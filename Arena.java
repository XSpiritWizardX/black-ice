import java.awt.*;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.Random;
import javax.swing.*;

// A single host simulates the arena. Clients send controls and receive snapshots.
final class Arena {
    static final int PORT=38625, VERSION=0x42494332;
    static final Color BLUE=new Color(39,204,255), PINK=new Color(255,92,132);
    static final Rectangle START=new Rectangle(194,583,332,52);
    static final String[] MODES={"Co-op (2-8)", "1 vs 1", "2 vs 2", "3 vs 3", "4 vs 4"};
    final Main game;
    final boolean host;
    final ServerSocket listener;
    final Socket[] connections=new Socket[8];
    final String[] names=new String[8];
    final Input[] controls=new Input[8];
    final Random rng=new Random();
    volatile boolean closed;
    volatile String error="";
    volatile int me;
    volatile World view=new World();
    int remaining, tick, spawnDelay, pickupDelay, teamSize;
    boolean bossPending;
    static final int BOSS=3;
    enum Power { NONE, HEAL, SHIELD, RAPID, DOUBLE }
    static final Power[] POWERS=Power.values();
    volatile String address="localhost";

    record Input(int dx,int dy,int x,int y,boolean fire) {
        void write(DataOutputStream out) throws IOException {
            out.writeByte(dx); out.writeByte(dy); out.writeShort(x); out.writeShort(y); out.writeBoolean(fire);
        }
        static Input read(DataInputStream in) throws IOException {
            return new Input(Integer.signum(in.readByte()),Integer.signum(in.readByte()),
                in.readShort(),in.readShort(),in.readBoolean());
        }
    }
    static final Input IDLE=new Input(0,0,0,0,false);

    static class Body {
        double x,y,vx,vy;
        int hp,team,cooldown,shield;
        String name="";
        Body(double x,double y,int team,int hp) {
            this.x=x; this.y=y; this.team=team; this.hp=hp;
        }
        double distance(Body b) { return Math.hypot(x-b.x,y-b.y); }
        void write(DataOutputStream out) throws IOException {
            out.writeShort((int)x); out.writeShort((int)y); out.writeByte(team);
            out.writeByte(hp); out.writeByte(shield);
        }
        static Body read(DataInputStream in) throws IOException {
            Body b=new Body(in.readShort(),in.readShort(),in.readByte(),in.readByte());
            b.shield=in.readUnsignedByte();
            return b;
        }
    }

    static class World {
        int mode, seconds, wave, countdown, rapid, damage, pickupX, pickupY;
        Power pickup=Power.NONE;
        String effect="";
        boolean started;
        String result="";
        Body[] skiers=new Body[8];
        ArrayList<Body> shots=new ArrayList<>(), monsters=new ArrayList<>();
        void write(DataOutputStream out) throws IOException {
            out.writeByte(mode); out.writeBoolean(started); out.writeShort(seconds); out.writeUTF(result);
            for(Body b:skiers) {
                out.writeBoolean(b!=null);
                if(b!=null) { out.writeUTF(b.name); b.write(out); }
            }
            out.writeShort(shots.size());
            for(Body b:shots) b.write(out);
            out.writeShort(monsters.size());
            for(Body b:monsters) b.write(out);
            if(mode==0 && started) {
                out.writeInt(wave);
                out.writeShort(countdown);
                out.writeByte(pickup.ordinal());
                out.writeShort(pickupX); out.writeShort(pickupY);
                out.writeUTF(effect);
            }
        }
        static World read(DataInputStream in) throws IOException {
            World w=new World();
            w.mode=in.readUnsignedByte();
            if(w.mode>4) throw new IOException("Invalid match");
            w.started=in.readBoolean(); w.seconds=in.readUnsignedShort(); w.result=in.readUTF();
            for(int i=0;i<8;i++) if(in.readBoolean()) {
                String name=in.readUTF();
                w.skiers[i]=Body.read(in); w.skiers[i].name=name;
            }
            int shots=in.readUnsignedShort();
            if(shots>256) throw new IOException("Too many shots");
            for(int i=0;i<shots;i++) w.shots.add(Body.read(in));
            int enemies=in.readUnsignedShort();
            if(enemies>0 && (w.mode!=0 || !w.started))
                throw new IOException("Invalid wave");
            if(enemies>128) throw new IOException("Too many monsters");
            for(int i=0;i<enemies;i++) w.monsters.add(Body.read(in));
            if(w.mode==0 && w.started) {
                w.wave=in.readInt();
                w.countdown=in.readUnsignedShort();
                int power=in.readUnsignedByte();
                if(w.wave<1 || power>=POWERS.length) throw new IOException("Invalid co-op state");
                w.pickup=POWERS[power];
                w.pickupX=in.readShort(); w.pickupY=in.readShort();
                w.effect=in.readUTF();
            }
            return w;
        }
    }

    static Arena choose(Main g) {
        int choice=JOptionPane.showOptionDialog(g,"Use a trusted network. Each player runs one game.",
            "Multiplayer",JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,
            new String[]{"Host match","Join match","Cancel"},"Host match");
        try {
            if(choice==0) {
                String mode=(String)JOptionPane.showInputDialog(g,"Choose a match","Host",
                    JOptionPane.PLAIN_MESSAGE,null,MODES,MODES[0]);
                if(mode!=null) return new Arena(g,g.username,java.util.Arrays.asList(MODES).indexOf(mode),null);
            } else if(choice==1) {
                String ip=JOptionPane.showInputDialog(g,"Host address (TCP port "+PORT+")","localhost");
                if(ip!=null && !ip.isBlank()) return new Arena(g,g.username,0,ip.trim());
            }
        } catch(IOException e) { JOptionPane.showMessageDialog(g,"Cannot host match: "+e.getMessage()); }
        return null;
    }

    Arena(Main game,String name,int mode,String ip) throws IOException {
        this.game=game;
        host=ip==null;
        listener=host ? new ServerSocket(PORT) : null;
        if(host) {
            view.mode=mode;
            names[0]=name;
            lobby();
            Thread.startVirtualThread(this::accept);
        } else {
            me=-1;
            Thread.startVirtualThread(()->join(ip,name));
        }
    }

    // Browser matches use the web service for transport.
    Arena(String name,int mode) {
        game=null;
        host=true;
        listener=null;
        view.mode=mode;
        names[0]=name;
        controls[0]=IDLE;
        lobby();
    }

    void accept() {
        try {
            address=NetworkInterface.networkInterfaces()
                .flatMap(NetworkInterface::inetAddresses)
                .filter(ip->ip instanceof Inet4Address && !ip.isLoopbackAddress())
                .sorted(java.util.Comparator.comparing(ip->!ip.isSiteLocalAddress()))
                .map(InetAddress::getHostAddress).findFirst().orElse("localhost");
        } catch(SocketException ignored) {}
        while(!closed) try {
            Socket s=listener.accept();
            Thread.startVirtualThread(()->serve(s));
        } catch(IOException e) {
            if(!closed) error="Listener stopped";
            break;
        }
    }

    int capacity() { return view.mode==0?8:view.mode*2; }
    synchronized void lobby() {
        for(int i=0;i<8;i++) {
            if(names[i]==null) { view.skiers[i]=null; continue; }
            int team=view.mode==0?0:i%2;
            Body b=new Body(90+(i/2)*180,team==0?595:155,team,8);
            if(view.mode==0) { b.x=90+(i%4)*180; b.y=320+(i/4)*130; }
            b.name=names[i];
            view.skiers[i]=b;
        }
    }

    synchronized int register(Socket s,String name) {
        if(closed || view.started || !name.matches("[A-Za-z0-9 _-]{1,16}") || name.isBlank()) return -1;
        for(int i=1;i<capacity();i++) if(names[i]==null) {
            names[i]=name; connections[i]=s; controls[i]=IDLE;
            lobby();
            return i;
        }
        return -1;
    }

    void serve(Socket s) {
        int id=-1;
        try(s) {
            s.setSoTimeout(6000); s.setTcpNoDelay(true);
            DataInputStream in=new DataInputStream(s.getInputStream());
            DataOutputStream out=new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            if(in.readInt()!=VERSION) return;
            id=register(s,in.readUTF());
            out.writeByte(id); out.flush();
            if(id<0) return;
            while(!closed) {
                Input input=Input.read(in);
                byte[] frame;
                synchronized(this) {
                    controls[id]=input;
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    view.write(new DataOutputStream(bytes));
                    frame=bytes.toByteArray();
                }
                out.write(frame); out.flush();
                Thread.sleep(22);
            }
        } catch(IOException ignored) {
        } catch(InterruptedException e) { Thread.currentThread().interrupt(); }
        finally {
            if(id>=0) synchronized(this) {
                connections[id]=null; names[id]=null;
                if(view.started) view.skiers[id].hp=0;
                else lobby();
            }
        }
    }

    volatile Input local=IDLE;
    void join(String ip,String name) {
        try(Socket s=new Socket()) {
            synchronized(this) { if(closed) return; connections[0]=s; }
            s.connect(new InetSocketAddress(ip,PORT),5000);
            s.setSoTimeout(6500); s.setTcpNoDelay(true);
            DataInputStream in=new DataInputStream(new BufferedInputStream(s.getInputStream()));
            DataOutputStream out=new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            out.writeInt(VERSION); out.writeUTF(name); out.flush();
            me=in.readByte();
            if(me<0 || me>=8) { error="Match full or already started"; return; }
            while(!closed) {
                local.write(out); out.flush();
                view=World.read(in);
            }
        } catch(IOException e) {
            if(!closed && view.result.isEmpty()) error="Host unreachable or disconnected";
        }
    }

    synchronized void close() {
        closed=true;
        if(listener!=null) try { listener.close(); } catch(IOException ignored) {}
        for(Socket s:connections) if(s!=null) try { s.close(); } catch(IOException ignored) {}
    }

    int count(World w) {
        int n=0;
        for(Body b:w.skiers) if(b!=null) n++;
        return n;
    }
    boolean ready(World w) { return count(w)>=(w.mode==0?2:w.mode*2); }

    synchronized void start() {
        if(!host || view.started || !ready(view)) return;
        view.started=true;
        if(view.mode==0) nextWave();
        else view.seconds=120;
    }

    void nextWave() {
        World w=view;
        w.wave++;
        teamSize=0;
        for(int i=0;i<8;i++) {
            if(names[i]==null) continue;
            teamSize++;
            Body b=w.skiers[i];
            if(b.hp<=0) { b.hp=4; b.shield=120; }
        }
        w.shots.clear();
        w.countdown=w.wave==1?0:180;
        bossPending=w.wave%5==0;
        remaining=(3+w.wave)*teamSize;
        spawnDelay=0;
        pickupDelay=0;
        w.pickup=Power.NONE;
    }

    void powerUps(World w) {
        if(w.rapid>0) w.rapid--;
        if(w.damage>0) w.damage--;
        if(w.countdown>0) return;
        if(pickupDelay--<=0) {
            // Offer a pickup each wave and refresh it during longer waves.
            w.pickup=POWERS[1+rng.nextInt(POWERS.length-1)];
            w.pickupX=70+rng.nextInt(581);
            w.pickupY=145+rng.nextInt(477);
            pickupDelay=600;
        }
        if(w.pickup==Power.NONE) return;
        for(Body b:w.skiers) {
            if(b==null || b.hp<=0 || Math.hypot(b.x-w.pickupX,b.y-w.pickupY)>35) continue;
            if(w.pickup==Power.HEAL) {
                boolean injured=false;
                for(Body ally:w.skiers) if(ally!=null && ally.hp>0 && ally.hp<8) injured=true;
                if(!injured) return;
            }
            for(Body ally:w.skiers) if(ally!=null && ally.hp>0) {
                if(w.pickup==Power.HEAL) ally.hp=Math.min(8,ally.hp+3);
                if(w.pickup==Power.SHIELD) ally.shield=240;
            }
            if(w.pickup==Power.RAPID) w.rapid=480;
            if(w.pickup==Power.DOUBLE) w.damage=480;
            w.pickup=Power.NONE;
            break;
        }
    }

    void advanceEnemies(World w) {
        if(w.countdown>0) { w.countdown--; return; }
        // Limit simultaneous bodies and movement speed, not the number of waves.
        if(remaining>0 && --spawnDelay<=0 && w.monsters.size()<96) {
            spawnDelay=Math.max(4,42/teamSize-(w.wave-1)/2);
            if(bossPending) {
                w.monsters.add(new Body(360,65,BOSS,Math.min(120,12+teamSize*6+w.wave)));
                bossPending=false;
            } else {
                remaining--;
                w.monsters.add(new Body(30+rng.nextInt(660),rng.nextBoolean()?60:714,2,
                    Math.min(100,2+(w.wave-1)/2)));
            }
        }
        double speed=Math.min(4.8,1.7+.17*w.wave);
        for(Body f:w.monsters) {
            Body target=null;
            for(Body b:w.skiers) if(b!=null && b.hp>0 && (target==null ||
                    f.distance(b)<f.distance(target))) target=b;
            if(target==null) break;
            boolean boss=f.team==BOSS;
            double d=Math.max(1,f.distance(target));
            double step=(boss ? .78 : 1)*speed/d;
            f.x+=(target.x-f.x)*step;
            f.y+=(target.y-f.y)*step;
            if(d<(boss?49:31) && target.shield==0) {
                target.hp=Math.max(0,target.hp-(boss?2:1));
                target.shield=45;
                if(!boss) f.hp=0;
            }
        }
    }

    int axis(int negative,int positive,int altNeg,int altPos) {
        return (game.keys[positive]||game.keys[altPos]?1:0)-(game.keys[negative]||game.keys[altNeg]?1:0);
    }

    void step() {
        double scale=game.viewScale();
        if(scale<=0) return;
        local=new Input(axis(37,39,'A','D'),axis(38,40,'W','S'),
            (int)((game.mouseX-game.getWidth()/2.0)/scale+360),
            (int)((game.mouseY-game.getHeight()/2.0)/scale+380),game.aiming);
        if(host) simulate(local);
    }

    synchronized void simulate(Input input) {
        World w=view;
        if(!w.started || !w.result.isEmpty()) return;
        controls[0]=input;
        tick++;
        if(w.mode==0) powerUps(w);
        for(int i=0;i<8;i++) {
            Body b=w.skiers[i];
            if(b==null || b.hp<=0) continue;
            Input cmd=controls[i];
            double pace=cmd.dx*cmd.dy==0?4.5:3.18;
            b.x=Math.clamp(b.x+pace*cmd.dx,22,698);
            b.y=Math.clamp(b.y+pace*cmd.dy,92,681);
            if(b.shield>0) b.shield--;
            if(b.cooldown>0) b.cooldown--;
            if(cmd.fire && b.cooldown==0) {
                double angle=Math.atan2(cmd.y-b.y,cmd.x-b.x);
                Body shot=new Body(b.x,b.y,b.team,1);
                shot.vx=11*Math.cos(angle); shot.vy=11*Math.sin(angle);
                w.shots.add(shot);
                b.cooldown=w.rapid>0?5:12;
            }
        }
        if(w.mode==0) advanceEnemies(w);
        for(Body shot:w.shots) {
            shot.x+=shot.vx; shot.y+=shot.vy;
            if(w.mode==0) {
                for(Body f:w.monsters) if(f.hp>0 && shot.distance(f)<(f.team==BOSS?45:25)) {
                    f.hp=Math.max(0,f.hp-(w.damage>0?2:1)); shot.hp=0; break;
                }
            } else {
                for(Body b:w.skiers) if(b!=null && b.hp>0 && b.team!=shot.team && shot.distance(b)<22) {
                    if(b.shield==0) { b.hp--; b.shield=14; }
                    shot.hp=0; break;
                }
            }
        }
        w.shots.removeIf(b->b.hp==0 || b.x<0 || b.x>720 || b.y<55 || b.y>720);
        w.monsters.removeIf(b->b.hp==0);
        int[] hp=new int[2];
        for(Body b:w.skiers) if(b!=null) hp[b.team]+=b.hp;
        if(w.mode==0) {
            if(hp[0]==0) w.result="Wipe on wave "+w.wave;
            else if(remaining==0 && w.monsters.isEmpty()) nextWave();
            w.effect=(w.rapid>0?"RAPID "+((w.rapid+59)/60)+"s  ":"")
                +(w.damage>0?"2x "+((w.damage+59)/60)+"s":"");
        } else {
            w.seconds=Math.max(0,120-tick/60);
            if(hp[0]==0 || hp[1]==0 || w.seconds==0)
                w.result=hp[0]==hp[1]?"Draw":hp[0]>hp[1]?"Blue wins!":"Red wins!";
        }
    }

    Color color(Body b) { return b.team==0?BLUE:PINK; }

    synchronized void draw(Graphics2D g) {
        World w=view;
        g.setColor(Main.INK); g.fillRect(0,0,720,760);
        game.lights(g,12);
        game.label(g,"ESC   /   Leave match",360,745,16,Main.GOLD);
        if(!error.isEmpty() || me<0) {
            game.label(g,error.isEmpty()?"Connecting...":error,360,365,23,Main.GOLD);
            return;
        }
        if(!w.started) {
            game.label(g,"BLACK ICE   /   "+MODES[w.mode],360,88,30,Color.WHITE);
            game.label(g,host?"Host: "+address+"   /   TCP "+PORT:"Waiting for the host",360,124,17,Main.GOLD);
            for(int i=0;i<8;i++) {
                Body b=w.skiers[i];
                if(b==null) continue;
                int x=190+(i%2)*340,y=215+(i/2)*65;
                game.label(g,(i==me?"> ":"")+(i+1)+"  "+b.name,x,y,19,color(b));
            }
            if(w.mode!=0) game.label(g,"BLUE                    RED",360,167,16,Color.WHITE);
            game.label(g,w.mode==0?"Endless waves  /  Pickups help the team":"Last team standing or most HP at timeout",360,495,20,Color.WHITE);
            game.label(g,"Equal stats   /   WASD or arrows   /   Hold to fire",360,537,16,Main.MINT);
            String status=ready(w)?(host?"START  /  ENTER":"Waiting for host"):"Players: "+count(w)+" / "+(w.mode==0?"2 minimum":w.mode*2);
            game.button(g,START,status,ready(w)&&host?Main.GOLD:Color.LIGHT_GRAY,Main.INK);
            game.label(g,"Host leaving ends the match",360,680,15,Color.LIGHT_GRAY);
            return;
        }
        g.setPaint(new GradientPaint(0,65,new Color(66,79,102),0,710,new Color(135,151,173)));
        g.fillRect(0,65,720,645);
        for(int i=0;i<52;i++) {
            g.setColor(new Color(255,255,255,90));
            g.fillRect(i*173%720,80+i*127%610,3,6);
        }
        Body self=w.skiers[me];
        String status=w.mode==0?"Wave "+w.wave+(w.wave%5==0?"  BOSS":""):MODES[w.mode]+"   "+w.seconds+"s";
        game.label(g,status,165,51,19,Main.GOLD);
        if(self!=null) game.label(g,self.hp>0?"P"+(me+1)+"   HP "+self.hp+"/8":"Spectating",530,51,19,color(self));
        if(w.mode==0) {
            if(w.pickup!=Power.NONE) {
                g.setColor(Main.INK); g.fillRoundRect(w.pickupX-37,w.pickupY-17,74,34,12,12);
                g.setColor(Main.MINT); g.drawRoundRect(w.pickupX-37,w.pickupY-17,74,34,12,12);
                game.label(g,w.pickup.name(),w.pickupX,w.pickupY+6,16,Main.MINT);
            }
            if(!w.effect.isEmpty()) game.label(g,w.effect,350,51,15,Main.MINT);
            for(Body f:w.monsters) {
                boolean boss=f.team==BOSS;
                game.sprite(g,Main.monsters[boss?8:(w.wave-1)%8],f.x,f.y,boss?94:48);
                if(boss) game.label(g,"HP "+f.hp,(int)f.x,(int)f.y+48,17,Main.GOLD);
            }
        }
        for(int i=0;i<8;i++) {
            Body b=w.skiers[i];
            if(b==null || b.hp<=0) continue;
            int x=(int)b.x,y=(int)b.y;
            g.setColor(color(b)); g.fillOval(x-21,y-21,42,42);
            game.sprite(g,"skier",x,y,39);
            if(i==me || b.shield>0) {
                g.setColor(b.shield>0?Color.WHITE:Main.GOLD);
                g.setStroke(new BasicStroke(3)); g.drawOval(x-24,y-24,48,48);
            }
            g.setColor(Main.INK); g.fillRect(x-19,y-41,38,16);
            game.label(g,"P"+(i+1),x,y-29,13,Color.WHITE);
            g.setColor(color(b)); g.fillRect(x-16,y+24,b.hp*4,4);
        }
        for(Body shot:w.shots) {
            int x=(int)shot.x,y=(int)shot.y;
            g.setColor(color(shot)); g.fillOval(x-8,y-8,16,16);
            g.setColor(Color.WHITE); g.fillOval(x-5,y-5,10,10);
        }
        if(w.countdown>0 && w.result.isEmpty()) {
            g.setColor(Main.INK); g.fillRect(0,330,720,81);
            game.label(g,"Wave "+w.wave+(w.wave%5==0?" / BOSS":"")+" in "+((w.countdown+59)/60),360,366,25,Main.GOLD);
            game.label(g,"Survive to bring fallen teammates back",360,394,17,Main.MINT);
        }
        if(!w.result.isEmpty()) {
            g.setColor(Main.INK); g.fillRect(0,300,720,145);
            game.label(g,w.result,360,368,37,Main.GOLD);
            game.label(g,"ESC to return to menu",360,410,18,Color.WHITE);
        }
    }
}

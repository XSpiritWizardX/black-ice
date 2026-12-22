import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public class Web {
    static final Map<String,Room> rooms = new HashMap<>();
    static final Map<String,Player> players = new HashMap<>();
    static class Room {
        Arena arena;
        Player[] seats = new Player[8];
        Room(String name,int mode) { arena=new Arena(name,mode); }
    }
    static class Player {
        String token=UUID.randomUUID().toString();
        long seen=System.nanoTime();
        int seq=-1;
        boolean streaming;
        Room room;
        int id;
    }

    static void leave(Player p) {
        Room r=p.room;
        Arena a=r.arena;
        if(p.id==0) {
            rooms.values().remove(r);
            for(Player other:r.seats) if(other!=null) players.remove(other.token);
        } else {
            players.remove(p.token);
            r.seats[p.id]=null;
            a.names[p.id]=null;
            if(a.view.started) a.view.skiers[p.id].hp=0;
            else a.lobby();
        }
    }

    static synchronized void tick() {
        long now=System.nanoTime();
        for(Player p:List.copyOf(players.values())) {
            if(!players.containsKey(p.token)) continue;
            long idle=now-p.seen;
            if(idle>20_000_000_000L) leave(p);
            else if(idle>500_000_000L) p.room.arena.controls[p.id]=Arena.IDLE;
        }
        for(Room r:rooms.values()) r.arena.simulate(r.arena.controls[0]);
    }

    static synchronized String command(String body) {
        String[] v=body.split(",");
        if(v[0].equals("new") || v[0].equals("join")) {
            String name=v[1], code=v[2];
            if(!name.matches("[A-Za-z0-9 _-]{1,16}") || name.isBlank()) return "Invalid name";
            Room r;
            int id=0;
            if(v[0].equals("new")) {
                if(!code.matches("[0-5]")) return "Invalid mode";
                if(rooms.size()>=100) return "Server full";
                do code=UUID.randomUUID().toString().substring(0,8);
                while(rooms.containsKey(code));
                r=new Room(name,Integer.parseInt(v[2]));
                rooms.put(code,r);
            } else {
                r=rooms.get(code);
                if(r==null) return "Room not found";
                id=r.arena.register(null,name);
                if(id<0) return "Room full or already playing";
            }
            Player p=new Player();
            p.room=r;
            p.id=id;
            players.put(p.token,p);
            r.seats[id]=p;
            return "ok,"+p.token+","+code+","+id;
        }
        Player p=players.get(v[1]);
        if(p==null) return "Room closed";
        Arena a=p.room.arena;
        switch(v[0]) {
            case "leave" -> leave(p);
            case "start" -> { if(p.id==0) a.start(); }
            case "input" -> {
                int seq=Integer.parseInt(v[2]);
                if(seq>p.seq) {
                    a.controls[p.id]=new Arena.Input(Integer.signum(Integer.parseInt(v[3])),
                        Integer.signum(Integer.parseInt(v[4])),Short.parseShort(v[5]),
                        Short.parseShort(v[6]),v[7].equals("1"));
                    p.seq=seq;
                    p.seen=System.nanoTime();
                }
            }
        }
        return "ok";
    }

    static void stream(HttpExchange x,String token) throws Exception {
        Player p;
        synchronized(Web.class) {
            p=players.get(token);
            if(p==null || p.streaming) { x.sendResponseHeaders(409,-1); return; }
            p.streaming=true;
        }
        try {
            x.getResponseHeaders().set("Content-Type","application/octet-stream");
            x.getResponseHeaders().set("X-Accel-Buffering","no");
            x.sendResponseHeaders(200,0);
            var out=new DataOutputStream(x.getResponseBody());
            while(true) {
                var bytes=new ByteArrayOutputStream();
                synchronized(Web.class) {
                    if(!players.containsKey(token)) return;
                    p.room.arena.view.write(new DataOutputStream(bytes));
                }
                out.writeShort(bytes.size());
                bytes.writeTo(out);
                out.flush();
                Thread.sleep(33);
            }
        } finally {
            synchronized(Web.class) { p.streaming=false; }
        }
    }

    // Pre-scale the original sprites once, exactly as Main does on desktop.
    static final Map<String,byte[]> sprites = new HashMap<>();
    static void loadSprites() throws IOException {
        try(var files=Files.walk(Path.of("images"))) {
            for(Path file:files.filter(f->f.toString().endsWith(".png")).toList()) {
                String path=file.toString().replace(File.separatorChar,'/');
                var bytes=new ByteArrayOutputStream();
                javax.imageio.ImageIO.write(Main.readSprite(path.substring(7,path.length()-4)),"png",bytes);
                sprites.put("/"+path,bytes.toByteArray());
            }
        }
    }

    // Publisher IDs are public identifiers, not API keys. Only permit the
    // exact AdSense pattern before interpolating it into HTML or ads.txt.
    static String publisherId(String configured) {
        if(configured==null) return "";
        String id=configured.trim();
        if(id.matches("pub-[0-9]{16}")) id="ca-"+id;
        return id.matches("ca-pub-[0-9]{16}")?id:"";
    }

    static boolean adTestMode() {
        return "true".equalsIgnoreCase(System.getenv("WEB_AD_TEST_MODE"));
    }

    static String adTags(String publisher,boolean testMode) {
        if(publisher.isEmpty()) return "<script>window.blackIceAdsTestMode="+testMode+";</script><script src=\"/ads.js\"></script>";
        return "<meta name=\"google-adsense-account\" content=\""+publisher+"\">\n"+
            "<script>window.blackIceAdsEnabled=true;window.blackIceAdsTestMode="+testMode+";</script>\n"+
            "<script src=\"/ads.js\"></script>\n"+
            "<script async "+
            (testMode?"data-adbreak-test=\"on\" ":"")+
            "data-ad-frequency-hint=\"120s\" src=\"https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js?client="+
            publisher+"\" crossorigin=\"anonymous\" onload=\"googleAds.tagLoaded()\" onerror=\"googleAds.tagFailed()\"></script>";
    }

    static void handle(HttpExchange x) {
        try(x) {
            String path=x.getRequestURI().getPath();
            x.getResponseHeaders().set("Cache-Control","no-store");
            byte[] data;
            String type="text/plain";
            if(path.equals("/health")) data="ok".getBytes();
            else if(x.getRequestMethod().equals("POST") &&
                    "1".equals(x.getRequestHeaders().getFirst("X-Game"))) {
                String body=new String(x.getRequestBody().readNBytes(129),UTF_8);
                if(body.length()>128) { x.sendResponseHeaders(413,-1); return; }
                if(path.equals("/stream")) { stream(x,body); return; }
                String result;
                try { result=command(body); }
                catch(IllegalArgumentException | IndexOutOfBoundsException e) { result="Invalid request"; }
                data=result.getBytes(UTF_8);
            } else if(path.equals("/ads.txt")) {
                String publisher=publisherId(System.getenv("WEB_AD_PUB_ID"));
                if(publisher.isEmpty()) { x.sendResponseHeaders(404,-1); return; }
                data=("google.com, "+publisher.substring(3)+", DIRECT, f08c47fec0942fa0\n").getBytes(UTF_8);
            } else if(path.equals("/") || path.equals("/ad-test")) {
                type="text/html; charset=utf-8";
                String publisher=publisherId(System.getenv("WEB_AD_PUB_ID"));
                boolean testMode=adTestMode() || path.equals("/ad-test");
                if(path.equals("/ad-test")) x.getResponseHeaders().set("X-Robots-Tag","noindex, nofollow");
                data=Files.readString(Path.of("web/index.html"),UTF_8)
                    .replace("<!-- GOOGLE_ADS -->",adTags(publisher,testMode)).getBytes(UTF_8);
            } else if(Set.of("/privacy-policy","/data-policy","/how-to-play","/rules").contains(path)) {
                // Standalone, crawlable documents; never inject advertising or consent tags.
                type="text/html; charset=utf-8";
                data=Files.readAllBytes(Path.of("web"+path+".html"));
            } else if(path.equals("/policy.css")) {
                type="text/css; charset=utf-8";
                data=Files.readAllBytes(Path.of("web/policy.css"));
            } else if(Set.of("/game.js","/solo.js","/ads.js","/data-controls.js").contains(path)) {
                type="text/javascript; charset=utf-8";
                data=Files.readAllBytes(Path.of("web"+path));
            } else if(sprites.containsKey(path)) {
                type="image/png";
                data=sprites.get(path);
            } else if(path.matches("/audio/(music|sfx)/[a-z_]+[.]wav")) {
                Path audio=Path.of("corrupted_descent_audio"+path.substring(6));
                if(!Files.isRegularFile(audio)) { x.sendResponseHeaders(404,-1); return; }
                x.getResponseHeaders().set("Content-Type","audio/wav");
                x.getResponseHeaders().set("Cache-Control","public, max-age=86400");
                x.sendResponseHeaders(200,Files.size(audio));
                Files.copy(audio,x.getResponseBody());
                return;
            } else { x.sendResponseHeaders(404,-1); return; }
            x.getResponseHeaders().set("Content-Type",type);
            x.sendResponseHeaders(200,data.length);
            x.getResponseBody().write(data);
        } catch(IOException ignored) {
        } catch(Exception e) { e.printStackTrace(); }
    }

    public static void main(String[] args) throws IOException {
        loadSprites();
        int port=Integer.parseInt(System.getenv().getOrDefault("PORT","10000"));
        var server=HttpServer.create(new InetSocketAddress("0.0.0.0",port),0);
        server.createContext("/",Web::handle);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate(Web::tick,0,16666667,TimeUnit.NANOSECONDS);
        server.start();
    }
}

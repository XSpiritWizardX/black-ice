import java.io.*;

// Run with java -ea ArenaTest after compiling the game and this file.
public class ArenaTest {
    static Arena match() {
        Arena a=new Arena("Host",0);
        a.register(null,"Guest");
        a.rng.setSeed(17);
        a.start();
        return a;
    }
    static Arena.World snapshot(Arena.World w) throws IOException {
        var bytes=new ByteArrayOutputStream();
        w.write(new DataOutputStream(bytes));
        return Arena.World.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
    }
    public static void main(String[] args) throws IOException {
        if(!ArenaTest.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        Arena a=match();
        Arena.World w=a.view;
        for(int n=1;n<=12;n++) {
            assert w.wave==n && w.result.isEmpty();
            assert a.remaining==(n+3)*2;
            for(int i=0;i<(n==1?0:180);i++) a.simulate(Arena.IDLE);
            assert w.monsters.isEmpty();
            a.simulate(Arena.IDLE);
            Arena.World client=snapshot(w);
            assert client.wave==n && client.pickup==w.pickup;
            assert (client.monsters.getFirst().team==Arena.BOSS)==(n%5==0);
            // Clear enemies immediately so we can exercise the real spawn schedule.
            for(int i=0;i<3000 && w.wave==n;i++) {
                w.monsters.clear();
                w.skiers[1].hp=0;
                a.simulate(Arena.IDLE);
            }
            assert w.wave==n+1 && w.skiers[1].hp==4;
        }
        a.names[1]=null;
        w.skiers[1].hp=0;
        a.nextWave();
        assert w.skiers[1].hp==0;
        w.skiers[0].hp=0;
        a.simulate(Arena.IDLE);
        assert w.result.contains("14");

        a=match();
        w=a.view;
        Arena.Body host=w.skiers[0],guest=w.skiers[1];
        a.pickupDelay=600;
        w.pickupX=(int)host.x; w.pickupY=(int)host.y;
        guest.hp=2;
        w.pickup=Arena.Power.HEAL;
        a.simulate(Arena.IDLE);
        assert guest.hp==5 && host.hp==8 && w.pickup==Arena.Power.NONE;
        w.pickup=Arena.Power.SHIELD;
        a.simulate(Arena.IDLE);
        assert guest.shield>230 && host.shield>230;
        w.pickup=Arena.Power.RAPID;
        a.simulate(new Arena.Input(0,0,90,0,true));
        assert host.cooldown==5;
        w.pickup=Arena.Power.DOUBLE;
        Arena.Body monster=new Arena.Body(host.x,host.y-22,2,3);
        w.monsters.add(monster);
        a.simulate(Arena.IDLE);
        assert monster.hp==1;
        assert snapshot(w).effect.contains("2x");
        a.spawnDelay=600;
        a.remaining=1;
        w.monsters.clear();
        for(int i=0;i<480;i++) a.simulate(Arena.IDLE);
        assert w.rapid==0 && w.damage==0 && w.effect.isEmpty();
        w.wave=70000;
        assert snapshot(w).wave==70000;
        System.out.println("Endless co-op tests passed");
        downhillRamp();
        downstream();
    }
    static void downhillRamp() {
        Arena game=new Arena("Host",Arena.DOWNHILL);
        game.register(null,"Guest");
        game.rng.setSeed(29);
        game.start();
        var w=game.view;
        assert w.course.size()==2 && w.course.stream().allMatch(p->p.team==Arena.COIN);
        int[] meters={0,39,40,199,200,649,650};
        int[] hazards={0,0,1,1,2,2,3};
        for(int i=0;i<meters.length;i++) {
            w.scroll=meters[i]*10;
            w.course.clear();
            game.addCourseRow(w,690);
            long count=w.course.stream().filter(p->p.team<=Arena.ROCK).count();
            assert count==hazards[i] && w.course.size()==count+1;
            var pickup=w.course.getLast();
            assert pickup.team>Arena.ROCK;
            assert w.course.stream().noneMatch(p->p!=pickup && p.x==pickup.x);
        }
        int[] speedMeters={0,74,75,249,250,549,550};
        int[] speeds={3,3,4,4,5,5,6};
        game.nextCourseRow=Integer.MAX_VALUE;
        for(int i=0;i<speedMeters.length;i++) {
            w.scroll=speedMeters[i]*10;
            int before=w.scroll;
            game.advanceDownhill(w);
            assert w.scroll-before==speeds[i];
        }
        w.monsters.clear();
        game.nextHunter=160;
        w.scroll=1590;
        game.advanceDownhill(w);
        assert w.monsters.isEmpty();
        w.scroll=1596;
        game.advanceDownhill(w);
        assert w.monsters.size()==1 && game.nextHunter==218;
        System.out.println("Downhill Co-op opening and staged difficulty checks passed");
    }

    static void downstream() throws IOException {
        Arena game=new Arena("Host",Arena.DOWNHILL);
        assert game.capacity()==8 && !game.ready(game.view);
        assert game.register(null,"Guest")==1;
        assert game.register(null,"Third")==2;
        game.rng.setSeed(29);
        game.start();
        var w=game.view;
        assert w.started && !w.course.isEmpty();
        var host=w.skiers[0]; var guest=w.skiers[1]; var third=w.skiers[2];
        guest.x=host.x; guest.y=host.y;
        w.course.clear();
        w.course.add(new Arena.Body(host.x,host.y+3,Arena.COIN,1));
        game.simulate(Arena.IDLE);
        assert w.coins==1 && w.course.isEmpty() && w.scroll==3;
        host.hp=4; guest.hp=4;
        w.course.add(new Arena.Body(host.x,host.y+3,Arena.HEAL,1));
        game.simulate(Arena.IDLE);
        assert host.hp==7 && guest.hp==7;
        w.course.add(new Arena.Body(host.x,host.y+3,Arena.SHIELD,1));
        game.simulate(Arena.IDLE);
        assert host.shield==240 && guest.shield==240 && third.shield==240;
        game.teamPickup(w,Arena.BOOST);
        int prior=w.scroll;
        game.simulate(Arena.IDLE);
        assert w.scroll-prior==6;
        w.course.add(new Arena.Body(510,600,Arena.TREE,1));
        w.course.add(new Arena.Body(610,600,Arena.COIN,1));
        guest.hp=0;third.hp=0;game.names[2]=null;
        w.scroll=2499;
        game.simulate(Arena.IDLE);
        assert guest.hp==4 && third.hp==0 && w.rally>0 && w.coins==4;
        var copy=snapshot(w);
        assert copy.mode==Arena.DOWNHILL && copy.rally==w.rally && copy.coins==w.coins
            && copy.scroll==w.scroll && copy.course.size()==w.course.size();
        w.scroll=4999;
        game.simulate(Arena.IDLE);
        assert w.monsters.stream().anyMatch(f->f.team==Arena.BOSS);
        host.hp=guest.hp=0;
        game.simulate(Arena.IDLE);
        assert w.result.contains("team coins");
        System.out.println("Downhill Co-op shared pickups, rally, and snapshot checks passed");
    }
}

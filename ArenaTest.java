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
    }
}

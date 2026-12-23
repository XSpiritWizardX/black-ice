public class SoloWeaponTest {
    static Main.Entity foe(double x) {
        var f=new Main.Entity("demon-deer",x,450);
        f.hp=5;
        return f;
    }
    static Main.Entity shot(String name,int age) {
        var b=new Main.Entity(name,360,450);
        b.age=age;
        if(Main.LANCE.equals(name)) b.pierced=new java.util.HashSet<>();
        return b;
    }
    public static void main(String[] args) throws Exception {
        if(!SoloWeaponTest.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        System.setProperty("java.awt.headless","true");
        Main g=new Main();
        g.setSize(Main.W,Main.H);
        g.mode=Main.Mode.RUN;
        g.reset();
        g.row(600,6); g.row(800,12);
        assert g.course.stream().filter(o->Main.LANCE.equals(o.name)).count()==1;
        assert g.course.stream().filter(o->Main.FROST.equals(o.name)).count()==1;
        g.course.clear();g.course.add(new Main.Entity(Main.LANCE,360,309));g.step();
        assert Main.LANCE.equals(g.weapon) && g.weaponTime==600;
        g.foes.clear();
        for(int x:new int[]{350,362,373,382}) g.foes.add(foe(x));
        g.balls.add(shot(Main.LANCE,0));g.step();
        assert g.foes.get(0).hp==3 && g.foes.get(1).hp==3 && g.foes.get(2).hp==3 && g.foes.get(3).hp==5;
        assert g.balls.isEmpty();
        g.foes.clear();g.foes.add(foe(360));g.balls.add(shot(Main.LANCE,0));
        g.step();g.step();assert g.foes.getFirst().hp==3;
        g.course.clear();g.course.add(new Main.Entity(Main.FROST,360,309));g.step();
        assert Main.FROST.equals(g.weapon) && g.weaponTime==600;
        g.foes.clear();g.balls.clear();
        for(int x:new int[]{360,430,490}) g.foes.add(foe(x));
        g.balls.add(shot(Main.FROST,0));g.step();
        assert g.foes.get(0).hp==3 && g.foes.get(1).hp==3 && g.foes.get(2).hp==5;
        assert g.foes.get(0).frozen==119 && g.foes.get(1).frozen==119 && g.foes.get(2).frozen==0;
        g.foes.clear();g.foes.add(foe(430));g.balls.add(shot(Main.FROST,24));g.step();
        assert g.foes.getFirst().hp==3 && g.foes.getFirst().frozen==119;
        g.weaponTime=1;g.aiming=true;g.cooldown=0;g.step();
        assert g.weapon==null && "snow".equals(g.balls.getFirst().name);
        g.reset();assert g.weapon==null && g.weaponTime==0;
        System.out.println("Desktop temporary weapon checks passed");
        assert Main.snowDensity(0)==95 && Main.snowDensity(600)>Main.snowDensity(200)
            && Main.snowDensity(1600)==Main.snowDensity(9999);
        assert g.nextStorm==10_001 && g.stormClock==0;
        g.campaignStage=1;g.scroll=100_000;
        g.stepWeather();
        assert g.stormClock==0 : "No warning at exactly 10,000 m";
        g.aiming=false;
        g.scroll=g.nextStorm*10-4;
        g.step();
        assert g.stormClock==Main.STORM_WARNING+Main.STORM_LENGTH && g.stormStrength()==0;
        g.mode=Main.Mode.PAUSE;
        g.step();
        assert g.stormClock==Main.STORM_WARNING+Main.STORM_LENGTH;
        g.mode=Main.Mode.RUN;
        for(int i=0;i<Main.STORM_WARNING+40;i++) g.stepWeather();
        assert g.stormClock==Main.STORM_LENGTH-40 && g.stormStrength()==1;
        var image=new java.awt.image.BufferedImage(Main.W,Main.H,java.awt.image.BufferedImage.TYPE_INT_RGB);
        var graphics=image.createGraphics();
        try { g.paint(graphics); } finally { graphics.dispose(); }
        g.stormClock=10;
        assert g.stormStrength()>0 && g.stormStrength()<1;
        for(int i=0;i<10;i++) g.stepWeather();
        assert g.stormClock==0 && g.nextStorm==12_501;
        g.scroll=125_000;
        g.stepWeather();
        assert g.stormClock==0;
        g.scroll=125_010;
        g.stepWeather();
        assert g.stormClock==Main.STORM_WARNING+Main.STORM_LENGTH;
        g.reset();
        assert g.scroll==0 && g.stormClock==0;
        System.out.println("Desktop snowfall and whiteout checks passed");

        // Temporary pickups enhance the starter without replacing its spread.
        assert new Main.Profile("Legacy",0,0,new int[g.levels.length]).starter().equals(Main.SNOW);
        g.starter=Main.SCATTER;
        g.reset(); g.aiming=false;
        g.mouseX=360; g.mouseY=650;
        g.throwBall();
        assert g.balls.size()==3 && g.balls.stream().allMatch(b->Main.SCATTER.equals(b.name));
        assert g.cooldown==20;
        assert g.balls.get(0).vx>0 && Math.abs(g.balls.get(1).vx)<.001 && g.balls.get(2).vx<0;
        g.balls.forEach(b->b.age=Main.SCATTER_LIFETIME);
        g.step();assert g.balls.isEmpty();
        g.levels[Main.Upgrade.TRIPLE.ordinal()]=1;
        g.volleys=0;g.throwBall();assert g.balls.size()==5;
        g.balls.clear();g.weapon=Main.LANCE;g.weaponTime=600;g.throwBall();
        assert g.balls.size()==3 && g.balls.stream().allMatch(b->Main.LANCE.equals(b.name)&&b.scatter);
        g.balls.clear();g.weaponTime=1;g.aiming=true;g.cooldown=0;g.step();
        assert g.weapon==null && Main.SCATTER.equals(g.starter) && g.balls.size()==3;
        g.aiming=false;g.balls.clear();g.doubleDamage=true;
        g.foes.clear();g.foes.add(foe(360));g.balls.add(shot(Main.SCATTER,0));g.step();
        assert g.foes.getFirst().hp==3;
        g.starter=Main.SNOW;g.levels[Main.Upgrade.TRIPLE.ordinal()]=0;g.reset();g.throwBall();
        assert g.balls.size()==1 && Main.SNOW.equals(g.balls.getFirst().name) && g.cooldown==11;
        System.out.println("Desktop starting weapon and scattergun checks passed");

        assert Main.MAX_LEVEL==10;
        java.util.Arrays.fill(g.levels,5);
        g.coins=100_000; g.mode=Main.Mode.TITLE; g.shop=true; g.shopPage=0;
        int spent=0;
        var buy=g.buyButton(Main.Upgrade.SPEED);
        for(int rank=5;rank<10;rank++) {
            spent+=g.price(Main.Upgrade.SPEED);
            g.menuClick(buy.getCenterX(),buy.getCenterY());
        }
        assert g.rank(Main.Upgrade.SPEED)==10 && g.coins==100_000-spent;
        g.menuClick(buy.getCenterX(),buy.getCenterY());
        assert g.rank(Main.Upgrade.SPEED)==10 && g.coins==100_000-spent;
        g.saveProgress();
        Main reloaded=new Main();
        assert reloaded.rank(Main.Upgrade.SPEED)==10 : "Rank 10 loads from the existing save format";
        assert Main.tripleSpread(5,1)==1 && Main.tripleSpread(10,1)==2;
        assert Main.tripleSpread(6,1)==1 && Main.tripleSpread(6,5)==2;
        java.util.Arrays.fill(g.levels,10);
        g.mode=Main.Mode.RUN; g.starter=Main.SNOW; g.reset(); g.boost=10;
        g.throwBall();
        assert g.lives==13 && g.balls.size()==5 && g.cooldown==1;
        g.balls.clear();g.starter=Main.SCATTER;g.throwBall();
        assert g.balls.size()==7 && g.cooldown==5;
        java.util.Arrays.fill(g.levels,0);g.reset();g.aiming=false;g.doubleDamage=false;
        assert g.foes.size()==2;
        assert Main.enemyInterval(0)==42 && Main.enemyInterval(8)==18;
        assert Main.enemyLimit(0)==9 && Main.enemyLimit(8)==25;
        assert Main.coinRadius(0)==72 && Main.coinRadius(10)==232;
        for(int i=1;i<=24;i++) {
            g.course.clear();g.row(800,i);
            assert g.course.stream().filter(o->o.name.equals("coin")).count()>=11;
            assert g.course.stream().filter(o->o.name.equals("deadwood") ||
                java.util.Arrays.asList(Main.hazards).contains(o.name)).count()==11;
        }
        g.course.clear();g.course.add(new Main.Entity("coin",420,309));
        int previous=g.coins;
        g.step(); assert g.coins==previous+1;
        g.foes.clear();g.balls.clear();
        Main.Entity ordinary=foe(360);
        g.damageSolo(ordinary,5);g.damageSolo(ordinary,5);
        assert g.coins==previous+2;
        Main.Entity boss=new Main.Entity("mountain_devourer",360,450);boss.hp=1;
        g.damageSolo(boss,1);assert g.coins==previous+10;
        System.out.println("Desktop progression, coin collection, enemy pacing and kill rewards passed");
        g.reset();g.mode=Main.Mode.RUN;g.aiming=false;g.scroll=99998;g.stormClock=100;g.boost=10;g.step();
        assert g.campaignArena&&g.scroll==100000&&g.course.isEmpty()&&g.foes.size()==1&&g.stormClock==0&&g.boost==0;
        Main.Entity elite=g.foes.getFirst();assert elite.elite&&elite.hp==140;
        g.keys['A']=true;
        for(int i=0;i<100;i++){g.shield=10;g.step();}
        g.keys['A']=false;
        assert g.arenaPlayerX==38&&g.scroll==100000&&g.course.isEmpty();
        g.enemyBolts.clear();g.arenaPlayerX=360;g.drift=0;elite.attack=0;elite.clock=44;elite.lock=360;g.shield=0;g.step();
        assert g.enemyBolts.size()==5;
        g.enemyBolts.clear();g.enemyBolts.add(new Main.Entity("enemyBolt",360,305));g.lives=10;g.shield=0;g.step();
        assert g.lives==8;
        g.enemyBolts.clear();elite.attack=1;elite.clock=59;elite.lock=360;g.shield=0;g.step();
        assert elite.y==305&&g.lives==5;
        elite.attack=2;elite.clock=49;g.shield=0;g.step();assert g.lives==3;
        g.arenaPlayerX=680;elite.clock=49;g.shield=0;g.step();assert g.lives==3;
        elite.clock=g.arenaPeriod-1;g.step();assert elite.attack==0&&elite.clock==0;
        var arenaGraphics=image.createGraphics();try{g.paint(arenaGraphics);}finally{arenaGraphics.dispose();}
        int before=g.coins;g.damageSolo(elite,elite.hp);g.step();
        assert g.campaignStage==1&&!g.campaignArena&&g.clearTicks==150&&g.coins==before+108;
        for(int i=0;i<151;i++)g.step();assert g.scroll>100000&&!g.course.isEmpty()&&g.coins==before+108;
        for(int stage=1;stage<11;stage++){
            g.scroll=Main.stageGate(stage)*10-1;g.clearTicks=0;g.step();
            assert g.campaignArena&&g.campaignStage==stage&&g.foes.size()==Main.bossCount(stage)&&g.course.isEmpty();
            int count=g.foes.size(); before=g.coins;
            if(count>1){g.damageSolo(g.foes.getFirst(),g.foes.getFirst().hp);g.step();assert g.campaignArena&&g.coins==before+8;}
            for(Main.Entity f:g.foes)g.damageSolo(f,f.hp);
            g.step();assert g.coins==before+8*count+Main.stageBonus(stage);
        }
        assert g.mode==Main.Mode.WON&&g.campaignStage==11&&g.scroll==350000;
        before=g.coins;g.step();assert before==g.coins;
        g.starter=Main.SCATTER;g.reset();g.weapon=Main.FROST;g.weaponTime=600;g.throwBall();
        assert g.balls.size()==3&&g.balls.stream().allMatch(b->b.scatter&&Main.FROST.equals(b.name))&&g.cooldown==20;
        System.out.println("Desktop eleven campaign arenas, attacks, rewards, victory and weapon enhancements passed");
    }
}

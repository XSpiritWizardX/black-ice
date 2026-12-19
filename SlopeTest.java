import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

public class SlopeTest {
    public static void main(String[] args) throws Exception {
        if(!SlopeTest.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        System.setProperty("java.awt.headless","true");
        Main g=new Main();
        g.setSize(Main.W,Main.H);
        g.mode=Main.Mode.RUN;
        g.reset();
        assert g.heading==0 && g.pendingHeading==-1;
        for(int h=0;h<8;h++) {
            boolean[] seen=new boolean[8];
            for(int roll=0;roll<7;roll++) {
                int n=Main.nextHeading(h,roll);
                assert n!=h && !seen[n];
                seen[n]=true;
            }
        }
        g.ticks=g.turnAt-Main.TURN_WARNING-1;
        g.step();
        int announced=g.pendingHeading;
        assert announced>0 && g.heading==0;
        g.step();
        assert g.pendingHeading==announced;
        g.mode=Main.Mode.PAUSE;
        int tick=g.ticks;
        g.step();
        assert g.ticks==tick && g.pendingHeading==announced;
        g.mode=Main.Mode.RUN;
        g.ticks=g.turnAt-1;
        g.step();
        assert g.heading==announced && g.pendingHeading==-1;
        assert Main.turnInterval(100)>Main.turnInterval(800) && Main.turnInterval(999999)==420;
        for(int h=0;h<8;h++) {
            g.reset();
            g.heading=h;
            g.step();
            assert Math.abs(g.cameraX-4*Main.SLOPE_X[h])<1e-9;
            assert Math.abs(g.cameraY-4*Main.SLOPE_Y[h])<1e-9;
        }
        g.reset();
        g.keys[KeyEvent.VK_W]=true;
        g.keys[KeyEvent.VK_D]=true;
        g.step();
        assert g.cameraX>0 && g.cameraY<4;
        assert Math.abs(g.drift+g.driftY)<1e-9;
        g.ticks=g.turnAt-Main.TURN_WARNING-1;
        g.step();
        var image=new BufferedImage(Main.W,Main.H,BufferedImage.TYPE_INT_RGB);
        var graphics=image.createGraphics();
        try { g.paint(graphics); } finally { graphics.dispose(); }
        System.out.println("Desktop eight-direction slope checks passed");
    }
}

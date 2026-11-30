import com.codingame.game.*;
import java.util.Random;

public class CollisionCheck {
    public static void main(String[] args) {
        // 1. Wall: a tank drives straight into an obstacle
        Game g = new Game(2, new Random(1));
        Rect r = g.obstacles.get(0);
        Tank t = g.tanks.get(0);
        for (Tank o : g.tanks) if (o != t) { o.x = 1550; o.y = 50 + 60 * o.id; }
        t.x = r.x - 45; t.y = r.y + r.h / 2; t.bodyAngle = 0;
        t.resetOrders(); t.moveX = r.x + 500; t.moveY = t.y;
        for (Tank o : g.tanks) if (o != t) o.resetOrders();
        g.turn = 1; g.simulateTurn();
        System.out.printf("wall: started 15 units from contact, moved %d, gap to wall now %.1f (expected 0..1)%n", t.x - t.prevX, r.distTo(t.x, t.y) - 30);

        // 2. Diagonal into a wall: should slide
        t.x = r.x - 31; t.y = r.y + r.h / 2; t.bodyAngle = 45;
        t.resetOrders(); t.moveX = t.x + 500; t.moveY = t.y + 500;
        g.simulateTurn();
        System.out.printf("slide: moved (%d,%d) along the wall%n", t.x - t.prevX, t.y - t.prevY);

        // 3. Head-on tanks (no obstacles)
        Game h = new Game(1, new Random(2));
        Tank a = h.tanks.get(0), b = h.tanks.get(1);
        a.x = 700; a.y = 450; a.bodyAngle = 0; b.x = 790; b.y = 450; b.bodyAngle = 180;
        a.resetOrders(); b.resetOrders(); a.moveX = 1500; a.moveY = 450; b.moveX = 100; b.moveY = 450;
        h.turn = 1; h.simulateTurn();
        System.out.printf("head-on: gap was 30, a moved %d, b moved %d, distance now %.0f (>= 60)%n", a.x - a.prevX, b.x - b.prevX, Math.hypot(a.x - b.x, a.y - b.y));

        // 4. Random fuzz: no tank ever overlaps an obstacle or another tank
        int bad = 0;
        Random rnd = new Random(3);
        for (long seed = 0; seed < 300; seed++) {
            Game f = new Game(3, new Random(seed));
            for (int turn = 1; turn <= 200; turn++) {
                f.turn = turn;
                for (Tank x : f.tanks) { x.resetOrders(); x.moveX = rnd.nextInt(1600); x.moveY = rnd.nextInt(900); }
                f.simulateTurn();
                for (Tank x : f.tanks) {
                    if (!x.isAlive()) continue; // wrecks do not block
                    if (!f.isFree(x.x, x.y)) bad++;
                    for (Tank y : f.tanks) if (x != y && y.isAlive() && Math.hypot(x.x - y.x, x.y - y.y) < 60) bad++;
                }
            }
        }
        System.out.println("fuzz (300 games x 200 turns, random moves): invalid positions = " + bad);
    }
}

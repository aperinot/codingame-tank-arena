import com.codingame.game.*;
import java.util.Random;

public class CommandCheck {
    static Tank fresh(Game g) {
        Tank t = g.tanks.get(0);
        t.x = 800; t.y = 450; t.bodyAngle = 0; t.turretAngle = 0;
        for (Tank o : g.tanks) { o.resetOrders(); if (o != t) { o.x = 100 + 60 * o.id; o.y = 60; } }
        return t;
    }
    public static void main(String[] args) throws Exception {
        Game g = new Game(1, new Random(1));
        Tank t = fresh(g); g.parseAction(t, "BACK 400 450"); g.simulateTurn();
        System.out.printf("BACK 400 450 (target behind): body %d, moved (%d,%d)  expected body 0, x -12%n", t.bodyAngle, t.x - t.prevX, t.y - t.prevY);
        t = fresh(g); g.parseAction(t, "BACK 800 900"); g.simulateTurn();
        System.out.printf("BACK 800 900 (target at 90 deg): body %d (rear turns towards target: expected 270)%n", t.bodyAngle);
        t = fresh(g); g.parseAction(t, "DRIVE 25 -30;TURN -40"); g.simulateTurn();
        System.out.printf("DRIVE 25 -30;TURN -40: body %d (exp 10), turret %d (exp 345), moved (%d,%d) (exp about -12,-2)%n", t.bodyAngle, t.turretAngle, t.x - t.prevX, t.y - t.prevY);
        t = fresh(g); g.parseAction(t, "MOVE 1200 450;DRIVE 0 5"); g.simulateTurn();
        System.out.printf("MOVE then DRIVE 0 5 (last wins): moved %d (exp 5)%n", t.x - t.prevX);
    }
}

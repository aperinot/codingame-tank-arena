import com.codingame.game.*;
import java.io.PrintWriter;
import java.util.Random;

/**
 * Dumps random games (random DRIVE / TURN / FIRE orders) so that the C++ boss simulation can be checked
 * against the real engine. Usage: SimDump file games
 */
public class SimDump {
    public static void main(String[] args) throws Exception {
        int games = Integer.parseInt(args[1]);
        Random rnd = new Random(42);
        try (PrintWriter out = new PrintWriter(args[0])) {
            out.println(games);
            for (int gi = 0; gi < games; gi++) {
                Game g = new Game(3, new Random(1000 + gi));
                out.println(g.obstacles.size());
                for (Rect r : g.obstacles) out.println(r.x + " " + r.y + " " + r.w + " " + r.h);
                int turns = 200;
                out.println(turns);
                for (int turn = 1; turn <= turns; turn++) {
                    g.turn = turn;
                    out.println(turn);
                    out.println(g.tanks.size());
                    for (Tank t : g.tanks) out.println(t.id + " " + t.owner + " " + t.x + " " + t.y + " " + t.bodyAngle + " " + t.turretAngle + " " + t.health + " " + t.cooldown);
                    out.println(g.bullets.size());
                    for (Bullet b : g.bullets) out.println(b.id + " " + b.shooterId + " " + b.x + " " + b.y + " " + b.angle);
                    for (Tank t : g.tanks) {
                        int dt = rnd.nextInt(21) - 10, sp = rnd.nextInt(33) - 12, tt = rnd.nextInt(31) - 15;
                        boolean fire = rnd.nextInt(3) == 0;
                        g.parseAction(t, "DRIVE " + dt + " " + sp + ";TURN " + tt + (fire ? ";FIRE" : ""));
                        out.println(dt + " " + sp + " " + tt + " " + (fire ? 1 : 0));
                    }
                    g.simulateTurn();
                    for (Tank t : g.tanks) out.println(t.id + " " + t.x + " " + t.y + " " + t.bodyAngle + " " + t.turretAngle + " " + t.health + " " + t.cooldown);
                    out.println(g.bullets.size());
                    for (Bullet b : g.bullets) out.println(b.id + " " + b.x + " " + b.y + " " + b.angle);
                }
            }
        }
    }
}

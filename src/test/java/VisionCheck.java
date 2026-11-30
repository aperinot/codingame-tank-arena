import com.codingame.game.*;
import java.util.Random;

/** Compares Game.canSee with a brute-force check (dense sampling of the line of sight). */
public class VisionCheck {
    static boolean inRect(Rect r, double x, double y) { return x > r.x && x < r.x + r.w && y > r.y && y < r.y + r.h; }
    public static void main(String[] args) {
        Random rnd = new Random(1);
        int checks = 0, mismatch = 0, blocked = 0;
        for (long seed = 0; seed < 400; seed++) {
            Game g = new Game(3, new Random(seed));
            Tank me = g.tanks.get(0), enemy = g.tanks.get(2);
            for (int k = 0; k < 200; k++) {
                me.x = 40 + rnd.nextInt(1520); me.y = 40 + rnd.nextInt(820); me.turretAngle = rnd.nextInt(360);
                enemy.x = 40 + rnd.nextInt(1520); enemy.y = 40 + rnd.nextInt(820);
                g.tanks.get(1).health = 0; // only one observer
                boolean inside = false;
                for (Rect r : g.obstacles) if (r.distTo(me.x, me.y) < 30 || r.distTo(enemy.x, enemy.y) < 30) inside = true;
                if (inside) continue;
                boolean los = true;
                for (int s = 0; s <= 4000 && los; s++) {
                    double x = me.x + (enemy.x - me.x) * s / 4000.0, y = me.y + (enemy.y - me.y) * s / 4000.0;
                    for (Rect r : g.obstacles) if (inRect(r, x, y)) { los = false; break; }
                }
                double d = Math.hypot(enemy.x - me.x, enemy.y - me.y);
                double diff = Math.abs(Geo.norm180(Geo.angleTo(me.x, me.y, enemy.x, enemy.y) - me.turretAngle));
                boolean expected = los && (d <= 300 || diff <= 30);
                if (!los) blocked++;
                checks++;
                if (expected != g.canSee(0, enemy)) mismatch++;
            }
        }
        System.out.println("checks " + checks + ", blocked by walls " + blocked + ", mismatches " + mismatch);
    }
}

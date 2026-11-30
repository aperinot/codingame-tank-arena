import com.codingame.game.*;
import java.util.List;
import java.util.Random;

/** Compares the drawn radar shape with a point-by-point visibility check. */
public class RadarCheck {
    static int SAMPLES = 400, SEEDS = 300;
    static boolean inPoly(List<int[]> poly, double x, double y) {
        boolean in = false;
        for (int i = 0, j = poly.size() - 1; i < poly.size(); j = i++) {
            double xi = poly.get(i)[0], yi = poly.get(i)[1], xj = poly.get(j)[0], yj = poly.get(j)[1];
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
        }
        return in;
    }
    static double edgeDist(List<int[]> poly, double x, double y) {
        double best = 1e9;
        for (int i = 0, j = poly.size() - 1; i < poly.size(); j = i++) {
            double ax = poly.get(j)[0], ay = poly.get(j)[1], bx = poly.get(i)[0], by = poly.get(i)[1];
            double dx = bx - ax, dy = by - ay, l2 = dx * dx + dy * dy;
            double u = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / l2));
            best = Math.min(best, Math.hypot(x - (ax + u * dx), y - (ay + u * dy)));
        }
        return best;
    }
    public static void main(String[] args) {
        if (args.length > 1) { SAMPLES = Integer.parseInt(args[0]); SEEDS = Integer.parseInt(args[1]); }
        Random rnd = new Random(5);
        long checks = 0, bad = 0; int badShapes = 0, shapes = 0;
        for (long seed = 0; seed < SEEDS; seed++) {
            Game g = new Game(3, new Random(seed));
            Tank t = g.tanks.get(0);
            for (int k = 0; k < 10; k++) {
                do { t.x = 40 + rnd.nextInt(1520); t.y = 40 + rnd.nextInt(820); } while (!g.isFree(t.x, t.y));
                t.turretAngle = rnd.nextInt(360);
                for (boolean cone : new boolean[] { true, false }) {
                    List<int[]> poly = RadarShape.polygon(g.obstacles, t, cone);
                    shapes++;
                    int b0 = (int) bad;
                    for (int s = 0; s < SAMPLES; s++) {
                        double x = rnd.nextDouble() * 1600, y = rnd.nextDouble() * 900;
                        if (edgeDist(poly, x, y) < 1.5) continue;
                        double d = Math.hypot(x - t.x, y - t.y);
                        double diff = Math.abs(Geo.norm180(Geo.angleTo(t.x, t.y, x, y) - t.turretAngle));
                        if (cone ? diff > 30 : d > 300) { if (inPoly(poly, x, y)) bad++; checks++; continue; }
                        if (!cone && d > 295) continue; // the disc is drawn as a polygon
                        boolean los = true;
                        for (Rect r : g.obstacles) if (r.segmentHit(t.x, t.y, x, y) >= 0) los = false;
                        checks++;
                        if (los != inPoly(poly, x, y)) bad++;
                    }
                    if (bad > b0) badShapes++;
                }
            }
        }
        System.out.printf("shapes %d (wrong: %d), points %d, wrong points %d%n", shapes, badShapes, checks, bad);
    }
}

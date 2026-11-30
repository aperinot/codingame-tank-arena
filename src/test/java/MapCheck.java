import com.codingame.game.*;
import java.util.Random;

/** Checks map/kit invariants over many seeds. */
public class MapCheck {
    public static void main(String[] args) {
        int bad = 0, kitsTotal = 0;
        double minKitKit = 1e9, minKitObs = 1e9, minObsCenter = 1e9, cover = 0, lastKitMax = 0;
        int fallback = 0, obsCount = 0, lastOutside = 0, minC = 999, maxC = 0, minW = 9999, maxW = 0, minH = 9999, maxH = 0;
        for (long seed = 0; seed < 5000; seed++) {
            Game g = new Game(3, new Random(seed));
            kitsTotal += g.kits.size();
            for (Kit a : g.kits) {
                for (Rect r : g.obstacles) minKitObs = Math.min(minKitObs, r.distTo(a.x, a.y));
                for (Kit b : g.kits) if (a != b) minKitKit = Math.min(minKitKit, Math.hypot(a.x - b.x, a.y - b.y));
            }
            if (g.kits.size() != 2 * Constants.KIT_TURNS.length) bad++;
            double c = 0;
            minC = Math.min(minC, g.obstacles.size()); maxC = Math.max(maxC, g.obstacles.size());
            for (Rect r : g.obstacles) { minW = Math.min(minW, r.w); maxW = Math.max(maxW, r.w); minH = Math.min(minH, r.h); maxH = Math.max(maxH, r.h); }
            for (Rect r : g.obstacles) { minObsCenter = Math.min(minObsCenter, r.distTo(800, 450)); c += r.w * (double) r.h; }
            cover += c / (1600.0 * 900); obsCount += g.obstacles.size();
            if (g.obstacles.size() > 0 && g.obstacles.get(0).x == 560 && g.obstacles.get(0).y == 200) fallback++;
            for (Kit k : g.kits) if (k.activeTurn == Constants.KIT_TURNS[Constants.KIT_TURNS.length - 1]) {
                double d = Math.hypot(k.x - 800, k.y - 450);
                lastKitMax = Math.max(lastKitMax, d);
                if (d > Constants.zoneRadius(k.activeTurn)) lastOutside++;
            }
        }
        System.out.printf("seeds with missing kits: %d, avg kits %.2f, min kit-kit %.0f, min kit-obstacle %.0f%n", bad, kitsTotal / 5000.0, minKitKit, minKitObs);
        System.out.printf("obstacles: avg %.1f rects, avg coverage %.1f%%, min distance to center %.0f, fallback layouts %d%n", obsCount / 5000.0, cover / 50.0, minObsCenter, fallback);
        System.out.printf("obstacleCount %d..%d, width %d..%d, height %d..%d%n", minC, maxC, minW, maxW, minH, maxH);
        System.out.printf("last kits: %d of %d outside the zone when they appear, max distance to center %.0f%n", lastOutside, 2 * 5000 - bad * 0, lastKitMax);
    }
}

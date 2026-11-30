package com.codingame.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Random but fair obstacle layouts: every piece is mirrored through the center of the arena, pieces keep a gap of
 * at least OBSTACLE_GAP between them and from the walls (so a tank can always drive around them), and spawn points
 * stay clear.
 */
public final class MapGenerator {
    private MapGenerator() {}

    private static final int STEP = 20;
    private static final int MARGIN = Constants.OBSTACLE_GAP;

    public static void generateObstacles(Random random, List<Rect> out, List<Tank> tanks) {
        double area = Constants.WIDTH * (double) Constants.HEIGHT;
        for (int attempt = 0; attempt < 400; attempt++) {
            List<Rect> rects = new ArrayList<>();
            int groups = 3 + random.nextInt(3); // 3..5 pieces per side
            int groupId = 0;
            for (int g = 0; g < groups; g++) {
                for (int tries = 0; tries < 60; tries++) {
                    List<Rect> piece = randomPiece(random, groupId);
                    if (piece == null) continue;
                    List<Rect> mirrored = new ArrayList<>();
                    for (Rect r : piece) mirrored.add(r.mirror(groupId + 1));
                    List<Rect> both = new ArrayList<>(piece);
                    both.addAll(mirrored);
                    if (fits(both, rects, tanks)) {
                        rects.addAll(both);
                        groupId += 2;
                        break;
                    }
                }
            }
            double covered = 0;
            for (Rect r : rects) covered += r.w * (double) r.h;
            double ratio = covered / area;
            if (rects.size() >= 6 && ratio >= 0.04 && ratio <= 0.12) {
                out.addAll(rects);
                return;
            }
        }
        // Fallback: a simple fair layout
        out.add(new Rect(560, 200, 60, 160, 0));
        out.add(new Rect(980, 540, 60, 160, 1));
        out.add(new Rect(720, 120, 160, 60, 2));
        out.add(new Rect(720, 720, 160, 60, 3));
    }

    private static int snap(int v) {
        return (v / STEP) * STEP;
    }

    private static int randRange(Random random, int lo, int hi) {
        return lo + random.nextInt(hi - lo + 1);
    }

    /** A crate, a wall or an L-shaped wall, placed at random. */
    private static List<Rect> randomPiece(Random random, int group) {
        List<Rect> piece = new ArrayList<>();
        int type = random.nextInt(3);
        int w, h;
        if (type == 0) { // crate
            w = snap(randRange(random, 60, 140));
            h = snap(randRange(random, 60, 140));
            int x = snap(randRange(random, MARGIN, Constants.WIDTH - MARGIN - w));
            int y = snap(randRange(random, MARGIN, Constants.HEIGHT - MARGIN - h));
            piece.add(new Rect(x, y, w, h, group));
        } else if (type == 1) { // straight wall
            int len = snap(randRange(random, 180, 340));
            boolean horizontal = random.nextBoolean();
            w = horizontal ? len : 40;
            h = horizontal ? 40 : len;
            int x = snap(randRange(random, MARGIN, Constants.WIDTH - MARGIN - w));
            int y = snap(randRange(random, MARGIN, Constants.HEIGHT - MARGIN - h));
            piece.add(new Rect(x, y, w, h, group));
        } else { // L-shape: a horizontal and a vertical arm sharing a corner
            int a = snap(randRange(random, 160, 260));
            int b = snap(randRange(random, 140, 220));
            int x = snap(randRange(random, MARGIN, Constants.WIDTH - MARGIN - a));
            int y = snap(randRange(random, MARGIN, Constants.HEIGHT - MARGIN - b));
            boolean top = random.nextBoolean();
            boolean left = random.nextBoolean();
            int hy = top ? y : y + b - 40;
            piece.add(new Rect(x, hy, a, 40, group));
            int vx = left ? x : x + a - 40;
            int vy = top ? y + 40 : y;
            piece.add(new Rect(vx, vy, 40, b - 40, group));
        }
        for (Rect r : piece) {
            if (r.x < MARGIN || r.y < MARGIN || r.x + r.w > Constants.WIDTH - MARGIN || r.y + r.h > Constants.HEIGHT - MARGIN) {
                return null;
            }
        }
        return piece;
    }

    private static boolean fits(List<Rect> candidate, List<Rect> existing, List<Tank> tanks) {
        // the piece must not touch its own mirror (pieces straddling the center are rejected)
        for (Rect a : candidate) {
            for (Rect b : candidate) {
                if (a.group != b.group && a.gap(b) < MARGIN) return false;
            }
            for (Rect b : existing) {
                if (a.gap(b) < MARGIN) return false;
            }
            for (Tank t : tanks) {
                if (a.distTo(t.x, t.y) < Constants.OBSTACLE_SPAWN_CLEARANCE) return false;
            }
            if (a.distTo(Constants.WIDTH / 2, Constants.HEIGHT / 2) < Constants.OBSTACLE_CENTER_CLEARANCE) return false;
        }
        return true;
    }
}

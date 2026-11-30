package com.codingame.game;

import java.util.ArrayList;
import java.util.List;

/** Geometry of the radar drawing: what a tank can see, cut by obstacles and walls (world coordinates). */
public final class RadarShape {
    private RadarShape() {}

    private static final double EPS = 0.05;

    /** Cone of the radar (from the tank center), or the close-range disc when cone == false. */
    public static List<int[]> polygon(List<Rect> obstacles, Tank t, boolean cone) {
        int half = Constants.RADAR_HALF_ANGLE;
        double range = cone ? Math.hypot(Constants.WIDTH, Constants.HEIGHT) : Constants.RADAR_CLOSE_RANGE;
        List<Double> rays = new ArrayList<>(); // angles relative to the turret
        if (cone) {
            for (int a = -half; a <= half; a += 3) rays.add((double) a);
        } else {
            for (int a = -180 + 10; a <= 180; a += 10) rays.add((double) a);
        }
        List<double[]> corners = new ArrayList<>();
        for (Rect r : obstacles) {
            corners.add(new double[] { r.x, r.y });
            corners.add(new double[] { r.x + r.w, r.y });
            corners.add(new double[] { r.x, r.y + r.h });
            corners.add(new double[] { r.x + r.w, r.y + r.h });
        }
        corners.add(new double[] { 0, 0 });
        corners.add(new double[] { Constants.WIDTH, 0 });
        corners.add(new double[] { 0, Constants.HEIGHT });
        corners.add(new double[] { Constants.WIDTH, Constants.HEIGHT });
        for (double[] c : corners) {
            if (Geo.dist(t.x, t.y, c[0], c[1]) > range) continue;
            double rel = Geo.norm180(Geo.angleTo(t.x, t.y, c[0], c[1]) - t.turretAngle);
            // rays just before and just after the corner (a ray exactly on a corner is ambiguous)
            for (double ra : new double[] { rel - EPS, rel + EPS }) {
                if (ra <= -180 || ra > 180) continue;
                if (cone && Math.abs(ra) > half) continue;
                rays.add(ra);
            }
        }
        if (!cone) {
            // where obstacle sides (and the arena borders) cross the edge of the disc
            List<Rect> all = new ArrayList<>(obstacles);
            all.add(new Rect(0, 0, Constants.WIDTH, Constants.HEIGHT, -1));
            for (Rect r : all) {
                double[][] sides = { { r.x, r.y, r.x + r.w, r.y }, { r.x, r.y + r.h, r.x + r.w, r.y + r.h },
                    { r.x, r.y, r.x, r.y + r.h }, { r.x + r.w, r.y, r.x + r.w, r.y + r.h } };
                for (double[] sd : sides) {
                    for (double[] p : circleCross(t.x, t.y, range, sd)) {
                        double rel = Geo.norm180(Geo.angleTo(t.x, t.y, p[0], p[1]) - t.turretAngle);
                        for (double ra : new double[] { rel - EPS, rel + EPS }) if (ra > -180 && ra <= 180) rays.add(ra);
                    }
                }
            }
        }
        rays.sort(Double::compare);

        List<int[]> pts = new ArrayList<>();
        if (cone) pts.add(new int[] { t.x, t.y });
        for (double rel : rays) {
            double ang = t.turretAngle + rel;
            double ex = t.x + range * Geo.cosDeg(ang), ey = t.y + range * Geo.sinDeg(ang);
            double tMin = 1;
            if (ex < 0) tMin = Math.min(tMin, t.x / (t.x - ex));
            if (ex > Constants.WIDTH) tMin = Math.min(tMin, (Constants.WIDTH - t.x) / (ex - t.x));
            if (ey < 0) tMin = Math.min(tMin, t.y / (t.y - ey));
            if (ey > Constants.HEIGHT) tMin = Math.min(tMin, (Constants.HEIGHT - t.y) / (ey - t.y));
            for (Rect r : obstacles) {
                double h = r.segmentHit(t.x, t.y, ex, ey);
                if (h >= 0 && h < tMin) tMin = h;
            }
            int px = (int) Math.round(t.x + (ex - t.x) * tMin);
            int py = (int) Math.round(t.y + (ey - t.y) * tMin);
            if (!pts.isEmpty() && pts.get(pts.size() - 1)[0] == px && pts.get(pts.size() - 1)[1] == py) continue;
            pts.add(new int[] { px, py });
        }
        // drop points lying on the segment between their neighbours (smaller replays)
        boolean changed = true;
        while (changed && pts.size() > 3) {
            changed = false;
            for (int i = 0; i < pts.size() && pts.size() > 3; i++) {
                if (cone && i == 0) continue; // keep the apex
                int[] a = pts.get((i + pts.size() - 1) % pts.size()), b = pts.get(i), c = pts.get((i + 1) % pts.size());
                if (distToSegment(b, a, c) < 0.6) {
                    pts.remove(i);
                    changed = true;
                    i--;
                }
            }
        }
        return pts;
    }

    /** Intersections of the circle (cx,cy,r) with the segment {x1,y1,x2,y2}. */
    private static List<double[]> circleCross(double cx, double cy, double r, double[] sd) {
        List<double[]> res = new ArrayList<>();
        double dx = sd[2] - sd[0], dy = sd[3] - sd[1], fx = sd[0] - cx, fy = sd[1] - cy;
        double a = dx * dx + dy * dy, b = 2 * (fx * dx + fy * dy), c = fx * fx + fy * fy - r * r;
        double disc = b * b - 4 * a * c;
        if (a == 0 || disc < 0) return res;
        double sq = Math.sqrt(disc);
        for (double u : new double[] { (-b - sq) / (2 * a), (-b + sq) / (2 * a) }) {
            if (u >= 0 && u <= 1) res.add(new double[] { sd[0] + u * dx, sd[1] + u * dy });
        }
        return res;
    }

    private static double distToSegment(int[] p, int[] a, int[] b) {
        double dx = b[0] - a[0], dy = b[1] - a[1];
        double len2 = dx * dx + dy * dy;
        if (len2 == 0) return Math.hypot(p[0] - a[0], p[1] - a[1]);
        double u = ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / len2;
        if (u <= 0 || u >= 1) return Double.MAX_VALUE; // not between its neighbours: keep it
        return Math.hypot(p[0] - (a[0] + u * dx), p[1] - (a[1] + u * dy));
    }
}

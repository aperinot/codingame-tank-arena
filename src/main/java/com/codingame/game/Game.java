package com.codingame.game;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Pure game simulation, independent from the SDK. */
public class Game {

    public static class InvalidActionException extends Exception {
        private static final long serialVersionUID = 1L;
        public InvalidActionException(String msg) { super(msg); }
    }

    public static class Hit {
        public final double x, y, t;
        public final Tank target;
        public final Bullet bullet;
        Hit(double x, double y, double t, Tank target, Bullet bullet) {
            this.x = x; this.y = y; this.t = t; this.target = target; this.bullet = bullet;
        }
    }

    public static class Pickup {
        public final Kit kit;
        public final Tank tank;
        public final int healed;
        Pickup(Kit kit, Tank tank, int healed) { this.kit = kit; this.tank = tank; this.healed = healed; }
    }

    public final int league;
    public final int tanksPerPlayer;
    public final List<Tank> tanks = new ArrayList<>();
    public final List<Bullet> bullets = new ArrayList<>();
    public final List<Rect> obstacles = new ArrayList<>();
    /** All kits of the game, including future and picked ones. */
    public final List<Kit> kits = new ArrayList<>();
    /** Bullets that stopped during the last turn (for the viewer). */
    public final List<Bullet> removedBullets = new ArrayList<>();
    public final List<Hit> hits = new ArrayList<>();
    public final List<Pickup> pickups = new ArrayList<>();
    private int nextEntityId = 0;
    /** Current turn, starting at 1. */
    public int turn = 0;

    public Game(int league, Random random) {
        this.league = league;
        this.tanksPerPlayer = Constants.tanksPerPlayer(league);
        createTanks(random);
        if (Constants.obstacles(league)) MapGenerator.generateObstacles(random, obstacles, tanks);
        if (Constants.kits(league)) createKits(random);
    }

    private void createTanks(Random random) {
        int[][] pos = new int[tanksPerPlayer][2];
        if (tanksPerPlayer == 1) {
            pos[0][0] = 150 + random.nextInt(250);
            pos[0][1] = 150 + random.nextInt(Constants.HEIGHT - 300);
        } else {
            int x = 120 + random.nextInt(180);
            int y1 = 120 + random.nextInt(230);
            pos[0][0] = x;
            pos[0][1] = y1;
            pos[1][0] = Math.max(100, Math.min(320, x - 60 + random.nextInt(121)));
            pos[1][1] = Math.min(Constants.HEIGHT - 120, y1 + 260 + random.nextInt(161));
        }
        for (int owner = 0; owner < 2; owner++) {
            for (int[] p : pos) {
                int x = owner == 0 ? p[0] : Constants.WIDTH - p[0];
                int y = owner == 0 ? p[1] : Constants.HEIGHT - p[1];
                int angle = Geo.norm360((int) Math.round(Geo.angleTo(x, y, Constants.WIDTH / 2.0, Constants.HEIGHT / 2.0)));
                tanks.add(new Tank(nextEntityId++, owner, x, y, angle));
            }
        }
    }

    private void createKits(Random random) {
        for (int activeTurn : Constants.KIT_TURNS) {
            for (int attempt = 0; attempt < 500; attempt++) {
                int x = 100 + random.nextInt(Constants.WIDTH - 200);
                int y = 100 + random.nextInt(Constants.HEIGHT - 200);
                int mx = Constants.WIDTH - x, my = Constants.HEIGHT - y;
                if (Geo.dist(x, y, mx, my) < 250) continue;
                boolean ok = true;
                for (Rect r : obstacles) {
                    if (r.distTo(x, y) < Constants.KIT_RADIUS + 50) { ok = false; break; }
                }
                // never on (or right next to) another kit, even one from an earlier wave
                for (Kit k : kits) {
                    if (Geo.dist(x, y, k.x, k.y) < Constants.KIT_MIN_SPACING || Geo.dist(mx, my, k.x, k.y) < Constants.KIT_MIN_SPACING) {
                        ok = false; break;
                    }
                }
                if (!ok) continue;
                kits.add(new Kit(nextEntityId++, x, y, activeTurn));
                kits.add(new Kit(nextEntityId++, mx, my, activeTurn));
                break;
            }
        }
    }

    public boolean fogOfWar() {
        return Constants.fog(league);
    }

    /** Living tanks of a player, sorted by id. */
    public List<Tank> tanksOf(int owner) {
        List<Tank> res = new ArrayList<>();
        for (Tank t : tanks) if (t.owner == owner && t.isAlive()) res.add(t);
        return res;
    }

    /** All tanks of a player (alive or not), sorted by id. */
    public List<Tank> allTanksOf(int owner) {
        List<Tank> res = new ArrayList<>();
        for (Tank t : tanks) if (t.owner == owner) res.add(t);
        return res;
    }

    public List<Kit> visibleKits() {
        return visibleKitsAt(turn);
    }

    /** Kits that appear in the input of the given turn. */
    public List<Kit> visibleKitsAt(int t) {
        List<Kit> res = new ArrayList<>();
        for (Kit k : kits) {
            if (!k.picked && t >= k.activeTurn - Constants.KIT_ANNOUNCE) res.add(k);
        }
        return res;
    }

    // ------------------------------------------------------------------ inputs

    public List<String> initInput(int player) {
        List<String> lines = new ArrayList<>();
        lines.add(Constants.WIDTH + " " + Constants.HEIGHT);
        lines.add(String.valueOf(tanksPerPlayer));
        lines.add(String.valueOf(obstacles.size()));
        for (Rect r : obstacles) lines.add(r.toString());
        return lines;
    }

    public boolean lineOfSight(double ax, double ay, double bx, double by) {
        for (Rect r : obstacles) {
            if (r.segmentHit(ax, ay, bx, by) >= 0) return false;
        }
        return true;
    }

    public boolean canSee(int player, Tank target) {
        if (target.owner == player) return true;
        return canSeePoint(player, target.x, target.y);
    }

    /** Radar rule, for enemy tanks and enemy shells: within 300 of one of your tanks or in its 60° cone, not behind an obstacle. */
    public boolean canSeePoint(int player, int x, int y) {
        if (!fogOfWar()) return true;
        for (Tank t : tanksOf(player)) {
            if (!lineOfSight(t.x, t.y, x, y)) continue;
            double d = Geo.dist(t.x, t.y, x, y);
            if (d <= Constants.RADAR_CLOSE_RANGE) return true;
            double diff = Math.abs(Geo.norm180(Geo.angleTo(t.x, t.y, x, y) - t.turretAngle));
            if (diff <= Constants.RADAR_HALF_ANGLE) return true;
        }
        return false;
    }

    public List<String> turnInput(int player) {
        List<String> entities = new ArrayList<>();
        for (Tank t : allTanksOf(player)) entities.add(tankLine(t, player)); // your tanks, destroyed ones included (health 0)
        for (Tank t : tanks) {
            // enemy tanks: alive ones inside the radar; destroyed ones are always listed (health 0)
            if (t.owner != player && (!t.isAlive() || canSee(player, t))) entities.add(tankLine(t, player));
        }
        for (Bullet b : bullets) {
            if (b.owner != player && !canSeePoint(player, b.x, b.y)) continue; // enemy shells: radar only
            entities.add(b.id + " SHELL " + (b.owner == player ? 1 : 0) + " " + b.x + " " + b.y + " " + b.angle + " -1 "
                + (b.owner == player ? b.shooterId : -1) + " -1"); // health = id of the tank that fired your shells
        }
        for (Kit k : visibleKits()) {
            entities.add(k.id + " REPAIR -1 " + k.x + " " + k.y + " -1 -1 " + Constants.KIT_HEAL + " " + k.cooldown(turn));
        }
        if (Constants.zone(league)) {
            entities.add("-1 ZONE -1 " + Constants.WIDTH / 2 + " " + Constants.HEIGHT / 2 + " -1 -1 " + Constants.zoneRadius(turn)
                + " " + Math.max(0, Constants.ZONE_SHRINK_START + 1 - turn)); // the radius first changes on turn 121
        }
        List<String> lines = new ArrayList<>();
        lines.add(String.valueOf(entities.size()));
        lines.addAll(entities);
        return lines;
    }

    private String tankLine(Tank t, int player) {
        return t.id + " TANK " + (t.owner == player ? 1 : 0) + " " + t.x + " " + t.y + " " + t.bodyAngle + " "
            + t.turretAngle + " " + t.health + " " + (t.isAlive() ? t.cooldown : 0);
    }

    // ----------------------------------------------------------------- actions

    /** Parses one output line for the given tank. */
    public void parseAction(Tank tank, String line) throws InvalidActionException {
        tank.resetOrders();
        if (line == null) throw new InvalidActionException("empty output");
        String[] commands = line.trim().split(";");
        for (String raw : commands) {
            String cmd = raw.trim();
            if (cmd.isEmpty()) continue;
            String[] parts = cmd.split("\\s+");
            String kw = parts[0].toUpperCase(Locale.ROOT);
            switch (kw) {
                case "WAIT":
                    break;
                case "MOVE":
                case "BACK":
                    if (parts.length < 3) throw new InvalidActionException(kw + " expects 2 integers: " + kw + " x y");
                    tank.moveX = parseInt(parts[1], cmd);
                    tank.moveY = parseInt(parts[2], cmd);
                    tank.reverse = kw.equals("BACK");
                    tank.driveTurn = tank.driveSpeed = null;
                    break;
                case "DRIVE":
                    if (parts.length < 3) throw new InvalidActionException("DRIVE expects 2 integers: DRIVE angle speed");
                    tank.driveTurn = clamp(parseInt(parts[1], cmd), -Constants.BODY_MAX_TURN, Constants.BODY_MAX_TURN);
                    tank.driveSpeed = clamp(parseInt(parts[2], cmd), -Constants.TANK_MAX_REVERSE_SPEED, Constants.TANK_MAX_SPEED);
                    tank.moveX = tank.moveY = null;
                    break;
                case "TURN":
                    if (parts.length < 2) throw new InvalidActionException("TURN expects 1 integer: TURN angle");
                    tank.turretTurn = clamp(parseInt(parts[1], cmd), -Constants.TURRET_MAX_TURN, Constants.TURRET_MAX_TURN);
                    tank.aimX = tank.aimY = null;
                    break;
                case "AIM":
                    if (parts.length < 3) throw new InvalidActionException("AIM expects 2 integers: AIM x y");
                    tank.aimX = parseInt(parts[1], cmd);
                    tank.aimY = parseInt(parts[2], cmd);
                    tank.turretTurn = null;
                    break;
                case "FIRE":
                    tank.fire = true;
                    break;
                case "MSG":
                    String msg = cmd.length() > 3 ? cmd.substring(3).trim() : "";
                    if (msg.length() > Constants.MAX_MESSAGE_LENGTH) msg = msg.substring(0, Constants.MAX_MESSAGE_LENGTH);
                    tank.message = msg;
                    break;
                default:
                    throw new InvalidActionException("unknown command '" + parts[0] + "' (expected MOVE, BACK, AIM, DRIVE, TURN, FIRE, MSG or WAIT)");
            }
        }
    }

    private static int parseInt(String s, String cmd) throws InvalidActionException {
        try {
            long v;
            try {
                v = Long.parseLong(s);
            } catch (NumberFormatException notAnInteger) {
                double d = Double.parseDouble(s); // decimal values are accepted and rounded
                if (Double.isNaN(d) || s.matches(".*[a-df-zA-DF-Z].*")) throw notAnInteger;
                v = Math.round(Math.max(-1e9, Math.min(1e9, d)));
            }
            if (v > 100000) v = 100000;
            if (v < -100000) v = -100000;
            return (int) v;
        } catch (NumberFormatException e) {
            throw new InvalidActionException("invalid number '" + s + "' in '" + cmd + "'");
        }
    }

    // -------------------------------------------------------------- simulation

    /** Drives the tank until contact, then slides with the rest of the movement. */
    private void moveTank(Tank t, double ux, double uy, double speed) {
        double done = advance(t, ux, uy, speed);
        double rest = speed - done;
        if (rest >= 1) {
            t.blocked = true;
            // slide: horizontal part of the remaining movement first, otherwise its vertical part
            double hx = ux * rest, vy = uy * rest;
            if (advance(t, Math.signum(hx), 0, Math.abs(hx)) < 1) {
                advance(t, 0, Math.signum(vy), Math.abs(vy));
            }
        }
    }

    /** A tank centered on (x,y) is inside the arena and does not overlap any obstacle. */
    public boolean isFree(int x, int y) {
        if (x < Constants.TANK_RADIUS || y < Constants.TANK_RADIUS || x > Constants.WIDTH - Constants.TANK_RADIUS
            || y > Constants.HEIGHT - Constants.TANK_RADIUS) return false;
        for (Rect r : obstacles) {
            if (r.distTo(x, y) < Constants.TANK_RADIUS) return false;
        }
        return true;
    }

    /**
     * Moves the tank along (ux,uy) by up to dist units, one unit at a time, and stops at the last free position
     * before the first contact. Returns the distance travelled.
     */
    private double advance(Tank t, double ux, double uy, double dist) {
        int sx = t.x, sy = t.y;
        double done = 0;
        int steps = (int) Math.floor(dist);
        for (int k = 1; k <= steps + 1; k++) {
            double s = Math.min(k, dist);
            if (s <= done) break;
            int nx = (int) Math.rint(sx + ux * s), ny = (int) Math.rint(sy + uy * s);
            if (!isFree(nx, ny)) break;
            t.x = nx;
            t.y = ny;
            done = s;
        }
        return done;
    }

    public void simulateTurn() {
        removedBullets.clear();
        hits.clear();
        pickups.clear();
        for (Bullet b : bullets) {
            b.spawnedThisTurn = false;
            b.prevX = b.x;
            b.prevY = b.y;
        }

        List<Tank> alive = new ArrayList<>();
        for (Tank t : tanks) {
            t.prevX = t.x;
            t.prevY = t.y;
            t.firedThisTurn = false;
            t.damageTakenThisTurn = 0;
            t.zoneDamageThisTurn = 0;
            t.blocked = false;
            if (t.isAlive()) alive.add(t);
        }

        // 1. Turrets rotate
        for (Tank t : alive) {
            if (t.turretTurn != null) {
                t.turretAngle = Geo.norm360(t.turretAngle + t.turretTurn);
            } else if (t.aimX != null && Geo.dist(t.x, t.y, t.aimX, t.aimY) >= 1) {
                double target = Geo.angleTo(t.x, t.y, t.aimX, t.aimY);
                t.turretAngle = Geo.rotateTowards(t.turretAngle, target, Constants.TURRET_MAX_TURN);
            }
        }

        // 2. Bodies rotate, tanks move: they advance until contact, then slide along what blocked them
        for (Tank t : alive) {
            if (t.driveSpeed != null) {
                t.bodyAngle = Geo.norm360(t.bodyAngle + t.driveTurn);
                int sp = t.driveSpeed;
                double heading = t.bodyAngle + (sp < 0 ? 180 : 0);
                moveTank(t, Geo.cosDeg(heading), Geo.sinDeg(heading), Math.abs(sp));
                continue;
            }
            if (t.moveX == null) continue;
            double d = Geo.dist(t.x, t.y, t.moveX, t.moveY);
            if (d < 1) continue;
            // BACK: the rear of the tank turns towards the target and the tank drives backwards (slower)
            double target = Geo.angleTo(t.x, t.y, t.moveX, t.moveY) + (t.reverse ? 180 : 0);
            t.bodyAngle = Geo.rotateTowards(t.bodyAngle, target, Constants.BODY_MAX_TURN);
            double remaining = Geo.norm180(target - t.bodyAngle);
            int maxSpeed = t.reverse ? Constants.TANK_MAX_REVERSE_SPEED : Constants.TANK_MAX_SPEED;
            double speed = Math.min(maxSpeed, d) * Math.max(0, Geo.cosDeg(remaining));
            double heading = t.bodyAngle + (t.reverse ? 180 : 0);
            moveTank(t, Geo.cosDeg(heading), Geo.sinDeg(heading), speed);
        }

        // 3. Tank collisions: overlapping tanks are pulled back along their movement until they just touch
        // All overlapping pairs are resolved at the same time (each tank uses the strongest pull-back among its pairs),
        // so the result does not depend on the order of the tanks: both players are treated the same.
        for (int iter = 0; iter < 10; iter++) {
            boolean any = false;
            int n = alive.size();
            int[] pull = new int[n];
            java.util.Arrays.fill(pull, 20); // 20 = keep the current position
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    Tank a = alive.get(i), b = alive.get(j);
                    if (Geo.dist(a.x, a.y, b.x, b.y) >= 2 * Constants.TANK_RADIUS) continue;
                    any = true;
                    int kk = 0;
                    for (int k = 19; k > 0; k--) {
                        if (Geo.dist(lerp(a.prevX, a.x, k), lerp(a.prevY, a.y, k), lerp(b.prevX, b.x, k), lerp(b.prevY, b.y, k)) >= 2 * Constants.TANK_RADIUS
                            && isFree(lerp(a.prevX, a.x, k), lerp(a.prevY, a.y, k)) && isFree(lerp(b.prevX, b.x, k), lerp(b.prevY, b.y, k))) {
                            kk = k;
                            break;
                        }
                    }
                    pull[i] = Math.min(pull[i], kk);
                    pull[j] = Math.min(pull[j], kk);
                    a.blocked = true;
                    b.blocked = true;
                }
            }
            if (!any) break;
            int[] nx = new int[n], ny = new int[n];
            for (int i = 0; i < n; i++) {
                Tank t = alive.get(i);
                nx[i] = lerp(t.prevX, t.x, pull[i]);
                ny[i] = lerp(t.prevY, t.y, pull[i]);
            }
            for (int i = 0; i < n; i++) {
                alive.get(i).x = nx[i];
                alive.get(i).y = ny[i];
            }
            if (iter == 9) {
                // pathological chain of collisions: overlapping tanks go back to their previous position
                for (Tank a : alive) for (Tank b : alive) {
                    if (a != b && Geo.dist(a.x, a.y, b.x, b.y) < 2 * Constants.TANK_RADIUS) {
                        a.x = a.prevX; a.y = a.prevY; b.x = b.prevX; b.y = b.prevY;
                    }
                }
            }
        }

        // 4. Repair kits
        for (Kit k : kits) {
            if (k.picked || turn < k.activeTurn) continue;
            for (Tank t : alive) {
                if (Geo.dist(t.x, t.y, k.x, k.y) <= Constants.TANK_RADIUS + Constants.KIT_RADIUS) {
                    int before = t.health;
                    t.health = Math.min(Constants.TANK_HEALTH, t.health + Constants.KIT_HEAL);
                    pickups.add(new Pickup(k, t, t.health - before));
                    k.picked = true;
                }
            }
        }

        // 5. Existing bullets move
        for (Bullet b : bullets) {
            double ex = b.x + Constants.BULLET_SPEED * Geo.cosDeg(b.angle);
            double ey = b.y + Constants.BULLET_SPEED * Geo.sinDeg(b.angle);
            double bestT = 2;
            Tank bestTank = null;
            for (Tank t : alive) {
                if (t.id == b.shooterId) continue; // friendly fire: only the shooter is immune to its own shell
                double tt = Geo.segmentCircleHit(b.x, b.y, ex, ey, t.x, t.y, Constants.TANK_RADIUS);
                if (tt >= 0 && tt < bestT) { bestT = tt; bestTank = t; }
            }
            double obsT = 2;
            for (Rect r : obstacles) {
                double tt = r.segmentHit(b.x, b.y, ex, ey);
                if (tt >= 0 && tt < obsT) obsT = tt;
            }
            double wallT = wallExitT(b.x, b.y, ex, ey);
            if (wallT >= 0 && wallT < obsT) obsT = wallT;

            if (bestTank != null && bestT <= obsT) {
                stopBullet(b, bestT, b.x + (ex - b.x) * bestT, b.y + (ey - b.y) * bestT, true);
                registerHit(b, bestTank, bestT);
            } else if (obsT <= 1) {
                stopBullet(b, obsT, b.x + (ex - b.x) * obsT, b.y + (ey - b.y) * obsT, false);
            } else {
                b.x = (int) Math.rint(ex);
                b.y = (int) Math.rint(ey);
            }
        }

        // 6. New bullets
        for (Tank t : alive) {
            if (t.fire && t.cooldown == 0) {
                int bx = (int) Math.rint(t.x + Constants.MUZZLE_LENGTH * Geo.cosDeg(t.turretAngle));
                int by = (int) Math.rint(t.y + Constants.MUZZLE_LENGTH * Geo.sinDeg(t.turretAngle));
                Bullet b = new Bullet(nextEntityId++, t.owner, t.id, bx, by, t.turretAngle);
                b.spawnedThisTurn = true;
                b.prevX = t.x;
                b.prevY = t.y;
                t.cooldown = Constants.FIRE_COOLDOWN + 1; // decremented below
                t.firedThisTurn = true;
                bullets.add(b);
                STAT_SHOTS[t.owner]++;
                // the barrel goes through an obstacle or out of the arena: the shell explodes against it
                double obsT = 2;
                for (Rect r : obstacles) {
                    double tt = r.segmentHit(t.x, t.y, bx, by);
                    if (tt >= 0 && tt < obsT) obsT = tt;
                }
                double wallT = wallExitT(t.x, t.y, bx, by);
                if (wallT >= 0 && wallT < obsT) obsT = wallT;
                if (obsT <= 1) {
                    stopBullet(b, 1, t.x + (bx - t.x) * obsT, t.y + (by - t.y) * obsT, false);
                    continue;
                }
                for (Tank target : alive) {
                    if (target != t && Geo.dist(bx, by, target.x, target.y) <= Constants.TANK_RADIUS) {
                        stopBullet(b, 1, bx, by, true);
                        registerHit(b, target, 1);
                        break;
                    }
                }
            }
        }

        // 7. Apply damage, clean up
        for (Hit h : hits) h.target.health = Math.max(0, h.target.health - Constants.BULLET_DAMAGE);
        if (Constants.zone(league)) {
            int radius = Constants.zoneRadius(turn);
            for (Tank t : alive) {
                t.zoneDamageThisTurn = 0;
                if (Geo.dist(t.x, t.y, Constants.WIDTH / 2.0, Constants.HEIGHT / 2.0) > radius) {
                    t.zoneDamageThisTurn = Math.min(t.health, Constants.ZONE_DAMAGE);
                    t.health -= t.zoneDamageThisTurn;
                    t.damageTakenThisTurn += t.zoneDamageThisTurn;
                }
            }
        }
        for (Tank t : alive) if (t.cooldown > 0) t.cooldown--;

        Iterator<Bullet> it = bullets.iterator();
        while (it.hasNext()) {
            Bullet b = it.next();
            if (b.isDead()) {
                removedBullets.add(b);
                it.remove();
            }
        }
    }

    private void stopBullet(Bullet b, double t, double x, double y, boolean hitTank) {
        b.endT = t;
        b.endX = x;
        b.endY = y;
        b.hitTank = hitTank;
    }

    /** Test statistics (not used by the game): shells fired and hits, per bullet owner. */
    public static final long[] STAT_SHOTS = new long[2], STAT_HITS = new long[2], STAT_FRIENDLY = new long[2];

    private void registerHit(Bullet b, Tank target, double t) {
        if (target.owner == b.owner) STAT_FRIENDLY[b.owner]++; else STAT_HITS[b.owner]++;
        target.damageTakenThisTurn += Constants.BULLET_DAMAGE;
        hits.add(new Hit(b.endX, b.endY, t, target, b));
    }

    /** Earliest t in [0,1] at which the segment leaves the arena, or -1. */
    private static double wallExitT(double ax, double ay, double bx, double by) {
        double t = -1;
        if (bx < 0) t = minPos(t, ax / (ax - bx));
        if (bx > Constants.WIDTH) t = minPos(t, (Constants.WIDTH - ax) / (bx - ax));
        if (by < 0) t = minPos(t, ay / (ay - by));
        if (by > Constants.HEIGHT) t = minPos(t, (Constants.HEIGHT - ay) / (by - ay));
        return t;
    }

    private static double minPos(double cur, double v) {
        v = Math.max(0, Math.min(1, v));
        return cur < 0 ? v : Math.min(cur, v);
    }

    /** Point at k/20 of the way from p (previous position) to c (current position), rounded. */
    private static int lerp(int p, int c, int k) {
        return (int) Math.rint(p + (c - p) * (k / 20.0));
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public int totalHealth(int owner) {
        int h = 0;
        for (Tank t : tanks) if (t.owner == owner) h += t.health;
        return h;
    }

    public int maxHealth() {
        return tanksPerPlayer * Constants.TANK_HEALTH;
    }

    public boolean isOver() {
        return tanksOf(0).isEmpty() || tanksOf(1).isEmpty();
    }
}

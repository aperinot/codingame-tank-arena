import java.util.*;
import com.codingame.game.*;

/** Edge-case stress tests: tanks rushing together, shells, kits, symmetry of the rules. */
public class StressCheck {
    static int overlaps = 0, invalid = 0;

    static void check(Game g, String what) {
        List<Tank> alive = new ArrayList<>();
        for (Tank t : g.tanks) if (t.isAlive()) alive.add(t);
        for (Tank t : alive) if (!g.isFree(t.x, t.y)) { invalid++; if (invalid < 5) System.out.println("invalid " + what + " tank " + t.id + " " + t.x + "," + t.y); }
        for (int i = 0; i < alive.size(); i++) for (int j = i + 1; j < alive.size(); j++) {
            Tank a = alive.get(i), b = alive.get(j);
            if (Math.hypot(a.x - b.x, a.y - b.y) < 2 * Constants.TANK_RADIUS - 1e-9) {
                overlaps++;
                if (overlaps < 5) System.out.println("overlap " + what + " turn " + g.turn + " tanks " + a.id + "," + b.id + " d=" + Math.hypot(a.x - b.x, a.y - b.y));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        // 1. all tanks rush to the same point / to each other, with DRIVE at full speed too
        for (int seed = 0; seed < 3000; seed++) {
            Random r = new Random(seed);
            Game g = new Game(3, new Random(seed));
            int px = 400 + r.nextInt(800), py = 200 + r.nextInt(500);
            for (int turn = 1; turn <= 200 && !g.isOver(); turn++) {
                g.turn = turn;
                for (Tank t : g.tanks) {
                    if (!t.isAlive()) continue;
                    String cmd;
                    switch ((seed + t.id) % 4) {
                        case 0: cmd = "MOVE " + px + " " + py; break;
                        case 1: cmd = "BACK " + px + " " + py; break;
                        case 2: { Tank o = g.tanks.get((t.id + 1) % g.tanks.size()); cmd = "MOVE " + o.x + " " + o.y; break; }
                        default: cmd = "DRIVE " + (r.nextInt(21) - 10) + " " + (r.nextBoolean() ? 20 : -12);
                    }
                    if (r.nextInt(3) == 0) cmd += ";FIRE";
                    cmd += ";AIM " + r.nextInt(1600) + " " + r.nextInt(900);
                    g.parseAction(t, cmd);
                }
                g.simulateTurn();
                check(g, "rush seed " + seed);
                if (turn % 50 == 0) { px = 300 + r.nextInt(1000); py = 150 + r.nextInt(600); }
            }
        }
        System.out.println("rush: overlaps " + overlaps + ", invalid positions " + invalid);

        // 2. symmetry: mirrored orders must give mirrored states (fairness)
        int asym = 0;
        for (int seed = 0; seed < 2000; seed++) {
            Random r = new Random(seed * 7 + 1);
            int league = 1 + seed % 3;
            Game g = new Game(league, new Random(seed));
            int n = g.tanksPerPlayer;
            for (int turn = 1; turn <= 200 && !g.isOver(); turn++) {
                g.turn = turn;
                String[] cmds = new String[n];
                for (int i = 0; i < n; i++) {
                    int mx = r.nextInt(1600), my = r.nextInt(900), ax = r.nextInt(1600), ay = r.nextInt(900);
                    cmds[i] = (r.nextInt(4) == 0 ? "BACK " : "MOVE ") + mx + " " + my + ";AIM " + ax + " " + ay + (r.nextInt(2) == 0 ? ";FIRE" : "");
                }
                for (int i = 0; i < n; i++) {
                    Tank a = g.tanks.get(i), b = g.tanks.get(n + i);
                    if (a.isAlive()) g.parseAction(a, cmds[i]);
                    String[] p = cmds[i].split(";");
                    StringBuilder m = new StringBuilder();
                    for (String c : p) {
                        String[] q = c.split(" ");
                        if (q.length == 3) m.append(q[0]).append(' ').append(1600 - Integer.parseInt(q[1])).append(' ').append(900 - Integer.parseInt(q[2]));
                        else m.append(c);
                        m.append(';');
                    }
                    if (b.isAlive()) g.parseAction(b, m.toString());
                }
                g.simulateTurn();
                boolean bad = false;
                for (int i = 0; i < n; i++) {
                    Tank a = g.tanks.get(i), b = g.tanks.get(n + i);
                    if (a.x != 1600 - b.x || a.y != 900 - b.y || a.health != b.health
                        || a.bodyAngle != (b.bodyAngle + 180) % 360 || a.turretAngle != (b.turretAngle + 180) % 360) bad = true;
                }
                if (bad) {
                    asym++;
                    if (asym <= 5) {
                        System.out.println("asymmetry league " + league + " seed " + seed + " turn " + turn);
                        for (int i = 0; i < n; i++) {
                            Tank a = g.tanks.get(i), b = g.tanks.get(n + i);
                            System.out.println("  " + a.x + "," + a.y + " hp" + a.health + " a" + a.bodyAngle + " t" + a.turretAngle
                                + "  vs mirrored " + (1600 - b.x) + "," + (900 - b.y) + " hp" + b.health + " a" + (b.bodyAngle + 180) % 360 + " t" + (b.turretAngle + 180) % 360);
                        }
                    }
                    break;
                }
            }
        }
        System.out.println("symmetry: asymmetric games " + asym + " / 2000");
    }
}

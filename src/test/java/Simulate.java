import com.codingame.gameengine.runner.MultiplayerGameRunner;
import com.codingame.gameengine.runner.simulate.GameResult;

/** Usage: Simulate league botA botB games -> prints wins/draws/losses of A */
public class Simulate {
    static String cmd(String p) { return p.endsWith(".py") || p.endsWith(".py3") ? "python3 " + p : p; }
    public static void main(String[] args) throws Exception {
        int league = Integer.parseInt(args[0]);
        String a = args[1], b = args[2];
        int n = Integer.parseInt(args[3]);
        long shA = 0, shB = 0, hA = 0, hB = 0;
        int win = 0, draw = 0, loss = 0, turnsTotal = 0, ffA = 0, ffB = 0;
        for (int i = 0; i < n; i++) {
            boolean swap = i % 2 == 1;
            MultiplayerGameRunner r = new MultiplayerGameRunner();
            r.setLeagueLevel(league);
            r.setSeed((long) (i / 2) * 7919 + 13);
            r.addAgent(cmd(swap ? b : a));
            r.addAgent(cmd(swap ? a : b));
            java.util.Arrays.fill(com.codingame.game.Game.STAT_SHOTS, 0); java.util.Arrays.fill(com.codingame.game.Game.STAT_HITS, 0);
            GameResult res = r.simulate();
            long[] S = com.codingame.game.Game.STAT_SHOTS, Hh = com.codingame.game.Game.STAT_HITS;
            shA += S[swap ? 1 : 0]; shB += S[swap ? 0 : 1]; hA += Hh[swap ? 1 : 0]; hB += Hh[swap ? 0 : 1];
            int sa = res.scores.get(swap ? 1 : 0), sb = res.scores.get(swap ? 0 : 1);
            if (sa > sb) win++; else if (sa < sb) loss++; else draw++;
            turnsTotal += res.summaries.size();
            for (String sm : res.summaries) if (sm != null) for (String line : sm.split("\n")) if (line.startsWith("Friendly fire!")) {
                boolean p0 = line.contains("$0");
                if (p0 != swap) ffA++; else ffB++;
            }
            int destroyed = 0;
            for (String sm : res.summaries) if (sm != null) for (String line : sm.split("\n")) { if (line.contains("is destroyed")) destroyed++; if (line.contains("invalid action") || line.contains("timeout")) System.out.println("SUMMARY game " + i + ": " + line); }
            if (destroyed > 4) System.out.println("BUG game " + i + ": " + destroyed + " 'destroyed' messages");
            for (var e : res.errors.entrySet()) for (String s : e.getValue()) if (s != null && s.contains("ANOMALY")) { System.out.println("ANOMALY agent " + e.getKey() + ": " + s.trim().split("\n")[0]); break; }
            if (res.failCause != null) System.out.println("FAIL " + res.failCause);
            for (var e : res.errors.entrySet()) for (String s : e.getValue()) if (s != null && !s.isEmpty()) { System.out.println("ERR " + e.getKey() + ": " + s); break; }
            System.out.println("game " + i + " A=" + sa + " B=" + sb);
        }
        System.out.printf("hit rate A %d/%d = %.1f%%, B %d/%d = %.1f%%%n", hA, shA, 100.0 * hA / Math.max(1, shA), hB, shB, 100.0 * hB / Math.max(1, shB));
        System.out.printf("A wins %d, draws %d, losses %d (avg frames %.1f), friendly hits A %d B %d%n", win, draw, loss, turnsTotal / (double) n, ffA, ffB);
    }
}

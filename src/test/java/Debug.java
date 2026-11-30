import com.codingame.gameengine.runner.MultiplayerGameRunner;
import com.codingame.gameengine.runner.simulate.GameResult;

public class Debug {
    public static void main(String[] args) {
        MultiplayerGameRunner r = new MultiplayerGameRunner();
        r.setLeagueLevel(Integer.parseInt(args[0]));
        r.setSeed(Long.parseLong(args[3]));
        r.addAgent(args[1].endsWith(".py") ? "python3 " + args[1] : args[1]);
        r.addAgent(args[2].endsWith(".py") ? "python3 " + args[2] : args[2]);
        GameResult res = r.simulate();
        int n = Integer.parseInt(args[4]);
        for (var e : res.outputs.entrySet()) {
            System.out.println("## agent " + e.getKey());
            for (int i = 0; i < Math.min(n, e.getValue().size()); i++) System.out.println("## " + i + ": " + String.valueOf(e.getValue().get(i)).replace("\n", " | "));
        }
        for (var e : res.errors.entrySet()) for (int i = 0; i < res.errors.get(e.getKey()).size(); i++) { String s = e.getValue().get(i); if (s != null && !s.isEmpty()) { System.out.println("## ERR " + e.getKey() + " " + i + ": " + s); break; } }
        System.out.println("## " + res.scores);
    }
}

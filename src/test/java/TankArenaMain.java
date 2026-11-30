import com.codingame.gameengine.runner.MultiplayerGameRunner;

/** Opens the local viewer on http://localhost:8888 */
public class TankArenaMain {
    static String cmd(String p) { return p.endsWith(".py") || p.endsWith(".py3") ? "python3 " + p : p; }
    public static void main(String[] args) {
        MultiplayerGameRunner gameRunner = new MultiplayerGameRunner();
        int league = args.length > 0 ? Integer.parseInt(args[0]) : 1;
        String a = args.length > 1 ? args[1] : "bots/leader.py";
        String b = args.length > 2 ? args[2] : "config/level" + league + "/Boss.py3";
        gameRunner.setLeagueLevel(league);
        if (args.length > 3) gameRunner.setSeed(Long.parseLong(args[3]));
        gameRunner.addAgent(cmd(a), a.replaceAll(".*/", ""));
        gameRunner.addAgent(cmd(b), b.replaceAll(".*/", ""));
        gameRunner.start();
    }
}

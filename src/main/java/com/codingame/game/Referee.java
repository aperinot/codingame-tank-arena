package com.codingame.game;

import java.util.List;

import com.codingame.gameengine.core.AbstractPlayer.TimeoutException;
import com.codingame.gameengine.core.AbstractReferee;
import com.codingame.gameengine.core.MultiplayerGameManager;
import com.codingame.gameengine.module.endscreen.EndScreenModule;
import com.codingame.gameengine.module.entities.GraphicEntityModule;
import com.codingame.gameengine.module.toggle.ToggleModule;
import com.codingame.gameengine.module.tooltip.TooltipModule;
import com.google.inject.Inject;

public class Referee extends AbstractReferee {
    @Inject private MultiplayerGameManager<Player> gameManager;
    @Inject private GraphicEntityModule graphicEntityModule;
    @Inject private TooltipModule tooltipModule;
    @Inject private ToggleModule toggleModule;
    @Inject private EndScreenModule endScreenModule;

    private Game game;
    private Viewer viewer;

    @Override
    public void init() {
        game = new Game(gameManager.getLeagueLevel(), gameManager.getRandom());
        gameManager.setMaxTurns(Constants.MAX_TURNS);
        gameManager.setFrameDuration(250);
        gameManager.setFirstTurnMaxTime(1000);
        gameManager.setTurnMaxTime(50);

        for (Player p : gameManager.getPlayers()) {
            for (String line : game.initInput(p.getIndex())) p.sendInputLine(line);
        }

        viewer = new Viewer(graphicEntityModule, tooltipModule, toggleModule, gameManager, game);
        viewer.init();
    }

    @Override
    public void gameTurn(int turn) {
        game.turn = turn;
        for (Player p : gameManager.getActivePlayers()) {
            p.setExpectedOutputLines(game.tanksPerPlayer);
            for (String line : game.turnInput(p.getIndex())) p.sendInputLine(line);
            p.execute();
        }

        for (Player p : gameManager.getActivePlayers()) {
            List<Tank> mine = game.allTanksOf(p.getIndex());
            try {
                List<String> outputs = p.getOutputs();
                for (int i = 0; i < mine.size(); i++) {
                    // one line per tank the player started with; lines of destroyed tanks are ignored
                    if (mine.get(i).isAlive()) game.parseAction(mine.get(i), outputs.get(i));
                }
            } catch (TimeoutException e) {
                p.deactivate(String.format("%s timeout!", p.getNicknameToken()));
                for (Tank t : mine) t.resetOrders();
            } catch (Game.InvalidActionException e) {
                p.deactivate(String.format("%s: invalid action: %s", p.getNicknameToken(), e.getMessage()));
                gameManager.addToGameSummary(GameManager_formatError(p.getNicknameToken() + ": " + e.getMessage()));
                for (Tank t : mine) t.resetOrders();
            }
        }

        for (Player p : gameManager.getPlayers()) {
            if (!p.isActive()) {
                for (Tank t : game.tanksOf(p.getIndex())) t.resetOrders();
            }
        }

        game.simulateTurn();
        viewer.update(turn);

        for (Game.Hit h : game.hits) {
            Player shooter = gameManager.getPlayer(h.bullet.owner);
            Player target = gameManager.getPlayer(h.target.owner);
            if (h.bullet.owner == h.target.owner) {
                gameManager.addToGameSummary(String.format("Friendly fire! %s hits its own tank %d (-%d)",
                    shooter.getNicknameToken(), h.target.id, Constants.BULLET_DAMAGE));
            } else {
                gameManager.addToGameSummary(String.format("%s hits %s (-%d)", shooter.getNicknameToken(),
                    target.getNicknameToken(), Constants.BULLET_DAMAGE));
            }
        }
        for (Game.Pickup pk : game.pickups) {
            gameManager.addToGameSummary(String.format("%s repairs tank %d (+%d)",
                gameManager.getPlayer(pk.tank.owner).getNicknameToken(), pk.tank.id, pk.healed));
        }
        for (Tank t : game.tanks) {
            if (t.zoneDamageThisTurn > 0 && t.health > 0 && game.turn % 10 == 0) {
                gameManager.addToGameSummary(String.format("Tank %d of %s is outside the zone (-%d per turn)", t.id,
                    gameManager.getPlayer(t.owner).getNicknameToken(), Constants.ZONE_DAMAGE));
            }
        }
        for (Tank t : game.tanks) {
            if (t.health == 0 && t.damageTakenThisTurn > 0) {
                gameManager.addToGameSummary(String.format("Tank %d of %s is destroyed!", t.id, gameManager.getPlayer(t.owner).getNicknameToken()));
            }
        }

        if (gameManager.getActivePlayers().size() < 2 || game.isOver()) {
            gameManager.endGame();
        }
    }

    private static String GameManager_formatError(String s) {
        return MultiplayerGameManager.formatErrorMessage(s);
    }

    @Override
    public void onEnd() {
        int[] scores = new int[2];
        String[] texts = new String[2];
        for (Player p : gameManager.getPlayers()) {
            int hp = game.totalHealth(p.getIndex());
            if (!p.isActive()) {
                p.setScore(-1);
                scores[p.getIndex()] = -1;
                texts[p.getIndex()] = "Disqualified";
            } else {
                p.setScore(hp);
                scores[p.getIndex()] = hp;
                texts[p.getIndex()] = hp + " HP";
            }
        }
        endScreenModule.setScores(scores, texts);
    }
}

package com.codingame.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.codingame.gameengine.core.MultiplayerGameManager;
import com.codingame.gameengine.module.entities.Circle;
import com.codingame.gameengine.module.entities.Curve;
import com.codingame.gameengine.module.entities.GraphicEntityModule;
import com.codingame.gameengine.module.entities.Group;
import com.codingame.gameengine.module.entities.Polygon;
import com.codingame.gameengine.module.entities.Rectangle;
import com.codingame.gameengine.module.entities.Sprite;
import com.codingame.gameengine.module.entities.SpriteAnimation;
import com.codingame.gameengine.module.entities.Text;
import com.codingame.gameengine.module.toggle.ToggleModule;
import com.codingame.gameengine.module.tooltip.TooltipModule;

public class Viewer {
    private static final int OX = 160;
    private static final int OY = 150;

    private static final String[] TRACK_FRAMES = { "tank_tracks_0.png", "tank_tracks_1.png", "tank_tracks_2.png", "tank_tracks_3.png" };
    private static final String[] TRACK_FRAMES_REV = { "tank_tracks_3.png", "tank_tracks_2.png", "tank_tracks_1.png", "tank_tracks_0.png" };

    private final GraphicEntityModule g;
    private final TooltipModule tooltips;
    private final ToggleModule toggles;
    private final MultiplayerGameManager<Player> gm;
    private final Game game;

    private class TankView {
        Tank tank;
        Group body, turret, overlay;
        Polygon radar, radarInner, proximity;
        Sprite hull, dome, barrel;
        SpriteAnimation tracksFwd, tracksBack;
        Rectangle hpFill;
        Text msg;
        Circle flash;
        double dispBody, dispTurret;
        int lastBody, lastTurret, lastBodyMoved = -1;
        boolean dead;
    }

    private final Map<Integer, TankView> tankViews = new HashMap<>();
    private final Map<Integer, Group> bulletViews = new HashMap<>();
    private final Deque<Group> bulletPool = new ArrayDeque<>();
    private final Map<Group, Sprite> bulletGlow = new HashMap<>();
    private final Deque<Circle> explosionPool = new ArrayDeque<>();
    private final List<Circle> fadingExplosions = new ArrayList<>();
    private final List<Circle> doneExplosions = new ArrayList<>();
    private final Map<Integer, Group> kitViews = new HashMap<>();
    private final Map<Integer, Text> kitTexts = new HashMap<>();
    private final Deque<Text> floatPool = new ArrayDeque<>();
    private final List<Text> floatUsed = new ArrayList<>();
    private final List<Sprite> scorches = new ArrayList<>();
    private int scorchIndex = 0;
    private static final int MAX_SCORCHES = 60;
    private final Rectangle[] hudHp = new Rectangle[2];
    private final Text[] hudHpText = new Text[2];
    private Text turnText;

    public Viewer(GraphicEntityModule g, TooltipModule tooltips, ToggleModule toggles, MultiplayerGameManager<Player> gm, Game game) {
        this.g = g;
        this.tooltips = tooltips;
        this.toggles = toggles;
        this.gm = gm;
        this.game = game;
    }

    private int color(int owner) {
        return gm.getPlayer(owner).getColorToken();
    }

    public void init() {
        int wall = 20;
        g.createTilingSprite().setImage("ground.png").setBaseWidth(1920).setBaseHeight(1080);
        g.createTilingSprite().setImage("floor.png").setX(OX).setY(OY)
            .setBaseWidth(Constants.WIDTH).setBaseHeight(Constants.HEIGHT).setTileScale(100.0 / 128); // 1 plate = 100 units
        // soft shadow cast by the walls on the floor
        g.createRectangle().setX(OX).setY(OY).setWidth(Constants.WIDTH).setHeight(10).setFillColor(0x000000).setAlpha(0.35);
        g.createRectangle().setX(OX).setY(OY).setWidth(10).setHeight(Constants.HEIGHT).setFillColor(0x000000).setAlpha(0.35);
        if (Constants.zone(game.league)) {
            // landing pad marking the final safe zone; its lights come on while the zone shrinks
            int cx = OX + Constants.WIDTH / 2, cy = OY + Constants.HEIGHT / 2;
            g.createSprite().setImage("center_pad.png").setX(cx).setY(cy).setAnchor(0.5).setScale(0.5);
            centerGlow = g.createSprite().setImage("center_glow.png").setX(cx).setY(cy).setAnchor(0.5).setScale(0.5).setAlpha(0);
        }
        g.createTilingSprite().setImage("wall_h.png").setX(OX).setY(OY - wall).setBaseWidth(Constants.WIDTH).setBaseHeight(wall);
        g.createTilingSprite().setImage("wall_h.png").setX(OX).setY(OY + Constants.HEIGHT).setBaseWidth(Constants.WIDTH).setBaseHeight(wall);
        g.createTilingSprite().setImage("wall_v.png").setX(OX - wall).setY(OY).setBaseWidth(wall).setBaseHeight(Constants.HEIGHT);
        g.createTilingSprite().setImage("wall_v.png").setX(OX + Constants.WIDTH).setY(OY).setBaseWidth(wall).setBaseHeight(Constants.HEIGHT);
        int[][] corners = { { OX - wall, OY - wall }, { OX + Constants.WIDTH, OY - wall },
            { OX - wall, OY + Constants.HEIGHT }, { OX + Constants.WIDTH, OY + Constants.HEIGHT } };
        for (int[] c : corners) {
            g.createSprite().setImage("corner.png").setX(c[0] + wall / 2).setY(c[1] + wall / 2).setAnchor(0.5);
        }
        for (Rect r : game.obstacles) drawObstacle(r);
        if (Constants.zone(game.league)) createZone();

        createHud();

        for (Tank t : game.tanks) {
            tankViews.put(t.id, createTank(t));
        }
    }

    private Circle zoneShade, zoneBorder;
    private Sprite centerGlow;
    private Text zoneText;
    private static final int ZONE_SHADE_WIDTH = 2400;

    /** Everything outside the safe zone is shaded red: a circle with a huge outline does the trick. */
    private void createZone() {
        int cx = OX + Constants.WIDTH / 2, cy = OY + Constants.HEIGHT / 2;
        int r = Constants.ZONE_START_RADIUS;
        zoneShade = g.createCircle().setX(cx).setY(cy).setRadius(r + ZONE_SHADE_WIDTH / 2).setFillAlpha(0)
            .setLineColor(0xb3001b).setLineWidth(ZONE_SHADE_WIDTH).setAlpha(0.3);
        zoneBorder = g.createCircle().setX(cx).setY(cy).setRadius(r).setFillAlpha(0)
            .setLineColor(0xff5a5a).setLineAlpha(0.9).setLineWidth(4);
        Rectangle mask = g.createRectangle().setX(OX).setY(OY).setWidth(Constants.WIDTH).setHeight(Constants.HEIGHT);
        g.createGroup(zoneShade, zoneBorder).setZIndex(8).setMask(mask);
        zoneText = g.createText("").setX(960).setY(108).setAnchor(0.5).setFontSize(26).setFillColor(0xff8a8a)
            .setStrokeColor(0x000000).setStrokeThickness(4).setFontWeight(Text.FontWeight.BOLD).setZIndex(70);
    }

    private void updateZone() {
        int r = Constants.zoneRadius(game.turn);
        if (centerGlow != null) {
            double k = (game.turn - Constants.ZONE_SHRINK_START) / (double) (Constants.ZONE_SHRINK_END - Constants.ZONE_SHRINK_START);
            centerGlow.setAlpha(Math.max(0, Math.min(1, k)));
        }
        zoneShade.setRadius(r + ZONE_SHADE_WIDTH / 2);
        zoneBorder.setRadius(r);
        int before = Constants.ZONE_SHRINK_START + 1 - game.turn; // same countdown as the input: the radius first changes on turn 121
        if (before > 0 && before <= 20) zoneText.setText("ZONE IN " + before);
        else if (before <= 0 && r > Constants.ZONE_END_RADIUS) zoneText.setText("ZONE SHRINKING");
        else if (before <= 0) zoneText.setText("FINAL ZONE");
        else zoneText.setText("");
    }

    private void drawObstacle(Rect r) {
        int x = OX + r.x, y = OY + r.y;
        g.createRectangle().setX(x + 8).setY(y + 8).setWidth(r.w).setHeight(r.h).setFillColor(0x000000).setAlpha(0.45).setZIndex(3);
        g.createTilingSprite().setImage("block.png").setX(x).setY(y).setBaseWidth(r.w).setBaseHeight(r.h)
            .setTileX(-r.x).setTileY(-r.y).setZIndex(4);
        g.createLine().setX(x + 2).setY(y + 2).setX2(x + r.w - 2).setY2(y + 2).setLineColor(0xffffff).setLineAlpha(0.35).setLineWidth(2).setZIndex(4);
        g.createLine().setX(x + 2).setY(y + 2).setX2(x + 2).setY2(y + r.h - 2).setLineColor(0xffffff).setLineAlpha(0.2).setLineWidth(2).setZIndex(4);
        g.createRectangle().setX(x).setY(y).setWidth(r.w).setHeight(r.h).setFillAlpha(0).setLineColor(0x15171a).setLineWidth(3).setZIndex(4);
    }

    private void createHud() {
        g.createRectangle().setX(OX - 20).setY(4).setWidth(Constants.WIDTH + 40).setHeight(118)
            .setFillColor(0x0b0d10).setAlpha(0.72);
        turnText = g.createText("TURN 0").setX(960).setY(63).setAnchor(0.5).setFontSize(36)
            .setFillColor(0xdddddd).setFontWeight(Text.FontWeight.BOLD);
        for (int i = 0; i < 2; i++) {
            Player p = gm.getPlayer(i);
            boolean left = i == 0;
            int avatarX = left ? OX : OX + Constants.WIDTH - 110;
            g.createRectangle().setX(avatarX - 4).setY(8).setWidth(110).setHeight(110).setFillColor(color(i));
            g.createSprite().setImage(p.getAvatarToken()).setX(avatarX + 51).setY(63).setAnchor(0.5)
                .setBaseWidth(102).setBaseHeight(102);
            int textX = left ? OX + 135 : OX + Constants.WIDTH - 135;
            g.createText(p.getNicknameToken()).setX(textX).setY(18).setFontSize(34).setFillColor(0xffffff)
                .setFontWeight(Text.FontWeight.BOLD).setAnchorX(left ? 0 : 1).setMaxWidth(500);
            int barX = left ? OX + 135 : OX + Constants.WIDTH - 135 - 450;
            g.createRectangle().setX(barX).setY(72).setWidth(450).setHeight(32).setFillColor(0x333b44)
                .setLineColor(0x000000).setLineWidth(2);
            hudHp[i] = g.createRectangle().setX(barX).setY(72).setWidth(450).setHeight(32).setFillColor(color(i));
            hudHpText[i] = g.createText(game.maxHealth() + " HP").setX(barX + 225).setY(88).setAnchor(0.5)
                .setFontSize(24).setFillColor(0xffffff).setStrokeColor(0x000000).setStrokeThickness(3);
        }
    }

    /** The second tank of a team gets white markings (same team color, so teams stay obvious). */
    private boolean isSecondTank(Tank t) {
        List<Tank> mates = game.allTanksOf(t.owner);
        return mates.size() > 1 && mates.indexOf(t) == 1;
    }

    private TankView createTank(Tank t) {
        TankView v = new TankView();
        v.tank = t;
        int c = color(t.owner);
        boolean second = isSecondTank(t);

        if (game.fogOfWar()) {
            // radar = what the tank can actually see: cone + close range, cut by obstacles and walls
            v.radar = g.createPolygon().setFillColor(c).setZIndex(5).setPointsInterpolationCurve(Curve.IMMEDIATE);
            v.radar.setFillAlpha(0.035).setLineColor(c).setLineAlpha(0.55).setLineWidth(2);
            toggles.displayOnToggleState(v.radar, "radar", true);
            // double outline for every tank: team color + thin inner line
            // (same team color for the first tank, white for the second one)
            v.radar.setLineWidth(5).setLineAlpha(0.4);
            v.radarInner = g.createPolygon().setFillAlpha(0).setLineColor(second ? 0xffffff : c)
                .setLineAlpha(second ? 0.55 : 0.9).setLineWidth(1.5).setZIndex(5).setPointsInterpolationCurve(Curve.IMMEDIATE);
            toggles.displayOnToggleState(v.radarInner, "radar", true);
            // close range: soft fill only, no outline (it is the outlines that clutter the view)
            v.proximity = g.createPolygon().setFillColor(c).setFillAlpha(0.06).setLineWidth(0).setZIndex(5)
                .setPointsInterpolationCurve(Curve.IMMEDIATE);
            toggles.displayOnToggleState(v.proximity, "radar", true);
            updateRadar(v);
        }

        // sprites are drawn at 2 px per world unit; tinted parts take the team color
        Sprite shadow = g.createSprite().setImage("tank_shadow.png").setAnchor(0.5).setBaseWidth(84).setBaseHeight(68);
        // two track animations: links moving forward or backward
        v.tracksFwd = g.createSpriteAnimation().setImages(TRACK_FRAMES).setAnchor(0.5).setScale(0.5)
            .setLoop(true).setDuration(200).setPlaying(false);
        v.tracksBack = g.createSpriteAnimation().setImages(TRACK_FRAMES_REV).setAnchor(0.5).setScale(0.5)
            .setLoop(true).setDuration(200).setPlaying(false).setVisible(false);
        v.hull = g.createSprite().setImage("tank_hull.png").setAnchor(0.5).setBaseWidth(72).setBaseHeight(56).setTint(c);
        v.body = g.createGroup(shadow, v.tracksFwd, v.tracksBack, v.hull).setZIndex(10);
        if (second) {
            v.body.add(g.createSprite().setImage("tank_marks.png").setAnchor(0.5).setBaseWidth(72).setBaseHeight(56));
        }

        v.barrel = g.createSprite().setImage("tank_barrel.png").setAnchorX(0).setAnchorY(0.5).setBaseWidth(48).setBaseHeight(12);
        v.dome = g.createSprite().setImage("tank_turret.png").setAnchor(0.5).setBaseWidth(34).setBaseHeight(34).setTint(c);
        v.turret = g.createGroup(v.barrel, v.dome).setZIndex(20);
        if (second) {
            v.turret.add(g.createSprite().setImage("turret_marks.png").setAnchor(0.5).setBaseWidth(34).setBaseHeight(34));
        }

        Rectangle hpBg = g.createRectangle().setX(-32).setY(-58).setWidth(64).setHeight(8).setFillColor(0x000000);
        v.hpFill = g.createRectangle().setX(-31).setY(-57).setWidth(62).setHeight(6).setFillColor(c);
        v.msg = g.createText("").setY(-80).setAnchor(0.5).setFontSize(22).setFillColor(0xffffff)
            .setStrokeColor(0x000000).setStrokeThickness(4);
        v.overlay = g.createGroup(hpBg, v.hpFill, v.msg).setZIndex(40);
        if (game.tanksPerPlayer > 1) {
            v.overlay.add(g.createText(String.valueOf(t.id)).setX(-44).setY(-54).setAnchor(0.5).setFontSize(20)
                .setFillColor(0xffffff).setStrokeColor(0x000000).setStrokeThickness(3).setFontWeight(Text.FontWeight.BOLD));
        }

        v.flash = g.createCircle().setRadius(14).setFillColor(0xfff3b0).setAlpha(0).setZIndex(30);

        v.lastBody = t.bodyAngle;
        v.lastTurret = t.turretAngle;
        v.dispBody = t.bodyAngle;
        v.dispTurret = t.turretAngle;
        placeTank(v);
        updateTooltip(v);
        return v;
    }

    private void placeTank(TankView v) {
        int x = OX + v.tank.x, y = OY + v.tank.y;
        v.body.setX(x).setY(y).setRotation(Math.toRadians(v.dispBody));
        v.turret.setX(x).setY(y).setRotation(Math.toRadians(v.dispTurret));
        v.overlay.setX(x).setY(y);
    }

    /**
     * Exact visibility polygon of a tank's radar: cone of +-RADAR_HALF_ANGLE (unlimited range) plus a circle of
     * RADAR_CLOSE_RANGE, cut by obstacles and arena walls. Rays are cast at regular angles (for the arcs) and just
     * before/after every obstacle corner (for sharp shadows).
     */
    /** Cone of the radar (from the tank center), or the close-range disc when cone == false. */
    private List<int[]> visibilityPolygon(Tank t, boolean cone) {
        List<int[]> pts = RadarShape.polygon(game.obstacles, t, cone);
        for (int[] p : pts) { p[0] += OX; p[1] += OY; }
        return pts;
    }

    private void updateRadar(TankView v) {
        Tank t = v.tank;
        v.radar.clearPoints();
        if (v.radarInner != null) v.radarInner.clearPoints();
        for (int[] p : visibilityPolygon(t, true)) {
            v.radar.addPoint(p[0], p[1]);
            if (v.radarInner != null) v.radarInner.addPoint(p[0], p[1]);
        }
        v.proximity.clearPoints();
        for (int[] p : visibilityPolygon(t, false)) v.proximity.addPoint(p[0], p[1]);
    }

    /** The tread links run while the tank moves, backwards when it reverses, faster when it is faster. */
    private void animateTracks(TankView v) {
        Tank t = v.tank;
        double dx = t.x - t.prevX, dy = t.y - t.prevY;
        double dist = Math.hypot(dx, dy);
        boolean turning = v.lastBodyMoved != t.bodyAngle;
        v.lastBodyMoved = t.bodyAngle;
        if (dist < 0.5 && !turning) {
            v.tracksFwd.setPlaying(false);
            v.tracksBack.setPlaying(false);
            return;
        }
        double along = dx * Geo.cosDeg(t.bodyAngle) + dy * Geo.sinDeg(t.bodyAngle);
        boolean reverse = along < -0.1;
        double speed = Math.max(dist, 4); // turning in place still moves the tracks
        int duration = (int) Math.max(70, Math.min(1000, 250.0 * 5 / speed)); // one link (5 units) per cycle
        v.tracksFwd.setVisible(!reverse).setPlaying(!reverse).setDuration(duration);
        v.tracksBack.setVisible(reverse).setPlaying(reverse).setDuration(duration);
    }

    private void updateTooltip(TankView v) {
        Tank t = v.tank;
        tooltips.setTooltipText(v.hull, String.format("id: %d%nhealth: %d%ncooldown: %d%nangle: %d%nturret: %d",
            t.id, t.health, t.cooldown, t.bodyAngle, t.turretAngle));
    }

    public void update(int turn) {
        turnText.setText("TURN " + turn);

        // explosions faded during the previous turn can be reused
        explosionPool.addAll(doneExplosions);
        doneExplosions.clear();
        // fade explosions from the previous turn
        for (Circle e : fadingExplosions) {
            e.setRadius(e == null ? 0 : 48, Curve.EASE_OUT).setAlpha(0, Curve.EASE_OUT);
            doneExplosions.add(e);
        }
        fadingExplosions.clear();

        for (TankView v : tankViews.values()) updateTank(v);
        updateKits();
        if (zoneShade != null) updateZone();
        updateBullets();
        for (Game.Hit h : game.hits) explode(h.x, h.y, h.t, false);
        for (TankView v : tankViews.values()) {
            if (!v.dead && !v.tank.isAlive()) {
                v.dead = true;
                explode(v.tank.x, v.tank.y, 0.8, true);
                // burnt wreck
                v.hull.setTint(0x3a3633, Curve.EASE_OUT);
                v.dome.setTint(0x3a3633, Curve.EASE_OUT);
                v.tracksFwd.setTint(0x6a6a6a, Curve.EASE_OUT).setPlaying(false);
                v.tracksBack.setTint(0x6a6a6a, Curve.EASE_OUT).setPlaying(false);
                v.barrel.setTint(0x6a6a6a, Curve.EASE_OUT);
                v.overlay.setAlpha(0);
                if (v.radar != null) v.radar.setAlpha(0);
                if (v.radarInner != null) v.radarInner.setAlpha(0);
                if (v.proximity != null) v.proximity.setAlpha(0);
            }
        }

        for (int i = 0; i < 2; i++) {
            int hp = game.totalHealth(i);
            hudHp[i].setWidth(Math.max(0, 450 * hp / game.maxHealth()));
            hudHpText[i].setText(hp + " HP");
        }
    }

    private void updateTank(TankView v) {
        Tank t = v.tank;
        if (v.dead) return;
        v.dispBody += Geo.norm180(t.bodyAngle - v.lastBody);
        v.dispTurret += Geo.norm180(t.turretAngle - v.lastTurret);
        v.lastBody = t.bodyAngle;
        v.lastTurret = t.turretAngle;
        placeTank(v);
        animateTracks(v);
        if (v.radar != null) updateRadar(v);
        v.hpFill.setWidth(Math.max(0, 62 * t.health / Constants.TANK_HEALTH));
        v.msg.setText(t.message == null ? "" : t.message);
        updateTooltip(v);

        if (t.firedThisTurn) {
            int fx = OX + (int) Math.round(t.x + Constants.MUZZLE_LENGTH * Geo.cosDeg(t.turretAngle));
            int fy = OY + (int) Math.round(t.y + Constants.MUZZLE_LENGTH * Geo.sinDeg(t.turretAngle));
            v.flash.setX(fx, Curve.IMMEDIATE).setY(fy, Curve.IMMEDIATE).setRadius(10, Curve.IMMEDIATE)
                .setAlpha(1, Curve.IMMEDIATE);
            g.commitEntityState(0, v.flash);
            v.flash.setRadius(22).setAlpha(0);
        }
    }

    private void updateKits() {
        floatPool.addAll(floatUsed);
        floatUsed.clear();
        for (Kit k : game.visibleKitsAt(game.turn + 1)) {
            Group gr = kitViews.get(k.id);
            if (gr == null) {
                Sprite icon = g.createSprite().setImage("repair.png").setAnchor(0.5).setBaseWidth(44).setBaseHeight(44);
                Text txt = g.createText("").setAnchor(0.5).setFontSize(26).setFillColor(0xffffff)
                    .setStrokeColor(0x000000).setStrokeThickness(4).setFontWeight(Text.FontWeight.BOLD);
                gr = g.createGroup(icon, txt).setX(OX + k.x).setY(OY + k.y).setZIndex(6).setAlpha(0).setScale(0.5);
                g.commitEntityState(0, gr);
                kitViews.put(k.id, gr);
                kitTexts.put(k.id, txt);
                tooltips.setTooltipText(icon, String.format("REPAIR %d%nheal: %d", k.id, Constants.KIT_HEAL));
            }
            int cd = k.cooldown(game.turn + 1);
            if (cd > 0) {
                gr.setAlpha(0.45).setScale(0.8);
                kitTexts.get(k.id).setText(String.valueOf(cd));
            } else {
                gr.setAlpha(1).setScale(game.turn % 2 == 0 ? 1.0 : 1.12, Curve.EASE_IN_AND_OUT);
                kitTexts.get(k.id).setText("");
            }
        }
        for (Game.Pickup pk : game.pickups) {
            Group gr = kitViews.get(pk.kit.id);
            if (gr != null) gr.setScale(1.8, Curve.EASE_OUT).setAlpha(0, Curve.EASE_OUT);
            Text f = floatPool.poll();
            if (f == null) {
                f = g.createText("").setAnchor(0.5).setFontSize(34).setFillColor(0x5ee06e).setStrokeColor(0x000000)
                    .setStrokeThickness(4).setFontWeight(Text.FontWeight.BOLD).setZIndex(60).setAlpha(0);
            }
            f.setText("+" + pk.healed).setX(OX + pk.tank.x, Curve.IMMEDIATE).setY(OY + pk.tank.y - 40, Curve.IMMEDIATE)
                .setAlpha(1, Curve.IMMEDIATE);
            g.commitEntityState(0, f);
            f.setY(OY + pk.tank.y - 100, Curve.EASE_OUT).setAlpha(0, Curve.EASE_IN);
            floatUsed.add(f);
        }
    }

    private Group takeBullet(Bullet b) {
        Group c = bulletPool.poll();
        if (c == null) {
            Sprite glow = g.createSprite().setImage("shell_glow.png").setAnchorX(0.62).setAnchorY(0.5).setBaseWidth(42).setBaseHeight(24);
            Sprite core = g.createSprite().setImage("shell_core.png").setAnchorX(0.62).setAnchorY(0.5).setBaseWidth(36).setBaseHeight(19);
            c = g.createGroup(glow, core).setZIndex(25).setAlpha(0);
            bulletGlow.put(c, glow);
        }
        bulletGlow.get(c).setTint(color(b.owner), Curve.IMMEDIATE);
        c.setRotation(Math.toRadians(b.angle), Curve.IMMEDIATE);
        return c;
    }

    private void updateBullets() {
        for (Bullet b : game.bullets) {
            Group c = bulletViews.get(b.id);
            if (c == null || b.spawnedThisTurn) {
                c = takeBullet(b);
                bulletViews.put(b.id, c);
                c.setX(OX + b.x, Curve.IMMEDIATE).setY(OY + b.y, Curve.IMMEDIATE).setAlpha(1, Curve.IMMEDIATE);
            } else {
                c.setX(OX + b.x).setY(OY + b.y);
            }
        }
        for (Bullet b : game.removedBullets) {
            Group c = bulletViews.remove(b.id);
            if (c == null) {
                c = takeBullet(b);
                c.setX(OX + b.prevX, Curve.IMMEDIATE).setY(OY + b.prevY, Curve.IMMEDIATE).setAlpha(1, Curve.IMMEDIATE);
                g.commitEntityState(0, c);
            }
            double t = Math.max(0, Math.min(0.98, b.endT));
            c.setX(OX + (int) Math.round(b.endX)).setY(OY + (int) Math.round(b.endY));
            g.commitEntityState(t, c);
            c.setAlpha(0);
            g.commitEntityState(Math.min(1, t + 0.02), c);
            bulletPool.add(c);
            if (!b.hitTank) spark(b.endX, b.endY, t);
        }
    }

    private void spark(double x, double y, double t) {
        Circle e = explosionPool.poll();
        if (e == null) e = g.createCircle().setZIndex(50).setAlpha(0);
        t = Math.max(0, Math.min(0.95, t));
        e.setX(OX + (int) Math.round(x), Curve.IMMEDIATE).setY(OY + (int) Math.round(y), Curve.IMMEDIATE)
            .setRadius(4, Curve.IMMEDIATE).setFillColor(0xfff3b0, Curve.IMMEDIATE).setLineWidth(0, Curve.IMMEDIATE)
            .setAlpha(0, Curve.IMMEDIATE);
        g.commitEntityState(t, e);
        e.setAlpha(1);
        g.commitEntityState(Math.min(1, t + 0.03), e);
        e.setRadius(14, Curve.EASE_OUT).setAlpha(0.5);
        fadingExplosions.add(e);
    }

    /** Leaves a persistent blast mark on the floor (recycles the oldest ones). */
    private void scorch(double x, double y, double t, boolean big) {
        Sprite s;
        if (scorches.size() < MAX_SCORCHES) {
            s = g.createSprite().setImage("scorch.png").setAnchor(0.5).setZIndex(2).setAlpha(0);
            scorches.add(s);
        } else {
            s = scorches.get(scorchIndex);
            scorchIndex = (scorchIndex + 1) % MAX_SCORCHES;
        }
        int size = big ? 150 : 60 + (int) (Math.abs(x * 7 + y * 13) % 25);
        s.setX(OX + (int) Math.round(x), Curve.IMMEDIATE).setY(OY + (int) Math.round(y), Curve.IMMEDIATE)
            .setBaseWidth(size).setBaseHeight(size).setRotation((x * 0.37 + y * 0.11) % (2 * Math.PI), Curve.IMMEDIATE)
            .setAlpha(0, Curve.IMMEDIATE);
        g.commitEntityState(Math.max(0, Math.min(0.97, t)), s);
        s.setAlpha(big ? 0.85 : 0.6);
    }

    private void explode(double x, double y, double t, boolean big) {
        scorch(x, y, t, big);
        Circle e = explosionPool.poll();
        if (e == null) e = g.createCircle().setZIndex(50).setAlpha(0);
        t = Math.max(0, Math.min(0.95, t));
        e.setX(OX + (int) Math.round(x), Curve.IMMEDIATE).setY(OY + (int) Math.round(y), Curve.IMMEDIATE)
            .setRadius(big ? 20 : 8, Curve.IMMEDIATE).setFillColor(big ? 0xff6b35 : 0xffd166, Curve.IMMEDIATE)
            .setLineColor(0xffffff, Curve.IMMEDIATE).setLineWidth(3, Curve.IMMEDIATE).setAlpha(0, Curve.IMMEDIATE);
        g.commitEntityState(t, e);
        e.setAlpha(1);
        g.commitEntityState(Math.min(1, t + 0.03), e);
        e.setRadius(big ? 70 : 28, Curve.EASE_OUT).setAlpha(0.8);
        fadingExplosions.add(e);
    }
}

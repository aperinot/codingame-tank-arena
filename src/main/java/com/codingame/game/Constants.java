package com.codingame.game;

public final class Constants {
    private Constants() {}

    public static final int WIDTH = 1600;
    public static final int HEIGHT = 900;

    public static final int MAX_TURNS = 200;

    public static final int TANK_RADIUS = 30;
    public static final int TANK_MAX_SPEED = 20;
    public static final int TANK_MAX_REVERSE_SPEED = 12;
    public static final int BODY_MAX_TURN = 10;
    public static final int TURRET_MAX_TURN = 15;
    public static final int TANK_HEALTH = 100;

    public static final int BULLET_SPEED = Integer.getInteger("ta.bulletSpeed", 100);
    public static final int BULLET_DAMAGE = 10;
    public static final int MUZZLE_LENGTH = 40;
    public static final int FIRE_COOLDOWN = Integer.getInteger("ta.fireCooldown", 3);

    /** League 2+: enemy tanks are visible only inside the radar. */
    public static final int RADAR_HALF_ANGLE = 30;
    public static final int RADAR_CLOSE_RANGE = 300;

    /** League 2+: obstacles. */
    public static final int OBSTACLE_GAP = 80;
    public static final int OBSTACLE_SPAWN_CLEARANCE = 140;
    /** No obstacle closer than this to the center of the arena: the final safe zone (radius 120) is always free. */
    public static final int OBSTACLE_CENTER_CLEARANCE = 160;

    /** League 3+: repair kits. */
    public static final int KIT_RADIUS = 20;
    public static final int KIT_HEAL = 30;
    public static final int KIT_ANNOUNCE = 5;
    public static final int KIT_MIN_SPACING = 150;
    public static final int[] KIT_TURNS = { 30, 70, 110 };

    /** League 2+: the safe zone shrinks towards the center of the arena at the end of the game. */
    public static final int ZONE_SHRINK_START = 120;
    public static final int ZONE_SHRINK_END = 180;
    public static final int ZONE_START_RADIUS = 920;
    public static final int ZONE_END_RADIUS = 120;
    public static final int ZONE_DAMAGE = 3;

    public static final int MAX_MESSAGE_LENGTH = 24;

    // League features
    public static boolean fog(int league) { return league >= 2; }
    public static boolean obstacles(int league) { return league >= 2; }
    public static boolean kits(int league) { return league >= 3; }
    public static boolean zone(int league) { return league >= 2; }

    /** Radius of the safe zone during the given turn. */
    public static int zoneRadius(int turn) {
        if (turn <= ZONE_SHRINK_START) return ZONE_START_RADIUS;
        if (turn >= ZONE_SHRINK_END) return ZONE_END_RADIUS;
        return (int) Math.round(ZONE_START_RADIUS - (ZONE_START_RADIUS - ZONE_END_RADIUS) * (double) (turn - ZONE_SHRINK_START) / (ZONE_SHRINK_END - ZONE_SHRINK_START));
    }
    public static int tanksPerPlayer(int league) { return league >= 3 ? 2 : 1; }
}

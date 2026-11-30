package com.codingame.game;

public class Tank {
    public final int id;
    public final int owner;
    public int x, y;
    public int bodyAngle;
    public int turretAngle;
    public int health = Constants.TANK_HEALTH;
    public int cooldown = 0;

    // Orders for the current turn
    public Integer moveX, moveY, aimX, aimY;
    /** true when the last movement order is BACK. */
    public boolean reverse;
    /** Expert orders: DRIVE turn speed, TURN turn (relative, clamped). */
    public Integer driveTurn, driveSpeed, turretTurn;
    public boolean fire;
    public String message;

    // Turn bookkeeping
    public int prevX, prevY;
    public boolean firedThisTurn;
    public int damageTakenThisTurn;
    public int zoneDamageThisTurn;
    public boolean blocked;

    public Tank(int id, int owner, int x, int y, int angle) {
        this.id = id;
        this.owner = owner;
        this.x = x;
        this.y = y;
        this.bodyAngle = angle;
        this.turretAngle = angle;
    }

    public boolean isAlive() {
        return health > 0;
    }

    public void resetOrders() {
        moveX = moveY = aimX = aimY = null;
        reverse = false;
        driveTurn = driveSpeed = turretTurn = null;
        fire = false;
        message = null;
        firedThisTurn = false;
        damageTakenThisTurn = 0;
        zoneDamageThisTurn = 0;
        blocked = false;
    }
}

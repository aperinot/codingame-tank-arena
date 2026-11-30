package com.codingame.game;

public class Bullet {
    public final int id;
    public final int owner;
    public final int shooterId;
    public int x, y;
    public final int angle;

    // Turn bookkeeping for the viewer
    public int prevX, prevY;
    public boolean spawnedThisTurn;
    /** Set when the bullet stops this turn: fraction of the turn at which it stopped. */
    public double endT = -1;
    public double endX, endY;
    public boolean hitTank;

    public Bullet(int id, int owner, int shooterId, int x, int y, int angle) {
        this.id = id;
        this.owner = owner;
        this.shooterId = shooterId;
        this.x = x;
        this.y = y;
        this.angle = angle;
        this.prevX = x;
        this.prevY = y;
    }

    public boolean isDead() {
        return endT >= 0;
    }
}

package com.codingame.game;

public class Kit {
    public final int id;
    public final int x, y;
    /** Turn at which the kit becomes collectable. */
    public final int activeTurn;
    public boolean picked;

    public Kit(int id, int x, int y, int activeTurn) {
        this.id = id; this.x = x; this.y = y; this.activeTurn = activeTurn;
    }

    /** Turns before the kit can be collected, as seen at the start of the given turn. */
    public int cooldown(int turn) {
        return Math.max(0, activeTurn - turn);
    }
}

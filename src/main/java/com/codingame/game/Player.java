package com.codingame.game;

import com.codingame.gameengine.core.AbstractMultiplayerPlayer;

public class Player extends AbstractMultiplayerPlayer {
    private int expectedOutputLines = 1;

    @Override
    public int getExpectedOutputLines() {
        return expectedOutputLines;
    }

    public void setExpectedOutputLines(int n) {
        expectedOutputLines = n;
    }
}

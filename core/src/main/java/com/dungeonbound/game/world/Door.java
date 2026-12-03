package com.dungeonbound.game.world;

/**
 * Door state, open animation, and opacity.
 * To be extracted from GameScreen door interaction logic.
 */
public class Door {
    public enum State { CLOSED, OPENING, OPEN, CLOSING }

    public State state = State.CLOSED;
    public float openProgress = 0f; // 0..1
    public float opacity = 1f;

    public void update(float dt) {
        // TODO
    }

    public boolean isPassable() {
        return state == State.OPEN || state == State.OPENING;
    }
}

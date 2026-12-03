package com.dungeonbound.game.entities;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Abstract base for all enemies (boss and small).
 * Concrete types and spawn logic still primarily live in GameScreen until full extraction.
 */
public abstract class Enemy implements RenderableActor {
    public float x, y;
    public int hp, maxHp;
    public boolean alive = true;

    @Override
    public float getSortY() {
        return y;
    }

    @Override
    public abstract void render(SpriteBatch batch);
}

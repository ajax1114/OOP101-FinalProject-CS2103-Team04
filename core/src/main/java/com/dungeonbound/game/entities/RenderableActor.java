package com.dungeonbound.game.entities;

/**
 * Marker / contract for depth sorting (draw order by feet Y).
 */
public interface RenderableActor {
    float getSortY();
    void render(com.badlogic.gdx.graphics.g2d.SpriteBatch batch);
}

package com.dungeonbound.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/** Sun level-up burst: 48 frames of 256x256 in ui/story/levelup_sun_sheet.png (8 cols x 6 rows), 25 fps. Drawn in the WORLD pass. */
public class LevelUpEffect implements Disposable {
    private static final int FRAME = 256, COLS = 8, ROWS = 6, COUNT = 48;

    private final Texture sheet;
    private final Animation<TextureRegion> anim;
    private float time = -1f;     // < 0 = not playing

    public LevelUpEffect() {
        sheet = new Texture(Gdx.files.internal("ui/story/levelup_sun_sheet.png"));
        sheet.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        TextureRegion[][] grid = TextureRegion.split(sheet, FRAME, FRAME);
        Array<TextureRegion> frames = new Array<>(COUNT);
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS && frames.size < COUNT; c++) frames.add(grid[r][c]);
        anim = new Animation<>(0.04f, frames, Animation.PlayMode.NORMAL);
    }

    public void start() { time = 0f; }

    public void update(float dt) {
        if (time < 0f) return;
        time += dt;
        if (anim.isAnimationFinished(time)) time = -1f;
    }

    /** Centered on (cx, cy) in world coordinates; the batch must be inside the world pass. */
    public void render(SpriteBatch batch, float cx, float cy, float size) {
        if (time < 0f) return;
        batch.draw(anim.getKeyFrame(time), cx - size / 2f, cy - size / 2f, size, size);
    }

    @Override public void dispose() { sheet.dispose(); }
}

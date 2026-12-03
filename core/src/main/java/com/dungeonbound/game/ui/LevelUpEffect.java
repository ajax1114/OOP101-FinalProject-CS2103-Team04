package com.dungeonbound.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.dungeonbound.game.screens.GameScreen;

/**
 * Level-up effect (storyboard E), drawn in the WORLD pass in two layers:
 *   renderBehind(...)  BEFORE the player sprite: the sun burst (48 frames of 256x256, 25 fps, additive glow)
 *   renderFront(...)   AFTER the player sprite:  white flash (+ optional "LEVEL UP!" text, see SHOW_TEXT)
 *
 * Timing (seconds after the level-up):
 *   0.00-0.10 flash | 0.00-1.92 sun | 1.92 onFinished -> GameScreen opens LevelUpWindow (the 3 cards)
 * No stat pop-ups here: the player picks what to upgrade on LevelUpWindow.
 */
public class LevelUpEffect implements Disposable {
    private static final int FRAME = 256, COLS = 8, ROWS = 6, COUNT = 48;
    private static final float FRAME_TIME = 0.04f;

    private static final float FLASH_END = 0.10f;
    private static final float TEXT_START = 0.80f, TEXT_END = 2.10f;
    // LevelUpWindow already shows a big "LEVEL UP!", so the text over the head is off by default.
    // true = text on (the effect then lasts 2.1s instead of 1.92s).
    private static final boolean SHOW_TEXT = false;
    private static final float SUN_END = COUNT * FRAME_TIME;                 // 1.92s
    private static final float TOTAL = SHOW_TEXT ? Math.max(SUN_END, TEXT_END) : SUN_END;

    private static final float TITLE_SCALE = 1.4f;        // "LEVEL UP!" is bigger than the normal tag font
    private static final boolean ADDITIVE_SUN = true;     // false = plain alpha blending, like before

    private static final Color AMBER = new Color(1f, 0.83f, 0.30f, 1f);

    private final Texture sheet;
    private final Animation<TextureRegion> anim;
    private final GlyphLayout layout = new GlyphLayout();
    private final Color tmp = new Color();

    private float time = -1f;     // < 0 = not playing
    private int level;
    private Runnable onFinished;

    public LevelUpEffect() {
        sheet = new Texture(Gdx.files.internal("ui/story/levelup_sun_sheet.png"));
        sheet.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        TextureRegion[][] grid = TextureRegion.split(sheet, FRAME, FRAME);
        Array<TextureRegion> frames = new Array<>(COUNT);
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS && frames.size < COUNT; c++) frames.add(grid[r][c]);
        anim = new Animation<>(FRAME_TIME, frames, Animation.PlayMode.NORMAL);
    }

    /** onFinished runs once when the effect ends (null = nothing). */
    public void start(int newLevel, Runnable onFinished) {
        this.level = newLevel;
        this.onFinished = onFinished;
        time = 0f;
    }

    public boolean isPlaying() { return time >= 0f; }

    public void update(float dt) {
        if (time < 0f) return;
        time += dt;
        if (time >= TOTAL) {
            time = -1f;
            Runnable r = onFinished;
            onFinished = null;
            if (r != null) r.run();
        }
    }

    // ------------------------------------------------------------------ layer 1: behind the player

    /** Sun centered on (cx, cy), world coordinates. Call BEFORE drawing the player sprite. */
    public void renderBehind(SpriteBatch batch, float cx, float cy, float size) {
        if (time < 0f || anim.isAnimationFinished(time)) return;
        if (ADDITIVE_SUN) batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(Color.WHITE);
        batch.draw(anim.getKeyFrame(time), cx - size / 2f, cy - size / 2f, size, size);
        if (ADDITIVE_SUN) batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    // ------------------------------------------------------------------ layer 2: in front of the player

    /**
     * Call AFTER drawing the player sprite. (px, py, pw, ph) = the rectangle the player sprite was drawn in.
     * playerFrame is redrawn additively for the white flash (null = skip the flash).
     */
    public void renderFront(SpriteBatch batch, BitmapFont font, TextureRegion playerFrame,
                            float px, float py, float pw, float ph) {
        if (time < 0f) return;

        // 1) white flash on the player
        if (time < FLASH_END && playerFrame != null) {
            float a = 1f - time / FLASH_END;
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 1f, 1f, a);
            batch.draw(playerFrame, px, py, pw, ph);
            batch.draw(playerFrame, px, py, pw, ph);           // twice = brighter
            batch.setColor(Color.WHITE);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        // 2) "LEVEL UP!" + "LV x -> y", rising from the head
        if (SHOW_TEXT && time >= TEXT_START && time < TEXT_END) {
            float cx = px + pw / 2f, head = py + ph;
            float t = (time - TEXT_START) / (TEXT_END - TEXT_START);
            float a = fade(t, 0.12f, 0.75f);
            float y = head + 14f + Interpolation.pow2Out.apply(t) * 18f;

            float sx = font.getData().scaleX, sy = font.getData().scaleY;
            font.getData().setScale(sx * TITLE_SCALE, sy * TITLE_SCALE);
            drawCentered(batch, font, "LEVEL UP!", cx, y + 14f, AMBER, a);
            font.getData().setScale(sx, sy);

            String lv = font.getData().hasGlyph('→') ? "LV " + (level - 1) + " → " + level : "LV " + level;
            drawCentered(batch, font, lv, cx, y, Color.WHITE, a);
            font.setColor(Color.WHITE);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** 0 -> 1 during [0, in], 1 until outStart, then 1 -> 0. */
    private static float fade(float t, float in, float outStart) {
        if (t < in) return t / in;
        if (t > outStart) return Math.max(0f, (1f - t) / (1f - outStart));
        return 1f;
    }

    private void drawCentered(SpriteBatch batch, BitmapFont font, String text, float cx, float y, Color c, float a) {
        layout.setText(font, text);
        float x = cx - layout.width / 2f;
        font.setColor(0f, 0f, 0f, a * 0.85f);
        font.draw(batch, text, x + 1f, y - 1f);
        font.setColor(tmp.set(c.r, c.g, c.b, a));
        font.draw(batch, text, x, y);
    }

    @Override public void dispose() { sheet.dispose(); }
}

package com.dungeonbound.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.utils.Disposable;

import java.util.Locale;
import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.story.Lang;
import com.dungeonbound.game.story.WikiCreature;

/**
 * Visual modal popup shown when a creature card is unlocked.
 * Features rotating gold sun rays, card shake & reveal with flash,
 * "UNLOCKED" pop banner, spark burst particles, and lore prompt.
 */
public class CardUnlockModal implements Disposable {

    private static final Color RAY_A = new Color(0.94f, 0.85f, 0.35f, 0.40f);
    private static final Color RAY_B = new Color(0.99f, 0.96f, 0.49f, 0.28f);
    private static final Color GLOW_CORE = new Color(1f, 0.95f, 0.65f, 0.50f);
    private static final Color GLOW_EDGE = new Color(0.93f, 0.79f, 0.23f, 0.15f);

    private static final Color INK = new Color(0.07f, 0.06f, 0.05f, 1f);
    private static final Color HINT_COLOR = new Color(1f, 0.96f, 0.80f, 1f);

    private static final int SPARK_COUNT = 16;
    private final float[] sparkDx = new float[SPARK_COUNT];
    private final float[] sparkDy = new float[SPARK_COUNT];

    private TextureAtlas atlas;
    private final GlyphLayout layout = new GlyphLayout();

    private boolean open = false;
    private String creatureId = "";
    private String creatureName = "";
    private TextureRegion cardRegion;
    private TextureRegion blurRegion;
    private float time = 0f;
    private float inputLock = 0.4f;

    public CardUnlockModal() {
        for (int i = 0; i < SPARK_COUNT; i++) {
            float angle = (float) (i * (2.0 * Math.PI / SPARK_COUNT) + Math.random() * 0.2);
            float dist = 140f + (float) (Math.random() * 80f);
            sparkDx[i] = (float) Math.cos(angle) * dist;
            sparkDy[i] = (float) Math.sin(angle) * dist;
        }
    }

    private void ensureAtlas() {
        if (atlas == null) {
            try {
                atlas = new TextureAtlas(Gdx.files.internal("wiki/wiki.atlas"));
            } catch (Exception ignored) {}
        }
    }

    public boolean isOpen() {
        return open;
    }

    public void open(String id) {
        ensureAtlas();
        this.creatureId = (id != null) ? id.toLowerCase(Locale.ROOT) : "tiyanak";
        this.creatureName = creatureId.substring(0, 1).toUpperCase(Locale.ROOT) + creatureId.substring(1);
        for (WikiCreature c : WikiCreature.ALL) {
            if (c.id.equalsIgnoreCase(this.creatureId)) {
                this.creatureName = c.name;
                break;
            }
        }

        if (atlas != null) {
            cardRegion = atlas.findRegion("card_" + creatureId);
            if (cardRegion == null) cardRegion = atlas.findRegion("card_tiyanak");
            blurRegion = atlas.findRegion("blur_" + creatureId);
            if (blurRegion == null) blurRegion = atlas.findRegion("blur_tiyanak");
        }

        time = 0f;
        inputLock = 0.45f;
        open = true;

        try {
            AudioManager.getInstance().playBtnSelect();
        } catch (Exception ignored) {}
    }

    public void close() {
        open = false;
    }

    public void update(float dt) {
        if (!open) return;
        time += dt;
        if (inputLock > 0f) {
            inputLock -= dt;
            return;
        }

        // Tap or press key to dismiss
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
                || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
                || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)
                || Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            close();
        }
    }

    public void render(ShapeRenderer shape, SpriteBatch batch, BitmapFont titleFont, BitmapFont hudFont,
                       float hw, float hh) {
        if (!open) return;

        float s = Math.max(1f, hh / 540f);
        float cx = hw / 2f;
        float cy = hh / 2f - 10f * s;

        // Card base size
        float cardW = 240f * s;
        float cardH = 324f * s;

        // Blur-to-sharp animation stages:
        // 0.0s - 0.55s: Shake, blurred card, dark & desaturated
        // 0.55s - 1.15s: Unblur & sharpen, cross-fade blur -> sharp, brightening to flare
        // 1.05s - 1.35s: Screen flash peak & fade
        // 1.15s - 1.45s: Card settles to scale 1.0
        // 1.45s+: Idle floating bob
        float cardScale = 0.92f;
        float blurAlpha = 1f;
        float sharpAlpha = 0f;
        float brightness = 0.35f;

        float shakeX = (time < 0.55f) ? (float) Math.sin(time * 38f) * 7f * s * (1f - time / 0.55f) : 0f;
        float bobY = (time >= 1.40f) ? (float) Math.sin((time - 1.40f) * 2.8f) * 5f * s : 0f;

        if (time < 0.55f) {
            cardScale = 0.92f;
            blurAlpha = 1f;
            sharpAlpha = 0f;
            brightness = 0.35f;
        } else if (time < 1.15f) {
            float t = (time - 0.55f) / 0.60f; // 0 -> 1
            cardScale = 0.92f + 0.14f * t;   // expands up to 1.06
            blurAlpha = Math.max(0f, 1f - t);
            sharpAlpha = Math.min(1f, t);
            brightness = 0.35f + 0.85f * t;  // 0.35 -> 1.20 flare
        } else if (time < 1.40f) {
            float t = (time - 1.15f) / 0.25f; // 0 -> 1
            cardScale = 1.06f - 0.06f * t;   // settles to 1.0
            blurAlpha = 0f;
            sharpAlpha = 1f;
            brightness = 1.20f - 0.20f * t;  // settles to 1.0
        } else {
            cardScale = 1f;
            blurAlpha = 0f;
            sharpAlpha = 1f;
            brightness = 1f;
        }

        float curW = cardW * cardScale;
        float curH = cardH * cardScale;
        float cardX = cx - curW / 2f + shakeX;
        float cardY = cy - curH / 2f + bobY;

        // ---- 1. SHAPES (Rays & Glow) ----
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);

        // Dim background
        shape.setColor(0.04f, 0.03f, 0.02f, 0.85f);
        shape.rect(0f, 0f, hw, hh);

        // Rotating rays (gradually saturate / brighten after 0.55s)
        float maxR = Math.max(hw, hh) * 0.95f;
        float rot = time * 20f;
        float rayAlphaMultiplier = Math.min(1f, 0.25f + 0.75f * (time / 1.15f));
        int rayCount = 24;
        for (int i = 0; i < rayCount; i++) {
            float a1 = (float) Math.toRadians(rot + i * (360f / rayCount));
            float a2 = (float) Math.toRadians(rot + (i + 1) * (360f / rayCount));
            Color c = (i % 2 == 0) ? RAY_A : RAY_B;
            shape.setColor(c.r, c.g, c.b, c.a * rayAlphaMultiplier);
            shape.triangle(cx, cy,
                    cx + (float) Math.cos(a1) * maxR, cy + (float) Math.sin(a1) * maxR,
                    cx + (float) Math.cos(a2) * maxR, cy + (float) Math.sin(a2) * maxR);
        }

        // Soft center glow
        shape.setColor(GLOW_EDGE.r, GLOW_EDGE.g, GLOW_EDGE.b, GLOW_EDGE.a * rayAlphaMultiplier);
        shape.circle(cx, cy, cardW * 1.3f, 40);
        shape.setColor(GLOW_CORE.r, GLOW_CORE.g, GLOW_CORE.b, GLOW_CORE.a * rayAlphaMultiplier);
        shape.circle(cx, cy, cardW * 0.75f, 32);

        // Spark particles burst (from 1.0s to 1.8s)
        if (time >= 1.0f && time <= 1.8f) {
            float t = (time - 1.0f) / 0.8f;
            float sparkAlpha = 1f - t;
            for (int i = 0; i < SPARK_COUNT; i++) {
                float sx = cx + sparkDx[i] * t * s;
                float sy = cy + sparkDy[i] * t * s;
                float r = (5.5f - t * 3.5f) * s;
                shape.setColor(1f, 0.95f, 0.50f, sparkAlpha);
                shape.circle(sx, sy, r, 10);
            }
        }

        // UNLOCKED banner box (pops at 1.15s)
        float bannerPop = (time < 1.15f) ? 0f : Math.min(1f, (time - 1.15f) / 0.35f);
        float popScale = Interpolation.bounceOut.apply(bannerPop);

        float bannerW = 280f * s * popScale;
        float bannerH = 48f * s * popScale;
        float bannerX = cx - bannerW / 2f;
        float bannerY = Math.min(hh - bannerH - 24f * s, cardY + curH + 16f * s);

        if (popScale > 0.05f) {
            // Drop shadow
            shape.setColor(0f, 0f, 0f, 0.45f);
            shape.rect(bannerX + 4f * s, bannerY - 4f * s, bannerW, bannerH);

            // White fill
            shape.setColor(Color.WHITE);
            shape.rect(bannerX, bannerY, bannerW, bannerH);

            // Black border
            shape.setColor(INK);
            float bw = 4f * s;
            shape.rect(bannerX, bannerY, bannerW, bw);
            shape.rect(bannerX, bannerY + bannerH - bw, bannerW, bw);
            shape.rect(bannerX, bannerY, bw, bannerH);
            shape.rect(bannerX + bannerW - bw, bannerY, bw, bannerH);
        }

        // White flash overlay (peaks around 1.05s)
        if (time >= 0.95f && time <= 1.45f) {
            float f = (1f - (time - 0.95f) / 0.50f) * 0.85f;
            shape.setColor(1f, 1f, 1f, Math.max(0f, f));
            shape.rect(0f, 0f, hw, hh);
        }

        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        // ---- 2. TEXT & CARD PASS ----
        batch.begin();

        // Draw Creature Card (Cross-fade blur to sharp)
        if (blurRegion != null && blurAlpha > 0.01f) {
            float b = Math.min(1f, brightness);
            batch.setColor(b, b, b, blurAlpha);
            batch.draw(blurRegion, cardX, cardY, curW, curH);
        }
        if (cardRegion != null && sharpAlpha > 0.01f) {
            float b = Math.min(1.3f, brightness);
            batch.setColor(Math.min(1f, b), Math.min(1f, b), Math.min(1f, b), sharpAlpha);
            batch.draw(cardRegion, cardX, cardY, curW, curH);
        }
        batch.setColor(Color.WHITE);

        // Banner Text: "UNLOCKED"
        if (popScale > 0.6f) {
            titleFont.setColor(INK);
            HudStyle.setPx(titleFont, 32f * s * popScale);
            layout.setText(titleFont, "UNLOCKED");
            titleFont.draw(batch, "UNLOCKED", cx - layout.width / 2f, bannerY + (bannerH + layout.height) / 2f);
        }

        // Creature Name under the card (fades in as card sharpens)
        if (sharpAlpha > 0.1f) {
            hudFont.setColor(1f, 0.88f, 0.40f, sharpAlpha);
            HudStyle.setPx(hudFont, 22f * s);
            layout.setText(hudFont, creatureName.toUpperCase(Locale.ROOT));
            hudFont.draw(batch, creatureName.toUpperCase(Locale.ROOT), cx - layout.width / 2f, cardY - 14f * s);
        }

        // Bottom Pulsing Hint
        if (time >= 1.2f) {
            float pulse = 0.55f + 0.45f * (float) Math.sin(time * 5f);
            hudFont.setColor(HINT_COLOR.r, HINT_COLOR.g, HINT_COLOR.b, pulse);
            HudStyle.setPx(hudFont, 14f * s);
            String hint = Lang.isTL() ? "PINDUTIN O ENTER PARA MAGPATULOY" : "TAP OR PRESS ENTER TO CONTINUE";
            layout.setText(hudFont, hint);
            hudFont.draw(batch, hint, cx - layout.width / 2f, 32f * s);
        }

        // Restore font scale
        titleFont.getData().setScale(1f);
        hudFont.getData().setScale(1f);

        batch.end();
    }

    @Override
    public void dispose() {
        if (atlas != null) {
            atlas.dispose();
            atlas = null;
        }
    }
}

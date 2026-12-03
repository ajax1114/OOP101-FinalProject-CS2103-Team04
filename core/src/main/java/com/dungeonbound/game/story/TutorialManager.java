package com.dungeonbound.game.story;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.ui.HudStyle;

/**
 * Interactive tutorial. Techniques used (from the two tutorial-design videos):
 *
 * 1. LEARN BY DOING  - every step finishes only when the player really does the action.
 *                      No wall of text, one short line per step.
 * 2. CONTEXT IN THE WORLD - a small key-cap floats above the player ("SPACE", "F"...) and a
 *                      bobbing arrow points at the objective, like the SHIFT label in the video.
 * 3. HINT ONLY WHEN STUCK - the extra hint line appears only after HINT_DELAY seconds
 *                      without progress, so people who already get it never see it.
 * 4. FEEDBACK + PROGRESS - "TAMA!" flash and progress pips so the player knows they did it.
 * 5. NEVER TRAP THE PLAYER - TAB skips, and a finished tutorial is remembered (Preferences),
 *                      so it does not come back on every restart.
 */
public class TutorialManager {

    public enum Step {
        //     title                 short instruction (one line)           key-cap   hint when stuck
        MOVE("Maglakad",            "Maglakad sa kahit anong direksyon.",   "WASD",  "Pindutin ang W, A, S, D (o gamitin ang joystick)."),
        TALK_GUIDE("Ang Gabay",     "Lapitan ang Gabay at kausapin siya.",  "E",     "Sundan ang palaso, tapos pindutin ang [E]."),
        ATTACK("Itak",              "Wagayway ang itak!",                   "SPACE", "Pindutin ang [SPACE] (o ang Attack Button)."),
        FIREBALL("Mahika",          "Magbato ng apoy!",                     "F",     "Pindutin ang [F]. Gumagamit ito ng MP."),
        INVENTORY("Gamit",          "Buksan ang iyong bag.",                "I",     "Pindutin ang [I] o ang Bag Icon."),
        OPEN_DOOR("Ang Pinto",      "Pasukin ang pinto para sa laban!",     "E",     "Lapitan ang pinto at pindutin ang [E]."),
        COMPLETED("Handa Ka Na!",   "Mag-ingat sa mga Tiyanak.",            null,    null);

        public final String title;
        public final String instruction;
        public final String keyLabel;   // null = no key-cap above the player
        public final String hint;       // null = no hint

        Step(String title, String instruction, String keyLabel, String hint) {
            this.title = title;
            this.instruction = instruction;
            this.keyLabel = keyLabel;
            this.hint = hint;
        }
    }

    private static final float HINT_DELAY = 8f;     // seconds without progress before the hint shows
    private static final float FLASH_TIME = 0.9f;   // length of the "TAMA!" flash
    private static final String PREF_FILE = "dungeonbound";
    private static final String PREF_KEY = "tutorialDone";
    private static final int TOTAL_STEPS = Step.COMPLETED.ordinal(); // COMPLETED is not counted

    private static final GlyphLayout LAYOUT = new GlyphLayout();

    private Step currentStep = Step.MOVE;
    private float moveTime = 0f;
    private float animTimer = 0f;   // time spent in the current step (bounce, hint, auto-close)
    private float flashTimer = 0f;  // > 0 while "TAMA!" is showing
    private boolean active = true;

    /** Starts the tutorial, unless the player already finished it before. */
    public TutorialManager() {
        if (isMarkedDone()) active = false;
    }

    public boolean isActive() { return active; }
    public Step getCurrentStep() { return currentStep; }

    /** True while the arrow should point at the Guide. */
    public boolean wantsGuideMarker() { return active && currentStep == Step.TALK_GUIDE; }

    /** True while the arrow should point at the door. */
    public boolean wantsDoorMarker() { return active && currentStep == Step.OPEN_DOOR; }

    /** Starts the tutorial again from step 1 (for example from the pause menu). */
    public void replay() {
        currentStep = Step.MOVE;
        moveTime = 0f;
        animTimer = 0f;
        flashTimer = 0f;
        active = true;
    }

    /** Ends the tutorial right away and remembers it. */
    public void skip() {
        if (!active) return;
        active = false;
        markDone();
    }

    /**
     * Call once per frame.
     *
     * @param attacked  true only on the frame the sword really swings
     * @param castFire  true only on the frame a fireball really leaves the player
     */
    public void update(float dt, float dirX, float dirY, boolean attacked, boolean castFire,
                       boolean inventoryOpen, boolean doorOpened, boolean nearGuide) {
        if (!active) return;
        animTimer += dt;
        if (flashTimer > 0f) flashTimer = Math.max(0f, flashTimer - dt);

        if (Gdx.input.isKeyJustPressed(Keys.TAB)) { // never trap the player
            skip();
            return;
        }

        switch (currentStep) {
            case MOVE:
                if (Math.abs(dirX) > 0.1f || Math.abs(dirY) > 0.1f) {
                    moveTime += dt;
                    if (moveTime > 1.2f) advanceStep(Step.TALK_GUIDE);
                }
                break;

            case TALK_GUIDE:
                if (nearGuide && Gdx.input.isKeyJustPressed(Keys.E)) advanceStep(Step.ATTACK);
                break;

            case ATTACK:
                if (attacked) advanceStep(Step.FIREBALL);
                break;

            case FIREBALL:
                if (castFire) advanceStep(Step.INVENTORY);
                break;

            case INVENTORY:
                if (inventoryOpen) advanceStep(Step.OPEN_DOOR);
                break;

            case OPEN_DOOR:
                if (doorOpened) advanceStep(Step.COMPLETED);
                break;

            case COMPLETED:
                if (animTimer > 3.0f) {
                    active = false;
                    markDone();
                }
                break;
        }
    }

    private void advanceStep(Step next) {
        currentStep = next;
        animTimer = 0f;
        flashTimer = FLASH_TIME;
        AudioManager.getInstance().playEnemyAlert(); // success chime
    }

    // ------------------------------------------------------------------ HUD pass

    /** Banner at the top centre, drawn in the HUD pass. Short text, progress pips, hint only when stuck. */
    public void render(ShapeRenderer shape, SpriteBatch batch, BitmapFont font, Viewport hud) {
        if (!active) return;

        float hw = hud.getWorldWidth();
        float hh = hud.getWorldHeight();

        boolean showHint = currentStep.hint != null && animTimer > HINT_DELAY;
        float bannerW = 440f;
        float bannerH = showHint ? 92f : 72f;
        float bannerX = (hw - bannerW) / 2f;
        float bannerY = hh - bannerH - 16f;
        float bounce = (float) Math.sin(animTimer * 5f) * 2f;
        float y = bannerY + bounce;

        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        HudStyle.box(shape, bannerX, y, bannerW, bannerH, 2.5f, HudStyle.GOLD, HudStyle.PANEL_DARK);

        // progress pips (done = gold, current = cream, todo = dark wood)
        if (currentStep != Step.COMPLETED) {
            float pip = 10f, gap = 6f;
            float total = TOTAL_STEPS * pip + (TOTAL_STEPS - 1) * gap;
            float px = bannerX + (bannerW - total) / 2f;
            float py = y + 9f;
            for (int i = 0; i < TOTAL_STEPS; i++) {
                shape.setColor(i < currentStep.ordinal() ? HudStyle.GOLD
                    : i == currentStep.ordinal() ? HudStyle.CREAM : HudStyle.PANEL_MID);
                shape.rect(px + i * (pip + gap), py, pip, 5f);
            }
        }
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        batch.begin();
        HudStyle.setPx(font, 14f);
        String head = currentStep == Step.COMPLETED
            ? currentStep.title.toUpperCase()
            : (currentStep.ordinal() + 1) + "/" + TOTAL_STEPS + "  " + currentStep.title.toUpperCase();
        HudStyle.drawCentered(batch, font, head, bannerX + bannerW / 2f, y + bannerH - 18f, HudStyle.GOLD);

        HudStyle.setPx(font, 13f);
        HudStyle.drawCentered(batch, font, currentStep.instruction,
            bannerX + bannerW / 2f, y + bannerH - 40f, HudStyle.CREAM);

        if (showHint) {
            HudStyle.drawFitted(batch, font, currentStep.hint, bannerX + bannerW / 2f, y + 28f,
                11f, bannerW - 24f, HudStyle.WOOD_LIGHT);
        }

        if (flashTimer > 0f) {
            float rise = (FLASH_TIME - flashTimer) * 30f;
            Color c = new Color(HudStyle.GOLD.r, HudStyle.GOLD.g, HudStyle.GOLD.b, Math.min(1f, flashTimer / 0.4f));
            HudStyle.setPx(font, 14f);
            HudStyle.drawCentered(batch, font, "TAMA!", bannerX + bannerW / 2f, y - 12f - rise, c);
        }
        font.setColor(Color.WHITE);
        batch.end();
    }

    // ------------------------------------------------------------------ WORLD pass

    /**
     * Floating key-cap above the player (the "SHIFT" label idea from the video).
     * Call in the WORLD pass, after the world batch.end(), with both projections set to worldCam.
     * worldTopY is a y in world coordinates (y up), a little above the player's head.
     */
    public void renderWorldPrompt(ShapeRenderer shape, SpriteBatch batch, BitmapFont font,
                                  float worldX, float worldTopY) {
        if (!active || currentStep.keyLabel == null) return;

        HudStyle.setPx(font, 10f);
        LAYOUT.setText(font, currentStep.keyLabel);
        float w = Math.max(18f, LAYOUT.width + 10f);
        float h = 16f;
        float bob = (float) Math.sin(animTimer * 6f) * 2f;
        float x = worldX - w / 2f;
        float y = worldTopY + bob;

        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        shape.setColor(HudStyle.INK);                      // small shadow under the key
        shape.rect(x, y - 2f, w, h);
        HudStyle.box(shape, x, y, w, h, 1.5f, HudStyle.GOLD, HudStyle.PANEL_DARK);
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        batch.begin();
        HudStyle.drawCentered(batch, font, currentStep.keyLabel, worldX, y + h / 2f, HudStyle.CREAM);
        font.setColor(Color.WHITE);
        batch.end();
    }

    /**
     * Bobbing arrow pointing down at an objective (guide or door).
     * Call in the WORLD pass. worldTopY = y in world coordinates (y up) of the top of the target.
     */
    public void renderMarker(ShapeRenderer shape, float worldX, float worldTopY) {
        if (!active) return;
        float bob = (float) Math.sin(animTimer * 5f) * 3f;
        float tipY = worldTopY + 6f + bob;

        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        shape.setColor(HudStyle.GOLD);
        shape.triangle(worldX - 7f, tipY + 10f, worldX + 7f, tipY + 10f, worldX, tipY);
        shape.rect(worldX - 3f, tipY + 10f, 6f, 8f);
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /**
     * TEMPORARY placeholder for the Guide: a plain block, until the real NPC sprite exists.
     * worldX / worldBottomY = bottom centre of the block in world coordinates (y up).
     */
    public void renderGuidePlaceholder(ShapeRenderer shape, float worldX, float worldBottomY) {
        if (!active) return;
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        HudStyle.box(shape, worldX - 9f, worldBottomY, 18f, 26f, 2f, HudStyle.INK, HudStyle.WOOD_LIGHT);
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    // ------------------------------------------------------------------ remember finished

    private static boolean isMarkedDone() {
        try {
            return Gdx.app.getPreferences(PREF_FILE).getBoolean(PREF_KEY, false);
        } catch (Exception e) {
            return false;
        }
    }

    private static void markDone() {
        try {
            Preferences p = Gdx.app.getPreferences(PREF_FILE);
            p.putBoolean(PREF_KEY, true);
            p.flush();
        } catch (Exception ignored) { }
    }
}

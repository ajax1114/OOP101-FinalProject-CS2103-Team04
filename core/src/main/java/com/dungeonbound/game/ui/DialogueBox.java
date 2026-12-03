package com.dungeonbound.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.screens.GameScreen;
import com.dungeonbound.game.story.Speaker;

/**
 * Dialogue Box system for talking to the Guide and other NPCs.
 * Features:
 * - Sequential line-by-line dialogue.
 * - Typewriter text effect.
 * - Speaker name plate and decorative border matching HudStyle.
 * - Tap / Click / SPACE / E / ENTER to advance or fast-forward.
 * - Callback runnable upon completing the conversation.
 */
public class DialogueBox implements Disposable {

    private final BitmapFont font;
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector2 tmp = new Vector2();

    private final Rectangle panelRect = new Rectangle();
    private final Rectangle namePlateRect = new Rectangle();

    private boolean active = false;
    private String speaker = "";
    private String[] lines = new String[0];
    private int currentLineIndex = 0;

    private float charTimer = 0f;
    private int visibleChars = 0;
    private static final float CHAR_SPEED = 0.025f; // seconds per character

    private float animTimer = 0f;
    private Runnable onComplete = null;
    private float s = 1f;

    public DialogueBox(BitmapFont font) {
        this.font = font;
    }

    public boolean isActive() {
        return active;
    }

    /** Starts a conversation with a speaker, lines, and an optional completion callback. */
    public void start(String speaker, String[] lines, Runnable onComplete) {
        if (lines == null || lines.length == 0) return;
        this.speaker = speaker;
        this.lines = lines;
        this.onComplete = onComplete;
        this.currentLineIndex = 0;
        this.charTimer = 0f;
        this.visibleChars = 0;
        this.animTimer = 0f;
        this.active = true;
        AudioManager.getInstance().playEnemyAlert(); // chime when dialogue opens
    }

    public void close() {
        active = false;
        if (onComplete != null) {
            Runnable cb = onComplete;
            onComplete = null;
            cb.run();
        }
    }

    public void layout(float w, float h) {
        s = Math.max(1f, h / 540f);
        float pw = Math.min(w * 0.88f, 620f * s);
        float ph = 120f * s;
        float px = (w - pw) / 2f;
        float py = 32f * s; // sits on the lower third of the screen

        panelRect.set(px, py, pw, ph);

        float nPlateW = 180f * s;
        float nPlateH = 28f * s;
        namePlateRect.set(px + 16f * s, py + ph - 12f * s, nPlateW, nPlateH);
    }

    public void update(float dt, Viewport hud) {
        if (!active) return;
        animTimer += dt;

        String currentLine = lines[currentLineIndex];
        if (visibleChars < currentLine.length()) {
            charTimer += dt;
            while (charTimer >= CHAR_SPEED && visibleChars < currentLine.length()) {
                charTimer -= CHAR_SPEED;
                visibleChars++;
            }
        }

        boolean advancePressed = Gdx.input.isKeyJustPressed(Keys.E)
                || Gdx.input.isKeyJustPressed(Keys.SPACE)
                || Gdx.input.isKeyJustPressed(Keys.ENTER);

        if (Gdx.input.justTouched()) {
            Vector2 p = hud.unproject(tmp.set(Gdx.input.getX(), Gdx.input.getY()));
            if (panelRect.contains(p.x, p.y)) {
                advancePressed = true;
            }
        }

        if (advancePressed) {
            if (visibleChars < currentLine.length()) {
                // First press: instant reveal entire line
                visibleChars = currentLine.length();
            } else {
                // Second press: advance to next line
                currentLineIndex++;
                if (currentLineIndex >= lines.length) {
                    close();
                } else {
                    visibleChars = 0;
                    charTimer = 0f;
                }
            }
        }

        if (Gdx.input.isKeyJustPressed(Keys.ESCAPE)) {
            close();
        }
    }

    public void render(ShapeRenderer shape, SpriteBatch batch, float screenW, float screenH) {
        if (!active) return;

        // Dim background slightly to focus on conversation
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        shape.setColor(0f, 0f, 0f, 0.40f);
        shape.rect(0f, 0f, screenW, screenH);

        // Dialogue Box Frame
        HudStyle.box(shape, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                3f * s, HudStyle.WOOD_LIGHT, HudStyle.PANEL_DARK);

        // Name plate
        HudStyle.box(shape, namePlateRect.x, namePlateRect.y, namePlateRect.width, namePlateRect.height,
                2f * s, HudStyle.GOLD, HudStyle.PANEL_MID);

        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        batch.begin();

        // Speaker Name
        HudStyle.setPx(font, 13f * s);
        HudStyle.drawCentered(batch, font, speaker.toUpperCase(),
                namePlateRect.x + namePlateRect.width / 2f,
                namePlateRect.y + namePlateRect.height / 2f, HudStyle.GOLD);

        // Dialogue Line (Typewriter)
        String currentLine = lines[currentLineIndex];
        String typedText = currentLine.substring(0, Math.min(visibleChars, currentLine.length()));

        HudStyle.setPx(font, 13f * s);
        font.setColor(HudStyle.CREAM);
        layout.setText(font, typedText, HudStyle.CREAM, panelRect.width - 36f * s, 10, true);
        font.draw(batch, layout, panelRect.x + 18f * s, panelRect.y + panelRect.height - 24f * s);

        // Pulsing prompt at bottom right of the box
        float pulse = (float) Math.sin(animTimer * 6f) * 0.3f + 0.7f;
        Color promptColor = new Color(HudStyle.GOLD.r, HudStyle.GOLD.g, HudStyle.GOLD.b, pulse);
        HudStyle.setPx(font, 10f * s);
        String prompt = (currentLineIndex < lines.length - 1)
                ? "[SPACE / E / Tap] Ituloy  >"
                : "[SPACE / E / Tap] Tapusin  *";
        HudStyle.drawLeft(batch, font, prompt,
                panelRect.x + panelRect.width - 150f * s, panelRect.y + 14f * s, promptColor);

        batch.end();
    }

    @Override
    public void dispose() {
        // font is shared and managed by GameScreen
    }
}

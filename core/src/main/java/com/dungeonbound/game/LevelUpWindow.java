package com.dungeonbound.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * The window that pops up every time the player levels up. The game waits (GameScreen pauses) until the
 * player picks one stat to upgrade:
 *
 *   Physical Attack  +2 ATK   (sword damage)
 *   Mana Attack      +2 MATK  (fireball damage)
 *   HP               +20 HP   (max health)
 *
 * Controls: click / tap a card, or press 1 / 2 / 3. LEFT / RIGHT moves the highlight and ENTER picks it.
 * (SPACE is not used on purpose: it is the attack key and could pick a card by accident.)
 *
 * It only shows the choice. GameScreen applies it (see GameScreen.applyLevelUpChoice).
 * It is drawn in the same wood-and-leather style as the inventory (see HudStyle).
 */
public class LevelUpWindow {
    public static final int ATK_BONUS = 2;
    public static final int MATK_BONUS = 2;
    public static final int HP_BONUS = 20;

    /** The three things the player can upgrade. */
    public enum Choice { PHYSICAL_ATTACK, MANA_ATTACK, HP }

    private static final int CARDS = 3;
    private static final float INPUT_DELAY = 0.45f; // clicks are ignored this long, so a click meant for the game cannot pick a card

    private static final Color CARD_FILL = new Color(0.25f, 0.16f, 0.12f, 1f);
    private static final Color CARD_HOVER = new Color(0.37f, 0.24f, 0.16f, 1f);
    private static final Color GLOW = new Color(1f, 0.75f, 0.25f, 0.30f);
    private static final Color NOTE = new Color(0.78f, 0.68f, 0.58f, 1f);
    private static final Color GAIN = new Color(0.55f, 0.92f, 0.50f, 1f);
    private static final Color SILVER = new Color(0.86f, 0.89f, 0.94f, 1f);
    private static final Color LEATHER = new Color(0.45f, 0.27f, 0.14f, 1f);

    private final BitmapFont font;            // shared with PlayerHud / Inventory; GameScreen disposes it
    private final Vector2 tmp = new Vector2();
    private final Color color = new Color();
    private final Rectangle panel = new Rectangle();
    private final Rectangle plate = new Rectangle();
    private final Rectangle[] cards = new Rectangle[CARDS];

    private final String[] names = {"Physical Attack", "Mana Attack", "HP"};
    private final String[] notes = {"Sword damage", "Fireball damage", "Max health"};
    private final String[] bonus = new String[CARDS];   // "+2 ATK"
    private final String[] change = new String[CARDS];  // "42 -> 44"

    private boolean open;
    private int level;
    private int moreWaiting;
    private int selected;
    private float lock;      // seconds until input is accepted
    private float time;      // seconds since it opened (fade-in and pulse)
    private int lastMouseX = -1, lastMouseY = -1;
    private float screenW, screenH;
    private float s = 1f;    // HUD scale

    public LevelUpWindow(BitmapFont font) {
        this.font = font;
        for (int i = 0; i < CARDS; i++) cards[i] = new Rectangle();
    }

    public boolean isOpen() {
        return open;
    }

    /**
     * Shows the window.
     * level = the level just reached, atk / matk / maxHp = the current stats (shown as "42 -> 44"),
     * moreWaiting = how many more level-ups are queued behind this one.
     */
    public void open(int level, int atk, int matk, int maxHp, int moreWaiting) {
        this.level = level;
        this.moreWaiting = moreWaiting;
        bonus[0] = "+" + ATK_BONUS + " ATK";
        bonus[1] = "+" + MATK_BONUS + " MATK";
        bonus[2] = "+" + HP_BONUS + " HP";
        change[0] = atk + " -> " + (atk + ATK_BONUS);
        change[1] = matk + " -> " + (matk + MATK_BONUS);
        change[2] = maxHp + " -> " + (maxHp + HP_BONUS);
        selected = 0;
        lock = INPUT_DELAY;
        time = 0f;
        lastMouseX = -1;
        lastMouseY = -1;
        open = true;
    }

    public void close() {
        open = false;
    }

    // ------------------------------------------------------------------ layout

    /** Call from resize(). w / h are the HUD size in pixels. */
    public void layout(float w, float h) {
        screenW = w;
        screenH = h;
        s = Math.max(1f, h / 540f);
        float pw = Math.min(w * 0.94f, 640f * s);
        float ph = Math.min(h * 0.92f, 400f * s);
        panel.set((w - pw) / 2f, (h - ph) / 2f, pw, ph);

        float pad = 18f * s;
        float gap = 14f * s;
        float plateW = Math.min(pw - 2f * pad, 320f * s);
        float plateH = 58f * s;
        plate.set(panel.x + (pw - plateW) / 2f, panel.y + ph - plateH - 14f * s, plateW, plateH);

        float cardTop = plate.y - 46f * s;                 // room for the sub-title under the plate
        float cardBottom = panel.y + pad + 24f * s;        // room for the hint line at the bottom
        float cardW = (pw - 2f * pad - (CARDS - 1) * gap) / CARDS;
        for (int i = 0; i < CARDS; i++) {
            cards[i].set(panel.x + pad + i * (cardW + gap), cardBottom, cardW, cardTop - cardBottom);
        }
    }

    // ------------------------------------------------------------------ input

    /** Handles the keys and clicks. Returns the choice once the player has made one, otherwise null. */
    public Choice update(Viewport hud, float dt) {
        if (!open) return null;
        time += dt;
        if (lock > 0f) {
            lock -= dt;
            return null;
        }

        int mx = Gdx.input.getX();
        int my = Gdx.input.getY();
        if (mx != lastMouseX || my != lastMouseY) {        // the highlight follows the mouse when it moves
            lastMouseX = mx;
            lastMouseY = my;
            Vector2 p = hud.unproject(tmp.set(mx, my));
            for (int i = 0; i < CARDS; i++) {
                if (cards[i].contains(p.x, p.y)) selected = i;
            }
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1) || Gdx.input.isKeyJustPressed(Input.Keys.NUMPAD_1)) return Choice.PHYSICAL_ATTACK;
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2) || Gdx.input.isKeyJustPressed(Input.Keys.NUMPAD_2)) return Choice.MANA_ATTACK;
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3) || Gdx.input.isKeyJustPressed(Input.Keys.NUMPAD_3)) return Choice.HP;
        if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT)) selected = Math.max(0, selected - 1);
        if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)) selected = Math.min(CARDS - 1, selected + 1);
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) || Gdx.input.isKeyJustPressed(Input.Keys.NUMPAD_ENTER)) {
            return Choice.values()[selected];
        }

        if (Gdx.input.justTouched()) {
            Vector2 p = hud.unproject(tmp.set(Gdx.input.getX(), Gdx.input.getY()));
            for (int i = 0; i < CARDS; i++) {
                if (cards[i].contains(p.x, p.y)) return Choice.values()[i];
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ drawing

    /** Draws the window on top of everything. The projections must already be the HUD camera's. */
    public void render(ShapeRenderer shape, SpriteBatch batch) {
        if (!open) return;
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        drawShapes(shape);
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        batch.begin();
        drawText(batch);
        batch.end();
    }

    private void drawShapes(ShapeRenderer shape) {
        float fade = Math.min(1f, time / 0.18f);
        shape.setColor(0f, 0f, 0f, 0.62f * fade);                      // dim the game
        shape.rect(0f, 0f, screenW, screenH);

        Rectangle p = panel;
        HudStyle.box(shape, p.x, p.y, p.width, p.height, 3f * s, HudStyle.WOOD_LIGHT, HudStyle.WOOD);
        shape.setColor(HudStyle.PANEL_DARK);
        shape.rect(p.x + 8f * s, p.y + 8f * s, p.width - 16f * s, p.height - 16f * s);

        HudStyle.box(shape, plate.x, plate.y, plate.width, plate.height, 3f * s, HudStyle.GOLD, HudStyle.PANEL_MID);

        for (int i = 0; i < CARDS; i++) {
            Rectangle c = cards[i];
            boolean on = i == selected;
            if (on) {
                shape.setColor(GLOW);
                shape.rect(c.x - 6f * s, c.y - 6f * s, c.width + 12f * s, c.height + 12f * s);
            }
            HudStyle.box(shape, c.x, c.y, c.width, c.height, (on ? 3f : 2f) * s,
                on ? HudStyle.GOLD : HudStyle.WOOD_LIGHT, on ? CARD_HOVER : CARD_FILL);

            float badge = 24f * s;                                      // the key to press: 1 / 2 / 3
            HudStyle.box(shape, c.x + 8f * s, c.y + c.height - badge - 8f * s, badge, badge, 2f * s,
                HudStyle.WOOD_LIGHT, HudStyle.PANEL_DARK);

            float u = Math.min(c.height * 0.15f, c.width * 0.20f);     // icon size
            float ix = c.x + c.width / 2f;
            float iy = c.y + c.height * 0.72f;
            if (i == 0) drawSword(shape, ix, iy, u);
            else if (i == 1) drawOrb(shape, ix, iy, u);
            else drawHeart(shape, ix, iy, u);
        }
    }

    private void drawSword(ShapeRenderer shape, float cx, float cy, float u) {
        shape.setColor(SILVER);                                         // blade and tip
        shape.rect(cx - u * 0.16f, cy - u * 0.15f, u * 0.32f, u * 1.15f);
        shape.triangle(cx - u * 0.16f, cy + u, cx + u * 0.16f, cy + u, cx, cy + u * 1.35f);
        shape.setColor(1f, 1f, 1f, 0.55f);                              // shine
        shape.rect(cx - u * 0.05f, cy - u * 0.10f, u * 0.08f, u * 1.0f);
        shape.setColor(HudStyle.GOLD);                                  // cross guard
        shape.rect(cx - u * 0.60f, cy - u * 0.30f, u * 1.2f, u * 0.20f);
        shape.setColor(LEATHER);                                        // grip
        shape.rect(cx - u * 0.10f, cy - u * 0.85f, u * 0.20f, u * 0.55f);
        shape.setColor(HudStyle.GOLD);                                  // pommel
        shape.circle(cx, cy - u * 0.95f, u * 0.17f, 14);
    }

    private void drawOrb(ShapeRenderer shape, float cx, float cy, float u) {
        shape.setColor(0.12f, 0.22f, 0.55f, 1f);
        shape.circle(cx, cy, u * 0.95f, 28);
        shape.setColor(HudStyle.MP);
        shape.circle(cx, cy, u * 0.80f, 28);
        shape.setColor(0.55f, 0.78f, 1f, 1f);
        shape.circle(cx - u * 0.18f, cy + u * 0.18f, u * 0.42f, 24);
        shape.setColor(1f, 1f, 1f, 0.9f);
        shape.circle(cx - u * 0.32f, cy + u * 0.34f, u * 0.14f, 12);
        float tw = 0.75f + 0.25f * (float) Math.sin(time * 5f);        // twinkling sparkles
        sparkle(shape, cx + u * 1.15f, cy + u * 0.80f, u * 0.20f * tw);
        sparkle(shape, cx - u * 1.10f, cy - u * 0.60f, u * 0.15f * (2f - tw));
    }

    private void sparkle(ShapeRenderer shape, float x, float y, float r) {
        shape.setColor(0.80f, 0.92f, 1f, 1f);
        shape.triangle(x - r, y, x + r, y, x, y + r * 2f);
        shape.triangle(x - r, y, x + r, y, x, y - r * 2f);
    }

    private void drawHeart(ShapeRenderer shape, float cx, float cy, float u) {
        shape.setColor(HudStyle.HP);
        shape.circle(cx - u * 0.45f, cy + u * 0.35f, u * 0.55f, 24);
        shape.circle(cx + u * 0.45f, cy + u * 0.35f, u * 0.55f, 24);
        shape.triangle(cx - u * 0.98f, cy + u * 0.20f, cx + u * 0.98f, cy + u * 0.20f, cx, cy - u);
        shape.setColor(1f, 0.62f, 0.62f, 0.85f);
        shape.circle(cx - u * 0.62f, cy + u * 0.52f, u * 0.14f, 10);
    }

    private void drawText(SpriteBatch batch) {
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 6f);
        color.set(HudStyle.GOLD).lerp(Color.WHITE, 0.30f * pulse);
        float tx = plate.x + plate.width / 2f;
        float ty = plate.y + plate.height / 2f;
        HudStyle.setPx(font, 36f * s);
        HudStyle.drawCentered(batch, font, "LEVEL UP!", tx + 2f * s, ty - 2f * s, Color.BLACK);
        HudStyle.drawCentered(batch, font, "LEVEL UP!", tx, ty, color);

        String sub = "You reached Level " + level + "  -  choose a stat to upgrade";
        if (moreWaiting > 0) sub = "Level " + level + "  -  " + moreWaiting + " more level-up" + (moreWaiting > 1 ? "s" : "") + " waiting";
        HudStyle.drawFitted(batch, font, sub, panel.x + panel.width / 2f, plate.y - 22f * s, 15f * s,
            panel.width - 40f * s, HudStyle.CREAM);

        for (int i = 0; i < CARDS; i++) {
            Rectangle c = cards[i];
            float cx = c.x + c.width / 2f;
            float maxW = c.width - 16f * s;

            HudStyle.drawFitted(batch, font, String.valueOf(i + 1), c.x + 8f * s + 12f * s,
                c.y + c.height - 8f * s - 12f * s, 14f * s, 20f * s, HudStyle.GOLD);
            HudStyle.drawFitted(batch, font, names[i], cx, c.y + c.height * 0.43f, 17f * s, maxW, HudStyle.CREAM);
            HudStyle.drawFitted(batch, font, bonus[i], cx, c.y + c.height * 0.31f, 26f * s, maxW, HudStyle.GOLD);
            HudStyle.drawFitted(batch, font, notes[i], cx, c.y + c.height * 0.20f, 12f * s, maxW, NOTE);
            HudStyle.drawFitted(batch, font, change[i], cx, c.y + c.height * 0.10f, 15f * s, maxW, GAIN);
        }

        HudStyle.drawFitted(batch, font, "Click a card  or press  1  /  2  /  3   (LEFT / RIGHT + ENTER also works)",
            panel.x + panel.width / 2f, panel.y + 24f * s, 12f * s, panel.width - 30f * s, NOTE);
    }
}

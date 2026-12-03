package com.dungeonbound.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.dungeonbound.game.screens.GameScreen;
import com.dungeonbound.game.entities.Player;

/**
 * Upper-left corner of the game screen: the character's profile picture, with the HP bar, the MP bar
 * and the money (in pesos) beside it. The inventory icon is placed right below the profile picture
 * (see Inventory.layout, which asks this class for getProfileRect()).
 */
public class PlayerHud {
    private static final Color BAR_BACK = new Color(0.10f, 0.06f, 0.05f, 0.95f);
    private static final Color XP_COLOR = new Color(0.60f, 0.40f, 0.90f, 1f);

    private final BitmapFont font; // shared with Inventory; GameScreen disposes it
    private final Rectangle profileRect = new Rectangle();
    private final Rectangle hpRect = new Rectangle();
    private final Rectangle mpRect = new Rectangle();
    private final Rectangle moneyRect = new Rectangle();
    private final Rectangle xpRect = new Rectangle();
    private float s = 1f; // HUD scale

    // the profile picture image; static so it is loaded only once
    private static Texture face;

    public PlayerHud(BitmapFont font) {
        this.font = font;
    }

    /** The profile picture's box. The inventory icon goes right below it. */
    public Rectangle getProfileRect() {
        return profileRect;
    }

    /** Call from resize(). w / h are the HUD size in pixels. */
    public void layout(float w, float h) {
        s = Math.max(1f, h / 540f);
        float margin = 10f * s;
        float size = 64f * s;
        profileRect.set(margin, h - margin - size, size, size);

        float barX = profileRect.x + size + 8f * s;
        float barW = 150f * s;
        float barH = 14f * s;
        float xpH = 12f * s;
        float gap = 3f * s;
        float top = profileRect.y + size;
        // four rows that all fit inside the profile picture's height: HP, MP, XP, money
        hpRect.set(barX, top - barH, barW, barH);
        mpRect.set(barX, hpRect.y - gap - barH, barW, barH);
        xpRect.set(barX, mpRect.y - gap - xpH, barW, xpH);
        moneyRect.set(barX, profileRect.y, barW, xpRect.y - gap - profileRect.y);
    }

    public void render(ShapeRenderer shape, SpriteBatch batch, Player player) {
        render(shape, batch, player.getPortrait(), player.getHp(), player.getMaxHp(),
            player.getMp(), player.getMaxMp(), player.getPesos());
    }

    public void render(ShapeRenderer shape, SpriteBatch batch, TextureRegion portrait,
                       int hp, int maxHp, int mp, int maxMp, int pesos) {
        render(shape, batch, portrait, hp, maxHp, mp, maxMp, pesos, 1, 0, 100);
    }

    /** Draws the profile picture, the HP / MP / XP bars, the player level and the money. */
    public void render(ShapeRenderer shape, SpriteBatch batch, TextureRegion portrait,
                       int hp, int maxHp, int mp, int maxMp, int pesos,
                       int level, int xp, int xpToNext) {
        render(shape, batch, portrait, hp, maxHp, mp, maxMp, pesos, level, xp, xpToNext, null);
    }

    /** Draws the profile picture, the HP / MP / XP bars, level, money, and difficulty badge. */
    public void render(ShapeRenderer shape, SpriteBatch batch, TextureRegion portrait,
                       int hp, int maxHp, int mp, int maxMp, int pesos,
                       int level, int xp, int xpToNext, String difficulty) {
        float badgeW = 60f * s;
        float badgeH = Math.max(16f * s, moneyRect.height);
        float badgeX = moneyRect.x + moneyRect.width - badgeW;
        float badgeY = moneyRect.y;
        Color diffColor = null;
        String badgeLabel = null;
        if (difficulty != null && !difficulty.isEmpty()) {
            badgeLabel = "Beginner".equalsIgnoreCase(difficulty) ? "EASY"
                : ("Hardcore".equalsIgnoreCase(difficulty) ? "HARD" : "NORMAL");
            diffColor = "Beginner".equalsIgnoreCase(difficulty) ? new Color(0.28f, 0.92f, 0.38f, 1f)
                : ("Hardcore".equalsIgnoreCase(difficulty) ? new Color(1f, 0.30f, 0.30f, 1f)
                : new Color(1f, 0.82f, 0.20f, 1f));
        }

        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        HudStyle.box(shape, profileRect.x, profileRect.y, profileRect.width, profileRect.height,
            3f * s, HudStyle.WOOD_LIGHT, HudStyle.PANEL_DARK);
        drawBar(shape, hpRect, hp / (float) maxHp, HudStyle.HP);
        drawBar(shape, mpRect, mp / (float) maxMp, HudStyle.MP);
        drawBar(shape, xpRect, xp / (float) Math.max(1, xpToNext), XP_COLOR);

        if (diffColor != null) {
            // Filled dark background for difficulty badge
            shape.setColor(0.10f, 0.08f, 0.06f, 0.92f);
            shape.rect(badgeX, badgeY, badgeW, badgeH);

            // Colored border matching the mode
            float bw = Math.max(1.5f, 1.5f * s);
            shape.setColor(diffColor);
            shape.rect(badgeX, badgeY, badgeW, bw);
            shape.rect(badgeX, badgeY + badgeH - bw, badgeW, bw);
            shape.rect(badgeX, badgeY, bw, badgeH);
            shape.rect(badgeX + badgeW - bw, badgeY, bw, badgeH);
        }

        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        batch.begin();
        float pad = 5f * s;
        if (face == null && Gdx.files.internal("player/portrait.png").exists()) {
            face = new Texture(Gdx.files.internal("player/portrait.png"));
            face.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        }
        float faceX = profileRect.x + pad, faceY = profileRect.y + pad;
        float faceSize = profileRect.width - 2f * pad;
        if (face != null) {
            batch.draw(face, faceX, faceY, faceSize, faceSize);
        } else {
            batch.draw(portrait, faceX, faceY, faceSize, faceSize); // portrait.png not found
        }

        HudStyle.setPx(font, 10f * s);
        HudStyle.drawCenteredShadow(batch, font, "HP " + hp + "/" + maxHp,
            hpRect.x + hpRect.width / 2f, hpRect.y + hpRect.height / 2f, Math.max(1f, s));
        HudStyle.drawCenteredShadow(batch, font, "MP " + mp + "/" + maxMp,
            mpRect.x + mpRect.width / 2f, mpRect.y + mpRect.height / 2f, Math.max(1f, s));

        HudStyle.setPx(font, 9f * s);
        HudStyle.drawCenteredShadow(batch, font, "Lv " + level + "   " + xp + "/" + xpToNext + " XP",
            xpRect.x + xpRect.width / 2f, xpRect.y + xpRect.height / 2f, Math.max(1f, s));

        HudStyle.setPx(font, 14f * s);
        HudStyle.drawLeft(batch, font, "\u20B1 " + pesos,
            moneyRect.x + 2f * s, moneyRect.y + moneyRect.height / 2f, HudStyle.GOLD);

        if (badgeLabel != null && diffColor != null) {
            HudStyle.setPx(font, 10f * s);
            font.setColor(diffColor);
            HudStyle.drawCentered(batch, font, "[" + badgeLabel + "]",
                badgeX + badgeW / 2f, badgeY + badgeH / 2f, diffColor);
        }
        batch.end();
    }

    /** A bar with a dark back, a wooden edge and a coloured fill (fraction 0..1). Shape must be in Filled mode. */
    private void drawBar(ShapeRenderer shape, Rectangle r, float fraction, Color fill) {
        float edge = 2f * s;
        HudStyle.box(shape, r.x, r.y, r.width, r.height, edge, HudStyle.WOOD, BAR_BACK);
        float f = Math.max(0f, Math.min(1f, fraction));
        float fw = (r.width - 2f * edge) * f;
        if (fw <= 0f) return;
        shape.setColor(fill);
        shape.rect(r.x + edge, r.y + edge, fw, r.height - 2f * edge);
        shape.setColor(1f, 1f, 1f, 0.22f); // light stripe on the top half
        shape.rect(r.x + edge, r.y + r.height / 2f, fw, r.height / 2f - edge);
    }
}

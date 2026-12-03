package com.dungeonbound.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.entities.Player;

/**
 * Shop modal system where players can purchase items using their Pesos.
 * Styled to match Inventory and HudStyle.
 */
public class ShopModal implements Disposable {

    public static class ShopItem {
        final String name;
        final String description;
        final Inventory.Category category;
        final int price;
        final String texturePath;
        final Texture texture;

        ShopItem(String name, String description, Inventory.Category category, int price, String texturePath) {
            this.name = name;
            this.description = description;
            this.category = category;
            this.price = price;
            this.texturePath = texturePath;
            this.texture = new Texture(Gdx.files.internal(texturePath));
            this.texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        }
    }

    public interface ShopListener {
        int getPesos();
        boolean deductPesos(int amount);
        void onPurchased(ShopItem item);
    }

    private final BitmapFont font;
    private final Array<ShopItem> wares = new Array<>();
    private final Vector2 tmp = new Vector2();

    private final Rectangle iconRect = new Rectangle();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle closeRect = new Rectangle();
    private final Rectangle buyButtonRect = new Rectangle();
    private final Rectangle[] cardRects;

    private boolean open = false;
    private int selectedIndex = 0;
    private String feedbackMessage = "";
    private float feedbackTimer = 0f;
    private Color feedbackColor = Color.WHITE;
    private float s = 1f;
    private float animTimer = 0f;

    public ShopModal(BitmapFont font) {
        this.font = font;

        // Stock the shop with folklore wares
        wares.add(new ShopItem("Yellow Potion", "Mabisang gamot pampanumbalik ng lakas at buhay (+50 HP).",
                Inventory.Category.POTIONS, 20, "items/yellow_potion.png"));
        wares.add(new ShopItem("Matulis na Itak", "Tradisyunal na sandata ng mga mandirigma, matalim at magaan.",
                Inventory.Category.WEAPONS, 45, "items/itak.png"));
        wares.add(new ShopItem("Banal na Sibat", "Sibat na binasbasan ng panalangin upang tumagos sa mga halimaw.",
                Inventory.Category.WEAPONS, 70, "items/sibat.png"));

        cardRects = new Rectangle[wares.size];
        for (int i = 0; i < cardRects.length; i++) cardRects[i] = new Rectangle();
    }

    public boolean isOpen() {
        return open;
    }

    public void open() {
        open = true;
        feedbackMessage = "";
        AudioManager.getInstance().playEnemyAlert();
    }

    public void close() {
        open = false;
    }

    public void toggle() {
        if (open) close();
        else open();
    }

    public Rectangle getIconRect() {
        return iconRect;
    }

    public void layout(float w, float h, Rectangle questIconRect) {
        s = Math.max(1f, h / 540f);

        // Shop button next to the quest icon (or bag icon)
        float iconSize = questIconRect.width;
        float gap = 8f * s;
        iconRect.set(questIconRect.x + iconSize + gap, questIconRect.y, iconSize, iconSize);

        // Centered shop modal
        float pw = Math.min(w * 0.90f, 560f * s);
        float ph = Math.min(h * 0.90f, 350f * s);
        panelRect.set((w - pw) / 2f, (h - ph) / 2f, pw, ph);

        float close = 30f * s;
        closeRect.set(panelRect.x + pw - close - 10f * s, panelRect.y + ph - close - 10f * s, close, close);

        // Buy button at the bottom
        float btnW = 180f * s;
        float btnH = 38f * s;
        buyButtonRect.set(panelRect.x + (pw - btnW) / 2f, panelRect.y + 18f * s, btnW, btnH);

        // Item cards in a horizontal row
        int count = wares.size;
        float cardW = (pw - 40f * s - (count - 1) * 14f * s) / count;
        float cardH = 150f * s;
        float startX = panelRect.x + 20f * s;
        float startY = panelRect.y + ph - 64f * s - cardH;

        for (int i = 0; i < count; i++) {
            cardRects[i].set(startX + i * (cardW + 14f * s), startY, cardW, cardH);
        }
    }

    public void update(float dt, Viewport hud, ShopListener listener) {
        if (Gdx.input.isKeyJustPressed(Keys.P) || Gdx.input.isKeyJustPressed(Keys.B)) {
            toggle();
        }

        if (feedbackTimer > 0f) {
            feedbackTimer -= dt;
            if (feedbackTimer <= 0f) feedbackMessage = "";
        }

        animTimer += dt;

        if (Gdx.input.justTouched()) {
            Vector2 p = hud.unproject(tmp.set(Gdx.input.getX(), Gdx.input.getY()));

            if (iconRect.contains(p.x, p.y)) {
                toggle();
                return;
            }

            if (open) {
                if (closeRect.contains(p.x, p.y)) {
                    close();
                    return;
                }

                // Check card selection
                for (int i = 0; i < cardRects.length; i++) {
                    if (cardRects[i].contains(p.x, p.y)) {
                        selectedIndex = i;
                        break;
                    }
                }

                // Buy button tapped
                if (buyButtonRect.contains(p.x, p.y)) {
                    attemptPurchase(listener);
                }
            }
        }

        if (open) {
            if (Gdx.input.isKeyJustPressed(Keys.ESCAPE)) {
                close();
            } else if (Gdx.input.isKeyJustPressed(Keys.ENTER) || Gdx.input.isKeyJustPressed(Keys.SPACE)) {
                attemptPurchase(listener);
            } else if (Gdx.input.isKeyJustPressed(Keys.LEFT)) {
                selectedIndex = Math.max(0, selectedIndex - 1);
            } else if (Gdx.input.isKeyJustPressed(Keys.RIGHT)) {
                selectedIndex = Math.min(wares.size - 1, selectedIndex + 1);
            }
        }
    }

    private void attemptPurchase(ShopListener listener) {
        if (listener == null || selectedIndex < 0 || selectedIndex >= wares.size) return;
        ShopItem item = wares.get(selectedIndex);

        if (listener.getPesos() >= item.price) {
            if (listener.deductPesos(item.price)) {
                listener.onPurchased(item);
                feedbackMessage = "Nabili: " + item.name + " (-" + item.price + " pesos)";
                feedbackColor = Color.GREEN;
                feedbackTimer = 2.5f;
                AudioManager.getInstance().playEnemyAlert(); // buy sound
            }
        } else {
            feedbackMessage = "Kulang ang pera! Kailangan: \u20B1" + item.price;
            feedbackColor = HudStyle.HP;
            feedbackTimer = 2.0f;
            AudioManager.getInstance().playEnemyHit(); // buzzer sound
        }
    }

    public void render(ShapeRenderer shape, SpriteBatch batch, float screenW, float screenH, int currentPesos) {
        // Draw the shop bag/cart icon on HUD
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        HudStyle.box(shape, iconRect.x, iconRect.y, iconRect.width, iconRect.height,
                2f * s, open ? HudStyle.GOLD : HudStyle.WOOD_LIGHT, HudStyle.PANEL_DARK);

        // Cart / stall icon drawing
        float ix = iconRect.x, iy = iconRect.y, isz = iconRect.width;
        shape.setColor(open ? HudStyle.GOLD : new Color(0.18f, 0.80f, 0.44f, 1f));
        shape.rect(ix + isz * 0.25f, iy + isz * 0.25f, isz * 0.50f, isz * 0.35f);
        shape.setColor(HudStyle.GOLD);
        shape.circle(ix + isz * 0.35f, iy + isz * 0.22f, isz * 0.08f, 8);
        shape.circle(ix + isz * 0.65f, iy + isz * 0.22f, isz * 0.08f, 8);
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        batch.begin();
        HudStyle.setPx(font, 9f * s);
        HudStyle.drawCentered(batch, font, "SHOP", ix + isz / 2f, iy + isz * 0.76f, HudStyle.GOLD);
        batch.end();

        if (!open) return;

        // Modal Panel
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);

        // Screen dimmer
        shape.setColor(0f, 0f, 0f, 0.60f);
        shape.rect(0f, 0f, screenW, screenH);

        // Main wood panel
        HudStyle.box(shape, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                3f * s, HudStyle.WOOD_LIGHT, HudStyle.PANEL_DARK);

        // Title Plate
        float plateW = 260f * s, plateH = 34f * s;
        HudStyle.box(shape, panelRect.x + (panelRect.width - plateW) / 2f,
                panelRect.y + panelRect.height - plateH - 8f * s, plateW, plateH,
                2f * s, HudStyle.GOLD, HudStyle.WOOD);

        // Close button
        HudStyle.box(shape, closeRect.x, closeRect.y, closeRect.width, closeRect.height,
                2f * s, new Color(0.9f, 0.4f, 0.4f, 1f), new Color(0.7f, 0.15f, 0.15f, 1f));
        shape.setColor(Color.WHITE);
        float cm = 7f * s;
        shape.rectLine(closeRect.x + cm, closeRect.y + cm, closeRect.x + closeRect.width - cm, closeRect.y + closeRect.height - cm, 2.5f * s);
        shape.rectLine(closeRect.x + cm, closeRect.y + closeRect.height - cm, closeRect.x + closeRect.width - cm, closeRect.y + cm, 2.5f * s);

        // Cards
        for (int i = 0; i < wares.size; i++) {
            Rectangle r = cardRects[i];
            boolean isSel = (i == selectedIndex);

            if (isSel) {
                // Glow
                shape.setColor(1f, 0.8f, 0.2f, 0.35f);
                shape.rect(r.x - 5f * s, r.y - 5f * s, r.width + 10f * s, r.height + 10f * s);
            }

            HudStyle.box(shape, r.x, r.y, r.width, r.height, 2f * s,
                    isSel ? HudStyle.GOLD : HudStyle.WOOD, HudStyle.PANEL_MID);

            // Price badge background
            shape.setColor(HudStyle.PANEL_DARK);
            shape.rect(r.x + 6f * s, r.y + 6f * s, r.width - 12f * s, 26f * s);
        }

        // Buy Button
        ShopItem selectedItem = wares.get(selectedIndex);
        boolean canAfford = currentPesos >= selectedItem.price;
        HudStyle.box(shape, buyButtonRect.x, buyButtonRect.y, buyButtonRect.width, buyButtonRect.height,
                2.5f * s, HudStyle.GOLD, canAfford ? new Color(0.18f, 0.60f, 0.28f, 1f) : new Color(0.40f, 0.20f, 0.20f, 1f));

        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        batch.begin();

        // Shop Title
        HudStyle.setPx(font, 16f * s);
        HudStyle.drawCentered(batch, font, "TINDAHAN NG GABAY",
                panelRect.x + panelRect.width / 2f,
                panelRect.y + panelRect.height - 24f * s, HudStyle.GOLD);

        // Player Pesos display inside shop
        HudStyle.setPx(font, 13f * s);
        HudStyle.drawLeft(batch, font, "Pera: \u20B1 " + currentPesos,
                panelRect.x + 22f * s, panelRect.y + panelRect.height - 24f * s, HudStyle.GOLD);

        // Render Cards content
        for (int i = 0; i < wares.size; i++) {
            ShopItem item = wares.get(i);
            Rectangle r = cardRects[i];

            // Item Texture
            float iw = item.texture.getWidth() * 2f * s;
            float ih = item.texture.getHeight() * 2f * s;
            batch.draw(item.texture, r.x + (r.width - iw) / 2f, r.y + r.height - ih - 16f * s, iw, ih);

            // Name
            HudStyle.drawFitted(batch, font, item.name,
                    r.x + r.width / 2f, r.y + 42f * s, 11f * s, r.width - 8f * s, HudStyle.CREAM);

            // Price
            HudStyle.drawCentered(batch, font, "\u20B1 " + item.price,
                    r.x + r.width / 2f, r.y + 19f * s, HudStyle.GOLD);
        }

        // Description of selected item
        if (selectedIndex >= 0 && selectedIndex < wares.size) {
            ShopItem sel = wares.get(selectedIndex);
            HudStyle.setPx(font, 11f * s);
            HudStyle.drawCentered(batch, font, sel.description,
                    panelRect.x + panelRect.width / 2f, panelRect.y + 78f * s, HudStyle.CREAM);
        }

        // Feedback / Notification
        if (!feedbackMessage.isEmpty()) {
            HudStyle.setPx(font, 12f * s);
            HudStyle.drawCentered(batch, font, feedbackMessage,
                    panelRect.x + panelRect.width / 2f, panelRect.y + 100f * s, feedbackColor);
        }

        // Buy button label
        HudStyle.setPx(font, 14f * s);
        HudStyle.drawCentered(batch, font, "BUMILI (\u20B1" + selectedItem.price + ")",
                buyButtonRect.x + buyButtonRect.width / 2f,
                buyButtonRect.y + buyButtonRect.height / 2f, Color.WHITE);

        batch.end();
    }

    @Override
    public void dispose() {
        for (ShopItem item : wares) {
            item.texture.dispose();
        }
    }
}

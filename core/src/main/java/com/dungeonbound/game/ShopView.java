package com.dungeonbound.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/**
 * Merchant / Black Market screen (layout follows Store_Merchant.png, designed in a 1080x720 space and scaled to fit the HUD).
 * Pick an item on the board -> the note shows price / owned / quantity -> CONFIRM buys or sells (BUY/SELL toggle).
 * Money is state.coins (pesos); bought items go to the project's Inventory (addItem / removeItem / getCount).
 * root is hidden by default; StoryDirector shows it at the midpoint of the teleport.
 */
public class ShopView implements Disposable {
    private static class Item {
        final String id, name, iconPath; final int price; Texture icon;
        Item(String id, String name, int price, String iconPath) { this.id = id; this.name = name; this.price = price; this.iconPath = iconPath; }
        boolean locked() { return id == null; }
        int sellPrice() { return Math.max(1, price / 2); }
    }

    private static final float DW = 1080f, DH = 720f;      // design space
    public final Group root = new Group();

    private final Group view = new Group();
    private final Group controls = new Group();     // note + qty + BUY/SELL + RESET/CONFIRM: appear after Leo finishes talking
    private final Image backing;
    private final QuestState state;
    private final Inventory inv;
    private final Array<Item> items = new Array<>();
    private final Array<Texture> textures = new Array<>();
    private final Sound sfxCoin;
    private final Runnable onExit;

    private static final float LEO_CX = 235f, LEO_TOP = 190f;   // design-space position of Leo (cart body is x 105..375)
    private Image leo;
    private float leoTime = 0f;

    private final Image selector, noteIcon, knob;
    private final Label nameL, priceL, ownedL, qtyL, coinsL, totalL, msgL, buyL, sellL;
    private final Texture texKnobBuy, texKnobSell;
    private final float[] slotX = new float[8], slotTopY = new float[8];

    private int selected = 0, qty = 1;
    private boolean buyMode = true;

    private static float Y(float top, float h) { return DH - top - h; }

    private Texture tex(String path, boolean nearest) {
        Texture t = new Texture(Gdx.files.internal(path));
        Texture.TextureFilter f = nearest ? Texture.TextureFilter.Nearest : Texture.TextureFilter.Linear;
        t.setFilter(f, f);
        textures.add(t); return t;
    }

    private Image img(Texture t, float x, float top, float w, float h) {
        Image i = new Image(t); i.setBounds(x, Y(top, h), w, h); return i;
    }

    private Label label(String text, Label.LabelStyle st, float px, float x, float top, float w, float h, int align) {
        Label l = new Label(text, st); l.setFontScale(px / 32f); l.setAlignment(align);
        l.setBounds(x, Y(top, h), w, h); l.setTouchable(Touchable.disabled); return l;
    }

    public ShopView(BitmapFont font, QuestState state, Inventory inv, Runnable onExit) {
        this.state = state; this.inv = inv; this.onExit = onExit;
        sfxCoin = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_coin.wav"));

        // the game's own item art (dungeon/items/*.png); the other slots are locked placeholders
        items.add(new Item("itak", "Itak", 100, "dungeon/items/itak.png"));
        items.add(new Item("sibat", "Sibat", 150, "dungeon/items/sibat.png"));
        items.add(new Item("yellow_potion", "Yellow Potion", 30, "dungeon/items/yellow_potion.png"));
        while (items.size < 8) items.add(new Item(null, "Coming soon", 0, null));
        for (Item it : items) if (it.iconPath != null) it.icon = tex(it.iconPath, true);

        Label.LabelStyle ink = new Label.LabelStyle(font, new Color(0.20f, 0.11f, 0.05f, 1f));
        Label.LabelStyle gold = new Label.LabelStyle(font, new Color(1f, 0.82f, 0.30f, 1f));
        Label.LabelStyle white = new Label.LabelStyle(font, Color.WHITE);

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888); pm.setColor(0, 0, 0, 1); pm.fill();
        Texture black = new Texture(pm); pm.dispose(); textures.add(black);
        backing = new Image(black); backing.setSize(960f, 640f);
        root.addActor(backing);
        view.setSize(DW, DH);
        root.addActor(view);

        view.addActor(img(tex("ui/story/shop_bg.png", false), 0, 0, DW, DH));

        // ---------- Leo behind the cart: upright, centred on the cart; the cart cut-out is drawn over his legs ----------
        // (no nameplate on the cart: his name is already on the dialogue tab)
        Texture leoTex = tex("ui/story/leo.png", false);
        float leoW = leoTex.getWidth() * 1.25f, leoH = leoTex.getHeight() * 1.25f;
        leo = img(leoTex, LEO_CX - leoW / 2f, LEO_TOP, leoW, leoH);
        leo.setOrigin(leoW / 2f, 0f);
        view.addActor(leo);
        view.addActor(img(tex("ui/story/shop_cart_front.png", false), 0, 0, DW, DH));   // same 1080x720 canvas as the bg

        // ---------- board with 8 slots ----------
        view.addActor(img(tex("ui/story/shop_board.png", false), 545, 45, 403, 250));
        view.addActor(label(Lang.t("shop.title"), white, 34f, 545, 50, 403, 40, Align.center));
        Texture slotTex = tex("ui/story/shop_slot.png", false);
        for (int i = 0; i < 8; i++) {
            final int idx = i;
            float cx = 615 + (i % 4) * 87, cy = 128 + (i / 4) * 90;
            slotX[i] = cx - 32; slotTopY[i] = cy - 32;
            Image slot = img(slotTex, cx - 32, cy - 32, 64, 64);
            slot.addListener(new ClickListener() {
                @Override public void clicked(InputEvent e, float x, float y) { select(idx); }
            });
            view.addActor(slot);
            Item it = items.get(i);
            if (it.icon != null) {
                float k = Math.min(40f / it.icon.getWidth(), 40f / it.icon.getHeight());
                float iw = it.icon.getWidth() * k, ih = it.icon.getHeight() * k;
                Image ic = img(it.icon, cx - iw / 2f, cy - ih / 2f, iw, ih); ic.setTouchable(Touchable.disabled); view.addActor(ic);
                view.addActor(label("\u20B1" + it.price, gold, 18f, cx - 35, cy + 34, 70, 22, Align.center));
            } else {
                view.addActor(label("?", white, 24f, cx - 32, cy - 32, 64, 64, Align.center));
            }
        }
        selector = img(tex("ui/story/shop_slot_sel.png", false), 0, 0, 64, 64);
        selector.setTouchable(Touchable.disabled);
        view.addActor(selector);

        controls.setSize(DW, DH);
        view.addActor(controls);
        // ---------- note (details + quantity) ----------
        controls.addActor(img(tex("ui/story/shop_note.png", false), 603, 318, 282, 292));
        noteIcon = img(black, 628, 362, 52, 52);
        noteIcon.setTouchable(Touchable.disabled);
        controls.addActor(noteIcon);
        nameL  = label("", ink, 22f, 690, 360, 190, 26, Align.left);
        priceL = label("", ink, 19f, 690, 386, 190, 24, Align.left);
        ownedL = label("", ink, 19f, 690, 408, 190, 24, Align.left);
        controls.addActor(nameL); controls.addActor(priceL); controls.addActor(ownedL);

        Texture round = tex("ui/story/shop_btn_round.png", false);
        Image minus = img(round, 632, 440, 38, 38), plus = img(round, 750, 440, 38, 38);
        minus.addListener(new ClickListener() { @Override public void clicked(InputEvent e, float x, float y) { changeQty(-1); } });
        plus.addListener(new ClickListener()  { @Override public void clicked(InputEvent e, float x, float y) { changeQty(+1); } });
        controls.addActor(minus); controls.addActor(plus);
        controls.addActor(label("-", white, 30f, 632, 440, 38, 38, Align.center));
        controls.addActor(label("+", white, 30f, 750, 440, 38, 38, Align.center));
        qtyL = label("x 1", ink, 26f, 674, 440, 74, 38, Align.center);
        controls.addActor(qtyL);

        Texture coinTex = tex("ui/story/coin_icon.png", true);
        controls.addActor(img(coinTex, 630, 514, 24, 24));
        coinsL = label("", ink, 21f, 662, 512, 210, 28, Align.left);
        controls.addActor(img(coinTex, 630, 554, 24, 24));
        totalL = label("", ink, 21f, 662, 552, 210, 28, Align.left);
        controls.addActor(coinsL); controls.addActor(totalL);

        // ---------- BUY / SELL toggle ----------
        Image toggle = img(tex("ui/story/shop_toggle.png", false), 592, 622, 232, 62);
        toggle.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { setMode(x < 116f); }
        });
        controls.addActor(toggle);
        texKnobBuy = tex("ui/story/shop_knob_buy.png", false); texKnobSell = tex("ui/story/shop_knob_sell.png", false);
        knob = img(texKnobBuy, 597, 629, 118, 48); knob.setTouchable(Touchable.disabled);
        controls.addActor(knob);
        buyL  = label(Lang.t("shop.buy_btn"),  white, 24f, 592, 622, 116, 62, Align.center);
        sellL = label(Lang.t("shop.sell_btn"), gold,  24f, 708, 622, 116, 62, Align.center);
        controls.addActor(buyL); controls.addActor(sellL);

        // ---------- RESET + CONFIRM ----------
        Image reset = img(tex("ui/story/shop_btn_reset.png", false), 848, 627, 122, 60);
        reset.addListener(new ClickListener() { @Override public void clicked(InputEvent e, float x, float y) { reset(); } });
        controls.addActor(reset);
        Image confirm = img(tex("ui/story/shop_btn_confirm.png", false), 405, 628, 170, 56);
        confirm.addListener(new ClickListener() { @Override public void clicked(InputEvent e, float x, float y) { confirm(); } });
        controls.addActor(confirm);

        msgL = label("", gold, 18f, 392, 592, 210, 30, Align.center);
        controls.addActor(msgL);

        // clickable "return" label (P / ESC also work)
        Label back = label(Lang.t("shop.back"), white, 20f, 24, 676, 300, 30, Align.left);
        back.setTouchable(Touchable.enabled);
        back.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { if (ShopView.this.onExit != null) ShopView.this.onExit.run(); }
        });
        view.addActor(back);

        root.setVisible(false);
        layout(960f, 640f);
        refresh();
    }

    /** Call from resize(): centers the 1080x720 design in the HUD and scales it to fit. */
    public void layout(float hw, float hh) {
        float s = Math.min(hw / DW, hh / DH);
        backing.setSize(hw, hh);
        view.setScale(s);
        view.setPosition((hw - DW * s) / 2f, (hh - DH * s) / 2f);
    }

    // ---------- logic ----------
    public void show() { root.setVisible(true); controls.setVisible(false); refresh(); }

    /** Leo is talking -> false (only the board is visible); when his box closes -> true (note, qty, BUY/SELL, CONFIRM). */
    public void setControlsVisible(boolean v) { controls.setVisible(v); }

    /** Leo breathes a little (a 2px stretch), so the scene is not frozen. Call every frame while the shop is open. */
    public void update(float dt) {
        if (!root.isVisible()) return;
        leoTime += dt;
        leo.setScaleY(1f + 0.012f * (float) Math.sin(leoTime * 2.2f));
    }
    public void hide() { root.setVisible(false); }

    private void select(int idx) { selected = idx; qty = 1; refresh(); }

    private void setMode(boolean buy) {
        buyMode = buy; qty = 1;
        ((TextureRegionDrawable) knob.getDrawable()).setRegion(new TextureRegion(buy ? texKnobBuy : texKnobSell));
        knob.addAction(Actions.moveTo(buy ? 597 : 701, knob.getY(), 0.15f));
        buyL.setColor(buy ? Color.WHITE : new Color(1f, 0.82f, 0.30f, 1f));
        sellL.setColor(buy ? new Color(1f, 0.82f, 0.30f, 1f) : Color.WHITE);
        refresh();
    }

    private void reset() { setMode(true); select(0); }

    private void changeQty(int d) {
        Item it = items.get(selected);
        if (it.locked()) return;
        int max = buyMode ? 99 : Math.max(1, inv.getCount(it.id));
        qty = Math.max(1, Math.min(max, qty + d));
        refresh();
    }

    private int unit(Item it) { return buyMode ? it.price : it.sellPrice(); }

    private void confirm() {
        Item it = items.get(selected);
        if (it.locked()) { say(Lang.t("shop.soon")); return; }
        int total = unit(it) * qty;
        if (buyMode) {
            if (state.coins < total) { say(Lang.t("shop.nomoney")); return; }
            state.coins -= total; inv.addItem(it.id, qty);
            sfxCoin.play(0.8f); say(Lang.t("shop.bought") + it.name + " x" + qty);
        } else {
            if (!inv.removeItem(it.id, qty)) { say(Lang.t("shop.noitem") + it.name); return; }
            state.coins += total; sfxCoin.play(0.8f); say(Lang.t("shop.sold") + it.name + " x" + qty);
            qty = 1;
        }
        refresh();
    }

    private void say(String m) {
        msgL.setText(m); msgL.clearActions(); msgL.getColor().a = 1f;
        msgL.addAction(Actions.sequence(Actions.delay(1.8f), Actions.fadeOut(0.4f)));
    }

    private void refresh() {
        Item it = items.get(selected);
        selector.setPosition(slotX[selected], Y(slotTopY[selected], 64));
        if (it.icon != null) {
            float k = Math.min(52f / it.icon.getWidth(), 52f / it.icon.getHeight());
            noteIcon.setDrawable(new TextureRegionDrawable(new TextureRegion(it.icon)));
            noteIcon.setSize(it.icon.getWidth() * k, it.icon.getHeight() * k);
            noteIcon.setPosition(628, Y(362, noteIcon.getHeight()));
            noteIcon.setVisible(true);
        } else noteIcon.setVisible(false);
        nameL.setText(it.name);
        if (it.locked()) { priceL.setText(""); ownedL.setText(""); qtyL.setText(""); totalL.setText(Lang.t("shop.total").replace("\u20B1", "") + "-"); }
        else {
            priceL.setText("\u20B1" + unit(it) + (buyMode ? "" : Lang.t("shop.sell")));
            ownedL.setText("(" + inv.getCount(it.id) + Lang.t("shop.owned") + ")");
            qtyL.setText("x " + qty);
            totalL.setText(Lang.t("shop.total") + unit(it) * qty);
        }
        coinsL.setText(Lang.t("shop.pesos") + state.coins);
    }

    @Override public void dispose() { for (Texture t : textures) t.dispose(); sfxCoin.dispose(); }
}

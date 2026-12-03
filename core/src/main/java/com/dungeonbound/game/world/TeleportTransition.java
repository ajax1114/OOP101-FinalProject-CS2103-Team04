package com.dungeonbound.game.world;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.utils.Disposable;

/**
 * Scroll-of-Black-Market teleport: the scroll flies from the HUD icon to the screen center and spins, a teal/purple/dark
 * portal expands until it covers the screen, you switch scenes at the midpoint, then the portal shrinks away.
 * Used both ways (area -> shop, shop -> area). root goes on the Stage as the LAST actor; call layout(hw, hh) from resize.
 */
public class TeleportTransition implements Disposable {
    public final Group root = new Group();

    private static final float ICON_H = 190f;
    private static final Color TEAL = new Color(0.15f, 0.73f, 0.67f, 1f);
    private static final Color PURPLE = new Color(0.45f, 0.26f, 0.63f, 1f);
    private static final Color DARK = new Color(0.07f, 0.05f, 0.12f, 1f);

    private final Texture texIcon, texCircle;
    private final Sound sfx;
    private final Image icon, ringTeal, ringPurple, ringDark;
    private final Actor blocker = new Actor();
    private float iconW, centerX = 480f, centerY = 320f, coverScale = 4f;
    private boolean busy = false;

    public TeleportTransition() {
        texIcon = new Texture(Gdx.files.internal("ui/story/scroll_blackmarket.png"));
        texIcon.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        Pixmap pm = new Pixmap(256, 256, Pixmap.Format.RGBA8888);
        pm.setColor(1f, 1f, 1f, 1f); pm.fillCircle(128, 128, 126);
        texCircle = new Texture(pm); pm.dispose();
        texCircle.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        sfx = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_teleport.wav"));

        blocker.setTouchable(Touchable.enabled);     // eats clicks while the transition runs
        ringTeal = circle(TEAL); ringPurple = circle(PURPLE); ringDark = circle(DARK);

        iconW = ICON_H * texIcon.getWidth() / texIcon.getHeight();
        icon = new Image(texIcon);
        icon.setSize(iconW, ICON_H);
        icon.setOrigin(iconW / 2f, ICON_H / 2f);
        icon.setTouchable(Touchable.disabled);

        root.addActor(blocker);
        root.addActor(ringTeal); root.addActor(ringPurple); root.addActor(ringDark);
        root.addActor(icon);
        root.setVisible(false);
        layout(960f, 640f);
    }

    private Image circle(Color c) {
        Image i = new Image(texCircle);
        i.setSize(256, 256); i.setOrigin(128, 128); i.setColor(c); i.setScale(0f);
        i.setTouchable(Touchable.disabled);
        return i;
    }

    /** Call from resize(): the portal grows from the middle of the HUD. */
    public void layout(float hw, float hh) {
        centerX = hw / 2f; centerY = hh / 2f;
        coverScale = (float) Math.hypot(hw, hh) / 256f * 1.05f;
        blocker.setBounds(0, 0, hw, hh);
        for (Image r : new Image[]{ringTeal, ringPurple, ringDark}) r.setPosition(centerX - 128f, centerY - 128f);
    }

    public boolean isBusy() { return busy; }

    /**
     * @param fromX,fromY where the scroll starts (the HUD shop icon)
     * @param atMidpoint  runs while the screen is fully covered: swap the scene here
     * @param onDone      runs when the portal has fully closed (optional)
     */
    public void play(float fromX, float fromY, Runnable atMidpoint, Runnable onDone) {
        if (busy) return;
        busy = true;
        root.setVisible(true);
        sfx.play(0.9f);

        ringTeal.setScale(0f); ringPurple.setScale(0f); ringDark.setScale(0f);
        icon.clearActions(); icon.setRotation(0f); icon.getColor().a = 1f;
        icon.setPosition(fromX - iconW / 2f, fromY - ICON_H / 2f);
        icon.setScale(0.3f);

        icon.addAction(Actions.sequence(
            Actions.parallel(
                Actions.moveTo(centerX - iconW / 2f, centerY - ICON_H / 2f, 0.30f, Interpolation.pow2Out),
                Actions.scaleTo(1.15f, 1.15f, 0.30f, Interpolation.swingOut),
                Actions.rotateBy(180f, 0.30f)),
            Actions.parallel(Actions.scaleTo(1f, 1f, 0.10f), Actions.rotateBy(90f, 0.10f)),
            Actions.parallel(
                Actions.scaleTo(0.15f, 0.15f, 0.45f, Interpolation.pow2In),
                Actions.rotateBy(540f, 0.45f, Interpolation.pow2In))));

        float start = 0.35f, grow = 0.50f;
        ringTeal.addAction(Actions.sequence(Actions.delay(start),
            Actions.scaleTo(coverScale, coverScale, grow, Interpolation.pow2In)));
        ringPurple.addAction(Actions.sequence(Actions.delay(start + 0.07f),
            Actions.scaleTo(coverScale, coverScale, grow, Interpolation.pow2In)));
        ringDark.addAction(Actions.sequence(Actions.delay(start + 0.14f),
            Actions.scaleTo(coverScale, coverScale, grow, Interpolation.pow2In)));

        root.addAction(Actions.sequence(
            Actions.delay(start + 0.14f + grow + 0.02f),
            Actions.run(() -> { icon.getColor().a = 0f; if (atMidpoint != null) atMidpoint.run(); }),
            Actions.delay(0.20f),
            Actions.run(() -> {                          // dark closes first, teal last
                ringDark.addAction(Actions.scaleTo(0f, 0f, 0.45f, Interpolation.pow2Out));
                ringPurple.addAction(Actions.sequence(Actions.delay(0.07f), Actions.scaleTo(0f, 0f, 0.45f, Interpolation.pow2Out)));
                ringTeal.addAction(Actions.sequence(Actions.delay(0.14f), Actions.scaleTo(0f, 0f, 0.45f, Interpolation.pow2Out)));
            }),
            Actions.delay(0.62f),
            Actions.run(() -> {
                root.setVisible(false);
                busy = false;
                if (onDone != null) onDone.run();
            })));
    }

    @Override public void dispose() { texIcon.dispose(); texCircle.dispose(); sfx.dispose(); }
}

package com.dungeonbound.game.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/**
 * Central place for shared textures, fonts, and atlases.
 * Screens should obtain assets from here instead of loading duplicates.
 * Full migration from GameScreen will move createFont / getTex / splitStrip / dispose here.
 */
public class GameAssets implements Disposable {
    private final Array<Texture> ownedTextures = new Array<>();
    private final Array<BitmapFont> ownedFonts = new Array<>();

    public Texture getTex(String path) {
        Texture t = new Texture(Gdx.files.internal(path));
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        ownedTextures.add(t);
        return t;
    }

    public BitmapFont createFont(int size) {
        // Placeholder – real FreeType generation still lives in GameScreen for now.
        BitmapFont font = new BitmapFont();
        ownedFonts.add(font);
        return font;
    }

    /** Split a horizontal strip atlas into equal frames. */
    public static TextureRegion[] splitStrip(Texture tex, int frameW, int frameH) {
        int cols = tex.getWidth() / frameW;
        TextureRegion[] frames = new TextureRegion[cols];
        for (int i = 0; i < cols; i++) {
            frames[i] = new TextureRegion(tex, i * frameW, 0, frameW, frameH);
        }
        return frames;
    }

    @Override
    public void dispose() {
        for (Texture t : ownedTextures) t.dispose();
        ownedTextures.clear();
        for (BitmapFont f : ownedFonts) f.dispose();
        ownedFonts.clear();
    }
}

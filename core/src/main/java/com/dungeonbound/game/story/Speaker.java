package com.dungeonbound.game.story;

import com.badlogic.gdx.graphics.g2d.TextureRegion;

import java.util.function.Supplier;

/** Who is talking: the name on the tab (can change at runtime, e.g. "???" until the player types a name) + the portrait. */
public class Speaker {
    private final Supplier<String> name;
    public final TextureRegion portrait;      // may be null (no portrait)

    public Speaker(String name, TextureRegion portrait) { this(() -> name, portrait); }
    public Speaker(Supplier<String> name, TextureRegion portrait) { this.name = name; this.portrait = portrait; }

    public String name() { return name.get(); }
}

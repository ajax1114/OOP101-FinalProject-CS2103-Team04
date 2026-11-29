package com.dungeonbound.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

import java.util.HashMap;
import java.util.Map;

public enum Lang {
    // Simple translation stub: returns the key itself. Replace with proper localization as needed.
    public static String t(String key) {
        // In a real implementation, map keys to language strings.
        return key;
    }
    TL("tl", "Sandaling Pahinga", "NAKATIGIL",
            "Ipagpatuloy", "Mga Gamit", "Talaan ng Nilalang", "Mga Setting", "Bumalik sa Simula"),
    EN("en", "Taking a Break", "PAUSED",
            "Resume", "Items", "Creature Lore", "Settings", "Back to Start");

    public final String code;
    public final String title;
    public final String tag;
    public final String[] items;

    Lang(String code, String title, String tag, String... items) {
        this.code = code;
        this.title = title;
        this.tag = tag;
        this.items = items;
    }

    public static Lang fromCode(String code, Lang fallback) {
        for (Lang l : values()) if (l.code.equalsIgnoreCase(code)) return l;
        return fallback;
    }

    public static Lang get() {
        Preferences prefs = Gdx.app.getPreferences("dungeonbound_settings");
        String code = prefs.getString("language", "TL");
        return "EN".equalsIgnoreCase(code) ? EN : TL;
    }

    public static boolean isTL() {
        return get() == TL;
    }

    // ------------------------------------------------------------------ key based text (shop, dialogue, NPC)

    private static final Map<String, String[]> TEXT = new HashMap<>();   // key -> {Tagalog, English}

    private static void add(String key, String tl, String en) {
        TEXT.put(key, new String[] {tl, en});
    }

    static {
        // dialogue
        add("dlg.enter",      "ENTER",                          "ENTER");
        add("dlg.name_hint",  "Ano ang pangalan mo?",           "What is your name?");
        add("dlg.nick_hint",  "Ano ang palayaw mo?",            "What is your nickname?");
        // NPC
        add("npc.talk",       "[E] Makipag-usap",               "[E] Talk");
        // shop (Black Market)
        add("shop.title",     "Itim na Pamilihan",              "Black Market");
        add("shop.buy_btn",   "BILI",                           "BUY");
        add("shop.sell_btn",  "BENTA",                          "SELL");
        add("shop.back",      "< Bumalik (X / ESC)",            "< Back (X / ESC)");
        add("shop.soon",      "Malapit na!",                    "Coming soon!");
        add("shop.nomoney",   "Kulang ang pera!",               "Not enough pesos!");
        add("shop.bought",    "Nabili: ",                       "Bought: ");
        add("shop.sold",      "Naibenta: ",                     "Sold: ");
        add("shop.noitem",    "Wala kang ",                     "You don't have ");
        add("shop.sell",      " (benta)",                       " (sell)");
        add("shop.owned",     " hawak",                         " owned");
        add("shop.total",     "Kabuuan: \u20B1",                "Total: \u20B1");
        add("shop.pesos",     "Pera: \u20B1",                   "Pesos: \u20B1");
    }

    /** Looks up a text by key in the current language. An unknown key comes back as the key itself, so it is easy to spot. */
    public static String t(String key) {
        String[] pair = TEXT.get(key);
        if (pair == null) return key;
        return isTL() ? pair[0] : pair[1];
    }
}

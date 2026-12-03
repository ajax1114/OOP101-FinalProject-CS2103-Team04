package com.dungeonbound.game.entities;
import com.dungeonbound.game.screens.GameScreen;

/** Player level + XP (the dungeon "level" in GameScreen is a different thing: that is the stage). */
public class PlayerStats {
    // Tune these numbers to your game balance
    public static final int XP_PER_HIT = 0;              // 0 = GameScreen already pays XP for every defeated enemy (rewardFor), so no extra per hit
    public static final int XP_PER_KILL = 0;             // 0 = same reason: GameScreen gives the kill XP
    public static final int XP_QUEST_OBJECTIVE = 20;     // each quest objective completed
    public static final int XP_QUEST_COMPLETE = 50;      // whole quest finished

    public interface Listener {
        void onXpGained(int amount, String source);
        void onLevelUp(int newLevel);
    }

    public int level = 1;
    public int xp = 0;                 // xp inside the current level
    private Listener listener;

    public void setListener(Listener l) { this.listener = l; }

    /** XP needed to go from `level` to `level + 1`: 100, 150, 200, ... (the curve GameScreen has always used). */
    public int xpToNext() { return 50 + 50 * level; }

    public void addXp(int amount, String source) {
        if (amount <= 0) return;
        xp += amount;
        if (listener != null) listener.onXpGained(amount, source);
        while (xp >= xpToNext()) {          // supports multiple level-ups at once
            xp -= xpToNext();
            level++;
            if (listener != null) listener.onLevelUp(level);
        }
    }

    public void onEnemyHit()    { addXp(XP_PER_HIT, "hit"); }
    public void onEnemyKilled() { addXp(XP_PER_KILL, "kill"); }
}

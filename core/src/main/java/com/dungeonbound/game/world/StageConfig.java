package com.dungeonbound.game.world;

/**
 * Static stage layout data: boss rooms, small-enemy spawns, and roamers.
 * Indices for {@link #AREAS} align with {@link com.dungeonbound.game.entities.BossType} stage order.
 */
public final class StageConfig {

    private StageConfig() {}

    /** Boss rooms as {tileX, tileY, width, height}. */
    public static final int[][] AREAS = {
        {22, 20, 11, 9},   // Aswang
        {34, 18, 21, 12},  // Manananggal
        {21, 30, 24, 17},  // Kapre
        {47, 30, 22, 17}   // Tikbalang
    };

    /**
     * Player spawn: small room south of the Aswang (walkable floor).
     * Aswang stays at BossType.ASWANG — do not move the boss.
     */
    public static final int[] PLAYER_START = {27, 24};
    public static final float BOSS_HEAL = 40f;

    public static final String[] SMALL_KEYS = {"balbal", "berberoka", "amalanhig"};
    public static final float SMALL_TRIGGER = 150f;
    /** Stage index whose boss brings its own small creatures (Manananggal). */
    public static final int WITH_BOSS_STAGE = 1;

    /**
     * Small spawns: {tileX, tileY, typeIndex in SMALL_KEYS, room}.
     * room -1 = upper hall; 0..3 = boss room of that stage.
     */
    public static final int[][] SMALL_SPAWNS = {
        {31, 10, 2, -1}, {34, 9, 0, -1}, {37, 11, 1, -1},
        {28, 23, 0, 0}, {30, 22, 0, 0},
        {41, 21, 1, 1}, {43, 22, 2, 1}, {41, 24, 0, 1},
        {37, 35, 2, 2}, {41, 34, 1, 2}, {39, 37, 2, 2},
        {57, 34, 0, 3}, {59, 35, 1, 3}, {61, 36, 2, 3}
    };

    public static final float ROAM_AGGRO = 160f;
    public static final float ROAM_LEASH = 250f;

    /**
     * Roamers: {tileX, tileY, typeIndex, idlePattern, chaseStyle, rangePx}.
     * idle: 0 sideways patrol, 1 vertical patrol, 2 wander, 3 circle.
     * chase: 0 direct, 1 weave, 2 spiral, 3 dash.
     */
    public static final int[][] ROAMERS = {
        {33, 19, 0, 0, 0, 48}, {28, 9, 2, 2, 1, 40}, {39, 9, 1, 3, 2, 26},
        {48, 12, 0, 0, 3, 36}, {51, 13, 2, 2, 0, 30},
        {37, 23, 1, 2, 1, 40}, {49, 24, 0, 1, 2, 30}, {59, 26, 0, 1, 0, 40},
        {52, 35, 2, 2, 1, 40}, {64, 41, 1, 0, 2, 32}, {52, 41, 0, 3, 3, 28}, {65, 35, 2, 1, 0, 32},
        {26, 35, 0, 2, 3, 40}, {27, 41, 1, 0, 1, 40}, {36, 41, 2, 3, 2, 26},
        {42, 40, 0, 1, 0, 40}, {30, 36, 1, 2, 0, 36}
    };
}

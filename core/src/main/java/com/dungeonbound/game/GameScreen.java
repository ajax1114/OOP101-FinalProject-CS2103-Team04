package com.dungeonbound.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.TextureData;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.viewport.ExtendViewport;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Mga Nilalang — five-stage Filipino folklore dungeon gameplay screen.
 * Ported to libGDX using map.json, tile atlas, player strips, and enemy PNG atlases.
 */
public class GameScreen implements Screen {

    private static final int TILE = 16;
    private static final float VIEW_W = 960f;
    private static final float VIEW_H = 640f;

    // ---- boss fights: Tiyanak first, then Manananggal, Kapre and finally Tikbalang ----
    private static final String[] TYPES = {"Tiyanak", "Manananggal", "Kapre", "Tikbalang"};
    private static final String[] KEYS = {"tiyanak", "manananggal", "kapre", "tikbalang"};
    /** The boss rooms {tileX, tileY, width, height}. The room of the current boss is tinted gold. */
    private static final int[][] AREAS = {
        {22, 20, 11, 9},   // Tiyanak room
        {34, 18, 21, 12},  // Manananggal room
        {21, 30, 24, 17},  // Kapre room
        {47, 30, 22, 17}   // Tikbalang room
    };
    private static final int[] PLAYER_START = {15, 15};                       // upper-left room
    private static final int[][] BOSS_SPAWNS = {{27, 24}, {44, 25}, {32, 40}, {58, 40}};
    private static final float[] BOSS_HP = {220f, 300f, 400f, 360f};
    private static final float[] BOSS_DAMAGE = {10f, 12f, 15f, 13f};          // damage to the player per hit
    private static final float[] BOSS_SIZE = {56f, 92f, 118f, 96f};           // drawn size in pixels
    private static final float[] BOSS_REACH = {40f, 54f, 62f, 56f};           // how close a boss must be to hit
    private static final float[] BOSS_SPEED = {1.15f, 1.0f, 0.9f, 1.3f};     // 1 = normal enemy speed
    private static final float BOSS_HEAL = 40f;                               // HP given back when a boss falls

    // ---- small creatures (head only). They wake up when the player comes near their spot ----
    private static final String[] SMALL_KEYS = {"balbal", "berberoka", "amalanhig"};
    private static final float SMALL_TRIGGER = 150f;                          // wake-up distance in pixels
    private static final int WITH_BOSS_STAGE = 1;                             // Manananggal brings his own small creatures
    /** {tileX, tileY, type (index in SMALL_KEYS), room}; room -1 = upper hall, 0..3 = room of that boss stage. */
    private static final int[][] SMALL_SPAWNS = {
        {31, 10, 2, -1}, {34, 9, 0, -1}, {37, 11, 1, -1},      // upper hall
        {28, 23, 0, 0}, {30, 22, 0, 0},                        // Tiyanak room
        {41, 21, 1, 1}, {43, 22, 2, 1}, {41, 24, 0, 1},        // Manananggal room (appear with the boss)
        {37, 35, 2, 2}, {41, 34, 1, 2}, {39, 37, 2, 2},        // Kapre room
        {57, 34, 0, 3}, {59, 35, 1, 3}, {61, 36, 2, 3}         // Tikbalang room
    };

    // ---- roaming small creatures: scattered around the map from the start, each one moves in its own way ----
    private static final float ROAM_AGGRO = 125f;                           // they notice the player inside this distance
    private static final float ROAM_LEASH = 300f;                           // they give up the chase when the player gets this far
    /**
     * {tileX, tileY, type (index in SMALL_KEYS), idle pattern, chase style, range in pixels}.
     * idle:  0 patrol sideways, 1 patrol up/down, 2 wander, 3 circle   (see SmallEnemyBrain.Idle)
     * chase: 0 direct, 1 weave, 2 spiral, 3 dash                       (see SmallEnemyBrain.Chase)
     */
    private static final int[][] ROAMERS = {
        {33, 19, 0, 0, 0, 48}, {28, 9, 2, 2, 1, 40}, {39, 9, 1, 3, 2, 26},        // hall and upper hall
        {48, 12, 0, 0, 3, 36}, {51, 13, 2, 2, 0, 30},                              // north-east room
        {37, 23, 1, 2, 1, 40}, {49, 24, 0, 1, 2, 30}, {59, 26, 0, 1, 0, 40},      // Manananggal room and the corridor to Tikbalang
        {52, 35, 2, 2, 1, 40}, {64, 41, 1, 0, 2, 32}, {52, 41, 0, 3, 3, 28}, {65, 35, 2, 1, 0, 32},   // Tikbalang room
        {26, 35, 0, 2, 3, 40}, {27, 41, 1, 0, 1, 40}, {36, 41, 2, 3, 2, 26},      // Kapre room
        {42, 40, 0, 1, 0, 40}, {30, 36, 1, 2, 0, 36}
    };

    private static class Tile {
        final int id, x, y;
        Tile(int id, int x, int y) {
            this.id = id;
            this.x = x;
            this.y = y;
        }
    }

    private static class Door {
        final float x, y, w, h;
        float open = 0f;
        boolean opening = false;
        float opacity = 1.0f;

        Door(float x, float y, float w, float h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    private static class Enemy {
        final String type;
        float x, y, hp, maxHp;
        float animTime = 0f;
        float attackCooldown = 0f;
        float hitFlash = 0f;
        boolean dying = false;
        boolean dead = false;
        float deathTime = 0f;
        boolean facingLeft = true;
        TextureRegion[] walkR, walkL, attackR, attackL, die;
        String action = "walk";
        boolean alerted = false;
        float alertTime = 0f;
        boolean boss = false;
        String name = "";
        float size = 48f;        // drawn size in pixels
        float damage = 9f;       // damage to the player per hit
        float speed = 1f;        // 1 = normal enemy speed
        float reach = 34f;       // how close it must be to hit the player
        float appear = 0f;       // appear effect: time passed
        float appearTime = 0f;   // appear effect: total time (0 = no effect)
        SmallEnemyBrain brain;   // only roaming small creatures have one (it decides how they move)
        boolean warn = false;    // shows the "!" while a dasher winds up for its lunge

        Enemy(String type, float x, float y) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.maxHp = this.hp = 85f;
        }

        /** True while the enemy is still fading in. It cannot hurt anyone or be hurt yet. */
        boolean isAppearing() {
            return appear < appearTime;
        }
    }

    private final Game game;
    private final AssetManager assets;
    private final List<Texture> ownedTextures = new ArrayList<>();
    private final SpriteBatch batch = new SpriteBatch();
    private final OrthographicCamera worldCam = new OrthographicCamera();
    private final ExtendViewport worldViewport = new ExtendViewport(VIEW_W, VIEW_H, worldCam);
    private final OrthographicCamera hudCam = new OrthographicCamera();
    private final ExtendViewport hudViewport = new ExtendViewport(VIEW_W, VIEW_H, hudCam);

    private Texture pixelTex;
    private BitmapFont hudFont;
    private BitmapFont smallFont;
    private BitmapFont bannerFont;
    private BitmapFont titleFont;
    private final GlyphLayout layout = new GlyphLayout();

    private Texture tileAtlas;
    private TextureAtlas enemyAtlas;
    private TextureAtlas ownedEnemyAtlas;
    private final Map<Integer, TextureRegion> tileRegions = new HashMap<>();
    private int mapWidth, mapHeight;
    private float worldHeight;
    private final List<Tile> drawTiles = new ArrayList<>();
    /** One flag per map pixel. True where the feet may stand: floor, minus the opaque pixels of wall tiles. */
    private boolean[] walkMask;
    private final Set<Long> trapTiles = new HashSet<>();
    private float trapDamageCooldown = 0f;

    private TextureRegion[] doorFrames;
    private final List<Door> doors = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final Map<String, TextureRegion[][]> smallAnims = new HashMap<>(); // type -> {walk, attack, die}
    private final boolean[] smallSpawned = new boolean[SMALL_SPAWNS.length];
    private final Map<String, TextureRegion[]> playerFrames = new HashMap<>();
    private final Map<String, TextureRegion[]> enemyAnimCache = new HashMap<>();
    private final Random random = new Random(412);

    private float px, py, playerAnimTime, playerAttackTime;
    private float playerIdleTime;          // seconds since the feet last actually moved
    private boolean playerMoving;          // true when the last update displaced the player
    private int facing = 3; // 0 up, 1 down, 2 left, 3 right

    /** Planted frames (index in each walk strip) + keys, used when the character stands still. */
    private static final int[] IDLE_FRAME = {1, 1, 1, 1};                 // up, down, left, right (feet together)
    private static final String[] WALK_KEY = {"up", "down", "left", "right"};
    private static final int BASE_HP = 100;       // starting stats; the level-up window raises them
    private static final int BASE_ATK = 42;        // sword damage
    private static final int BASE_MATK = 30;       // fireball damage
    private float playerHp = BASE_HP;
    private int playerMaxHp = BASE_HP;
    private int playerAtk = BASE_ATK;
    private int playerMatk = BASE_MATK;
    private int level = 0;
    private boolean inTutorialMap = true;
    private boolean tutorialBossDefeated = false;
    /**
     * The tutorial map is two rooms stacked vertically: the Tiyanak room on top (rows 0..21) and the
     * starting room below it. TUTORIAL_ROOM_SHIFT is how many rows the starting room was pushed down.
     * The starting room's top door (connect door) opens into the Tiyanak room; the portal at the top of the
     * Tiyanak room leads to the main dungeon once the Tiyanak is defeated and Norsh has said goodbye.
     */
    private static final int TUTORIAL_ROOM_SHIFT = 19;
    private static final int[] TUTORIAL_PLAYER_START = {13, 15 + TUTORIAL_ROOM_SHIFT};  // starting room
    private static final int[] TUTORIAL_BOSS_START = {13, 10};                           // Tiyanak room
    private static final int[] TUTORIAL_AREA = {4, 4, 19, 17};                           // Tiyanak room (gold tint)
    private Door tutorialConnectDoor = null;   // starting room -> Tiyanak room
    // The way out of the tutorial is a portal at the top of the Tiyanak room. It opens after Norsh's goodbye.
    private float portalOpen = 0f, portalAnim = 0f;
    private static final float PORTAL_X = 13f * 16f, PORTAL_Y = 6f * 16f + 8f;   // top-down map coordinates
    private boolean swingPending = false;      // a sword swing is in progress (counted for the tutorial when it ends)
    private float cameraX, cameraY, zoom = 1.0f;
    private float playerHurtTime = 0f;
    private float attackCooldown = 0f;
    private float stageBanner = 2.0f;
    private boolean gameWon = false;
    private boolean gameOver = false;
    private boolean disposed = false;
    // ---- Audio state ----
    private float footstepTimer = 0f;
    private static final float FOOTSTEP_INTERVAL = 0.3f;
    private boolean gameOverSoundPlayed = false;
    private boolean victorySoundPlayed = false;
    private float lowHpSfxCooldown = 0f;

    // ---- touch controls, profile HUD, inventory, fireballs ----
    private static final float FIRE_COOLDOWN = 0.7f;  // seconds between fireballs
    private static final float FIRE_MP_COST = 10f;
    private static final float MP_REGEN = 2f;         // MP per second

    private final ShapeRenderer shape = new ShapeRenderer();
    private final Joystick joystick = new Joystick();
    private ActionButtons buttons;
    private Fireballs fireballs;
    private Inventory inventory;
    private PlayerHud playerHud;
    private BitmapFont uiFont;          // font of the profile HUD and the inventory (has the peso sign)
    private TextureRegion portrait;     // face shown in the profile picture
    private float playerMp = 50f;
    private final float playerMaxMp = 50f;
// Pesos live in story.state.coins (the quest reward and the shop use the same wallet; it starts at 0)
private static final int START_PESOS = 0;
private int pesos = START_PESOS;            // money, shown as the peso sign in the HUD
    private float fireCooldown = 0f;
   

    // ---- XP and level (rewards for defeating enemies) ----
    // Level and XP live in story.stats (same 100 / 150 / 200 ... curve; quest rewards add XP there too)
    private int knownLevel = 1;                                      // last level seen in story.stats, to open the LEVEL UP! window
    private static final float DOOR_RANGE = 80f;                    // how close you must be to open a door
    private final Rectangle doorButton = new Rectangle();           // on-screen "OPEN DOOR" button
    private final Vector2 touchTmp = new Vector2();
    private Door promptDoor = null;                                 // closed door near the player (null = none)
    private LevelUpWindow levelUpWindow;                             // pick a stat every time the player levels up
    private final InfoPanel infoPanel = new InfoPanel();            // top-right info panel (boss portrait, stats, remaining count)
    private final CardUnlockModal cardUnlockModal = new CardUnlockModal(); // creature card unlock visual modal
    private float levelUpDelay = 0f;                                 // brief star burst flourish before opening 3 cards
    private StoryDirector story;                                     // Chapter 1 story flow: Norsh's dialogue, quest, scroll, Leo's shop
    private TutorialManager tutorial;                                // "learn by doing" key prompts, shown after the intro dialogue
    private int pendingLevelUps = 0;                                 // level-ups that still wait for a choice
    private final List<FloatText> floatTexts = new ArrayList<>();   // "+20 XP +P20" pop-ups above defeated enemies

    private static class FloatText {
        final float x, y;   // y = dungeon coordinates (grows downward)
        final String text;
        float time = 0f;

        FloatText(float x, float y, String text) {
            this.x = x;
            this.y = y;
            this.text = text;
        }
    }
    private float aimX = 1f, aimY = 0f; // direction the next fireball flies (y grows downward)

    /** Tells the fireballs about walls and enemies. */
    private final DoorwayAssist.Floor standCheck = this::canStand;   // lets the player slide into narrow passages

    private final Fireballs.World fireWorld = new Fireballs.World() {
        @Override
        public boolean isBlocked(float x, float y) {
            return !canStand(x, y);
        }

        @Override
        public boolean hitEnemy(float x, float y) {
            for (Enemy e : enemies) {
                if (e.dead || e.dying || e.isAppearing()) continue;
                if (Math.hypot(e.x - x, e.y - y) < 20.0 + (e.boss ? 12.0 : 0.0)) {
                    damageEnemy(e, playerMatk);
                    return true;
                }
            }
            return false;
        }
    };

    public GameScreen(Game game, AssetManager assets) {
        this.game = game;
        this.assets = assets;
        init();
    }

    public GameScreen(Game game) {
        this(game, null);
    }

    private void init() {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        pixelTex = new Texture(pm);
        pm.dispose();

        hudFont = createFont(15);
        smallFont = createFont(12);
        bannerFont = createFont(28);
        titleFont = createFont(40);

        tileAtlas = getTex(inTutorialMap ? "map/tutorial_tiles.png" : "map/tiles.png");
        doorFrames = splitStrip(getTex("map/DoorAnimation.png"), 9);
        if (assets != null && assets.isLoaded("enemies/enemies.atlas", TextureAtlas.class)) {
            enemyAtlas = assets.get("enemies/enemies.atlas", TextureAtlas.class);
        } else {
            ownedEnemyAtlas = new TextureAtlas(Gdx.files.internal("enemies/enemies.atlas"));
            enemyAtlas = ownedEnemyAtlas;
        }

        loadMap();
        loadPlayer();
        beginLevel(0);

        uiFont = HudStyle.createFont();
        playerHud = new PlayerHud(uiFont);
        levelUpWindow = new LevelUpWindow(uiFont);
        inventory = new Inventory(uiFont);
        story = new StoryDirector(hudViewport, batch, inventory);
        story.setCardUnlockHandler(
            () -> cardUnlockModal.open("tiyanak"),
            () -> !cardUnlockModal.isOpen()
        );
        story.setDifficultyHandler(this::applyDifficulty);
        tutorial = new TutorialManager();
        int startTileX = inTutorialMap ? TUTORIAL_PLAYER_START[0] : PLAYER_START[0];
        int startTileY = inTutorialMap ? TUTORIAL_PLAYER_START[1] : PLAYER_START[1];
        int[] guideStart = nearestWalkable(startTileX + 2, startTileY);
        story.setGuide(guideStart[0] * TILE + 8f, guideStart[1] * TILE + 8f);
        if (inTutorialMap) {
            // Norsh leads the player to a spot just below the Tiyanak room's door (far enough not to wake the Tiyanak)
            int[] goal = nearestWalkable(13, 2 + TUTORIAL_ROOM_SHIFT + 6);
            story.setGuideGoal(goal[0] * TILE + 8f, goal[1] * TILE + 8f);
            // ...and first walks a lap round the starting room (the player follows him); tile coordinates of the room
            int[][] lap = {{19, 11}, {19, 19}, {7, 19}, {7, 11}};
            float[][] tour = new float[lap.length][];
            for (int i = 0; i < lap.length; i++) {
                int[] t = nearestWalkable(lap[i][0], lap[i][1] + TUTORIAL_ROOM_SHIFT);
                tour[i] = new float[]{t[0] * TILE + 8f, t[1] * TILE + 8f};
            }
            story.setGuideTour(tour);
        }
        buttons = new ActionButtons(hudViewport);
        fireballs = new Fireballs();
        portrait = new TextureRegion(playerFrames.get("downDetail")[0], 22, 28, 56, 56); // head and shoulders
    }

    private BitmapFont createFont(int size) {
        FreeTypeFontGenerator gen = new FreeTypeFontGenerator(Gdx.files.internal("fonts/font_body.ttf"));
        FreeTypeFontParameter p = new FreeTypeFontParameter();
        p.size = size;
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        p.characters = FreeTypeFontGenerator.DEFAULT_CHARS;
        BitmapFont f = gen.generateFont(p);
        gen.dispose();
        return f;
    }

    private Texture getTex(String path) {
        if (assets != null && assets.isLoaded(path, Texture.class)) {
            return assets.get(path, Texture.class);
        }
        Texture t = new Texture(Gdx.files.internal(path));
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        ownedTextures.add(t);
        return t;
    }

    private TextureRegion[] splitStrip(Texture tex, int frames) {
        int cw = tex.getWidth() / frames;
        int ch = tex.getHeight();
        TextureRegion[] out = new TextureRegion[frames];
        for (int i = 0; i < frames; i++) {
            out[i] = new TextureRegion(tex, i * cw, 0, cw, ch);
        }
        return out;
    }

    private void loadMap() {
        drawTiles.clear();
        doors.clear();
        trapTiles.clear();
        tileRegions.clear();
        tutorialConnectDoor = null;

        JsonValue root = new JsonReader().parse(Gdx.files.internal(inTutorialMap ? "map/tutorial_map.json" : "map/map.json"));
        mapWidth = root.getInt("mapWidth");
        mapHeight = root.getInt("mapHeight");
        worldHeight = mapHeight * TILE;
        List<Tile> floorTiles = new ArrayList<>();
        List<Tile> blockingTiles = new ArrayList<>();

        List<List<Tile>> parsedLayers = new ArrayList<>();
        JsonValue layers = root.get("layers");
        for (JsonValue layer = layers.child; layer != null; layer = layer.next) {
            String name = layer.getString("name");
            List<Tile> layerTiles = new ArrayList<>();
            boolean blocking = isBlockingLayer(name);
            boolean isTraps = name.trim().equalsIgnoreCase("traps");
            boolean isBaseFloor = inTutorialMap ? name.equalsIgnoreCase("floor") : name.equalsIgnoreCase("New layer");
            boolean isDoorLayer = name.equalsIgnoreCase("door wall open");
            boolean isDoorDetailsLayer = name.trim().equalsIgnoreCase("details wall/ doors");

            JsonValue tiles = layer.get("tiles");
            for (JsonValue tile = tiles.child; tile != null; tile = tile.next) {
                int id = tile.getInt("id");
                int x = tile.getInt("x");
                int y = tile.getInt("y");
                boolean isTutorialDoorWall = inTutorialMap && (x == 12 || x == 13) && (y == 21 || y == 22) && blocking;
                boolean skipStaticDoorFrame = (!inTutorialMap && (isDoorLayer || isDoorDetailsLayer) && isStaticDoorFrameTile(id))
                    || isTutorialDoorWall;
                if (!skipStaticDoorFrame) {
                    layerTiles.add(new Tile(id, x, y));
                }

                if (x >= 0 && y >= 0 && x < mapWidth && y < mapHeight) {
                    if (blocking && !isTutorialDoorWall && !isEdgeTrim(id) && !skipStaticDoorFrame) {
                        blockingTiles.add(new Tile(id, x, y));
                    }
                    if (isTraps) trapTiles.add((((long) y) << 32) | (x & 0xffffffffL));
                    if (isBaseFloor && (inTutorialMap ? id == 63 : (id == 0 || id == 1))) {
                        floorTiles.add(new Tile(id, x, y));
                    }
                    if (isDoorLayer && id == 78) {
                        doors.add(new Door(x * TILE, y * TILE, 2 * TILE, 2 * TILE));
                    }
                }
            }
            parsedLayers.add(layerTiles);
        }

        // JSON layers are stored front-to-back; reverse order paints the floor first and walls/props above.
        for (int li = parsedLayers.size() - 1; li >= 0; li--) {
            drawTiles.addAll(parsedLayers.get(li));
        }

        if (inTutorialMap) {
            // Door between the starting room and the Tiyanak room (top-center of the starting room)
            int connectY = 2 + TUTORIAL_ROOM_SHIFT;
            tutorialConnectDoor = new Door(12 * TILE, connectY * TILE, 2 * TILE, 2 * TILE);
            doors.add(tutorialConnectDoor);
            for (int dx = 12; dx <= 13; dx++) {
                for (int dy = connectY; dy <= connectY + 1; dy++) {
                    floorTiles.add(new Tile(63, dx, dy));
                    final int fdx = dx, fdy = dy;
                    boolean hasFloor = false;
                    for (Tile t : drawTiles) {
                        if (t.x == fdx && t.y == fdy && t.id == 63) {
                            hasFloor = true;
                            break;
                        }
                    }
                    if (!hasFloor) {
                        drawTiles.add(0, new Tile(63, fdx, fdy));
                    }
                }
            }
        }

        buildWalkMask(floorTiles, blockingTiles);

        // Door objects block until they open. The static frame must not also seal the opening.
        for (Door d : doors) {
            fillWalkRect(Math.round(d.x), Math.round(d.y), Math.round(d.w), Math.round(d.h));
        }
        if (!inTutorialMap) {
            // Corner caps (tile 64) sit on the floor passage just north of the Tiyanak door and
            // pinch it shut. The cells are real floor; only these two caps are opened.
            fillWalkRect(20 * TILE, 18 * TILE, TILE, TILE);
            fillWalkRect(27 * TILE, 18 * TILE, TILE, TILE);
        }
    }

    /**
     * Floor tiles start walkable. Opaque pixels of wall tiles are then punched out, so a brick
     * blocks where it is drawn and a thin edge highlight does not seal the whole cell.
     * Empty space outside the floor stays blocked.
     */
    private void buildWalkMask(List<Tile> floorTiles, List<Tile> blockingTiles) {
        int mw = mapWidth * TILE;
        int mh = mapHeight * TILE;
        walkMask = new boolean[mw * mh];
        Pixmap tiles = new Pixmap(Gdx.files.internal(inTutorialMap ? "map/tutorial_tiles.png" : "map/tiles.png"));
        int cols = tiles.getWidth() / TILE;
        for (Tile t : floorTiles) {
            fillWalkRect(t.x * TILE, t.y * TILE, TILE, TILE);
        }
        for (Tile t : blockingTiles) {
            int col = t.id % cols;
            int row = t.id / cols;
            int originX = t.x * TILE;
            int originY = t.y * TILE;
            for (int py = 0; py < TILE; py++) {
                for (int px = 0; px < TILE; px++) {
                    int alpha = tiles.getPixel(col * TILE + px, row * TILE + py) & 0xff;
                    if (alpha > 40) {
                        int mx = originX + px;
                        int my = originY + py;
                        if (mx >= 0 && my >= 0 && mx < mw && my < mh) {
                            walkMask[my * mw + mx] = false;
                        }
                    }
                }
            }
        }
        tiles.dispose();
    }

    private void fillWalkRect(int x, int y, int w, int h) {
        int mw = mapWidth * TILE;
        int mh = mapHeight * TILE;
        int x1 = Math.min(mw, x + w);
        int y1 = Math.min(mh, y + h);
        for (int py = Math.max(0, y); py < y1; py++) {
            for (int px = Math.max(0, x); px < x1; px++) {
                walkMask[py * mw + px] = true;
            }
        }
    }

    private boolean isBlockingLayer(String n) {
        String s = n.toLowerCase(Locale.ROOT).trim();
        if (s.equals("wall vertical")
            || s.equals("wall horizontal")
            || s.equals("walls details")
            || s.equals("details wall/ doors")) {
            return true;
        }
        return inTutorialMap && (s.equals("wall design") || s.equals("wall design 2"));
    }

    /** Highlight strips drawn along the edge of a floor tile. They are not the wall body. */
    private boolean isEdgeTrim(int id) {
        return !inTutorialMap && (id == 61 || id == 155 || id == 156 || id == 159);
    }

    private static boolean isStaticDoorFrameTile(int id) {
        return id == 78 || id == 79 || id == 80 || id == 83 || id == 84 || id == 87 || id == 88
            || id == 162 || id == 163 || id == 164 || id == 165;
    }

    private void loadPlayer() {
        // The front view is built from the same small sprite as up/left/right (same body, same palette),
        // so the character keeps its look when it turns. 7 frames, matching walk_up.
        playerFrames.put("down", splitStrip(getTex("player/walk_down_game.png"), 7));
        // ...while the detailed front art is kept for the portrait / level-up.
        playerFrames.put("downDetail", splitStrip(getTex("player/walk_down.png"), 8));
        playerFrames.put("up", splitStrip(getTex("player/walk_up.png"), 7));
        playerFrames.put("left", splitStrip(getTex("player/walk_left.png"), 8));
        playerFrames.put("right", splitStrip(getTex("player/walk_right.png"), 9));
        playerFrames.put("swordLeft", splitStrip(getTex("player/sword_left.png"), 6));
        playerFrames.put("swordRight", splitStrip(getTex("player/sword_right.png"), 6));
        alignPlayerFeet();
    }

    // ---- feet alignment: every walk frame (and every direction) is drawn so the feet touch the same spot ----
    private static final float PLAYER_DRAW_W = 34f, PLAYER_DRAW_H = 46f;
    private final Map<String, float[]> feetShiftY = new HashMap<>(); // per frame: extra y so the feet stay on the ground
    private final Map<String, Float> feetShiftX = new HashMap<>();   // per direction: extra x so the feet stay centred

    private static class FeetInfo {
        float[] gap;   // space (game pixels) between the feet and the bottom edge of the frame
        float idleX;   // x of the feet centre in the standing frame (game pixels)
    }

    /** Reads the strip's pixels and finds the lowest opaque row (the feet) of every frame. */
    private FeetInfo measureFeet(String path, int frames, int idleFrame) {
        Texture tex = getTex(path);
        TextureData td = tex.getTextureData();
        if (!td.isPrepared()) td.prepare();
        Pixmap pm = td.consumePixmap();
        int cw = pm.getWidth() / frames, ch = pm.getHeight();
        FeetInfo fi = new FeetInfo();
        fi.gap = new float[frames];
        for (int f = 0; f < frames; f++) {
            int bottom = -1;
            for (int y = ch - 1; y >= 0 && bottom < 0; y--) {
                for (int x = 0; x < cw; x++) {
                    if ((pm.getPixel(f * cw + x, y) & 0xff) != 0) { bottom = y; break; }
                }
            }
            if (bottom < 0) bottom = ch - 1;
            fi.gap[f] = (ch - 1 - bottom) * PLAYER_DRAW_H / ch;
            if (f == idleFrame) {
                int min = cw, max = -1;
                for (int y = Math.max(0, bottom - 5); y <= bottom; y++) {
                    for (int x = 0; x < cw; x++) {
                        if ((pm.getPixel(f * cw + x, y) & 0xff) != 0) { min = Math.min(min, x); max = Math.max(max, x); }
                    }
                }
                fi.idleX = max < 0 ? PLAYER_DRAW_W / 2f : (min + max) / 2f / cw * PLAYER_DRAW_W;
            }
        }
        if (td.disposePixmap()) pm.dispose();
        return fi;
    }

    private void alignPlayerFeet() {
        feetShiftY.clear();
        feetShiftX.clear();
        try {
            FeetInfo down = measureFeet("player/walk_down_game.png", 7, IDLE_FRAME[1]);
            float targetGap = down.gap[Math.min(IDLE_FRAME[1], down.gap.length - 1)];
            float targetX = down.idleX;
            String[] keys = {"up", "down", "left", "right"};
            String[] files = {"player/walk_up.png", "player/walk_down_game.png", "player/walk_left.png", "player/walk_right.png"};
            int[] frames = {7, 7, 8, 9};
            for (int i = 0; i < keys.length; i++) {
                FeetInfo fi = measureFeet(files[i], frames[i], IDLE_FRAME[i]);
                float[] sy = new float[fi.gap.length];
                for (int f = 0; f < sy.length; f++) sy[f] = targetGap - fi.gap[f];
                feetShiftY.put(keys[i], sy);
                feetShiftX.put(keys[i], targetX - fi.idleX);
            }
        } catch (Exception ex) {
            feetShiftY.clear(); // if anything goes wrong, draw like before
            feetShiftX.clear();
        }
    }

    private TextureRegion[] getEnemyStrip(String type, String state) {
        String key = type + "_" + state;
        if (enemyAnimCache.containsKey(key)) {
            return enemyAnimCache.get(key);
        }
        Array<TextureAtlas.AtlasRegion> found = enemyAtlas.findRegions(key);
        if (found == null || found.size == 0) {
            enemyAnimCache.put(key, null);
            return null;
        }
        TextureRegion[] regions = found.toArray(TextureRegion.class);
        enemyAnimCache.put(key, regions);
        return regions;
    }

    private boolean isSmallType(String type) {
        for (String k : SMALL_KEYS) {
            if (k.equals(type)) return true;
        }
        return false;
    }

    /** Each small creature has one picture sheet: row 1 = walk (4), row 2 = attack (3), row 3 = die (4); frames are 32x32. */
    private TextureRegion[][] smallAnimations(String type) {
        TextureRegion[][] cached = smallAnims.get(type);
        if (cached != null) return cached;
        Texture tex = getTex("enemies/small/" + type + ".png");
        int[] counts = {4, 3, 4};
        TextureRegion[][] out = new TextureRegion[3][];
        for (int row = 0; row < 3; row++) {
            out[row] = new TextureRegion[counts[row]];
            for (int i = 0; i < counts[row]; i++) {
                out[row][i] = new TextureRegion(tex, i * 32, row * 32, 32, 32);
            }
        }
        smallAnims.put(type, out);
        return out;
    }

    private void loadEnemyAnimations(Enemy e) {
        if (isSmallType(e.type)) {
            TextureRegion[][] a = smallAnimations(e.type);
            e.walkR = a[0];
            e.walkL = a[0];   // the faces look at you, so left = right (the draw code mirrors it)
            e.attackR = a[1];
            e.attackL = a[1];
            e.die = a[2];
            return;
        }
        e.walkR = getEnemyStrip(e.type, "walkR");
        e.walkL = getEnemyStrip(e.type, "walkL");
        e.attackR = getEnemyStrip(e.type, "attackR");
        e.attackL = getEnemyStrip(e.type, "attackL");
        e.die = getEnemyStrip(e.type, "die");
        if (e.walkL == null) e.walkL = e.walkR;
        if (e.attackL == null) e.attackL = e.attackR;
    }

    /** Starts (or restarts) the game: the player stands in the first room and only the Tiyanak boss is waiting. */
    private void beginLevel(int n) {
        level = n;
        tutorialBossDefeated = false;
        if (fireballs != null) fireballs.clear();
        enemies.clear();
        for (int i = 0; i < smallSpawned.length; i++) smallSpawned[i] = false;
        for (Door d : doors) {
            d.open = 0f;
            d.opening = false;
        }
        int startTileX = inTutorialMap ? TUTORIAL_PLAYER_START[0] : PLAYER_START[0];
        int startTileY = inTutorialMap ? TUTORIAL_PLAYER_START[1] : PLAYER_START[1];
        int[] playerStart = nearestWalkable(startTileX, startTileY);
        px = playerStart[0] * TILE + 8f;
        py = playerStart[1] * TILE + 8f;

        portalOpen = 0f;
        spawnBoss(level, false);
        spawnRoamers();
        stageBanner = 2.6f;
        gameOver = false;
        updateCamera(true);
    }

    /** Transitions out of the tutorial room into the main dungeon (map/map.json). */
    private void enterMainDungeon() {
        if (!inTutorialMap) return;
        inTutorialMap = false;
        story.dismissGuide();
        zoom = 1.0f;          // the tutorial forces a close-up camera; the main dungeon starts at the normal zoom
        portalOpen = 0f;
        tileAtlas = getTex("map/tiles.png");
        loadMap();
        beginLevel(tutorialBossDefeated ? 1 : 0);
        if (level == WITH_BOSS_STAGE) spawnStageSmalls(level);
    }

    public int getBaseMaxHp() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 150;
        return BASE_HP;
    }

    public int getBaseAtk() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 48;
        if ("Hardcore".equalsIgnoreCase(diff)) return 40;
        return BASE_ATK;
    }

    public int getBaseMatk() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 36;
        if ("Hardcore".equalsIgnoreCase(diff)) return 28;
        return BASE_MATK;
    }

    public float getEnemyHpMultiplier() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 0.80f;
        if ("Hardcore".equalsIgnoreCase(diff)) return 1.45f;
        return 1.15f;
    }

    public float getEnemyDamageMultiplier() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 0.75f;
        if ("Hardcore".equalsIgnoreCase(diff)) return 1.45f;
        return 1.15f;
    }

    public void applyDifficulty(String difficulty) {
        playerMaxHp = getBaseMaxHp();
        playerHp = playerMaxHp;
        playerAtk = getBaseAtk();
        playerMatk = getBaseMatk();

        // Update active enemies with the new difficulty stats
        for (Enemy e : enemies) {
            if (e.dead) continue;
            if (e.boss) {
                float baseHp = BOSS_HP[level];
                float baseDmg = BOSS_DAMAGE[level];
                e.maxHp = baseHp * getEnemyHpMultiplier();
                e.hp = e.maxHp;
                e.damage = baseDmg * getEnemyDamageMultiplier();
            } else {
                float baseHp = e.type.equals("berberoka") ? 55f : (e.type.equals("amalanhig") ? 46f : 38f);
                e.maxHp = baseHp * getEnemyHpMultiplier();
                e.hp = e.maxHp;
                e.damage = 6f * getEnemyDamageMultiplier();
            }
        }
    }

    /** Puts the boss of this stage in its room. withEffect = it fades in (used when the previous boss was beaten). */
    private void spawnBoss(int stage, boolean withEffect) {
        int bx = (inTutorialMap && stage == 0) ? TUTORIAL_BOSS_START[0] : BOSS_SPAWNS[stage][0];
        int by = (inTutorialMap && stage == 0) ? TUTORIAL_BOSS_START[1] : BOSS_SPAWNS[stage][1];
        int[] safe = nearestWalkable(bx, by, 7f);
        Enemy boss = new Enemy(KEYS[stage], safe[0] * TILE + 8f, safe[1] * TILE + 8f);
        boss.boss = true;
        boss.name = TYPES[stage];
        boss.maxHp = boss.hp = BOSS_HP[stage] * getEnemyHpMultiplier();
        boss.damage = BOSS_DAMAGE[stage] * getEnemyDamageMultiplier();
        boss.size = BOSS_SIZE[stage];
        boss.reach = BOSS_REACH[stage];
        boss.speed = BOSS_SPEED[stage];
        loadEnemyAnimations(boss);
        if (withEffect) {
            boss.appearTime = 1.2f;
            AudioManager.getInstance().playEnemyAlert();
        }
        enemies.add(boss);
    }

    /** Wakes up one small creature at its spot (SMALL_SPAWNS[index]). */
    private void spawnSmall(int index) {
        int[] sp = SMALL_SPAWNS[index];
        smallSpawned[index] = true;
        int[] safe = nearestWalkable(sp[0], sp[1], 7f);
        Enemy e = createSmall(SMALL_KEYS[sp[2]], safe[0] * TILE + 8f, safe[1] * TILE + 8f);
        e.appearTime = 0.5f;
        e.alerted = true;      // they go straight for the player
        e.alertTime = 0.4f;
        enemies.add(e);
    }

    /** A small creature with the usual small-creature stats (used for the wake-up ones and the roaming ones). */
    private Enemy createSmall(String type, float x, float y) {
        Enemy e = new Enemy(type, x, y);
        e.name = type;
        float baseHp = type.equals("berberoka") ? 55f : (type.equals("amalanhig") ? 46f : 38f);
        e.maxHp = e.hp = baseHp * getEnemyHpMultiplier();
        e.damage = 6f * getEnemyDamageMultiplier();
        e.size = 30f;
        e.speed = 1.25f;
        e.reach = 22f;
        loadEnemyAnimations(e);
        return e;
    }

    /** Scatters the roaming small creatures over the map. They are awake from the start and move on their own. */
    private void spawnRoamers() {
        if (inTutorialMap) return;   // the tutorial has no small creatures
        for (int[] r : ROAMERS) {
            int[] safe = nearestWalkable(r[0], r[1], 7f);
            Enemy e = createSmall(SMALL_KEYS[r[2]], safe[0] * TILE + 8f, safe[1] * TILE + 8f);
            e.brain = new SmallEnemyBrain(SmallEnemyBrain.Idle.values()[r[3]], SmallEnemyBrain.Chase.values()[r[4]],
                e.x, e.y, r[5], random.nextLong());
            e.facingLeft = random.nextBoolean();
            enemies.add(e);
        }
    }

    /** Wakes up all small creatures that belong to a boss room at once (the Manananggal's three). */
    private void spawnStageSmalls(int stage) {
        for (int i = 0; i < SMALL_SPAWNS.length; i++) {
            if (SMALL_SPAWNS[i][3] == stage && !smallSpawned[i]) spawnSmall(i);
        }
    }

    private boolean inDoor(float x, float y) {
        for (Door d : doors) {
            if (d.open < 0.96f && x + 6f > d.x && x - 6f < d.x + d.w && y + 3f > d.y && y - 5f < d.y + d.h) {
                return true;
            }
        }
        return false;
    }

    private boolean isPlayerUnderDoor(Door d) {
        return (d.open > 0f || d.opening)
            && px >= d.x - 12f && px <= d.x + d.w + 12f
            && py >= d.y - 14f && py <= d.y + d.h + 8f;
    }

    private void renderDoor(Door d) {
        int idx = Math.min(doorFrames.length - 1, (int) (d.open * (doorFrames.length - 1) + 0.0001f));
        float dw = 56f;
        float dh = dw * (113f / 95f);
        float dx = d.x + TILE - dw / 2f;
        float dyTop = d.y - dh * (18f / 113f);
        if (d.opacity < 0.999f) {
            batch.setColor(1f, 1f, 1f, d.opacity);
        }
        batch.draw(doorFrames[idx], dx, toWorldY(dyTop, dh), dw, dh);
        if (d.opacity < 0.999f) {
            batch.setColor(Color.WHITE);
        }
    }

    private boolean isWalkablePoint(float x, float y) {
        int px = (int) Math.floor(x);
        int py = (int) Math.floor(y);
        int mw = mapWidth * TILE;
        int mh = mapHeight * TILE;
        if (px < 0 || py < 0 || px >= mw || py >= mh) return false;
        if (!walkMask[py * mw + px]) return false;
        return !inDoor(x, y);
    }

    private boolean canStand(float x, float y) {
        return canStand(x, y, 4.5f);
    }

    private boolean canStand(float x, float y, float r) {
        return isWalkablePoint(x - r, y - r)
            && isWalkablePoint(x + r, y - r)
            && isWalkablePoint(x - r, y + r)
            && isWalkablePoint(x + r, y + r);
    }

    private int[] nearestWalkable(int tx, int ty) {
        return nearestWalkable(tx, ty, 4.5f);
    }

    private int[] nearestWalkable(int tx, int ty, float radius) {
        int bestX = tx, bestY = ty;
        double best = Double.MAX_VALUE;
        int minX = Math.max(0, tx - 12);
        int maxX = Math.min(mapWidth - 1, tx + 12);
        int minY = Math.max(0, ty - 12);
        int maxY = Math.min(mapHeight - 1, ty + 12);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                float cx = x * TILE + 8f;
                float cy = y * TILE + 8f;
                if (canStand(cx, cy, radius)) {
                    double d = (x - tx) * (double) (x - tx) + (y - ty) * (double) (y - ty);
                    if (d < best) {
                        best = d;
                        bestX = x;
                        bestY = y;
                    }
                }
            }
        }
        return new int[]{bestX, bestY};
    }

    /** The part of the map the camera may show (top-down pixels): minX, minY, maxX, maxY. The tutorial hides the black border around its rooms. */
    private float[] cameraBounds() {
        if (inTutorialMap) {
            return new float[]{3f * TILE, 2f * TILE, 24f * TILE, 42f * TILE};   // both rooms' walls, nothing outside them
        }
        return new float[]{0f, 0f, mapWidth * TILE, mapHeight * TILE};
    }

    /** Smallest zoom at which the camera view fits inside the bounds (the tutorial never zooms out past this; 0 = no limit). */
    private float fitZoom() {
        if (!inTutorialMap) return 0f;
        float[] b = cameraBounds();
        return Math.max(worldViewport.getWorldWidth() / (b[2] - b[0]), worldViewport.getWorldHeight() / (b[3] - b[1]));
    }

    private void setZoom(float value) {
        float fit = fitZoom();
        zoom = Math.max(Math.max(0.65f, fit), Math.min(Math.max(2.25f, fit * 1.6f), value));
        updateCamera(false);
    }

    private void updateCamera(boolean snap) {
        float fit = fitZoom();
        if (zoom < fit) zoom = fit;     // tutorial: full close-up, the black outside of the map is never visible
        float[] b = cameraBounds();
        float visibleW = worldViewport.getWorldWidth() / zoom;
        float visibleH = worldViewport.getWorldHeight() / zoom;
        float targetX = px - visibleW / 2f;
        float targetY = py - visibleH / 2f;
        targetX = Math.max(b[0], Math.min(Math.max(b[0], b[2] - visibleW), targetX));
        targetY = Math.max(b[1], Math.min(Math.max(b[1], b[3] - visibleH), targetY));
        if (snap) {
            cameraX = targetX;
            cameraY = targetY;
        } else {
            cameraX += (targetX - cameraX) * 0.22f;
            cameraY += (targetY - cameraY) * 0.22f;
        }
        worldCam.zoom = 1f / zoom;
        worldCam.position.set(cameraX + visibleW / 2f, worldHeight - (cameraY + visibleH / 2f), 0f);
        worldCam.update();
    }

    private float toWorldY(float topY, float h) {
        return worldHeight - topY - h;
    }

    private void updateGame(float dt) {
        // Any early return (dialogue, level-up window, inventory, pause) must not leave the walk cycle running.
        playerMoving = false;
        playerIdleTime += dt;
        if (gameOver || gameWon) {
            if (Gdx.input.isKeyJustPressed(Keys.ESCAPE)) {
                openPauseMenu();
                return;
            }
            if (Gdx.input.isKeyJustPressed(Keys.R)) {
                playerMaxHp = getBaseMaxHp();
                playerHp = playerMaxHp;
                playerAtk = getBaseAtk();
                playerMatk = getBaseMatk();
                playerMp = playerMaxMp;
                fireCooldown = 0f;
                story.stats.level = 1;
                story.stats.xp = 0;
                knownLevel = 1;
                story.state.coins = story.state.rewardClaimed ? QuestState.STARTER_REWARD : 0;   // story progress is kept
                pendingLevelUps = 0;
                levelUpWindow.close();
                floatTexts.clear();
                fireballs.clear();
                gameWon = false;
                gameOver = false;
                gameOverSoundPlayed = false;
                victorySoundPlayed = false;
                lowHpSfxCooldown = 0f;
                AudioManager.getInstance().playMusic("audio/bgm_battle.wav", true, 0.65f);
                beginLevel(0);
            }
            return;
        }

        // story flow: intro dialogue, quest panel, scroll / shop trip. The level-up window counts as an open window.
        story.startIntroOnce();
        story.setDeathScenePlaying(anyEnemyDying());   // Norsh's goodbye waits until the death animation is over
        story.update(dt, inventory.isOpen() || levelUpWindow.isOpen(), px, py);
        pesos = story.state.coins;
        syncLevelUps();   // quest rewards give XP too

        // LEVEL UP! window: let the star burst play for ~0.65s first, then freeze and open cards
        if (levelUpDelay > 0f) {
            levelUpDelay -= dt;
            buttons.pollSword();
            buttons.pollFire();
            return;
        }

        if (pendingLevelUps > 0 && !levelUpWindow.isOpen() && !story.blocksGame()) {
            levelUpWindow.open(story.stats.level - pendingLevelUps + 1, playerAtk, playerMatk, playerMaxHp, pendingLevelUps - 1);
        }
        if (levelUpWindow.isOpen()) {
            buttons.pollSword();   // throw away taps made on the buttons meanwhile
            buttons.pollFire();
            LevelUpWindow.Choice choice = levelUpWindow.update(hudViewport, dt);
            if (choice != null) applyLevelUpChoice(choice);
            return;
        }
        if (cardUnlockModal.isOpen()) {
            buttons.pollSword();
            buttons.pollFire();
            cardUnlockModal.update(dt);
            return;
        }

        boolean inventoryWasOpen = inventory.isOpen();
        if (Gdx.input.isKeyJustPressed(Keys.H)) infoPanel.toggleHidden();
        if (!story.blocksGame()) inventory.update(hudViewport);  // I / tap the bag opens it; ESC closes it (not during a dialogue, the quest panel or the shop)
        if (Gdx.input.isKeyJustPressed(Keys.ESCAPE) && !inventoryWasOpen && !story.escapeUsed()) {   // ESC may just have closed the quest panel / shop
            openPauseMenu();
            return;
        }
        if (Gdx.input.isKeyJustPressed(Keys.EQUALS) || Gdx.input.isKeyJustPressed(Keys.PLUS)
            || Gdx.input.isKeyJustPressed(Keys.NUMPAD_ADD)) {
            setZoom(zoom * 1.12f);
        }
        if (Gdx.input.isKeyJustPressed(Keys.MINUS) || Gdx.input.isKeyJustPressed(Keys.NUMPAD_SUBTRACT)) {
            setZoom(zoom / 1.12f);
        }

        if (story.blocksGame() || inventory.isOpen()) { // pause gameplay while story UI or inventory panel is open
            buttons.pollSword();   // throw away taps made on the buttons meanwhile
            buttons.pollFire();
            advanceDeathScenes(dt);      // a dying enemy finishes its death animation even while a dialogue is open
            settleDeaths();
            tickTutorial(dt, 0f, 0f, false, false, false);   // the "open your bag" step is done here
            return;
        }
        if (story.blocksGame()) { // a dialogue, the quest panel, the shop or the teleport is on screen: the world waits
            buttons.pollSword();
            buttons.pollFire();
            return;
        }

        if (stageBanner > 0f) stageBanner = Math.max(0f, stageBanner - dt);
        for (int i = floatTexts.size() - 1; i >= 0; i--) {
            FloatText ft = floatTexts.get(i);
            ft.time += dt;
            if (ft.time > 1.4f) floatTexts.remove(i);
        }
        if (playerHurtTime > 0f) playerHurtTime = Math.max(0f, playerHurtTime - dt);
        if (lowHpSfxCooldown > 0f) lowHpSfxCooldown = Math.max(0f, lowHpSfxCooldown - dt);
        if (attackCooldown > 0f) attackCooldown = Math.max(0f, attackCooldown - dt);
        if (playerAttackTime > 0f) {
            playerAttackTime = Math.max(0f, playerAttackTime - dt);
            if (playerAttackTime <= 0f && swingPending) { // one full swing is enough for the sword practice
                swingPending = false;
                story.markAttacked();
            }
        }
        if (trapDamageCooldown > 0f) trapDamageCooldown = Math.max(0f, trapDamageCooldown - dt);

        DungeonBound.ControlScheme scheme = DungeonBound.getControlSchemePref();
        boolean up = false, down = false, left = false, right = false;
        if (scheme == DungeonBound.ControlScheme.WASD) {
            up = Gdx.input.isKeyPressed(Keys.W);
            down = Gdx.input.isKeyPressed(Keys.S);
            left = Gdx.input.isKeyPressed(Keys.A);
            right = Gdx.input.isKeyPressed(Keys.D);
        } else if (scheme == DungeonBound.ControlScheme.ARROWS) {
            up = Gdx.input.isKeyPressed(Keys.UP);
            down = Gdx.input.isKeyPressed(Keys.DOWN);
            left = Gdx.input.isKeyPressed(Keys.LEFT);
            right = Gdx.input.isKeyPressed(Keys.RIGHT);
        }

        float dx = (right ? 1f : 0f) - (left ? 1f : 0f);
        float dy = (down ? 1f : 0f) - (up ? 1f : 0f);
        if (scheme == DungeonBound.ControlScheme.TOUCH) {
            Vector2 stick = joystick.update(hudViewport);
            dx += stick.x;
            dy -= stick.y; // the joystick's y points up, the dungeon's y points down
        }
        float len = (float) Math.hypot(dx, dy);
        if (len > 0f) {
            story.markMoved();
            dx /= len;
            dy /= len;
            aimX = dx; // fireballs fly where the player last walked
            aimY = dy;
            if (Math.abs(dx) > Math.abs(dy)) {
                facing = dx < 0f ? 2 : 3;
            } else {
                facing = dy < 0f ? 0 : 1;
            }
        }

        // Walk animation and footsteps follow the feet, not the key: pushing a wall keeps the sprite calm.
        float oldPx = px, oldPy = py;
        float speed = 2.35f * 60f * dt;
        movePlayer(dx * speed, dy * speed);
        playerMoving = Math.abs(px - oldPx) > 0.001f || Math.abs(py - oldPy) > 0.001f;

        if (playerMoving) {
            playerAnimTime += dt;
            playerIdleTime = 0f;
            // Footstep SFX every FOOTSTEP_INTERVAL seconds while actually moving
            footstepTimer -= dt;
            if (footstepTimer <= 0f) {
                AudioManager.getInstance().playFootstep();
                footstepTimer = FOOTSTEP_INTERVAL;
            }
        } else {
            footstepTimer = 0f; // reset so the next step fires immediately
        }

        int playerTileX = (int) Math.floor(px / TILE);
        int playerTileY = (int) Math.floor(py / TILE);
        long playerTileKey = (((long) playerTileY) << 32) | (playerTileX & 0xffffffffL);
        if (trapTiles.contains(playerTileKey) && trapDamageCooldown <= 0f) {
            trapDamageCooldown = 48f / 60f;
            hurtPlayer(8f);
        }

        boolean swordPressed = false;
        boolean firePressed = false;
         scheme = DungeonBound.getControlSchemePref();
        if (scheme == DungeonBound.ControlScheme.WASD) {
            swordPressed = Gdx.input.isKeyPressed(Keys.SPACE) | buttons.pollSword();
            firePressed = Gdx.input.isKeyJustPressed(Keys.F) | buttons.pollFire();
        } else if (scheme == DungeonBound.ControlScheme.ARROWS) {
            swordPressed = Gdx.input.isButtonJustPressed(com.badlogic.gdx.Input.Buttons.LEFT) | buttons.pollSword();
            firePressed = (Gdx.input.isButtonJustPressed(com.badlogic.gdx.Input.Buttons.RIGHT) || Gdx.input.isKeyJustPressed(Keys.F)) | buttons.pollFire();
        } else {
            swordPressed = buttons.pollSword();
            firePressed = buttons.pollFire();
        }
        boolean swung = false, cast = false, openedDoor = false;   // told to the tutorial at the end of the frame

        if (swordPressed && attackCooldown <= 0f) {
            swingPending = true;
            attackCooldown = 28f / 60f;
            swung = true;
            playerAttackTime = 0.42f;
            AudioManager.getInstance().playSwordSwing();
            for (Enemy e : enemies) {
                if (!e.dead && !e.dying && !e.isAppearing() && Math.hypot(e.x - px, e.y - py) < 57.0 + (e.boss ? 20.0 : 0.0)) {
                    damageEnemy(e, playerAtk);
                }
            }
        }

        // fireball: costs MP, then has a short cooldown
        if (fireCooldown > 0f) fireCooldown = Math.max(0f, fireCooldown - dt);
        playerMp = Math.min(playerMaxMp, playerMp + MP_REGEN * dt);
        if (firePressed && fireCooldown <= 0f && playerMp >= FIRE_MP_COST) {
            story.markFired();
            playerMp -= FIRE_MP_COST;
            cast = true;
            fireCooldown = FIRE_COOLDOWN;
            fireballs.shoot(px, py, aimX, aimY);
        }
        fireballs.update(dt, fireWorld);

        // doors: press E, or tap the OPEN DOOR button that shows up when a closed door is near
        Door nearest = null;
        double best = DOOR_RANGE;
        for (Door d : doors) {
            double dist = Math.hypot(d.x + d.w / 2f - px, d.y + d.h / 2f - py);
            if (dist < best && !d.opening && d.open < 1f) {
                best = dist;
                nearest = d;
            }
        }
        promptDoor = nearest;
        boolean openPressed = Gdx.input.isKeyJustPressed(Keys.E);
        if (nearest != null && Gdx.input.justTouched()) {
            Vector2 tap = hudViewport.unproject(touchTmp.set(Gdx.input.getX(), Gdx.input.getY()));
            if (doorButton.contains(tap.x, tap.y)) openPressed = true;
        }
        if (openPressed && nearest != null) {
            openedDoor = true;
            nearest.opening = true;
            if (nearest == tutorialConnectDoor) story.markDoorOpened();
            AudioManager.getInstance().playDoorOpen();
        }

        for (Door d : doors) {
            if (d.opening) {
                d.open = Math.min(1f, d.open + dt / 0.78f);
            }
            // Door opacity: lower opacity when entering (like in standard dungeon/RPG games)
            boolean nearDoorway = px >= d.x - 12f && px <= d.x + d.w + 12f
                && py >= d.y - 16f && py <= d.y + d.h + 20f;
            boolean entering = (d.open > 0f || d.opening) && nearDoorway;
            float targetOpacity = entering ? 0.35f : 1.0f;
            d.opacity += (targetOpacity - d.opacity) * Math.min(1f, dt * 8f);
        }

        // The exit portal opens once the Tiyanak is down and Norsh has said goodbye; walking into it enters the main dungeon
        if (inTutorialMap) {
            portalAnim += dt;
            if (tutorialBossDefeated && story.isFarewellDone()) {
                if (portalOpen <= 0f) AudioManager.getInstance().playDoorOpen();
                portalOpen = Math.min(1f, portalOpen + dt / 1.2f);
            }
            if (portalOpen >= 1f && Math.hypot(px - PORTAL_X, py - PORTAL_Y) < 14.0) {
                enterMainDungeon();
                return;
            }
        }

        // small creatures wake up when the player comes near their spot (main dungeon only)
        if (!inTutorialMap) {
            for (int i = 0; i < SMALL_SPAWNS.length; i++) {
                if (smallSpawned[i] || SMALL_SPAWNS[i][3] == WITH_BOSS_STAGE) continue; // those come with their boss
                float sx = SMALL_SPAWNS[i][0] * TILE + 8f;
                float sy = SMALL_SPAWNS[i][1] * TILE + 8f;
                if (Math.hypot(px - sx, py - sy) < SMALL_TRIGGER) spawnSmall(i);
            }
        }

        float enemySpeed = 0.72f * 60f * dt;
        for (Enemy e : enemies) {
            if (e.dead) continue;
            e.animTime += dt;
            if (e.isAppearing()) {
                e.appear += dt;
                continue;
            }
            if (e.hitFlash > 0f) e.hitFlash = Math.max(0f, e.hitFlash - dt);
            if (e.attackCooldown > 0f) e.attackCooldown = Math.max(0f, e.attackCooldown - dt);

            if (e.dying) {
                e.deathTime += dt;
                int dieLen = e.die == null ? 0 : e.die.length;
                if (dieLen == 0 || e.deathTime > Math.max(0.65f, dieLen * 0.075f)) {
                    e.dead = true;
                }
                continue;
            }

            double dist = Math.hypot(px - e.x, py - e.y);
            if (e.brain != null) {      // roaming small creature: it has its own way of moving
                updateRoamer(e, dt, dist);
                continue;
            }
            if (!e.alerted && dist < (e.boss ? 215.0 : 190.0)) {
                e.alerted = true;
                e.alertTime = 2.0f;
                AudioManager.getInstance().playEnemyAlert();
            }
            if (e.alerted && e.alertTime > 0f) {
                e.alertTime = Math.max(0f, e.alertTime - dt);
                e.action = "walk";
                e.facingLeft = px < e.x;
            } else if (e.alerted && dist < (e.boss ? 320.0 : 230.0)) {
                e.facingLeft = px < e.x;
                double attackRange = e.reach;
                if (dist > attackRange) {
                    e.action = "walk";
                    float vx = (px - e.x) / (float) dist;
                    float vy = (py - e.y) / (float) dist;
                    float step = enemySpeed * e.speed;
                    float nx = e.x + vx * step;
                    float ny = e.y + vy * step;
                    if (canStand(nx, ny, 7f)) {
                        // Full diagonal move is clear
                        e.x = nx;
                        e.y = ny;
                    } else if (canStand(nx, e.y, 7f)) {
                        // Wall-slide: horizontal only
                        e.x = nx;
                    } else if (canStand(e.x, ny, 7f)) {
                        // Wall-slide: vertical only
                        e.y = ny;
                    }
                    // Safety: if enemy somehow drifted into a non-walkable tile, nudge back
                    if (!canStand(e.x, e.y, 6f)) {
                        int[] safe = nearestWalkable((int)(e.x / TILE), (int)(e.y / TILE), 7f);
                        e.x = safe[0] * TILE + 8f;
                        e.y = safe[1] * TILE + 8f;
                    }
                } else {
                    e.action = "attack";
                    hurtPlayer(e);
                }
            } else {
                e.action = "walk";
            }
        }

        settleDeaths();

        tickTutorial(dt, dx, dy, swung, cast, openedDoor);
        updateCamera(false);
    }

    /** Enemies that are dying keep playing their death animation even while a dialogue or window pauses the world. */
    private void advanceDeathScenes(float dt) {
        for (Enemy e : enemies) {
            if (e.dead || !e.dying) continue;
            e.animTime += dt;
            e.deathTime += dt;
            int dieLen = e.die == null ? 0 : e.die.length;
            if (dieLen == 0 || e.deathTime > Math.max(0.65f, dieLen * 0.075f)) e.dead = true;
        }
    }

    private boolean anyEnemyDying() {
        for (Enemy e : enemies) if (e.dying && !e.dead) return true;
        return false;
    }

    /** Removes the enemies whose death scene is over and handles a fallen boss (reward, next boss). */
    private void settleDeaths() {
        boolean bossDown = false;
        for (Enemy e : enemies) {
            if (e.dead && e.boss) bossDown = true;
        }
        enemies.removeIf(e -> e.dead);
        if (bossDown && !gameOver) {
            // reward: some HP back and full MP, then the next boss appears
            playerHp = Math.min(playerMaxHp, playerHp + BOSS_HEAL);
            playerMp = playerMaxMp;
            if (inTutorialMap) {
                tutorialBossDefeated = true;
                AudioManager.getInstance().playLevelUp();
            } else if (level < TYPES.length - 1) {
                level++;
                AudioManager.getInstance().playLevelUp();
                spawnBoss(level, true);
                if (level == WITH_BOSS_STAGE) spawnStageSmalls(level);
                stageBanner = 2.8f;
            } else {
                gameWon = true;
                if (!victorySoundPlayed) {
                    AudioManager.getInstance().playVictory();
                    victorySoundPlayed = true;
                }
            }
        }
    }

    /** Level-ups can come from kills or from quest rewards (both add XP in story.stats): queue the stat-choice window for each. */
    private void syncLevelUps() {
        if (story.stats.level > knownLevel) {
            pendingLevelUps += story.stats.level - knownLevel;
            knownLevel = story.stats.level;
            levelUpDelay = 0.65f; // let the star / sun flourish establish first
        }
    }

    /** Feeds the interactive tutorial. It starts only after the intro dialogue, and TAB skips it. */
    private void tickTutorial(float dt, float dirX, float dirY, boolean attacked, boolean castFire, boolean doorOpened) {
        if (inTutorialMap) {                       // Norsh's script already teaches every step in order; the key prompts would repeat it
            if (tutorial.isActive()) tutorial.skip();
            return;
        }
        if (!story.isIntroDone()) return;
        tutorial.update(dt, dirX, dirY, attacked, castFire, inventory.isOpen(), doorOpened, story.nearGuide(px, py));
    }

    /** The player's move for this frame. If a one-tile passage is just a few pixels to the side, it slides in. */
    private void movePlayer(float mx, float my) {
        if (mx != 0f) {
            if (canStand(px + mx, py)) px += mx;
            else if (my == 0f) py += DoorwayAssist.slide(standCheck, px, py, mx, 0f);
        }
        if (my != 0f) {
            if (canStand(px, py + my)) py += my;
            else if (mx == 0f) px += DoorwayAssist.slide(standCheck, px, py, 0f, my);
        }
    }

    /** An enemy that is close enough hits the player (once per attack cooldown). */
    private void hurtPlayer(Enemy e) {
        if (e.attackCooldown > 0f) return;
        playerHp -= e.damage;
        e.attackCooldown = 58f / 60f;
        playerHurtTime = 12f / 60f;
        AudioManager.getInstance().playPlayerHurt();
        if (playerHp <= 0f) {
            playerHp = 0f;
            gameOver = true;
            if (!gameOverSoundPlayed) {
                AudioManager.getInstance().playGameOver();
                gameOverSoundPlayed = true;
            }
        }
    }

    /** One frame of a roaming small creature: it patrols / wanders / circles until it notices you, then chases in its own style. */
    private void updateRoamer(Enemy e, float dt, double dist) {
        SmallEnemyBrain brain = e.brain;
        if (!e.alerted && dist < ROAM_AGGRO) {
            e.alerted = true;
            e.alertTime = 0.5f;
            AudioManager.getInstance().playEnemyAlert();
        } else if (e.alerted && dist > ROAM_LEASH) {   // you got away: it goes back to its own business
            e.alerted = false;
            e.alertTime = 0f;
            brain.calm();
        }
        e.warn = false;
        float speed = 0.72f * 60f * e.speed;           // pixels per second (same pace as the other enemies)

        if (e.alerted && e.alertTime > 0f) {           // the "!" moment: it has seen you
            e.alertTime = Math.max(0f, e.alertTime - dt);
            e.action = "walk";
            e.facingLeft = px < e.x;
        } else if (e.alerted) {
            e.facingLeft = px < e.x;
            if (dist > e.reach) {
                e.action = "walk";
                brain.chase(dt, e.x, e.y, px, py, (float) dist, speed);
                e.warn = brain.isWindingUp();
                moveRoamer(e);
            } else {
                e.action = "attack";
                hurtPlayer(e);
            }
        } else {
            e.action = "walk";
            brain.idle(dt, e.x, e.y, speed);
            moveRoamer(e);
            if (brain.moveX < -0.01f) e.facingLeft = true;
            else if (brain.moveX > 0.01f) e.facingLeft = false;
        }
    }

    /** Moves a roaming creature where its brain wants to go, sliding along walls like the other enemies do. */
    private void moveRoamer(Enemy e) {
        float mx = e.brain.moveX;
        float my = e.brain.moveY;
        if (mx == 0f && my == 0f) return;
        float ox = e.x;
        float oy = e.y;
        float nx = e.x + mx;
        float ny = e.y + my;
        if (canStand(nx, ny, 7f)) {
            e.x = nx;
            e.y = ny;
        } else if (canStand(nx, e.y, 7f)) {
            e.x = nx;
        } else if (canStand(e.x, ny, 7f)) {
            e.y = ny;
        }
        if (e.x == ox && e.y == oy) e.brain.blocked();   // a wall: turn around / pick another way
        if (!canStand(e.x, e.y, 6f)) {                   // safety: never stay inside a wall
            int[] safe = nearestWalkable((int) (e.x / TILE), (int) (e.y / TILE), 7f);
            e.x = safe[0] * TILE + 8f;
            e.y = safe[1] * TILE + 8f;
        }
    }

    /** XP and pesos for defeating this enemy: small creatures 20, Tiyanak 50, Manananggal 70, Tikbalang 100, Kapre 120. */
    private int rewardFor(Enemy e) {
        if (!e.boss) return 20;
        switch (e.type) {
            case "tiyanak": return 50;
            case "manananggal": return 70;
            case "tikbalang": return 100;
            case "kapre": return 120;
            default: return 20;
        }
    }

    private void giveReward(Enemy e) {
        int amount = rewardFor(e);
        story.state.coins += amount;
        pesos = story.state.coins;
        floatTexts.add(new FloatText(e.x, e.y - e.size * 0.9f, "+" + amount + " XP  +\u20B1" + amount));
        story.stats.addXp(amount, "kill");   // level 1 -> 2: 100 XP, 2 -> 3: 150 ... ; the story plays the level-up sound + sun burst
        syncLevelUps();                      // the LEVEL UP! window opens on the next frame
    }

    /** The player picked a stat in the LEVEL UP! window. */
    private void applyLevelUpChoice(LevelUpWindow.Choice choice) {
        String text;
        switch (choice) {
            case PHYSICAL_ATTACK:
                playerAtk += LevelUpWindow.ATK_BONUS;
                text = "+" + LevelUpWindow.ATK_BONUS + " ATK";
                break;
            case MANA_ATTACK:
                playerMatk += LevelUpWindow.MATK_BONUS;
                text = "+" + LevelUpWindow.MATK_BONUS + " MATK";
                break;
            default:
                playerMaxHp += LevelUpWindow.HP_BONUS;
                playerHp = Math.min(playerMaxHp, playerHp + LevelUpWindow.HP_BONUS);   // the new HP is filled in too
                text = "+" + LevelUpWindow.HP_BONUS + " HP";
                break;
        }
        pendingLevelUps = Math.max(0, pendingLevelUps - 1);
        levelUpWindow.close();   // if more level-ups are waiting, the window opens again next frame
        floatTexts.add(new FloatText(px, py - 36f, text));
        AudioManager.getInstance().playBtnSelect();
    }

    private void hurtPlayer(float dmg) {
        playerHp = Math.max(0f, playerHp - dmg);
        playerHurtTime = 12f / 60f;
        AudioManager.getInstance().playPlayerHurt();
        if (playerHp <= 0f) {
            gameOver = true;
            if (!gameOverSoundPlayed) {
                AudioManager.getInstance().stopMusic();
                AudioManager.getInstance().playGameOver();
                gameOverSoundPlayed = true;
            }
        } else if (playerHp <= 30f && lowHpSfxCooldown <= 0f) {
            AudioManager.getInstance().playLowHp();
            lowHpSfxCooldown = 3.5f;
        }
    }

    /** Hurts an enemy (sword or fireball). When its HP is gone it starts dying. */
    private void damageEnemy(Enemy e, float damage) {
        e.hp -= damage;
        e.hitFlash = 7f / 60f;
        if (e.brain != null && !e.alerted) e.alerted = true;   // roaming creatures fight back when hit
        story.onEnemyHit();
        if (e.hp <= 0f && !e.dying) {
            e.dying = true;
            e.deathTime = 0f;
            e.action = "die";
            // Bosses and the small folklore creatures (balbal, berberoka, amalanhig)
            // all have Bestiary entries; unlock the card the first time each one falls.
            boolean newly = WikiProgress.unlock(e.type);
            if (newly && !inTutorialMap) {
                cardUnlockModal.open(e.type);
            }
            giveReward(e);
            story.onEnemyKilled(e.type);     // quest objectives, Norsh's goodbye after the first Tiyanak, "continue your journey"
            if (e.boss) tutorial.skip();     // the player is past the tutorial now
            AudioManager.getInstance().playEnemyDie();
        } else {
            AudioManager.getInstance().playEnemyHit();
        }
    }

    private void openPauseMenu() {
        if (game instanceof DungeonBound) {
            DungeonBound db = (DungeonBound) game;
            db.setScreen(PauseMenuScreen.create(
                db,
                () -> db.setScreen(this, false),
                () -> { // "Items": back to the game with the inventory open
                    inventory.openPanel();
                    db.setScreen(this, false);
                },
                () -> {
                    story.notifyBestiaryOpened();
                    db.setScreen(new WikiMenuScreen(db, 0, this::openPauseMenu));
                },
                () -> {
                    dispose();
                    db.setScreen(new StartMenuScreen(db));
                }
            ), false);
        } else {
            game.setScreen(new StartMenuScreen(game));
            dispose();
        }
    }

    private TextureRegion getTileRegion(int id) {
        TextureRegion r = tileRegions.get(id);
        if (r != null) return r;
        int sx = (id % 8) * TILE;
        int sy = (id / 8) * TILE;
        if (sx + TILE <= tileAtlas.getWidth() && sy + TILE <= tileAtlas.getHeight()) {
            r = new TextureRegion(tileAtlas, sx, sy, TILE, TILE);
            tileRegions.put(id, r);
            return r;
        }
        return null;
    }

    private TextureRegion getAnimFrame(TextureRegion[] frames, float time, float fps) {
        if (frames == null || frames.length == 0) return null;
        int idx = ((int) (time * fps)) % frames.length;
        return frames[idx];
    }

    private void drawRect(float x, float y, float w, float h, Color color) {
        batch.setColor(color);
        batch.draw(pixelTex, x, y, w, h);
        batch.setColor(Color.WHITE);
    }

    @Override
    public void show() {
        InputMultiplexer input = new InputMultiplexer();
        input.addProcessor(story.input()); // dialogue, quest panel and shop (first, so they get the taps)
        input.addProcessor(buttons); // sword / fireball buttons
        input.addProcessor(new InputAdapter() {
            @Override
            public boolean scrolled(float amountX, float amountY) {
                setZoom(zoom * (amountY < 0f ? 1.12f : 1f / 1.12f));
                return true;
            }
        });
        Gdx.input.setInputProcessor(input);
        if (DungeonBound.consumeGameReset()) {
            story.state.difficulty = DungeonBound.getDifficultyPref();
            playerMaxHp = getBaseMaxHp();
            playerHp = playerMaxHp;
            playerAtk = getBaseAtk();
            playerMatk = getBaseMatk();
            playerMp = playerMaxMp;
            fireCooldown = 0f;
            story.stats.level = 1;
            story.stats.xp = 0;
            knownLevel = 1;
            story.state.coins = 0;
            pesos = 0;
            pendingLevelUps = 0;
            levelUpWindow.close();
            floatTexts.clear();
            fireballs.clear();
            gameWon = false;
            gameOver = false;
            gameOverSoundPlayed = false;
            victorySoundPlayed = false;
            lowHpSfxCooldown = 0f;
            tutorialBossDefeated = false;
            beginLevel(0);
            if (!inTutorialMap && level == WITH_BOSS_STAGE) spawnStageSmalls(level);
        }
        if (DungeonBound.consumeTutorialReplay()) {
            story.replayTutorial();
        } else {
            story.startIntroOnce();
        }
        // Start battle BGM + ambience when entering GameScreen
        AudioManager.getInstance().playMusic("audio/bgm_battle.wav", true, 0.65f);
        AudioManager.getInstance().playAmbience("audio/amb_crickets.wav", true, 0.4f);
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, 1f / 30f);
        AudioManager.getInstance().update(dt);
        updateGame(dt);

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // ---- World pass
        worldViewport.apply();
        batch.setProjectionMatrix(worldCam.combined);
        batch.begin();
        batch.setColor(Color.WHITE);   // scene2d (the story Stage) leaves the batch tinted; the closed quest banner is alpha 0 and made the map vanish

        for (Tile t : drawTiles) {
            TextureRegion r = getTileRegion(t.id);
            if (r != null) {
                batch.draw(r, t.x * TILE, toWorldY(t.y * TILE, TILE), TILE, TILE);
            }
        }

        int[] area = inTutorialMap ? TUTORIAL_AREA : AREAS[level];
        drawRect(area[0] * TILE, toWorldY((area[1] + area[3]) * TILE, 0f),
            area[2] * TILE, area[3] * TILE, new Color(230f / 255f, 180f / 255f, 80f / 255f, 18f / 255f));

        for (Door d : doors) {
            if (!isPlayerUnderDoor(d)) {
                renderDoor(d);
            }
        }

        for (Enemy e : enemies) {
            if (e.dead) continue;
            boolean flip = e.facingLeft;
            TextureRegion[] anim;
            if (e.dying) anim = e.die;
            else if (e.action.equals("attack")) anim = flip ? e.attackL : e.attackR;
            else anim = flip ? e.walkL : e.walkR;

            TextureRegion im = getAnimFrame(anim, e.dying ? e.deathTime : e.animTime, e.dying ? 13f : 11f);
            float size = e.size;
            float fade = e.isAppearing() ? e.appear / e.appearTime : 1f; // fade-in while appearing
            float drawW = size;
            float drawH = size;
            if (im != null) {
                float ratio = (float) im.getRegionWidth() / Math.max(1, im.getRegionHeight());
                drawW = size * Math.max(0.7f, Math.min(1.35f, ratio));
            }
            if (e.hitFlash > 0f && !e.dying) {
                batch.setColor(1f, 0.7f, 0.7f, 1f);
            } else if (fade < 1f) {
                batch.setColor(1f, 1f, 1f, fade);
            }
            float dy = toWorldY(e.y - drawH + 7f, drawH) - (1f - fade) * 10f; // rises up while appearing
            if (im != null) {
                boolean mirror = flip && (anim == e.walkR || anim == e.attackR);
                float dx = e.x - drawW / 2f;
                if (mirror) {
                    batch.draw(im, dx + drawW, dy, -drawW, drawH);
                } else {
                    batch.draw(im, dx, dy, drawW, drawH);
                }
            }
            batch.setColor(Color.WHITE);

            if (!e.dying && !e.isAppearing()) {
                float barW = e.size * (e.boss ? 0.55f : 0.9f);
                float barX = e.x - barW / 2f;
                float barY = dy + drawH + 2f;
                drawRect(barX, barY, barW, 5f, new Color(25f / 255f, 15f / 255f, 15f / 255f, 1f));
                drawRect(barX, barY, barW * Math.max(0f, e.hp / e.maxHp), 5f,
                    new Color(190f / 255f, 45f / 255f, 38f / 255f, 1f));
                if ((e.alerted && e.alertTime > 0f) || e.warn) {
                    smallFont.setColor(new Color(1f, 220f / 255f, 90f / 255f, 1f));
                    smallFont.draw(batch, "!", e.x - 2f, dy + drawH + 17f);
                }
            }
        }

        boolean idle = playerAttackTime <= 0f && !playerMoving;
        TextureRegion[] pAnim = playerAttackTime > 0f
            ? playerFrames.get(facing == 2 ? "swordLeft" : "swordRight")
            : playerFrames.get(WALK_KEY[facing]);
        float pTime = playerAttackTime > 0f ? Math.max(0f, 0.42f - playerAttackTime) : playerAnimTime;
        float pFps = playerAttackTime > 0f ? 14f : 10f;
        TextureRegion pFrame;
        int pIdx = 0;
        float idleShade = 1f; // 1 = normal colour; dips a little while standing still (breathing look, no movement)
        if (idle) {
            TextureRegion[] idleFrames = playerFrames.get(WALK_KEY[facing]);
            pIdx = Math.min(IDLE_FRAME[facing], idleFrames.length - 1);
            pFrame = idleFrames[pIdx];
            idleShade = 1f - 0.10f * (0.5f - 0.5f * (float) Math.cos(playerIdleTime * 2.2f)); // colour breathing, sprite stays still
        } else {
            pFrame = getAnimFrame(pAnim, pTime, pFps);
            if (pAnim != null && pAnim.length > 0) pIdx = ((int) (pTime * pFps)) % pAnim.length;
        }
        float feetOffX = 0f, feetOffY = 0f; // keeps the feet planted on the same spot in every frame
        if (playerAttackTime <= 0f) {
            float[] sy = feetShiftY.get(WALK_KEY[facing]);
            Float sx = feetShiftX.get(WALK_KEY[facing]);
            if (sy != null && pIdx < sy.length) feetOffY = sy[pIdx];
            if (sx != null) feetOffX = sx;
        }
        float pw = playerAttackTime > 0f ? 50f : 34f;
        float ph = playerAttackTime > 0f ? 50f : 46f;
        story.renderWorldBehindPlayer(batch, worldHeight, px, py);    // level-up sun, BEHIND the player
        if (pFrame != null) {
            if (playerHurtTime > 0f) batch.setColor(1f, 0.55f, 0.55f, 1f);
            else if (idleShade < 1f) batch.setColor(idleShade, idleShade, idleShade, 1f);
            batch.draw(pFrame, px - pw / 2f + feetOffX, toWorldY(py - ph + 7f, ph) + feetOffY, pw, ph);
            batch.setColor(Color.WHITE);
        }

        for (Door d : doors) {
            if (isPlayerUnderDoor(d)) {
                renderDoor(d);
            }
        }

        for (FloatText ft : floatTexts) {
            float a = Math.max(0f, 1f - ft.time / 1.4f);
            HudStyle.setPx(uiFont, 12f);
            HudStyle.drawCentered(batch, uiFont, ft.text, ft.x, worldHeight - ft.y + ft.time * 22f,
                new Color(1f, 0.86f, 0.40f, a));
        }

        fireballs.render(batch, worldHeight);

        TextureRegion[] downFrames = playerFrames.get("down");
        TextureRegion flashFrame = pFrame != null ? pFrame
            : (downFrames != null && downFrames.length > 0 ? downFrames[0] : null);
        // Norsh, "talk" prompt and the level-up flash on the player (called ONCE: it used to be called twice)
        story.renderWorld(batch, worldHeight, flashFrame, smallFont, px, py, level, pw, ph);

        batch.end();

        if (inTutorialMap && portalOpen > 0f) drawPortal();

        // interactive tutorial in the world: key-cap above the player, arrow on Norsh / the door
        if (story.isIntroDone() && !story.blocksGame() && tutorial.isActive()) {
            shape.setProjectionMatrix(worldCam.combined);
            tutorial.renderWorldPrompt(shape, batch, uiFont, px, worldHeight - py + 52f);
            if (tutorial.wantsGuideMarker() && story.getGuideX() >= 0f) {
                tutorial.renderMarker(shape, story.getGuideX(), worldHeight - story.getGuideY() + 72f);
            } else if (tutorial.wantsDoorMarker()) {
                Door target = null;   // the closed door nearest to the current boss room
                double bestD = Double.MAX_VALUE;
                float roomX = (AREAS[level][0] + AREAS[level][2] / 2f) * TILE;
                float roomY = (AREAS[level][1] + AREAS[level][3] / 2f) * TILE;
                for (Door d : doors) {
                    if (d.open >= 1f) continue;
                    double dd = Math.hypot(d.x + d.w / 2f - roomX, d.y + d.h / 2f - roomY);
                    if (dd < bestD) { bestD = dd; target = d; }
                }
                if (target != null) tutorial.renderMarker(shape, target.x + target.w / 2f, worldHeight - target.y + 14f);
            }
        }

        // ---- HUD pass
        hudViewport.apply();
        batch.setProjectionMatrix(hudCam.combined);
        shape.setProjectionMatrix(hudCam.combined);
        float hw = hudViewport.getWorldWidth();
        float hh = hudViewport.getWorldHeight();

        if (!inTutorialMap) {
            boolean bossAwake = false;
            for (Enemy e : enemies) {
                if (!e.boss || e.dead || e.isAppearing()) continue;
                if (e.alerted || Math.hypot(px - e.x, py - e.y) <= 330.0) {
                    bossAwake = true;
                    break;
                }
            }
            int remaining = 0;
            for (Enemy e : enemies) {
                if (!e.dead && !e.dying) remaining++;
            }
            String currentBoss = level < TYPES.length ? TYPES[level] : "Boss";
            String bKey = level < KEYS.length ? KEYS[level] : "tiyanak";
            TextureRegion bossPortrait = enemyAtlas != null ? enemyAtlas.findRegion(bKey + "_walkL") : null;
            if (bossPortrait == null && enemyAtlas != null) {
                bossPortrait = enemyAtlas.findRegion(bKey + "_walkR");
            }
            infoPanel.update(delta, bossAwake, hw, hh);
            infoPanel.render(shape, batch, hudFont, smallFont, currentBoss, bossPortrait, playerAtk, playerMatk, remaining);
        }

        if (DungeonBound.getControlSchemePref() == DungeonBound.ControlScheme.TOUCH) {
            joystick.render(shape);                                              // bottom left
            buttons.render(shape, batch, attackCooldown > 0f, fireCooldown / FIRE_COOLDOWN); // bottom right
        }
        playerHud.render(shape, batch, portrait, Math.round(playerHp), playerMaxHp,
            Math.round(playerMp), Math.round(playerMaxMp), story.state.coins,
            story.stats.level, story.stats.xp, story.stats.xpToNext(), story.state.difficulty);      // upper left
        inventory.render(shape, batch, hw, hh);                              // bag icon below the profile
        story.renderHud(shape, batch, uiFont);

        batch.begin();
        drawOverlays();    // level banner, game over / win screen
        batch.end();

        if (story.isIntroDone() && !story.blocksGame()) tutorial.render(shape, batch, uiFont, hudViewport);   // step banner (top centre)
        story.renderStage();                                                 // dialogue, quest panel, shop, teleport
        batch.setColor(Color.WHITE);                                         // undo the tint scene2d leaves behind

        levelUpWindow.render(shape, batch);                                  // LEVEL UP! window, on top of everything
        cardUnlockModal.render(shape, batch, titleFont, hudFont, hw, hh);    // Creature card unlock visual modal on top
    }

    /** The tutorial's exit: a swirling portal, drawn with shapes (no sprite needed). It grows while it opens. */
    private void drawPortal() {
        float cx = PORTAL_X, cy = worldHeight - PORTAL_Y;
        float o = portalOpen, t = portalAnim;
        float rw = 15f * o, rh = 21f * o;
        shape.setProjectionMatrix(worldCam.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        for (int i = 4; i >= 1; i--) {                                   // soft glow
            float g = 1f + i * 0.22f;
            shape.setColor(0.45f, 0.30f, 1f, 0.10f * o);
            shape.ellipse(cx - rw * g, cy - rh * g, 2f * rw * g, 2f * rh * g);
        }
        shape.setColor(0.35f, 0.55f, 1f, 0.95f * o);                      // rim
        shape.ellipse(cx - rw, cy - rh, 2f * rw, 2f * rh);
        shape.setColor(0.08f, 0.03f, 0.22f, 1f * o);                      // dark middle
        shape.ellipse(cx - rw * 0.8f, cy - rh * 0.8f, 1.6f * rw, 1.6f * rh);
        for (int i = 0; i < 12; i++) {                                   // spiralling sparks
            float f = (i / 12f + t * 0.35f) % 1f;
            float a = t * 2.4f + i * 0.9f;
            float r = 1f - f;
            shape.setColor(0.75f, 0.85f, 1f, (0.25f + 0.75f * f) * o);
            shape.circle(cx + (float) Math.cos(a) * rw * 0.75f * r, cy + (float) Math.sin(a) * rh * 0.75f * r, 1.4f + 1.2f * f);
        }
        float pulse = 0.8f + 0.2f * (float) Math.sin(t * 5f);
        shape.setColor(1f, 1f, 1f, 0.85f * o);                            // bright core
        shape.ellipse(cx - 3.5f * pulse * o, cy - 5f * pulse * o, 7f * pulse * o, 10f * pulse * o);
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private void drawOverlays() {
        float hh = hudViewport.getWorldHeight();
        float hw = hudViewport.getWorldWidth();

        if (promptDoor != null && !inventory.isOpen() && !gameOver && !gameWon && !story.blocksGame()) {
            drawRect(doorButton.x - 2f, doorButton.y - 2f, doorButton.width + 4f, doorButton.height + 4f,
                new Color(0.98f, 0.78f, 0.25f, 1f));
            drawRect(doorButton.x, doorButton.y, doorButton.width, doorButton.height, new Color(0.25f, 0.16f, 0.12f, 1f));
            String label = "OPEN DOOR  (E)";
            hudFont.setColor(new Color(1f, 0.89f, 0.63f, 1f));
            layout.setText(hudFont, label);
            hudFont.draw(batch, label, doorButton.x + (doorButton.width - layout.width) / 2f,
                doorButton.y + (doorButton.height + layout.height) / 2f);
        }

        // boss health bar (top centre) once the boss is awake or close
        for (Enemy e : enemies) {
            if (!e.boss || e.dead || e.isAppearing()) continue;
            if (!e.alerted && Math.hypot(px - e.x, py - e.y) > 330.0) continue;
            float bw = 380f;
            float bx = (hw - bw) / 2f;
            float by = hh - 44f;
            drawRect(bx - 3f, by - 3f, bw + 6f, 20f, new Color(0f, 0f, 0f, 200f / 255f));
            drawRect(bx, by, bw * Math.max(0f, e.hp / e.maxHp), 14f, new Color(190f / 255f, 45f / 255f, 38f / 255f, 1f));
            String bossName = e.name.toUpperCase(Locale.ROOT);
            hudFont.setColor(new Color(1f, 222f / 255f, 160f / 255f, 1f));
            layout.setText(hudFont, bossName);
            hudFont.draw(batch, bossName, (hw - layout.width) / 2f, hh - 10f);
        }

        if (stageBanner > 0f) {
            drawRect(hw / 2f - 170f, hh - 118f, 340f, 56f, new Color(0f, 0f, 0f, 175f / 255f));
            String bMsg = "BOSS " + (level + 1) + " — " + TYPES[level].toUpperCase(Locale.ROOT);
            bannerFont.setColor(new Color(1f, 222f / 255f, 160f / 255f, 1f));
            layout.setText(bannerFont, bMsg);
            bannerFont.draw(batch, bMsg, (hw - layout.width) / 2f, hh - 78f);
        }

        if (gameOver || gameWon) {
            drawRect(0f, 0f, hw, hh, new Color(0f, 0f, 0f, 210f / 255f));
            String msg = gameWon ? "DUNGEON CLEARED" : "YOU HAVE FALLEN";
            titleFont.setColor(Color.WHITE);
            layout.setText(titleFont, msg);
            titleFont.draw(batch, msg, (hw - layout.width) / 2f, hh / 2f + 40f);

            String sub = gameWon
                ? "You defeated all four bosses. Press R to play again."
                : "Press R to restart from the first boss.";
            hudFont.setColor(Color.WHITE);
            layout.setText(hudFont, sub);
            hudFont.draw(batch, sub, (hw - layout.width) / 2f, hh / 2f - 10f);
        }
    }

    @Override
    public void resize(int w, int h) {
        worldViewport.update(w, h, false);
        hudViewport.update(w, h, true);
        float hw = hudViewport.getWorldWidth();
        float hh = hudViewport.getWorldHeight();
        joystick.layout(hh);                                        // bottom left
        // "OPEN DOOR" button: just above the info panel (which is 108 high and centred on the joystick)
        doorButton.set(joystick.getCenterX() + joystick.getRadius() + 18f, joystick.getCenterY() + 54f + 10f, 190f, 40f);
        buttons.layout(hw, hh);                                     // bottom right
        playerHud.layout(hw, hh);                                   // upper left
        infoPanel.layout(hw, hh);                                   // upper right
        levelUpWindow.layout(hw, hh);                               // centre
        inventory.layout(hw, hh, playerHud.getProfileRect());       // icon right below the profile
        story.layout(hw, hh, inventory.getIconRect());              // Quest / Scroll icons sit in the bag's row
        updateCamera(true);
    }

    @Override public void pause() {}
    @Override public void resume() {}

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
    }

    @Override
    public void dispose() {
        if (disposed) return;
        disposed = true;
        if (levelUpWindow != null) {
            levelUpWindow.dispose();
        }
        cardUnlockModal.dispose();
        batch.dispose();
        shape.dispose();
        story.dispose();
        inventory.dispose();
        buttons.dispose();
        fireballs.dispose();
        uiFont.dispose();
        pixelTex.dispose();
        hudFont.dispose();
        smallFont.dispose();
        bannerFont.dispose();
        titleFont.dispose();
        for (Texture t : ownedTextures) {
            t.dispose();
        }
        ownedTextures.clear();
        if (ownedEnemyAtlas != null) {
            ownedEnemyAtlas.dispose();
            ownedEnemyAtlas = null;
        }
        if (assets != null) {
            assets.dispose();
        }
    }
}

package com.dungeonbound.game;

import static com.dungeonbound.game.DialogueRunner.*;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * Runs the whole Chapter 1 tutorial on top of GameScreen:
 *   Guide dialogue -> Quest (NEW badge, unrolling panel, CLAIM) -> Scroll of Black Market -> teleport -> shop -> back,
 * plus XP / level-up. GameScreen only needs the hooks listed in README_INTEGRATION.md.
 * Everything draws on a Stage that uses the HUD viewport, so it lines up with PlayerHud / Inventory.
 */
public class StoryDirector implements PlayerStats.Listener, Disposable {
    public final QuestState state = new QuestState();
    public final PlayerStats stats = new PlayerStats();

    private final Viewport hud;
    private final Stage stage;
    private final BitmapFont stageFont;          // own copy of the HUD font (scale stays 1; Labels scale themselves)
    private final DialogueRunner dialogue;
    private final QuestPanel questPanel;
    private final ShopView shop;
    private final TeleportTransition teleport;
    private final StoryIcons icons;
    private final LevelUpEffect fx;
    private final Sound sfxNotify, sfxLevel, sfxVanish;
    private final Vector2 tmp = new Vector2();

    private static final int KEY_SCROLL = Input.Keys.X;   // Scroll of Black Market (change here if you want another key)
    private static final int KEY_QUEST = Input.Keys.Q;

    private final Texture texNorsh, texPortraitNorsh, texPortraitLeo, texPortraitPlayer;
    private final Speaker norsh, leo, player, system, narrator;   // system = "SYSTEM" box without portrait, narrator = no name tab, no portrait

    private boolean inShop, shopOpened, backFromShop;
    private int shopVisits = 0;
    private boolean introStarted, introDone, escapeUsed;
    private float guideX = -1f, guideY = -1f;    // top-down map coordinates, like px / py in GameScreen

    // Norsh's goodbye (after the first kill): he walks up to the player, glows, then fades out and the Quest System takes over
    private boolean farewellPending, farewellStarted, guideAura, guideLeaving, guideGone;
    private float farewellTimer = 0f, guideT = 0f, guideAlpha = 1f;
    private int areaLevel = 0;                   // dungeonLevel as last seen by renderWorld (for the 2nd quest)

    public StoryDirector(Viewport hudViewport, SpriteBatch batch, Inventory inventory) {
        this.hud = hudViewport;
        stageFont = HudStyle.createFont();
        stage = new Stage(hudViewport, batch);
        state.stats = stats;
        stats.setListener(this);

        sfxNotify = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_notify.wav"));
        sfxLevel = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_levelup.wav"));
        sfxVanish = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_teleport.wav"));             // placeholder for the "magic" sounds
        texNorsh = nearest(new Texture(Gdx.files.internal("ui/story/norsh.png")));                    // Norsh's world sprite (24x38)
        texPortraitNorsh = nearest(new Texture(Gdx.files.internal("ui/story/portraits/norsh.png")));  // placeholder crops of the sprites
        texPortraitLeo = nearest(new Texture(Gdx.files.internal("ui/story/portraits/leo.png")));
        texPortraitPlayer = nearest(new Texture(Gdx.files.internal("ui/story/portraits/player.png")));
        norsh = new Speaker("Norsh", new TextureRegion(texPortraitNorsh));
        leo = new Speaker("Leo", new TextureRegion(texPortraitLeo));
        player = new Speaker(() -> state.named ? state.playerName : "???", new TextureRegion(texPortraitPlayer));
        system = new Speaker("SYSTEM", null);
        narrator = new Speaker("", null);
        dialogue = new DialogueRunner(stageFont, () -> state.playerName);
        dialogue.setPlayer(player);
        questPanel = new QuestPanel(stageFont, state, null);
        shop = new ShopView(stageFont, state, inventory, this::useScroll);
        teleport = new TeleportTransition();
        icons = new StoryIcons();
        fx = new LevelUpEffect();

        // draw order: shop < quest panel < dialogue < teleport
        stage.addActor(shop.root);
        stage.addActor(questPanel.root);
        stage.addActor(dialogue.root);
        stage.addActor(teleport.root);
        buildScript();
    }

    private static Texture nearest(Texture t) { t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest); return t; }

    // ------------------------------------------------------------------ script

    private void buildScript() {
        final Speaker N = norsh, L = leo, P = player, SYS = system, NAR = narrator;
        final DialogueRunner d = dialogue;
        // Markup in the text: {w}wave{/w}  {s}shake{/s}  {y}amber{/}  {r}red{/}  {b}blue{/}  {g}green{/}  {p} extra pause.
        // "Player_Name" becomes the player's name (amber) automatically.

        d.label("intro")
         // ---- Scene 1: awakening (the player's name tab shows "???" until the name is typed) ----
         .line(P, "Anong... nangyari?")
         .line(N, "Kamusta? Nagising ka na rin.")
         .options(                                                    // each answer gets its own reply (all three used to get "Kalma lang")
             opt("Nasaan ako?", N, "Nasa loob ka ng isang Dungeon. Kalma lang, hindi ka nag-iisa."),
             opt("Sino ka?", N, "Hehe, sandali lang, magpapakilala ako."),
             opt("Ahhhh!", N, "Kalma lang, kalma! Hindi ako nangangagat."))
         .line(N, "Ako si {y}Norsh{/}, ang iyong Guide. Tutulungan at gagabayan kita sa Dungeon na ito.")
         // ---- name / nickname ----
         .line(N, "Bago ang lahat... {p}ano nga ba ang pangalan mo?")
         .input(Lang.t("dlg.name_hint"), 12, "Bayani", v -> { state.playerName = v; state.named = true; })
         .line(N, "Player_Name, ha? Ang ganda! Yan ba ang gusto mong itawag ko sa iyo, o may palayaw ka?")
         .options(
             opt("Player_Name na lang"),
             optGoto("May palayaw ako", "nick"),
             optRun("Bayani na lang", () -> state.playerName = "Bayani"))
         .jump("named")
         .label("nick")
         .input(Lang.t("dlg.nick_hint"), 12, "Bayani", v -> state.playerName = v)
         .label("named")
         .line(N, "Sige! Player_Name ang itatawag ko sa iyo.")
         // ---- Scene 2: difficulty + controls ----
         .line(N, "Ngayon, sabihin mo sa akin, Player_Name: gaano ka na kahasa sa paglalaro?")
         .options(
             optRunReply("Baguhan lang ako", () -> state.difficulty = "Beginner", N, "Walang problema! Dahan-dahan lang tayo."),
             optRunReply("Sakto lang ang galing ko", () -> state.difficulty = "Intermediate", N, "Sakto! Madali mong mauunawaan ito."),
             optRunReply("Sanay na sanay na ako!", () -> state.difficulty = "Hardcore", N, "Ooh, ang yabang! Tingnan natin 'yan, hehe."))
         .line(N, "Tutulungan kitang masanay sa mundong ito.")
         .line(P, "(Alahh, natrap ba ako sa laro? Paano na ako makakauwi >o<)")
         .line(N, "Anong controls naman ang nakasanayan mong gamitin?")
         .options(opt("WASD + Space"), opt("Arrow Keys + Mouse"), opt("Touch / Joystick"))
         .line(N, "Noted! Makikita mo ang lahat ng controls sa menu. Pindutin ang {y}ESC{/} para sa pause menu.")
         .label("controls")
         .line(N, "{y}WASD{/} o ang joystick ang gagalaw sa iyo. {y}SPACE{/} (SWORD) ang pang-atake.")
         .line(N, "Pindutin ang {r}F{/} (FIRE) para sa fireball, na gumagamit ng MP. {y}E{/} ang pambukas ng pinto.")
         .line(N, "{y}I{/} ang Bag, {y}Q{/} ang Quest, at {y}X{/} ang Scroll ng Black Market.")
         .line(N, "Ayos ka lang ba, Player_Name? Baka nahihirapan ka na?")
         .options(optGoto("Pwede bang pakiulit?", "controls"), opt("Gets na gets!"), opt("Ayos lang ako."))
         .line(N, "Magaling! Mukhang naiintindihan mo na. Maraming salamat sa pakikinig, Player_Name!")
         // ---- Scene 3: pesos -> QUEST first ----
         .line(N, "Marunong ka na! Ngayon, alam mo ba kung paano mag-ipon ng {y}pesos{/}?")
         .options(                                                    // different reply per answer (all three used to get the same one)
             opt("Para san ang pesos?", N, "Pambili ng armas at gamit sa shop! Ang {y}pesos{/} dito ay nakukuha mo sa mga quest at laban."),
             opt("Syempre, Oo Naman!", N, "Ayos! Pero iba ang pera sa mundong ito. Ang {y}pesos{/} dito ay nakukuha mo sa mga quest at laban."),
             opt("Meron ako nun", N, "Hindi mo magagamit ang pera mo sa mundong ito... Ang {y}pesos{/} dito ay nakukuha mo sa mga quest at laban."))
         .line(P, "Ha? E paano ako makakakuha ng pesos?")
         .line(N, "Diyan papasok ang {y}Quest{/}. Bibigyan kita ng una mong misyon, at may reward kang pesos pagkatapos.")
         .action(() -> {                                              // NEW quest: badge + sound
             state.followedGuide = true; state.exploredDungeon = true;
             state.receiveQuest();
             sfxNotify.play(0.8f);
         })
         .line(N, "Nakikita mo ba yung kumikinang na {r}NEW{/} sa tabi ng bag? Pindutin ang {y}Q{/} o i-click ang icon para buksan ang Quest!")
         .waitUntil(questPanel::isOpen)
         .line(N, "Natapos mo na ang unang dalawa! May reward ka na, pindutin ang {g}Claim{/}.")
         .waitUntil(() -> state.rewardClaimed)
         .line(P, "Ahh, ganito pala gumagana ang Quest!")
         .line(N, "Tama! Tuwing may bagong quest, lalabas ang {r}NEW{/} sa icon. Huwag mong kalimutang tingnan.")
         .options(
             opt("Maraming Salamat talaga sa'yo!", N, "Walang anuman, Player_Name!"),
             opt("Paano ang mechanics nun?", N, "Tapusin mo ang objectives, buksan ang Quest, tapos pindutin ang Claim."),
             opt("Paano ito Makakatulong?", N, "Ang pesos ay pambili ng gamit sa shop. Doon ka kukuha ng pang-laban."))
         // ---- Scene 4: Scroll of Black Market ----
         .line(N, "Ngayong may {y}100 pesos{/} ka na, may ibibigay ako sa iyo.")
         .action(() -> { state.scrollGiven = true; sfxNotify.play(0.8f); })   // icon pops in next to the Quest icon
         .line(SYS, "Natanggap mo ang {b}Scroll of Black Market{/}!")           // (the "binigay" step that was missing in the plan)
         .line(N, "Dadalhin ka ng {b}Scroll of Black Market{/} sa shop. Pindutin ang {y}X{/} (o ang icon sa tabi ng Quest) para buksan ito. Gamitin mo lang kapag kailangan.")
         .line(P, "(Astig naman nito...)")
         .options(
             opt("Anong pakinabangan ng Shop?", N, "Doon ka makakabili ng armas at gamit na pang-laban."),
             opt("Naintindihan ko."),
             opt("Maraming Salamat sa iyong gabay!", N, "Hehe, wala 'yon! Subukan mo na."))
         .line(N, "Sige, subukan mong gamitin ang Scroll of Black Market.")
         .waitUntil(() -> shopOpened)
         // ---- Leo's shop (his box has his portrait; the Buy/Sell panel appears when he is done) ----
         .line(P, "Whoa! Dito pala ako dadalhin ng scroll?!")
         .line(L, "Hehe, may bagong customer! {y}Welcome{/} sa {y}Black Market{/}. Ako si {y}Leo{/}, {s}mura lang{/s} dito!")
         .line(L, "May {y}itak{/} akong ibebenta sa halagang {y}₱100{/}... {p}sakto sa pera mo!")
         .line(L, "Kapag tapos ka na, pindutin mo ang {y}X{/}, ang {y}ESC{/}, o ang Bumalik sa kaliwang-ibaba.")
         .waitUntil(() -> backFromShop)
         // ---- Scene 5: first fight ----
         .line(N, "Welcome back, Player_Name! Sana nakabili ka ng {y}itak{/}, kakailanganin mo iyan.")
         .line(N, "Ngayon, kung ayos ka na sa lahat, handa ka na bang harapin ang mga pagsubok na naghihintay sa iyo?")
         .line(N, "Kailangan mong talunin ang mga {r}mythological creature{/} na iyong makakaharap.")
         .line(P, "(Kakayanin ko ba toh?)")
         .line(N, "Huwag kang mag-alala, sa paglelevel up mo ay malalagpasan mo ito. Gamitin mong gabay ang Quest para malaman kung handa ka na.")
         // the cue before the Tiyanak (it used to jump straight to "Sandali... Ano 'yon?" with no warning)
         .line(NAR, "Biglang may maririnig na kakaibang ingay mula sa hindi kalayuan...")       // TODO sfx: crying baby
         .line(NAR, "{s}Uwaaa... uwaaa...{/s}")
         .line(P, "Sandali... Ano 'yon? May umiiyak na bata?")
         .line(P, "(Baka may iba pa akong kasamahan dito...)")
         .line(NAR, "{s}Hihihihi...{/s}")                                                        // TODO sfx: creepy giggle
         .line(P, "A-Ano 'yon?!")
         .line(N, "Hehe. Mukhang may bisita tayo. Panahon na para makilala mo ang una mong makakaharap na nilalang.")
         .line(P, "{s}AHHHH! Totoong Tiyanak!!{/s}")
         .line(N, "Hehe! Welcome to your first encounter, Player_Name!")
         .line(P, "WELCOME?! Hindi ba dapat tinutulungan mo ako?")
         .line(N, "Huwag kang mag-alala, tuturuan kita. {y}SPACE{/} para sa itak, {r}F{/} para sa fireball. Kaya mo 'yan!")
         .action(() -> introDone = true)
         .stop()
         // ---- press E near Norsh later ----
         .label("hint")
         .line(N, "{y}SPACE{/} ang pang-atake, {r}F{/} ang fireball, {y}E{/} ang pinto, {y}X{/} ang shop. Kaya mo 'yan, Player_Name!")
         .stop()
         // ---- back in the shop later (Leo greets again) ----
         .label("shop_return")
         .line(L, "Balik ka rin, Player_Name! Bili na, {s}mura lang{/s}, hehe.")
         .stop()
         // ---- after the first kill: Wiki card -> Norsh says goodbye -> the Quest System takes over ----
         .label("farewell")
         .line(N, "Napakagaling, Player_Name! Lumalakas ka na!")
         .action(() -> sfxNotify.play(0.8f))
         .line(SYS, "{y}Wiki Card Unlocked{/}")
         .line(P, "Anong tunog 'yon?")
         .line(N, "Sa mundong ito, bawat {r}Mythological Creature{/} na matalo mo ay may katumbas na card. Nandoon ang mahahalagang detalye tungkol sa kanila.")
         .line(N, "Tinatawag itong {y}Bestiary{/}, ang Wiki ng bawat Mythological Creature. Makikita mo ito sa menu screen.")
         .options(
             opt("Astig naman!", N, "Hehe, mas astig kapag kumpleto mo na silang lahat!"),
             opt("Paano nga ulit buksan?", N, "Buksan mo ang menu, tapos piliin ang {y}Bestiary{/}."),
             opt("Marami pa ba akong makakalaban?", N, "Marami! Makikilala mo sila habang ine-explore mo ang Dungeon."))
         .line(P, "Ang dami ko pa palang kailangang matutunan! Buti na lang nandiyan ka, Norsh.")
         .line(N, "Hehe... Player_Name, may kailangan akong sabihin sa iyo.")
         .line(P, "Hmm? Bakit parang seryoso ka?")
         .line(N, "Kailangan ko nang umalis. May isang mahalagang bagay akong kailangang asikasuhin.")
         .line(P, "Ha?! Umalis? Paano naman ako? Hindi ko pa nga alam ang lahat tungkol sa lugar na ito!")
         .line(N, "Alam ko... {p}at pasensya na kung iiwan kita nang ganito.")
         .line(P, "Sandali! Hindi ba ikaw ang Guide ko? Hindi ba trabaho mong samahan ako?")
         .line(N, "May isang bagay kang dapat malaman... {p}{y}I am One with the Quest.{/}")
         .line(P, "One with the Quest? Ano'ng ibig mong sabihin?")
         .line(N, "Bahagi ako ng {y}Quest System{/}. Kahit hindi mo na ako nakikita, magagabayan pa rin kita.")
         .line(P, "Pero hindi iyon pareho! Mas madali sana kung nandito ka...")
         .line(N, "Huwag kang matakot sa mundong ito, Player_Name. Mas malakas ka kaysa sa inaakala mo.")
         .line(P, "Pero... paano kung hindi ko kayanin?")
         .line(N, "Then {y}find a way{/}. {p}I know you can.")
         .action(() -> { guideAura = true; sfxVanish.play(0.5f); })      // magical energy starts to surround Norsh
         .line(P, "Teka! May isa pa akong gustong itanong! Bakit ako napunta rito? Paano ako makakauwi?!")
         .line(N, "Ang sagot... {p}ay nasa dulo ng iyong paglalakbay.")
         .line(P, "Norsh?!")
         .line(N, "Hanggang sa muli, Player_Name.")
         .action(() -> { guideLeaving = true; sfxVanish.play(0.9f); })   // Norsh fades out (the box hides while we wait)
         .waitUntil(() -> guideGone)
         .line(P, "...")
         .line(P, "Hayy... Ni hindi man lang ako nakapagpaalam nang maayos.")
         .action(() -> sfxNotify.play(0.8f))
         .line(SYS, "{b}SYSTEM NOTIFICATION{/}{p}  Quest System: {g}ONLINE{/}")
         .line(SYS, "{y}QUEST SYSTEM ACTIVATED{/}{p}  Guide Connection: {r}Suspended{/}")
         .line(SYS, "Your journey will now continue independently.")
         .line(P, "So... mag-isa na talaga ako?")
         .action(() -> { state.startJourney(); sfxNotify.play(0.8f); })  // NEW badge again
         .line(SYS, "{y}NEW QUEST{/}{p}  A Journey Without a Guide. Pindutin ang {y}Q{/} para makita.")
         .line(P, "Sige, Norsh. Tatapusin ko ang nasimulan natin.")
         .line(NAR, "Mula sa dilim ng pasilyo, may umalingawngaw na malayong ungol...")           // TODO sfx: distant monster growl
         .line(P, "Pero sana... {p}magkita pa tayo ulit.")
         .stop();
    }

    // ------------------------------------------------------------------ hooks for GameScreen

    /** Put this in GameScreen's InputMultiplexer (first). */
    public InputProcessor input() { return stage; }

    /** Call from resize() after inventory.layout(...). bag = inventory.getIconRect(). */
    public void layout(float hw, float hh, Rectangle bag) {
        float s = Math.max(1f, hh / 540f);
        dialogue.layout(hw, hh);
        teleport.layout(hw, hh);
        shop.layout(hw, hh);
        questPanel.layout(bag, s);
        icons.layout(hh, bag);
    }

    /** Where the Guide stands, in GameScreen's top-down map coordinates (tile * TILE + 8). */
    public void setGuide(float x, float y) { guideX = x; guideY = y; }

    /** Starts the intro dialogue the first time only. */
    public void startIntroOnce() {
        if (introStarted) return;
        introStarted = true;
        dialogue.startAt("intro");
    }

    /** True while a dialogue, the quest panel, the shop or the teleport is on screen: GameScreen should pause the world. */
    public boolean blocksGame() { return dialogue.isRunning() || questPanel.isOpen() || inShop || teleport.isBusy(); }

    /** True if ESC was used this frame to close the quest panel / leave the shop (so GameScreen should not open the pause menu). */
    public boolean escapeUsed() { return escapeUsed; }

    /** True once the intro dialogue has finished (the interactive tutorial starts from here). */
    public boolean isIntroDone() { return introDone; }

    /** Where Norsh stands (top-down map coordinates). Negative = he is not in the world (not placed yet, or he left). */
    public float getGuideX() { return guideX; }
    public float getGuideY() { return guideY; }

    public boolean nearGuide(float px, float py) {
        return guideX >= 0f && Math.hypot(px - guideX, py - guideY) < 40.0;
    }

    /** Call every frame at the top of updateGame (before blocksGame()). */
    public void update(float dt, boolean inventoryOpen, float px, float py) {
        escapeUsed = false;
        fx.update(dt);
        icons.update(dt, state);
        stage.act(dt);
        dialogue.update(dt);
        questPanel.update();
        if (inShop) { shop.update(dt); shop.setControlsVisible(!dialogue.isBoxVisible() && !teleport.isBusy()); }

        // 2nd quest: "Explore the next Dungeon Area" is done once the player is past the first area
        if (state.journeyStarted && areaLevel > 0) state.completeJourney(0);

        // Norsh's goodbye: glow, then fade out (runs while the dialogue waits on guideGone)
        guideT += dt;
        if (guideLeaving && !guideGone) {
            guideAlpha = Math.max(0f, guideAlpha - dt / 1.2f);
            if (guideAlpha <= 0f) { guideGone = true; guideX = -1f; }
        }
        // first kill -> after the death animation, Norsh walks up to the player and says goodbye
        if (farewellPending) {
            farewellTimer -= dt;
            if (farewellTimer <= 0f && !dialogue.isRunning() && !inShop && !questPanel.isOpen() && !teleport.isBusy() && !inventoryOpen) {
                farewellPending = false; farewellStarted = true;
                guideX = px + 44f; guideY = py; guideAlpha = 1f;
                dialogue.startAt("farewell");
            }
        }

        boolean free = !inventoryOpen && !dialogue.isBoxVisible() && !teleport.isBusy();
        if (!free) return;

        if (Gdx.input.isKeyJustPressed(KEY_QUEST) && state.questReceived && !inShop) questPanel.toggle();
        if (Gdx.input.isKeyJustPressed(KEY_SCROLL) && state.scrollGiven && !questPanel.isOpen()) useScroll();

        if (Gdx.input.justTouched() && !inShop) {
            Vector2 p = hud.unproject(tmp.set(Gdx.input.getX(), Gdx.input.getY()));
            if (icons.questHit(p) && state.questReceived) questPanel.toggle();
            else if (icons.shopHit(p) && state.scrollGiven && !questPanel.isOpen()) useScroll();
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (questPanel.isOpen()) { questPanel.close(); escapeUsed = true; }
            else if (inShop) { useScroll(); escapeUsed = true; }
        }

        if (introDone && !inShop && !questPanel.isOpen() && !dialogue.isRunning()
                && nearGuide(px, py) && Gdx.input.isKeyJustPressed(Input.Keys.E)) {
            dialogue.startAt("hint");
        }
    }

    /** Scroll icon / P / ESC / "Bumalik": teleport to the shop and back. */
    private void useScroll() {
        if (!state.scrollGiven || teleport.isBusy()) return;
        final boolean toShop = !inShop;
        Vector2 from = icons.shopCenter();
        teleport.play(from.x, from.y,
            () -> {                                   // screen fully covered -> swap scenes
                inShop = toShop;
                questPanel.close();
                if (toShop) shop.show(); else shop.hide();
            },
            () -> {                                   // portal closed -> let the dialogue continue
                if (toShop) {
                    shopOpened = true;
                    if (shopVisits++ > 0 && !dialogue.isRunning()) dialogue.startAt("shop_return");   // Leo greets again
                } else backFromShop = true;
            });
    }

    // ------------------------------------------------------------------ drawing

    /**
     * World pass (batch already begun): Norsh (the Guide), the "E: Talk" prompt and the level-up sun on the player.
     * px / py are GameScreen's player position (top-down). frame = e.g. playerFrames.get("down")[0].
     */
    public void renderWorld(SpriteBatch batch, float worldHeight, TextureRegion frame, BitmapFont tagFont,
                            float px, float py, int dungeonLevel) {
        areaLevel = dungeonLevel;
        if ((dungeonLevel == 0 || farewellStarted) && guideX >= 0f) {   // farewell: in this game the next boss stage starts right when Tiyanak falls, so Norsh must stay visible
            float a = guideAlpha;
            if (guideAura && !guideLeaving) a *= 0.7f + 0.3f * (float) Math.sin(guideT * 14f);        // magical energy: flickers
            float lift = (1f - guideAlpha) * 18f;                                                       // rises a little while fading out
            batch.setColor(1f, 1f, 1f, a);
            batch.draw(texNorsh, guideX - 12f, worldHeight - guideY - 4f + lift, 24f, 38f);   // Norsh's own sprite (1.0x scale)
            batch.setColor(Color.WHITE);
            tagFont.setColor(1f, 0.86f, 0.35f, a);
            tagFont.draw(batch, "Norsh", guideX - 14f, worldHeight - guideY + 42f + lift);
            if (introDone && !dialogue.isRunning() && nearGuide(px, py)) tagFont.draw(batch, Lang.t("npc.talk"), guideX - 22f, worldHeight - guideY + 54f);
            tagFont.setColor(Color.WHITE);
        }
        fx.render(batch, px, worldHeight - py + 16f, 130f);
    }

    /** HUD pass, before the stage: the Quest [Q] and Scroll [X] icons + "LV / XP". */
    public void renderHud(ShapeRenderer shape, SpriteBatch batch, BitmapFont uiFont) {
        icons.render(shape, batch, uiFont, state, stats, questPanel.isOpen());
    }

    /** HUD pass: dialogue, quest panel, shop, teleport (call when the batch is NOT between begin/end). */
    public void renderStage() { stage.draw(); }

    // ------------------------------------------------------------------ combat hooks

    public void onEnemyHit() { stats.onEnemyHit(); }

    public void onEnemyKilled(String enemyType) {
        stats.onEnemyKilled();
        boolean isTiyanak = enemyType == null || "tiyanak".equalsIgnoreCase(enemyType);
        if (isTiyanak) {
            state.completeObjective(2);          // "Win your first fight" (only counts Tiyanak)
            if (introDone && !farewellStarted && !farewellPending) { farewellPending = true; farewellTimer = 1.4f; }
        }
        else if (state.journeyStarted && areaLevel > 0) state.completeJourney(1);                                    // "Continue your journey"
    }

    /** Backwards-compatible overload: defaults to tiyanak. */
    public void onEnemyKilled() { onEnemyKilled("tiyanak"); }

    // ------------------------------------------------------------------ PlayerStats.Listener

    @Override public void onXpGained(int amount, String source) { }

    @Override public void onLevelUp(int newLevel) {
        sfxLevel.play(0.9f);
        fx.start();
    }

    @Override public void dispose() {
        stage.dispose();
        stageFont.dispose();
        dialogue.dispose(); questPanel.dispose(); shop.dispose(); teleport.dispose();
        icons.dispose(); fx.dispose(); sfxNotify.dispose(); sfxLevel.dispose(); sfxVanish.dispose();
        texNorsh.dispose(); texPortraitNorsh.dispose(); texPortraitLeo.dispose(); texPortraitPlayer.dispose();
    }
}

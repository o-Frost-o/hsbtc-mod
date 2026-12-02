package com.hypixel.translation.interception;

import com.hypixel.translation.config.ComponentCategory;
import com.hypixel.translation.config.InterceptionMode;
import com.hypixel.translation.config.ModConfig;
import com.hypixel.translation.core.DialogueDictionary;
import com.hypixel.translation.core.ItemDictionary;
import com.hypixel.translation.core.TokenRecord;
import com.hypixel.translation.core.TranslationCore;
import com.hypixel.translation.core.UntranslatedCaptureQueue;
import com.hypixel.translation.e2e.BaseE2ETest;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@Tag("interception")
@Tag("component")
public class InterceptionTranslatorsTest extends BaseE2ETest {

    @Test
    @DisplayName("Verify TooltipTranslator alt/shift preview toggle and subtitle")
    void testTooltipTranslatorPreviewAndSubtitle() {
        ModConfig config = ModConfig.getInstance();
        config.setEnableAltShiftPreview(true);
        config.setShowEnglishSubtitle(false);

        List<Component> originalTooltip = List.of(
                Component.literal("§dHeroic Hyperion ✪✪✪✪✪"),
                Component.literal("§7Damage: §c+260")
        );

        // When Alt/Shift is NOT down -> Translated
        List<Component> normal = TooltipTranslator.translateItemTooltip(null, originalTooltip, false);
        assertEquals(2, normal.size());
        assertTrue(normal.get(0).getString().contains("英雄") || normal.get(0).getString().contains("亥伯龍"));

        // When Alt/Shift IS down -> Reverts to original English
        List<Component> preview = TooltipTranslator.translateItemTooltip(null, originalTooltip, true);
        assertEquals(2, preview.size());
        assertEquals("§dHeroic Hyperion ✪✪✪✪✪", preview.get(0).getString());
        assertEquals("§7Damage: §c+260", preview.get(1).getString());

        // When showEnglishSubtitle is enabled
        config.setShowEnglishSubtitle(true);
        // Note: passing null stack skips item subtitle, but testing with simulated stack logic
        List<Component> normalSub = TooltipTranslator.translateItemTooltip(null, originalTooltip, false);
        assertNotNull(normalSub);
        config.setShowEnglishSubtitle(false);
    }

    @Test
    @DisplayName("Verify ChatTranslator Alt-key original English preview for NPC dialogues and interactive options")
    void testChatTranslatorNpcAltPreview() {
        ModConfig config = ModConfig.getInstance();
        boolean prevPreview = config.isEnableAltShiftPreview();
        config.setEnableAltShiftPreview(true);
        try {
            com.hypixel.translation.core.TranslationCore core = com.hypixel.translation.core.TranslationCore.getInstance();
            DialogueDictionary diag = core.getDialogueDictionary();
            diag.registerDialogue("[NPC] Adventurer Saul: So, have you defeated The Professor yet?",
                    "[NPC] 冒險家索爾（Adventurer Saul）：那麼，你打敗教授了嗎？");
            diag.registerDialogue("[BOSS] Bonzo: Welcome to my arena!",
                    "[BOSS] 邦佐（Bonzo）：歡迎來到我的競技場！");
            diag.registerDialogue("Sending to server mini123A...",
                    "正在傳送至伺服器 mini123A...");
            diag.registerDialogue("[Yes, I am ready!]",
                    "[是的，我準備好了！]");

            Component npc = Component.literal("§e[NPC] §fAdventurer Saul§f: So, have you defeated The Professor yet?");
            Component boss = Component.literal("§c[BOSS] Bonzo§f: Welcome to my arena!");
            Component option = Component.literal("§a[Yes, I am ready!]").setStyle(
                    Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/selectnpcoption 1"))
                            .withHoverEvent(new HoverEvent.ShowText(Component.literal("§eClick to reply")))
            );
            Component serverNotice = Component.literal("§7Sending to server mini123A...");
            Component playerChat = Component.literal("§b[MVP+] SomePlayer§f: hello!");

            assertTrue(ChatTranslator.isNpcDialogue(npc));
            assertTrue(ChatTranslator.isNpcDialogue(boss));
            assertTrue(ChatTranslator.isNpcDialogue(option));
            assertFalse(ChatTranslator.isNpcDialogue(serverNotice));
            assertFalse(ChatTranslator.isNpcDialogue(playerChat));

            // Alt NOT pressed -> NPC & BOSS & option & notice are translated
            assertTrue(ChatTranslator.translateChatMessage(npc, false).getString().contains("冒險家索爾"));
            assertTrue(ChatTranslator.translateChatMessage(boss, false).getString().contains("邦佐"));
            assertEquals("§a[是的，我準備好了！]", ChatTranslator.translateChatMessage(option, false).getString());
            assertEquals("§7正在傳送至伺服器 mini123A...", ChatTranslator.translateChatMessage(serverNotice, false).getString());

            // Alt pressed -> NPC, BOSS, and NPC options revert to original English (with ClickEvent/Style intact);
            // non-NPC system notices remain translated.
            Component npcAlt = ChatTranslator.translateChatMessage(npc, true);
            assertEquals(npc.getString(), npcAlt.getString());
            Component bossAlt = ChatTranslator.translateChatMessage(boss, true);
            assertEquals(boss.getString(), bossAlt.getString());
            Component optionAlt = ChatTranslator.translateChatMessage(option, true);
            assertEquals(option.getString(), optionAlt.getString());
            assertInstanceOf(ClickEvent.RunCommand.class, optionAlt.getStyle().getClickEvent());
            assertEquals("§7正在傳送至伺服器 mini123A...", ChatTranslator.translateChatMessage(serverNotice, true).getString());

            // Disabled Alt preview setting -> keeps translated text even when altDown=true
            config.setEnableAltShiftPreview(false);
            assertTrue(ChatTranslator.translateChatMessage(npc, true).getString().contains("冒險家索爾"));
        } finally {
            config.setEnableAltShiftPreview(prevPreview);
        }
    }

    @Test
    @DisplayName("Verify TooltipTranslator generic tooltip translation")
    void testGenericTooltipTranslation() {
        List<Component> generic = List.of(
                Component.literal("Damage"),
                Component.literal("Strength")
        );
        List<Component> translated = TooltipTranslator.translateGenericTooltip(generic);
        assertEquals(2, translated.size());
        assertEquals("傷害", translated.get(0).getString());
        assertEquals("力量", translated.get(1).getString());
    }

    @Test
    @DisplayName("Verify ScoreboardTranslator translation")
    void testScoreboardTranslator() {
        Component objective = Component.literal("SKYBLOCK");
        Component translated = ScoreboardTranslator.translate(objective);
        assertNotNull(translated);

        String line = ScoreboardTranslator.translateText("Damage");
        assertEquals("傷害", line);
    }

    @Test
    @DisplayName("Verify HologramTranslator NPC and click tags")
    void testHologramTranslator() {
        Component npcTag = Component.literal("§e[NPC] §aElle §e: §bCLICK");
        Component translated = HologramTranslator.translate(npcTag, null);
        assertNotNull(translated);
        assertTrue(translated.getString().contains("點擊"));
    }

    @Test
    @DisplayName("Verify InterceptionManager routing queries")
    void testInterceptionManagerRouting() {
        com.hypixel.translation.interception.InterceptionManager manager = com.hypixel.translation.interception.InterceptionManager.getInstance();
        manager.setMode(ComponentCategory.TOOLTIPS, InterceptionMode.DISPLAY);
        assertTrue(manager.shouldInterceptDisplay(ComponentCategory.TOOLTIPS));
        assertFalse(manager.shouldInterceptPacket(ComponentCategory.TOOLTIPS));

        manager.setMode(ComponentCategory.CHAT, InterceptionMode.PACKET);
        assertFalse(manager.shouldInterceptDisplay(ComponentCategory.CHAT));
        assertTrue(manager.shouldInterceptPacket(ComponentCategory.CHAT));

        manager.setMode(ComponentCategory.SCOREBOARD, InterceptionMode.DISABLED);
        assertFalse(manager.shouldInterceptDisplay(ComponentCategory.SCOREBOARD));
        assertFalse(manager.shouldInterceptPacket(ComponentCategory.SCOREBOARD));

        // Restore defaults
        manager.setMode(ComponentCategory.TOOLTIPS, InterceptionMode.DISPLAY);
        manager.setMode(ComponentCategory.CHAT, InterceptionMode.DISPLAY);
        manager.setMode(ComponentCategory.SCOREBOARD, InterceptionMode.DISPLAY);
    }

    private static List<Style> collectCharStyles(Component comp) {
        List<Style> styles = new ArrayList<>();
        comp.visit((style, text) -> {
            if (text != null) {
                for (int i = 0; i < text.length(); i++) {
                    styles.add(style);
                }
            }
            return Optional.empty();
        }, Style.EMPTY);
        return styles;
    }

    @Test
    @DisplayName("Verify ScoreboardTranslator reassembles Hypixel team split with legacy § codes and dummy §h entry")
    void testScoreboardHypixelTeamSplitWithLegacyCodesAndDummyEntry() {
        tokenDictionary.registerToken(new TokenRecord("LOC_YOUR_ISLAND", "Your Island", "你的島嶼", "", "§a", "location"));

        Component split = Component.empty()
                .append(Component.literal(" §7\ue067 §aYour Isla"))
                .append(Component.literal("§h"))
                .append(Component.literal("§and"));

        Component translated = ScoreboardTranslator.translate(split, tokenDictionary, null);
        assertEquals(" \ue067 你的島嶼", translated.getString());
        List<Style> styles = collectCharStyles(translated);
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GRAY), styles.get(1).getColor());
        int idxIsland = translated.getString().indexOf("你的島嶼");
        assertTrue(idxIsland >= 0);
        for (int i = idxIsland; i < idxIsland + "你的島嶼".length(); i++) {
            assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), styles.get(i).getColor());
        }
    }

    @Test
    @DisplayName("Verify ScoreboardTranslator animated title styled siblings and RGB TextColor preservation")
    void testScoreboardAnimatedTitleStyledSiblingsAndRgbPreservation() {
        Component animatedTitle = Component.empty()
                .append(Component.literal("SKYBL").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal("O").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Component.literal("CK").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

        Component translatedTitle = ScoreboardTranslator.translate(animatedTitle, tokenDictionary, null);
        assertEquals("空島生存", translatedTitle.getString());
        List<Style> titleStyles = collectCharStyles(translatedTitle);
        for (Style s : titleStyles) {
            assertTrue(s.isBold());
            assertTrue(TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(s.getColor())
                    || TextColor.fromLegacyFormat(ChatFormatting.YELLOW).equals(s.getColor()));
        }

        tokenDictionary.registerToken(new TokenRecord("LOC_YOUR_ISLAND", "Your Island", "你的島嶼", "", "§a", "location"));
        TextColor greenRgb = TextColor.fromRgb(0x55FF55);
        TextColor orangeRgb = TextColor.fromRgb(0xFFAA00);
        Component rgbSplit = Component.empty()
                .append(Component.literal("Your ").setStyle(Style.EMPTY.withColor(greenRgb)))
                .append(Component.literal("Island").setStyle(Style.EMPTY.withColor(orangeRgb)));

        Component translatedRgb = ScoreboardTranslator.translate(rgbSplit, tokenDictionary, null);
        assertEquals("你的島嶼", translatedRgb.getString());
        List<Style> rgbStyles = collectCharStyles(translatedRgb);
        assertEquals(greenRgb, rgbStyles.get(0).getColor());
        assertEquals(orangeRgb, rgbStyles.get(rgbStyles.size() - 1).getColor());
    }

    @Test
    @DisplayName("Verify ScoreboardTranslator numeric anchor preservation and DialogueDictionary match")
    void testScoreboardNumericAnchorPreservationAndDialogueMatch() {
        Component purse = Component.empty()
                .append(Component.literal("Purse: ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal("1,234").withStyle(ChatFormatting.GOLD));
        Component translatedPurse = ScoreboardTranslator.translate(purse, tokenDictionary, null);
        assertEquals("錢包: 1,234", translatedPurse.getString());
        List<Style> purseStyles = collectCharStyles(translatedPurse);
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.WHITE), purseStyles.get(0).getColor());
        int numIdx = translatedPurse.getString().indexOf("1,234");
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GOLD), purseStyles.get(numIdx).getColor());

        DialogueDictionary diag = new DialogueDictionary(tokenDictionary, new ItemDictionary());
        diag.loadFromJson("""
                {
                  "dialogues": {
                    "Talk to Calvin": "與凱文交談"
                  }
                }
                """);
        Component talk = Component.empty()
                .append(Component.literal("Talk to ").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal("Calvin").withStyle(ChatFormatting.YELLOW));
        Component translatedTalk = ScoreboardTranslator.translate(talk, tokenDictionary, diag);
        assertEquals("與凱文交談", translatedTalk.getString());
        for (Style s : collectCharStyles(translatedTalk)) {
            assertEquals(TextColor.fromLegacyFormat(ChatFormatting.YELLOW), s.getColor());
        }

        // Regression C4: colon anchor + forward-contiguous space tie-break preserves GOLD on "目標：" and YELLOW on "與 NPC 對話"
        diag.loadFromJson("""
                {
                  "dialogues": {
                    "Objective: Talk to the NPC": "目標：與 NPC 對話"
                  }
                }
                """);
        Component objectiveNpc = Component.empty()
                .append(Component.literal("Objective: ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal("Talk to the NPC").withStyle(ChatFormatting.YELLOW));
        Component translatedNpc = ScoreboardTranslator.translate(objectiveNpc, tokenDictionary, diag);
        assertEquals("目標：與 NPC 對話", translatedNpc.getString());
        List<Style> npcStyles = collectCharStyles(translatedNpc);
        TextColor gold = TextColor.fromLegacyFormat(ChatFormatting.GOLD);
        TextColor yellow = TextColor.fromLegacyFormat(ChatFormatting.YELLOW);
        for (int idx = 0; idx < "目標：".length(); idx++) {
            assertEquals(gold, npcStyles.get(idx).getColor(), "Expected GOLD at index " + idx);
        }
        for (int idx = "目標：".length(); idx < translatedNpc.getString().length(); idx++) {
            assertEquals(yellow, npcStyles.get(idx).getColor(), "Expected YELLOW at index " + idx);
        }
    }

    @Test
    @DisplayName("Verify ScoreboardTranslator edge cases and junk capture suppression")
    void testScoreboardEdgeCasesAndJunkCaptureSuppression() {
        assertNull(ScoreboardTranslator.translate(null));
        assertEquals("", ScoreboardTranslator.translate(Component.empty()).getString());
        assertEquals("   ", ScoreboardTranslator.translate(Component.literal("   ")).getString());
        assertEquals("§h", ScoreboardTranslator.translate(Component.literal("§h")).getString());
        assertEquals("X", ScoreboardTranslator.translate(Component.literal("X")).getString());

        assertFalse(TranslationCore.shouldCaptureUntranslated("§h", ComponentCategory.SCOREBOARD));
        assertFalse(TranslationCore.shouldCaptureUntranslated("11/18/26 m24AN", ComponentCategory.SCOREBOARD));
        assertFalse(TranslationCore.shouldCaptureUntranslated("11/18/26  L21G", ComponentCategory.SCOREBOARD));
        assertFalse(TranslationCore.shouldCaptureUntranslated("www.hypixel.net", ComponentCategory.SCOREBOARD));
        assertFalse(TranslationCore.shouldCaptureUntranslated(" §72:00pm", ComponentCategory.SCOREBOARD));
        assertTrue(TranslationCore.shouldCaptureUntranslated("Mysterious Unknown Line", ComponentCategory.SCOREBOARD));
    }

    @Test
    @DisplayName("Verify TranslationCore UI categories Dialogue routing, false-positive guards, and Style/Event preservation")
    void testTranslationCoreUiCategoriesDialogueRoutingAndFalsePositiveGuards() {
        tokenDictionary.registerToken(new TokenRecord("UI_BESTIARY", "Bestiary", "圖鑑", "", "", "ui"));
        tokenDictionary.registerToken(new TokenRecord("UI_BINGO", "Bingo", "賓果模式", "", "", "ui"));

        DialogueDictionary diag = new DialogueDictionary(tokenDictionary, new ItemDictionary());
        diag.loadFromJson("""
                {
                  "dialogues": {
                    "An": "安",
                    "Sam": "山姆",
                    "Bestiary": "圖鑑管理員",
                    "Bingo": "賓果指導員",
                    "Pinging...": "正在偵測延遲...",
                    "Click to open the Hypixel Leveling menu": "點擊開啟 Hypixel 等級選單"
                  },
                  "patterns": [
                    {"regex": "^Sending to server (.+?)\\\\.\\\\.\\\\.$", "zh_tw": "正在傳送至伺服器 $1..."}
                  ]
                }
                """);

        com.hypixel.translation.core.TranslationCore core = new com.hypixel.translation.core.TranslationCore(
                tokenDictionary,
                new ItemDictionary(),
                diag,
                dynamicItemCombiner,
                loreParser,
                new UntranslatedCaptureQueue(100),
                interceptionManager,
                textTraverser,
                ModConfig.getInstance()
        );

        for (ComponentCategory cat : List.of(
                ComponentCategory.TOOLTIPS,
                ComponentCategory.CONTAINER_UI,
                ComponentCategory.TAB_LIST,
                ComponentCategory.SCOREBOARD
        )) {
            assertEquals("正在偵測延遲...", core.translateAndCapture("Pinging...", cat));
            assertEquals("正在傳送至伺服器 mini123A...", core.translateAndCapture("Sending to server mini123A...", cat));
            assertEquals("點擊開啟 Hypixel 等級選單",
                    core.translateAndCapture("Click to open the §3Hypixel Leveling §emenu", cat));
            assertEquals("圖鑑", core.translateAndCapture("Bestiary", cat));
            assertEquals("賓果模式", core.translateAndCapture("Bingo", cat));
            assertEquals("§8AN", core.translateAndCapture("§8AN", cat));
            assertEquals("an", core.translateAndCapture("an", cat));
            assertEquals("Sam", core.translateAndCapture("Sam", cat));
            assertEquals("[SAM]", core.translateAndCapture("[SAM]", cat));
            assertEquals("12345", core.translateAndCapture("12345", cat));
        }

        // CHAT continues using full DialogueDictionary.translate (translating NPC Sam)
        assertEquals("[NPC] 山姆: Hello", core.translateAndCapture("[NPC] Sam: Hello", ComponentCategory.CHAT));

        // TextTraverser via TranslationCore preserves Style, TextColor, ClickEvent, HoverEvent
        TextColor rgb = TextColor.fromRgb(0x33CC99);
        ClickEvent click = new ClickEvent.RunCommand("/warp hub");
        HoverEvent hover = new HoverEvent.ShowText(Component.literal("Damage").withStyle(ChatFormatting.RED));
        Component styled = Component.literal("Pinging...")
                .setStyle(Style.EMPTY.withColor(rgb).withClickEvent(click).withHoverEvent(hover));
        Component traversed = core.getTextTraverser().translateRecursive(
                styled, s -> core.translateAndCapture(s, ComponentCategory.TOOLTIPS));
        assertEquals("正在偵測延遲...", traversed.getString());
        assertEquals(rgb, traversed.getStyle().getColor());
        assertEquals(click, traversed.getStyle().getClickEvent());
        assertInstanceOf(HoverEvent.ShowText.class, traversed.getStyle().getHoverEvent());
        assertEquals("傷害", ((HoverEvent.ShowText) traversed.getStyle().getHoverEvent()).value().getString());
    }

    @Test
    @DisplayName("Verify [BOSS] prefix fallback, typographic normalization, Watcher 0.27.2 & supplemented dialogues")
    void testBossPrefixNormalizationAndSupplementedDialogues() {
        com.hypixel.translation.core.TranslationCore core = com.hypixel.translation.core.TranslationCore.getInstance();
        DialogueDictionary prod = core.getDialogueDictionary();

        // 1. The Watcher 0.27.2 shortened greeting + Alt preview toggle
        String watcherRaw = "§c[BOSS] The Watcher§f: §rAh, we meet again. As I foresaw...";
        String watcherZh = prod.translate(watcherRaw);
        assertTrue(watcherZh.contains("守望者"), "Expected Watcher name translated: " + watcherZh);
        assertTrue(watcherZh.contains("預見"), "Expected Watcher 0.27.2 greeting translated: " + watcherZh);
        assertEquals(watcherRaw, ChatTranslator.translateChatMessage(Component.literal(watcherRaw), true).getString());

        // 2. Typographic normalization (ASCII ' and ... match curly ’ and … in dictionary; verify BODY translated, not just boss name)
        String bonzoZh = prod.translate("[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.");
        assertTrue(bonzoZh.contains("邦佐") && bonzoZh.contains("無敵"), "Bonzo ASCII apostrophe body must translate: " + bonzoZh);

        String goldorZh = prod.translate("[BOSS] Goldor: Little ants, plotting and scheming, thinking they are invincible...");
        assertTrue(goldorZh.contains("戈爾德") && goldorZh.contains("螻蟻"), "Goldor ASCII ellipsis body must translate: " + goldorZh);

        // 3. Wither King (no "The"), Livid opening + clone patterns, Maxor, Sadan, Arachne
        assertTrue(prod.translate("[BOSS] Wither King: You... again?").contains("凋零之王"));
        assertTrue(prod.translate("[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows.").contains("暗影之主"));
        String hockeyLivid = prod.translate("[BOSS] Hockey Livid: Impossible! How did you figure out which one I was?!");
        assertTrue(hockeyLivid.contains("冰球蒼白") && hockeyLivid.contains("真身"), "Livid clone pattern failed: " + hockeyLivid);
        assertTrue(prod.translate("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!").contains("麥克索"));
        assertTrue(prod.translate("[BOSS] Sadan: You weren't supposed to wake up that Golem, O_Frost_O!").contains("O_Frost_O"));
        assertTrue(prod.translate("[BOSS] Arachne: Ahhhh...A calling...").contains("阿拉克妮"));

        // 4. [BOSS] prefix fallback for unknown body translates boss name and preserves capture; bare [BOSS] unchanged
        assertEquals("[BOSS]", prod.translate("[BOSS]"));
        assertEquals("[BOSS] UnknownBoss: Unmapped body text", prod.translate("[BOSS] UnknownBoss: Unmapped body text"));
        String watcherPartial = prod.translate("[BOSS] The Watcher: Completely brand new unmapped watcher line.");
        assertTrue(watcherPartial.contains("守望者") && watcherPartial.contains("Completely brand new unmapped watcher line."),
                "Expected [BOSS] fallback to translate known boss name: " + watcherPartial);

        // 5. Gameplay-log & wiki supplemented NPC / system dialogues
        assertTrue(prod.translate("[NPC] Elizabeth: Hey O_Frost_O!").contains("O_Frost_O"));
        assertTrue(prod.translate("[NPC] Elizabeth: Hello, welcome to the Community Center!").contains("社區中心"));
        assertTrue(prod.translate("[NPC] Susan: Awesome! You're our 330974th volunteer!").contains("330974"));
        assertTrue(prod.translate("[NPC] Brigette: Sorry O_Frost_O, I'll go grab a chair real quick, and get someone to clean up this mess.").contains("O_Frost_O"));
        assertTrue(prod.translate("[NPC] Frozen Alex: Brrrrr, it's so cold around here.").contains("冰凍艾力克斯"));
        assertTrue(prod.translate("[NPC] Gulliver: Buk bawk bakok!").contains("格列佛"));
        assertTrue(prod.translate("[NPC] Gary: It's me. I'm Gary.").contains("蓋瑞"));
        assertTrue(prod.translate("[NPC] Maaike: Keep an eye out, I see all sorts of treasure in these walls throughout the day.").contains("瑪艾克"));
        assertTrue(prod.translate("[NPC] Piggy: You buy Shiny Orb from me, plop it on pig - oink!").contains("閃亮寶珠"));
        assertTrue(prod.translate("[NPC] Salesman: If you want to support us, head over to the Hypixel Store at store.hypixel.net!").contains("store.hypixel.net"));
        assertTrue(prod.translate("[NPC] Mort: Right-click the Orb for spells, and Left-click (or Drop) to use your Ultimate!").contains("莫特"));
        assertTrue(prod.translate("The BLOOD DOOR has been opened!").contains("鮮血之門"));
        assertTrue(prod.translate("O_Frost_O opened a WITHER door!").contains("凋零之門"));
        assertTrue(prod.translate("[NPC] Scorpius: Funny how life works, huh?").contains("史考皮斯"));
        assertTrue(prod.translate("[NPC] Angler Marvin: Come on down kid, come on down!").contains("釣客馬文"));
        assertTrue(prod.translate("[NPC] Loras: Greetings, traveler.").contains("洛拉斯"));
        assertTrue(prod.translate("[Absolutely]").contains("當然沒問題"));

        // 6. Hologram capture noise filter prevents username/counter starvation
        assertFalse(TranslationCore.shouldCaptureUntranslated("BxttleReaper133", ComponentCategory.ENTITY_TAGS));
        assertFalse(TranslationCore.shouldCaptureUntranslated("131 Players", ComponentCategory.ENTITY_TAGS));
        assertFalse(TranslationCore.shouldCaptureUntranslated("172ms", ComponentCategory.ENTITY_TAGS));
        assertFalse(TranslationCore.shouldCaptureUntranslated("[127]", ComponentCategory.ENTITY_TAGS));
        assertTrue(TranslationCore.shouldCaptureUntranslated("Mysterious Floating Lore", ComponentCategory.ENTITY_TAGS));
    }

    @Test
    @DisplayName("Verify [STATUE], Three Weirdos, Watcher 2-dot/fail, multiline chat, hologram body capture, player chat filter, item localizer, and option ClickEvent alignment")
    void testStatueMultilineHologramCapturePlayerFilterAndOptionAlignment() {
        ModConfig config = ModConfig.getInstance();
        boolean prevCapture = config.isUntranslatedCapture();
        boolean prevAlt = config.isEnableAltShiftPreview();
        config.setUntranslatedCapture(true);
        config.setEnableAltShiftPreview(true);
        com.hypixel.translation.core.TranslationCore core = com.hypixel.translation.core.TranslationCore.getInstance();
        DialogueDictionary prod = core.getDialogueDictionary();
        try {
            // 1. [STATUE] Oruo the Omniscient (exact, dynamic, fallback, bare guard, Alt preview)
            assertEquals("[STATUE]", prod.translate("[STATUE]"));
            String oruoIntro = prod.translate("[STATUE] Oruo the Omniscient: I am Oruo the Omniscient. I have lived many lives. I have learned all there is to know.");
            assertTrue(oruoIntro.contains("全知者歐魯歐") && oruoIntro.contains("輪迴"), "Oruo intro failed: " + oruoIntro);
            String oruoCorrect = prod.translate("[STATUE] Oruo the Omniscient: O_Frost_O answered Question #2 correctly!");
            assertTrue(oruoCorrect.contains("全知者歐魯歐") && oruoCorrect.contains("O_Frost_O") && oruoCorrect.contains("#2"),
                    "Oruo question pattern failed: " + oruoCorrect);
            String oruoFallback = prod.translate("[STATUE] Oruo the Omniscient: Unmapped statue trivia statement.");
            assertTrue(oruoFallback.contains("全知者歐魯歐") && oruoFallback.contains("Unmapped statue trivia statement."),
                    "Oruo fallback failed: " + oruoFallback);
            Component oruoComp = Component.literal("§4[STATUE] Oruo the Omniscient§f: One more question!");
            assertTrue(ChatTranslator.isNpcDialogue(oruoComp));
            assertEquals(oruoComp.getString(), ChatTranslator.translateChatMessage(oruoComp, true).getString());
            assertTrue(ChatTranslator.translateChatMessage(oruoComp, false).getString().contains("最後一題"));

            // 2. Watcher 2-dot & failure variants, Three Weirdos, Kuudra, logs & static-placeholder patterns
            assertTrue(prod.translate("[BOSS] The Watcher: I'm starting to get tired of seeing you around here..").contains("看膩"));
            assertTrue(prod.translate("[BOSS] The Watcher: You will make an excellent addition to my collection.").contains("收藏"));
            assertTrue(prod.translate("[NPC] Hope: At least one of them is lying, and the reward is not in Gwendolyn's chest!").contains("Gwendolyn"));
            assertTrue(prod.translate("[NPC] Elle: What just happened!? Is this Kuudra's real lair?").contains("庫德拉"));
            assertTrue(prod.translate("O_Frost_O has been eaten by Kuudra!").contains("吞下肚"));
            assertTrue(prod.translate("[NPC] Dulin: Hello, O_Frost_O. Thank you for coming.").contains("O_Frost_O"));
            assertTrue(prod.translate("DUNGEON BUFF! You found a Blessing of Stone V! (05s)").contains("磐石祝福"));
            assertTrue(prod.translate("Your Kill Combo has expired! You reached a 21 Kill Combo!").contains("21 連殺"));
            assertTrue(prod.translate("Bigfoot hit you with Stomp for 4,200 damage!").contains("4,200"));
            assertTrue(prod.translate("Select an option: [The /report command. Noted.]").contains("[/report"));
            assertTrue(prod.translate("Select an option: [Yeah.]").contains("["));

            // 3. Item localization in DialogueDictionary via TranslationCore captureLocalizer
            String rareDrop = prod.translate("RARE DROP! Hyperion (+73 Magic Find)");
            assertTrue(rareDrop.contains("亥伯龍") && rareDrop.contains("73"), "Expected ItemDictionary lookup in dialogue pattern: " + rareDrop);

            // 4. Multi-line chat message splits on \n and preserves ClickEvent
            ClickEvent deliveryClick = new ClickEvent.RunCommand("/pickupstash");
            Component multiLine = Component.literal("§6You have §e4 §6unclaimed deliveries!\n")
                    .append(Component.literal("§eClick here or talk to Jerry to claim them!")
                            .setStyle(Style.EMPTY.withClickEvent(deliveryClick)));
            Component multiOut = TranslationCore.translateComponent(multiLine, ComponentCategory.CHAT);
            String multiStr = multiOut.getString();
            assertTrue(multiStr.contains("\n") && multiStr.contains("4") && multiStr.contains("傑瑞"),
                    "Expected multi-line chat to translate both lines: " + multiStr);
            assertTrue(multiOut.visit((style, text) -> deliveryClick.equals(style.getClickEvent())
                    ? Optional.of(true) : Optional.empty(), Style.EMPTY).orElse(false),
                    "Expected ClickEvent preserved on second line of multiline chat");

            Component catacombsEntry = Component.literal("-----------------------------\n[VIP] O_Frost_O entered The Catacombs, Entrance!\n-----------------------------");
            String catEntryOut = TranslationCore.translateComponent(catacombsEntry, ComponentCategory.CHAT).getString();
            assertTrue(catEntryOut.contains("地下墓穴") && catEntryOut.contains("O_Frost_O"),
                    "Expected Catacombs multi-line entry banner translated: " + catEntryOut);

            // 5. HologramTranslator captures partially translated [BOSS] floating hologram when body is unknown
            String unseenHolo = "[BOSS] The Watcher: Unseen floating watcher test speech 9981.";
            Component holoOut = HologramTranslator.translate(Component.literal(unseenHolo), null);
            assertTrue(holoOut.getString().contains("守望者"), "Expected boss name translated in hologram: " + holoOut.getString());
            assertTrue(core.getUntranslatedQueue().getRecords().values().stream()
                    .anyMatch(r -> r.cleanText().equals(unseenHolo)),
                    "Expected partially translated [BOSS] hologram body to be captured into UntranslatedCaptureQueue");

            // 6. SkyBlock player chat + hover card noise is ignored and never captured
            String hoverCard = "[VIP] DivineBlaze_\nHypixel Level: 120\nAchievement Points: 2,500\nGuild: None\n\nClick to view DivineBlaze_'s profile!";
            Component sbPlayerChat = Component.empty()
                    .append(Component.literal("[220] α ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("[VIP] DivineBlaze_").setStyle(
                            Style.EMPTY.withHoverEvent(new HoverEvent.ShowText(Component.literal(hoverCard)))))
                    .append(Component.literal(": unique player chat xyz991"));
            int beforeCount = core.getUntranslatedQueue().size();
            Component playerOut = TranslationCore.translateComponent(sbPlayerChat, ComponentCategory.CHAT);
            assertEquals(sbPlayerChat.getString(), playerOut.getString());
            assertEquals(beforeCount, core.getUntranslatedQueue().size(),
                    "Player chat and its hover card must not add any capture entries");
            assertFalse(TranslationCore.shouldCaptureUntranslated("[MVP", ComponentCategory.CHAT));
            assertFalse(TranslationCore.shouldCaptureUntranslated("[MVP+] Geret19 joined the lobby!", ComponentCategory.CHAT));
            assertFalse(TranslationCore.shouldCaptureUntranslated("Click to show social options for daturasniffer", ComponentCategory.CHAT));
            assertFalse(TranslationCore.shouldCaptureUntranslated(hoverCard, ComponentCategory.CHAT));
            assertTrue(TranslationCore.shouldCaptureUntranslated("CROWD: Brand new crowd chant!", ComponentCategory.CHAT));

            // 7. Multi-option Select an option preserves distinct ClickEvents on each option
            ClickEvent click0 = new ClickEvent.RunCommand("/selectnpcoption 0");
            ClickEvent click1 = new ClickEvent.RunCommand("/selectnpcoption 1");
            Component multiOpt = Component.literal("Select an option: ")
                    .append(Component.literal("[Yes]").setStyle(Style.EMPTY.withClickEvent(click0)))
                    .append(Component.literal(" "))
                    .append(Component.literal("[Huh?]").setStyle(Style.EMPTY.withClickEvent(click1)));
            Component optOut = TranslationCore.translateComponent(multiOpt, ComponentCategory.CHAT);
            assertEquals("選擇一個選項：[好] [蛤？]", optOut.getString());
            assertTrue(optOut.visit((style, text) -> click0.equals(style.getClickEvent()) && text.contains("好")
                    ? Optional.of(true) : Optional.empty(), Style.EMPTY).orElse(false),
                    "Option 0 ClickEvent must stay aligned on [好]");
            assertTrue(optOut.visit((style, text) -> click1.equals(style.getClickEvent()) && text.contains("蛤")
                    ? Optional.of(true) : Optional.empty(), Style.EMPTY).orElse(false),
                    "Option 1 ClickEvent must stay aligned on [蛤？]");
        } finally {
            config.setUntranslatedCapture(prevCapture);
            config.setEnableAltShiftPreview(prevAlt);
        }
    }

    @Test
    @DisplayName("Verify ellipsis resilience (.. vs ... and spacing), unified Watcher format, and deduplicated fallback patterns")
    void testEllipsisResilienceAndDeduplicatedFallbackPatterns() {
        com.hypixel.translation.core.TranslationCore core = com.hypixel.translation.core.TranslationCore.getInstance();
        DialogueDictionary prod = core.getDialogueDictionary();

        // 1. Watcher 2-dot vs 3-dot and ellipsis spacing variants resolve without duplicate entries
        String foresaw3 = prod.translate("[BOSS] The Watcher: Ah, we meet again. As I foresaw...");
        assertTrue(foresaw3.contains("守望者（The Watcher）") && !foresaw3.contains("（The Watcher）（The Watcher）"),
                "Watcher bilingual reference should appear exactly once: " + foresaw3);
        assertEquals(foresaw3, prod.translate("[BOSS] The Watcher: Ah, we meet again. As I foresaw.."));

        assertTrue(prod.translate("[BOSS] The Watcher: Oh... hello?").contains("你們好"));
        assertTrue(prod.translate("[BOSS] The Watcher: Oh.. hello?").contains("你們好"));
        assertTrue(prod.translate("[BOSS] The Watcher: You've arrived too early, I haven't even set up...").contains("布置好"));
        assertTrue(prod.translate("[BOSS] The Watcher: Anyway, let's fight... I guess.").contains("開打"));
        assertTrue(prod.translate("[BOSS] The Watcher: Ouch... just kidding.").contains("騙你們"));
        assertTrue(prod.translate("[BOSS] The Watcher: I sense many dead spirits eager to return to the living...").contains("亡靈"));
        assertTrue(prod.translate("[BOSS] The Watcher: My Watchful Eyes are keeping their... eyes... on you!").contains("監視之眼"));
        assertTrue(prod.translate("[BOSS] The Watcher: My Watchful Eyes are keeping their.. eyes.. on you!").contains("監視之眼"));
        assertTrue(prod.translate("[BOSS] The Watcher: I've knocked down those pillars to go for a more... open concept.").contains("開放式格局"));
        assertTrue(prod.translate("[BOSS] The Watcher: I'm starting to get tired of seeing you around here..").contains("看膩"));

        // 2. Other boss ellipsis variants & exact-match precedence preserved (Goldor ... vs ....)
        String bonzoWait = prod.translate("[BOSS] Bonzo: Wait...");
        assertTrue(bonzoWait.contains("邦佐") && bonzoWait.contains("等等"), "Bonzo Wait... ellipsis fallback failed: " + bonzoWait);
        String scarfTech = prod.translate("[BOSS] Scarf: His technique... is too advanced...");
        assertTrue(scarfTech.contains("斯卡夫") && scarfTech.contains("招式"), "Scarf ellipsis fallback failed: " + scarfTech);
        String goldor3 = prod.translate("[BOSS] Goldor: ...");
        String goldor4 = prod.translate("[BOSS] Goldor: ....");
        assertTrue(goldor3.contains("……") && !goldor3.contains("…………"), "Exact 3-dot Goldor must win: " + goldor3);
        assertTrue(goldor4.contains("…………"), "Exact 4-dot Goldor must win: " + goldor4);

        // 3. Dynamic pattern 2-dot ellipsis fallback & single-dot negative boundary
        assertTrue(prod.translate("[NPC] Jake: .. BETH?? AND O_Frost_O, WHAT ARE YOU GUYS DOING IN HERE???").contains("O_Frost_O"));
        DialogueDictionary isolated = new DialogueDictionary();
        isolated.registerDialogue("Hello... World", "哈囉……世界");
        assertEquals("哈囉……世界", isolated.translate("Hello.. World"));
        assertEquals("哈囉……世界", isolated.translate("Hello...World"));
        assertEquals("哈囉……世界", isolated.translate("Hello ... World"));
        assertEquals("Hello. World", isolated.translate("Hello. World"), "Single period must never match ellipsis fallback");

        // 4. Folded & genuine broader fallback patterns after shadow deduplication
        assertTrue(prod.translate("[NPC] Lucius: You've purchased 1 item from the Dark Auction.").contains("1"));
        assertTrue(prod.translate("[NPC] Lucius: You've purchased 14 items from the Dark Auction.").contains("14"));
        assertTrue(prod.translate("[NPC] Ugo: You too O_Frost_O, you and your friends fought bravely, we couldn't have done it without you.").contains("O_Frost_O"));
        assertTrue(prod.translate("[NPC] Ugo: You too O_Frost_O, you and your friends fought bravely, we couldn't have done it without you").contains("O_Frost_O"));
        assertTrue(prod.translate("[NPC] Captain Ahone: O_Frost_O! Perfect timing.").contains("O_Frost_O"));
        assertTrue(prod.translate("[NPC] Royal Guard: Today the King is Brammor.").contains("Brammor"));
        assertTrue(prod.translate("[NPC] Sirius: First up we have a Spirit Mask, the starting bid is 500,000 Coins!").contains("500,000"));
        assertTrue(prod.translate("[NPC] Elizabeth: ✆ Hey, O_Frost_O! I just wanted to let you know that your Co-op Bank Account Upgrade has finished!").contains("Co-op Bank"));
        assertTrue(prod.translate("[NPC] Pablo: ✆ Are you available? I desperately need a Dandelion today.").contains("急需"));
        assertTrue(prod.translate("You are the 1st player to obtain this item!").contains("1"));
        assertTrue(prod.translate("You placed a Trap near a Shard location! (6/10 traps placed)").contains("6/10"));
        assertTrue(prod.translate("You dug out a Griffin Burrow! (3/5)").contains("3/5"));

        // 5. Bidirectional dynamic pattern ellipsis (.. <-> ..., spacing around ...) and inline §-inside-ellipsis
        String velyna1 = prod.translate("[NPC] Velyna: 1,500 Intelligence! That's... ok I guess!");
        assertTrue(velyna1.contains("1,500") && velyna1.contains("算可以吧"), "Velyna ellipsis spacing failed: " + velyna1);
        String velyna2 = prod.translate("[NPC] Velyna: 1,500 Intelligence! That's.. ok I guess!");
        assertTrue(velyna2.contains("1,500") && velyna2.contains("算可以吧"), "Velyna 2-dot spacing failed: " + velyna2);
        String rabbitUncle = prod.translate("[NPC] Rabbit Uncle: O_Frost_O... you have to hire me. Please.");
        assertTrue(rabbitUncle.contains("O_Frost_O") && rabbitUncle.contains("求你了"), "Rabbit Uncle ellipsis spacing failed: " + rabbitUncle);
        String jakeNoSpace = prod.translate("[NPC] Jake: ..BETH?? AND O_Frost_O, WHAT ARE YOU GUYS DOING IN HERE???");
        assertTrue(jakeNoSpace.contains("O_Frost_O") && jakeNoSpace.contains("這裡"), "Jake 2-dot no-space failed: " + jakeNoSpace);
        String colorInDots = prod.translate("§c[BOSS] The Watcher§f: Ah, we meet again. As I foresaw§7.§8.§7.");
        assertTrue(colorInDots.contains("守望者") && colorInDots.contains("預見"), "Color inside ellipsis failed: " + colorInDots);

        isolated.registerPattern("^Wait\\.\\. (?<who>[A-Za-z]+)$", "等等……${who}");
        assertEquals("等等……Alice", isolated.translate("Wait... Alice"));
        assertEquals("等等……Alice", isolated.translate("Wait...Alice"));
        assertEquals("Wait. Alice", isolated.translate("Wait. Alice"), "Single period must never match ellipsis pattern");

        // 6. Inline obfuscated §k decorative wrapper fallback
        String partyBanner = prod.translate("§b§k§lA§r §aEveryone is having a party in the §bVillage§a!");
        assertTrue(partyBanner.startsWith("§b§k§lA§r ") && partyBanner.contains("村莊"),
                "Inline §k wrapper must be preserved while translating announcement: " + partyBanner);
        String cakeBanner = prod.translate("§b§k§lA§r §dCLICK HERE to get your SPECIAL new year cake!");
        assertTrue(cakeBanner.startsWith("§b§k§lA§r ") && cakeBanner.contains("新年蛋糕"),
                "Inline §k new year cake banner failed: " + cakeBanner);

        // 7. Newly supplemented Watcher/Boss/Catacombs/log/converted-placeholder entries
        assertTrue(prod.translate("[BOSS] The Watcher: We're always watching. Come down from there!").contains("一直盯著"));
        assertTrue(prod.translate("[BOSS] The Watcher: This one looks like a fighter.").contains("很會打"));
        assertTrue(prod.translate("[BOSS] The Watcher: Hmm... This one!").contains("就這個"));
        assertTrue(prod.translate("[BOSS] The Watcher: Ouch, just kidding...").contains("騙你們"));
        assertTrue(prod.translate("[BOSS] Goldor: Don't think you can hide from me").contains("戈爾德"));
        assertTrue(prod.translate("[NPC] Mort: ✆ Could you maybe give me a Spirit Mask?").contains("靈魂面具"));
        assertTrue(prod.translate("[NPC] Frosty: I noticed you don't have a Snow Cannon, would you like to buy another?").contains("雪球加農砲"));
        assertTrue(prod.translate("You hear the sound of something opening...").contains("機關開啟"));
        assertTrue(prod.translate("Click HERE to re-queue into The Catacombs!").contains("地下墓穴"));
        assertTrue(prod.translate("Complete the Quiz").contains("測驗"));
        assertTrue(prod.translate("The Flamethrower hit you for 1,283.8 damage!").contains("1,283.8"));
        assertTrue(prod.translate("The Tripwire Trap hit you for 1,480.2 damage!").contains("1,480.2"));
        assertTrue(prod.translate("Request join for Dungeon Hub #3 (mini98DQ)...").contains("mini98DQ"));
        assertTrue(prod.translate("Used Ragnarok!").contains("Ragnarok"));
        assertTrue(prod.translate("+50 Kill Combo").contains("50 連殺"));
        assertTrue(prod.translate("Warped to Community Center!").contains("Community Center"));
        assertTrue(prod.translate("Elizabeth gave you 75 SkyBlock Gems!").contains("75"));
        assertTrue(prod.translate("DUPLICATE RABBIT! +5,771,605 Chocolate").contains("5,771,605"));
        assertTrue(prod.translate("One or more items didn't fit in your inventory and were added to your material stash! Click here to pick them up!").contains("儲藏庫"));
        assertTrue(prod.translate("☺ A Golden Jerry appeared!").contains("傑瑞"));
        assertTrue(prod.translate("[NPC] Pablo: I need a Enchanted Dandelion.").contains("巴勃羅"));
        assertTrue(prod.translate("[NPC] Rezzus: For this event, you are on the Red team!").contains("雷祖斯"));
        assertTrue(prod.translate("[NPC] Jacob: ✆ Howdy, just telling ya there are contests today for Wheat, Carrot, and Potato!").contains("雅各布"));
        assertTrue(prod.translate("[NPC] Rusty: Ever wondered how I find all the things that other players lost? I outsource it. Right now, someone is looking for their Wheat. Can you find that for me?").contains("拉斯蒂"));
        assertTrue(prod.translate("You have just received 1 coin as interest in your personal bank account!").contains("1"));
        assertTrue(prod.translate("Since you've been away you earned 500 coins as interest in your personal bank account!").contains("500"));

        // 8. Styled multi-sibling Watcher component preserves colors, and multi-sibling unknown CHAT captures full line (not fragments)
        Component styledWatcher = Component.literal("[BOSS] The Watcher").withStyle(ChatFormatting.RED)
                .append(Component.literal(": ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal("Ah, we meet again. As I foresaw..").withStyle(ChatFormatting.WHITE));
        Component styledWatcherOut = TranslationCore.translateComponent(styledWatcher, ComponentCategory.CHAT);
        assertTrue(styledWatcherOut.getString().contains("守望者（The Watcher）") && styledWatcherOut.getString().contains("預見"));
        List<Style> watcherStyles = collectCharStyles(styledWatcherOut);
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.RED), watcherStyles.get(0).getColor());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.WHITE), watcherStyles.get(watcherStyles.size() - 1).getColor());

        ModConfig config = ModConfig.getInstance();
        boolean prevCapture = config.isUntranslatedCapture();
        config.setUntranslatedCapture(true);
        try {
            // Tagged [S] / Guild channel player chat and bare [NPC] must never be captured
            assertFalse(TranslationCore.shouldCaptureUntranslated("[NPC]", ComponentCategory.CHAT));
            assertFalse(TranslationCore.shouldCaptureUntranslated("[BOSS]", ComponentCategory.CHAT));
            assertFalse(TranslationCore.shouldCaptureUntranslated("[STATUE]", ComponentCategory.CHAT));
            assertFalse(TranslationCore.shouldCaptureUntranslated("[S] [12930] [MVP+] lovixey: ok bro", ComponentCategory.CHAT));
            assertFalse(TranslationCore.shouldCaptureUntranslated("Guild > [MVP+] TestUser: hello", ComponentCategory.CHAT));

            int beforeSize = core.getUntranslatedQueue().size();
            Component unrankedSplit = Component.literal("RandomGuy").append(Component.literal(": unique chat xyz774"));
            assertEquals(unrankedSplit.getString(), TranslationCore.translateComponent(unrankedSplit, ComponentCategory.CHAT).getString());
            assertEquals(beforeSize, core.getUntranslatedQueue().size(), "Unranked split player chat must not leak fragments into capture queue");

            Component unknownNotice = Component.literal("§eMystery ").append(Component.literal("§6Event ").append(Component.literal("§etriggered unique9921!")));
            TranslationCore.translateComponent(unknownNotice, ComponentCategory.CHAT);
            assertTrue(core.getUntranslatedQueue().getRecords().values().stream()
                            .anyMatch(r -> r.cleanText().equals("Mystery Event triggered unique9921!")),
                    "Multi-sibling untranslated CHAT notice must capture full line, not fragments");
            assertTrue(core.getUntranslatedQueue().getRecords().values().stream()
                            .noneMatch(r -> r.cleanText().equals("Mystery") || r.cleanText().equals("Event")),
                    "Multi-sibling untranslated CHAT notice must NOT pollute queue with sibling fragments");
        } finally {
            config.setUntranslatedCapture(prevCapture);
        }
    }

    @Test
    @DisplayName("Verify advanced mobs, modifier prefixes, and half-translated UI fixes (Generow, Stats & Equipment, Dragon Guide, Loadouts, Tab/ActionBar/Holograms)")
    void testAdvancedMobsModifiersAndHalfTranslatedMenus() {
        com.hypixel.translation.core.TranslationCore.initialize();
        com.hypixel.translation.core.TranslationCore core = com.hypixel.translation.core.TranslationCore.getInstance();
        com.hypixel.translation.core.TokenDictionary prodTokens = core.getTokenDictionary();

        // 1. Advanced SkyBlock mobs & bosses via HologramTranslator
        assertEquals("虛空狂熱者", HologramTranslator.translate(Component.literal("Voidling Fanatic"), null).getString());
        assertEquals("虛空極端分子", HologramTranslator.translate(Component.literal("Voidling Extremist"), null).getString());
        assertEquals("虛空信徒", HologramTranslator.translate(Component.literal("Voidling Devotee"), null).getString());
        assertEquals("虛空激進派", HologramTranslator.translate(Component.literal("Voidling Radical"), null).getString());
        assertEquals("虛空狂魔", HologramTranslator.translate(Component.literal("Voidcrazed Maniac"), null).getString());
        assertEquals("重裝狂熱者", HologramTranslator.translate(Component.literal("Zealot Bruiser"), null).getString());
        assertEquals("地穴潛行者", HologramTranslator.translate(Component.literal("Crypt Lurker"), null).getString());
        assertEquals("地穴噬魂者", HologramTranslator.translate(Component.literal("Crypt Souleater"), null).getString());
        assertEquals("地穴恐懼領主", HologramTranslator.translate(Component.literal("Crypt Dreadlord"), null).getString());
        assertEquals("迷失冒險者", HologramTranslator.translate(Component.literal("Lost Adventurer"), null).getString());
        assertEquals("憤怒考古學家", HologramTranslator.translate(Component.literal("Angry Archaeologist"), null).getString());
        assertEquals("雪怪", HologramTranslator.translate(Component.literal("Yeti"), null).getString());
        assertEquals("馴鹿龍", HologramTranslator.translate(Component.literal("Reindrake"), null).getString());
        assertEquals("格林奇", HologramTranslator.translate(Component.literal("Grinch"), null).getString());
        assertEquals("史萊姆", HologramTranslator.translate(Component.literal("Slime"), null).getString());
        assertEquals("苦力怕", HologramTranslator.translate(Component.literal("Creeper"), null).getString());
        assertEquals("深淵怪", HologramTranslator.translate(Component.literal("Fels"), null).getString());
        assertEquals("寶箱怪", HologramTranslator.translate(Component.literal("Mimic"), null).getString());

        // 2. Compositional Dungeon/SkyBlock mob modifier prefixes & inline nametags
        assertEquals("強健的地穴潛行者", HologramTranslator.translate(Component.literal("Healthy Crypt Lurker"), null).getString());
        assertEquals("治癒的地穴噬魂者", HologramTranslator.translate(Component.literal("Healing Crypt Souleater"), null).getString());
        assertEquals("烈焰的地穴潛行者", HologramTranslator.translate(Component.literal("Flaming Crypt Lurker"), null).getString());
        assertEquals("疾速的地穴恐懼領主", HologramTranslator.translate(Component.literal("Speedy Crypt Dreadlord"), null).getString());
        assertEquals("風暴的地穴潛行者", HologramTranslator.translate(Component.literal("Stormy Crypt Lurker"), null).getString());
        assertEquals("腐化疾速的地穴潛行者", HologramTranslator.translate(Component.literal("Corrupted Speedy Crypt Lurker"), null).getString());
        assertEquals("黃金食屍鬼", HologramTranslator.translate(Component.literal("Golden Ghoul"), null).getString(),
                "Exact mob name Golden Ghoul must win over generic Golden modifier");
        assertEquals("§8[§7Lv50§8] §c✯ 強健的地穴潛行者 §a200k§f/§a200k§c❤",
                HologramTranslator.translate(Component.literal("§8[§7Lv50§8] §c✯ Healthy Crypt Lurker §a200k§f/§a200k§c❤"), null).getString());

        // Split-sibling bare mob name
        Component splitMob = Component.literal("Healthy ").withStyle(ChatFormatting.RED)
                .append(Component.literal("Crypt Lurker").withStyle(ChatFormatting.RED));
        assertEquals("強健的地穴潛行者", HologramTranslator.translate(splitMob, null).getString());

        // Anti-corruption guard: ambiguous single-word mob names must NOT corrupt English prose
        assertEquals("Chill out in the shadow", prodTokens.translateText("Chill out in the shadow"));
        assertEquals("Healthy food and Golden apple", HologramTranslator.translateMobString("Healthy food and Golden apple", prodTokens));

        // 3. Generow (冬日贈禮) live-wrapped multi-paragraph tooltip with colored ꤥ icons
        List<Component> generowTooltip = List.of(
                Component.literal("Gift Milestones").withStyle(ChatFormatting.GOLD),
                Component.literal("For the whole month of December, I'll").withStyle(ChatFormatting.GRAY),
                Component.literal("reward you if you donate Gifts to").withStyle(ChatFormatting.GRAY),
                Component.literal("different players!").withStyle(ChatFormatting.GRAY),
                Component.empty(),
                Component.literal("While holding a gift in your hand,").withStyle(ChatFormatting.GRAY),
                Component.literal("you'll see a little ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("ꤥ GIFT").withStyle(ChatFormatting.GREEN))
                        .append(Component.literal(" icon next").withStyle(ChatFormatting.GRAY)),
                Component.literal("to the name of other players.").withStyle(ChatFormatting.GRAY),
                Component.empty(),
                Component.literal("GREEN ").withStyle(ChatFormatting.GREEN)
                        .append(Component.literal("ꤥ").withStyle(ChatFormatting.GREEN))
                        .append(Component.literal(" means you have not").withStyle(ChatFormatting.GRAY)),
                Component.literal("gifted them yet this year, and ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("RED").withStyle(ChatFormatting.RED)),
                Component.literal("ꤥ").withStyle(ChatFormatting.RED)
                        .append(Component.literal(" means you have already gifted").withStyle(ChatFormatting.GRAY)),
                Component.literal("that player.").withStyle(ChatFormatting.GRAY),
                Component.empty(),
                Component.literal("You can gift players by").withStyle(ChatFormatting.GRAY),
                Component.literal("right-clicking them with any gift:").withStyle(ChatFormatting.GRAY),
                Component.literal("white, green, or even red!").withStyle(ChatFormatting.GRAY),
                Component.empty(),
                Component.literal("Rewards are claimable once per").withStyle(ChatFormatting.GRAY),
                Component.literal("Minecraft account!").withStyle(ChatFormatting.GRAY),
                Component.empty(),
                Component.literal("You can earn Gifts by playing on the").withStyle(ChatFormatting.GRAY),
                Component.literal("Winter Island, like fishing or mining in").withStyle(ChatFormatting.GRAY),
                Component.literal("the Glacial Cave, or participating in").withStyle(ChatFormatting.GRAY),
                Component.literal("special events!").withStyle(ChatFormatting.GRAY),
                Component.empty(),
                Component.literal("Also don't forget to check out your").withStyle(ChatFormatting.GRAY),
                Component.literal("Advent Calendar in your SkyBlock").withStyle(ChatFormatting.GRAY),
                Component.literal("Menu!").withStyle(ChatFormatting.GRAY)
        );
        List<Component> generowOut = TooltipTranslator.translateContainerTooltip(null, generowTooltip, "Generow");
        String generowJoined = generowOut.stream().map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
        String generowFlat = generowJoined.replace("\n", "");
        assertTrue(generowFlat.contains("十二月期間"), "Generow December paragraph failed: " + generowJoined);
        assertTrue(generowFlat.contains("禮物圖示"), "Generow gift icon paragraph failed: " + generowJoined);
        assertTrue(generowFlat.contains("綠色") && generowFlat.contains("紅色"), "Generow GREEN/RED paragraph failed: " + generowJoined);
        assertTrue(generowFlat.contains("右鍵點擊來贈送"), "Generow right-click paragraph failed: " + generowJoined);
        assertTrue(generowFlat.contains("帳號僅限領取一次"), "Generow account paragraph failed: " + generowJoined);
        assertTrue(generowFlat.contains("冬日島"), "Generow Winter Island paragraph failed: " + generowJoined);
        assertTrue(generowFlat.contains("降臨節日曆"), "Generow Advent Calendar paragraph failed: " + generowJoined);
        assertFalse(TranslationCore.hasUntranslatedProse(generowJoined),
                "Generow tooltip must have zero untranslated English prose:\n" + generowJoined);

        // 4. Stats & Equipment title, headings, descriptions, and colonless icon stats
        assertEquals("裝備與屬性總覽",
                TranslationCore.translateComponent(Component.literal("Stats & Equipment"), ComponentCategory.CONTAINER_UI).getString());
        List<Component> statsTooltip = List.of(
                Component.literal("Mining Stats").withStyle(ChatFormatting.BLUE),
                Component.literal("Stats that influence what you can").withStyle(ChatFormatting.GRAY),
                Component.literal("break, how quickly you can break it,").withStyle(ChatFormatting.GRAY),
                Component.literal("and how many drops you receive").withStyle(ChatFormatting.GRAY),
                Component.literal("when mining.").withStyle(ChatFormatting.GRAY),
                Component.empty(),
                Component.literal(" \ue015 Mining Speed 110"),
                Component.literal(" \ue053 Mining Fortune 120"),
                Component.literal(" \ue051 Cocoa Beans Fortune 37"),
                Component.literal(" \ue01a Magic Find 23.4")
        );
        List<Component> statsOut = TooltipTranslator.translateContainerTooltip(null, statsTooltip, "Stats & Equipment");
        String statsJoined = statsOut.stream().map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
        assertTrue(statsJoined.contains("採礦屬性") && statsJoined.contains("採礦速度 110")
                        && statsJoined.contains("可可豆幸運 37") && statsJoined.contains("23.4"),
                "Stats & Equipment tooltip failed:\n" + statsJoined);
        assertFalse(TranslationCore.hasUntranslatedProse(statsJoined),
                "Stats & Equipment must have zero untranslated prose:\n" + statsJoined);

        // 5. Dragon Guide separated & typo-corrected paragraphs
        List<Component> dragonTooltip = List.of(
                Component.literal("Old Dragon").withStyle(ChatFormatting.GOLD),
                Component.literal("They are slower but more healthy,"),
                Component.literal("as Dragons never stop growing."),
                Component.empty(),
                Component.literal("In order to complete a Dragon"),
                Component.literal("Summoning Ritual adventurers must"),
                Component.literal("place 8 summoning eyes on the"),
                Component.literal("pedestals beneath the dragon egg."),
                Component.empty(),
                Component.literal("Dragons are powerful creatures"),
                Component.literal("who drop equally powerful loot, a"),
                Component.literal("strong group of adventurers is"),
                Component.literal("required to defeat one."),
                Component.empty(),
                Component.literal("Their Lightning and Fireball attacks"),
                Component.literal("are the most powerful. They are"),
                Component.literal("protecting the Dragon Realm from"),
                Component.literal("invasions of other dimensions.")
        );
        List<Component> dragonOut = TooltipTranslator.translateContainerTooltip(null, dragonTooltip, "Dragon Guide");
        String dragonJoined = dragonOut.stream().map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
        String dragonFlat = dragonJoined.replace("\n", "").replace(" ", "");
        assertTrue(dragonFlat.contains("遠古巨龍") && dragonFlat.contains("永遠不會停止成長")
                        && dragonFlat.contains("8顆召喚之眼") && dragonFlat.contains("閃電與火球攻擊"),
                "Dragon Guide tooltip failed:\n" + dragonJoined);
        assertFalse(TranslationCore.hasUntranslatedProse(dragonJoined),
                "Dragon Guide must have zero untranslated prose:\n" + dragonJoined);

        // 6. Loadouts, Jerry, SkyBlock Menu, Community Shop, Greater Backpack Soul Eater, Game Menu
        assertEquals("(2/3) 裝備配置組",
                TranslationCore.translateComponent(Component.literal("(2/3) Loadouts"), ComponentCategory.CONTAINER_UI).getString());
        assertEquals("領取物品",
                TranslationCore.translateComponent(Component.literal("Claim Item"), ComponentCategory.CONTAINER_UI).getString());
        List<Component> jerryTooltip = List.of(
                Component.literal("Deliveries"),
                Component.literal("Any items that may be delivered to"),
                Component.literal("yourself or your island will appear"),
                Component.literal("here for collection!"),
                Component.empty(),
                Component.literal("You have 4 deliveries available to"),
                Component.literal("collect!")
        );
        String jerryJoined = TooltipTranslator.translateContainerTooltip(null, jerryTooltip, "Jerry The Assistant")
                .stream().map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
        String jerryFlat = jerryJoined.replace("\n", "").replace(" ", "");
        assertTrue(jerryFlat.contains("顯示在此供你領取") && jerryFlat.contains("4份快遞待領取"),
                "Jerry tooltip failed:\n" + jerryJoined);

        List<Component> skyblockMenuTooltip = List.of(
                Component.literal("Advent Calendar 2026"),
                Component.literal("Status: Not active!"),
                Component.literal("Obtain the Cookie Buff from Booster"),
                Component.literal("Cookies in the hub's Community Shop.")
        );
        String sbMenuJoined = TooltipTranslator.translateContainerTooltip(null, skyblockMenuTooltip, "SkyBlock Menu")
                .stream().map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
        String sbMenuFlat = sbMenuJoined.replace("\n", "").replace(" ", "");
        assertTrue(sbMenuFlat.contains("降臨節日曆2026") && sbMenuFlat.contains("狀態：未啟用")
                        && sbMenuFlat.contains("增益餅乾"),
                "SkyBlock Menu tooltip failed:\n" + sbMenuJoined);

        List<Component> soulEaterTooltip = List.of(
                Component.literal("Soul Eater V"),
                Component.literal("Your weapon gains 10x the Mob"),
                Component.literal("Damage of the latest monster killed"),
                Component.literal("and adds it as  Strength on your"),
                Component.literal("next critical hit. (Max 5k outside"),
                Component.literal("Dungeons)."),
                Component.empty(),
                Component.literal("Applicable on: Bow, Longsword, Sword"),
                Component.literal("Requires Enchanting 36 to apply.")
        );
        String soulEaterJoined = TooltipTranslator.translateContainerTooltip(null, soulEaterTooltip, "Enchant Item")
                .stream().map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
        String soulEaterFlat = soulEaterJoined.replace("\n", "").replace(" ", "");
        assertTrue(soulEaterFlat.contains("10倍") && soulEaterFlat.contains("5k")
                        && soulEaterFlat.contains("適用類型：弓、長劍、劍")
                        && soulEaterFlat.contains("需要附魔等級36才能套用"),
                "Soul Eater tooltip failed:\n" + soulEaterJoined);

        // 7. Holograms, Tab List, Action Bar, Scoreboard
        assertEquals("4 份待領快遞", HologramTranslator.translate(Component.literal("4 DELIVERIES"), null).getString());
        assertEquals("實驗台", HologramTranslator.translate(Component.literal("EXPERIMENTATION TABLE"), null).getString());
        assertEquals("雪球加農砲", HologramTranslator.translate(Component.literal("SNOW CANNON"), null).getString());
        assertEquals("點擊此處移除", HologramTranslator.translate(Component.literal("Click HERE to remove"), null).getString());
        assertEquals("玩家屬性", TranslationCore.translateComponent(Component.literal("Player Stats"), ComponentCategory.TAB_LIST).getString());
        assertEquals("精華：", TranslationCore.translateComponent(Component.literal("Essence:"), ComponentCategory.TAB_LIST).getString());
        assertEquals(" 馴鹿龍 0", TranslationCore.translateComponent(Component.literal(" Reindrake 0"), ComponentCategory.TAB_LIST).getString());
        assertEquals(" 雪人佛羅斯蒂 1", TranslationCore.translateComponent(Component.literal(" Frosty 1"), ComponentCategory.TAB_LIST).getString());
        assertEquals("以及其他 3 名玩家……", TranslationCore.translateComponent(Component.literal("and 3 other players..."), ComponentCategory.TAB_LIST).getString());
        assertEquals("§D§L終界競速賽 00:08.184",
                core.translateAndCapture("§D§LTHE END RACE §e00:08.184", ComponentCategory.ACTION_BAR));
        assertEquals("§c§l魔力不足",
                core.translateAndCapture("§c§lNOT ENOUGH MANA", ComponentCategory.ACTION_BAR));
        assertEquals(" \ue067 酒館", ScoreboardTranslator.translate(Component.literal(" \ue067 Tavern")).getString());
    }
}

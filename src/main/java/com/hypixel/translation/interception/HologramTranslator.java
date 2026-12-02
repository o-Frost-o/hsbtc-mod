package com.hypixel.translation.interception;

import com.hypixel.translation.config.ComponentCategory;
import com.hypixel.translation.config.ModConfig;
import com.hypixel.translation.core.DialogueDictionary;
import com.hypixel.translation.core.ItemDictionary;
import com.hypixel.translation.core.ItemTranslationRecord;
import com.hypixel.translation.core.MenuDictionary;
import com.hypixel.translation.engine.DynamicItemCombiner;
import com.hypixel.translation.core.TokenDictionary;
import com.hypixel.translation.core.TranslationCore;
import com.hypixel.translation.core.UntranslatedCaptureQueue;
import com.hypixel.translation.engine.TextTraverser;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles translation of floating holograms, NPC nametags, ArmorStand markers,
 * and TextDisplay entities during client entity rendering.
 */
public class HologramTranslator {
    private static final Pattern OUTER_FORMAT = Pattern.compile("^((?:\\s|§[0-9a-fk-orA-FK-OR])*)(.*?)((?:\\s|§[0-9a-fk-orA-FK-OR])*)$");
    private static final Pattern INLINE_MOB_NAMETAG_PATTERN = Pattern.compile(
            "^((?:\\s|§[0-9a-fk-orA-FK-OR])*\\[(?:§[0-9a-fk-orA-FK-OR])*Lv\\d+(?:§[0-9a-fk-orA-FK-OR])*\\](?:\\s|§[0-9a-fk-orA-FK-OR])+)"
            + "((?:[^A-Za-z0-9\\s§]+\\s*(?:§[0-9a-fk-orA-FK-OR])*)*)"
            + "([A-Za-z][A-Za-z' -]{1,50}?)"
            + "((?:\\s|§[0-9a-fk-orA-FK-OR])+\\d[\\d.,kKmMbB]*(?:§[0-9a-fk-orA-FK-OR])*/.*)$"
    );
    private static final Pattern BARE_MOB_NAME_PATTERN = Pattern.compile(
            "^((?:\\s|§[0-9a-fk-orA-FK-OR])*)"
            + "((?:[^A-Za-z0-9\\s§]+\\s*(?:§[0-9a-fk-orA-FK-OR])*)*)"
            + "([A-Za-z][A-Za-z' -]{1,50}?)"
            + "((?:\\s|§[0-9a-fk-orA-FK-OR])*)$"
    );

    private static final Map<String, String> MOB_MODIFIERS = Map.ofEntries(
            Map.entry("healthy", "強健的"),
            Map.entry("healing", "治癒的"),
            Map.entry("flaming", "烈焰的"),
            Map.entry("speedy", "疾速的"),
            Map.entry("stormy", "風暴的"),
            Map.entry("fortified", "堅固的"),
            Map.entry("boomer", "爆裂的"),
            Map.entry("golden", "黃金的"),
            Map.entry("stealthy", "匿蹤的"),
            Map.entry("corrupted", "腐化的"),
            Map.entry("runic", "符文的"),
            Map.entry("derpy", "呆萌的"),
            Map.entry("mighty", "強力的"),
            Map.entry("enraged", "狂怒的"),
            Map.entry("volatile", "不穩定的"),
            Map.entry("explosive", "爆炸的"),
            Map.entry("freezing", "冰凍的"),
            Map.entry("venomous", "劇毒的"),
            Map.entry("vampiric", "吸血的"),
            Map.entry("armored", "裝甲的"),
            Map.entry("cursed", "詛咒的"),
            Map.entry("raging", "暴怒的"),
            Map.entry("zealous", "狂熱的"),
            Map.entry("invisible", "隱形的"),
            Map.entry("elusive", "神出鬼沒的")
    );

    /**
     * Entity-nametag-only mob names for single-word or ambiguous English words that must NOT be
     * registered in global TokenDictionary Trie (to avoid corrupting normal English prose/UI).
     */
    private static final Map<String, String> ENTITY_ONLY_MOBS = Map.ofEntries(
            Map.entry("agarimoo", "蘑菇牛海怪"),
            Map.entry("alligator", "短吻鱷"),
            Map.entry("areita", "艾蕾塔"),
            Map.entry("automaton", "自動機兵"),
            Map.entry("bambuleaf", "竹葉獸"),
            Map.entry("banshee", "報喪女妖"),
            Map.entry("bezal", "烈焰魔貝扎爾"),
            Map.entry("billygoat", "公山羊"),
            Map.entry("birries", "漿果靈"),
            Map.entry("blight", "枯萎魔"),
            Map.entry("bloodbat", "嗜血蝙蝠"),
            Map.entry("bluebird", "青鳥"),
            Map.entry("bogged", "沼骸"),
            Map.entry("brineling", "鹽水靈"),
            Map.entry("broodmother", "蛛母"),
            Map.entry("butterfly", "蝴蝶"),
            Map.entry("catfish", "鯰魚"),
            Map.entry("cavernfish", "洞穴魚"),
            Map.entry("chill", "寒意靈"),
            Map.entry("chillblade", "寒鋒衛"),
            Map.entry("chillshot", "寒矢手"),
            Map.entry("chuckwalla", "肥尾鬣蜥"),
            Map.entry("coralot", "珊瑚獸"),
            Map.entry("creeper", "苦力怕"),
            Map.entry("creeperlobber", "苦力怕投擲手"),
            Map.entry("cricket", "蟋蟀"),
            Map.entry("deadgehog", "亡靈刺蝟"),
            Map.entry("doomspiral", "末日螺旋"),
            Map.entry("dragon", "終界龍"),
            Map.entry("dragonfly", "蜻蜓"),
            Map.entry("dreadwing", "恐懼之翼"),
            Map.entry("driftling", "漂流靈"),
            Map.entry("duplico", "複製魔"),
            Map.entry("ent", "樹人"),
            Map.entry("fels", "深淵怪"),
            Map.entry("firefly", "螢火蟲"),
            Map.entry("fireslinger", "熾炎投擲者"),
            Map.entry("flare", "烈焰魔火"),
            Map.entry("fledgling", "雛血族"),
            Map.entry("flipflopper", "彈跳魚"),
            Map.entry("flitter", "振翅蛾"),
            Map.entry("fluffling", "絨球獸"),
            Map.entry("foxtrot", "狐步獸"),
            Map.entry("frosty", "雪人佛羅斯蒂"),
            Map.entry("frozille", "冰霜怪"),
            Map.entry("gazer", "凝視者"),
            Map.entry("gemzie", "寶石靈"),
            Map.entry("ghast", "地獄幽靈"),
            Map.entry("gimmiegold", "貪金怪"),
            Map.entry("gorf", "青蛙怪"),
            Map.entry("grinch", "格林奇"),
            Map.entry("grunt", "地城小兵"),
            Map.entry("haggard", "憔悴魔"),
            Map.entry("harpy", "鷹身女妖"),
            Map.entry("hewver", "斬伐怪"),
            Map.entry("hideonfloor", "藏地怪"),
            Map.entry("hideonleaf", "藏葉怪"),
            Map.entry("hideonwall", "藏壁怪"),
            Map.entry("hideyho", "躲藏怪"),
            Map.entry("honeybug", "蜂蜜蟲"),
            Map.entry("honeyhog", "蜂蜜豬"),
            Map.entry("honeymite", "蜂蜜蟎"),
            Map.entry("hydrospear", "水矛衛"),
            Map.entry("inkling", "墨水怪"),
            Map.entry("invisibug", "隱形蟲"),
            Map.entry("knifethrower", "飛刀手"),
            Map.entry("litterbug", "垃圾蟲"),
            Map.entry("littlefoot", "小腳怪"),
            Map.entry("locust", "蝗蟲"),
            Map.entry("lotum", "蓮花靈"),
            Map.entry("lotusfish", "蓮花魚"),
            Map.entry("lumisquid", "發光魷魚"),
            Map.entry("macaw", "金剛鸚鵡"),
            Map.entry("manticore", "蠍獅"),
            Map.entry("matcho", "火柴巨人"),
            Map.entry("mimic", "寶箱怪"),
            Map.entry("minotaur", "牛頭人"),
            Map.entry("mite", "塵蟎"),
            Map.entry("mochibear", "麻糬熊"),
            Map.entry("mossybit", "青苔怪"),
            Map.entry("moth", "飛蛾"),
            Map.entry("murderlover", "嗜殺魔"),
            Map.entry("murkbat", "暗影蝠"),
            Map.entry("nightmare", "夢魘"),
            Map.entry("nozzlenose", "噴嘴鼻"),
            Map.entry("nutcracker", "胡桃鉗"),
            Map.entry("parakeet", "長尾鸚鵡"),
            Map.entry("phanflare", "幻炎靈"),
            Map.entry("polaris", "極星獸"),
            Map.entry("puff", "膨脹魚"),
            Map.entry("reindrake", "馴鹿龍"),
            Map.entry("rockmite", "岩石蟎"),
            Map.entry("salmon", "鮭魚"),
            Map.entry("scarecrow", "稻草人"),
            Map.entry("scrappy", "碎屑怪"),
            Map.entry("scribe", "抄寫幽魂"),
            Map.entry("seacurse", "海咒靈"),
            Map.entry("seashine", "海光靈"),
            Map.entry("shadow", "暗影魔"),
            Map.entry("shuddersquid", "顫慄魷魚"),
            Map.entry("shy", "害羞怪"),
            Map.entry("shyworm", "害羞蟲"),
            Map.entry("silkbreeze", "絲風靈"),
            Map.entry("skeletor", "骷髏王"),
            Map.entry("slime", "史萊姆"),
            Map.entry("snoozle", "瞌睡獸"),
            Map.entry("solsnatcher", "奪日魔"),
            Map.entry("sphinx", "獅身人面獸"),
            Map.entry("splatter", "濺墨怪"),
            Map.entry("sprawl", "蔓生怪"),
            Map.entry("stoneworm", "石蠕蟲"),
            Map.entry("stridersurfer", "熾足踏浪者"),
            Map.entry("strongarm", "強腕怪"),
            Map.entry("superprotectron", "超級守護機"),
            Map.entry("tadgang", "蝌蚪幫"),
            Map.entry("tentacle", "觸手"),
            Map.entry("tepid", "溫吞怪"),
            Map.entry("tewtil", "海龜怪"),
            Map.entry("thrall", "血僕"),
            Map.entry("thyst", "紫晶蟲"),
            Map.entry("tidetot", "潮汐幼靈"),
            Map.entry("tiki", "提基魔像"),
            Map.entry("titanoboa", "泰坦巨蟒"),
            Map.entry("torrid", "熾熱魔"),
            Map.entry("treefrog", "樹蛙"),
            Map.entry("troodon", "傷齒龍"),
            Map.entry("vanquisher", "征服者"),
            Map.entry("volt", "伏特魔"),
            Map.entry("werewolf", "狼人"),
            Map.entry("wetwing", "濕翼鳥"),
            Map.entry("withermancer", "凋零術師"),
            Map.entry("woodchucker", "擲木獸"),
            Map.entry("woodlouse", "潮蟲"),
            Map.entry("wraith", "幽魂"),
            Map.entry("wumpa", "溫帕果獸"),
            Map.entry("yeti", "雪怪"),
            Map.entry("yog", "熔岩史萊姆"),
            Map.entry("zombuddy", "殭屍夥伴")
    );

    /**
     * Translates a mob nametag string (bare mob name, modifier-prefixed mob name, or inline
     * "[LvN] [modifier] MobName HP/MaxHP❤" tag) using TokenDictionary mob/boss tokens and the
     * entity-only mob table. Returns the input unchanged if not a recognized mob nametag.
     */
    public static String translateMobString(String raw, TokenDictionary dict) {
        if (raw == null || raw.isBlank()) return raw;

        Matcher inline = INLINE_MOB_NAMETAG_PATTERN.matcher(raw);
        if (inline.matches()) {
            String mobZh = resolveMobOrModifiedMob(inline.group(3), dict);
            if (mobZh != null) {
                return inline.group(1) + inline.group(2) + mobZh + inline.group(4);
            }
        }

        Matcher bare = BARE_MOB_NAME_PATTERN.matcher(raw);
        if (bare.matches()) {
            String mobZh = resolveMobOrModifiedMob(bare.group(3), dict);
            if (mobZh != null) {
                return bare.group(1) + bare.group(2) + mobZh + bare.group(4);
            }
        }

        return raw;
    }

    private static String resolveMobOrModifiedMob(String name, TokenDictionary dict) {
        if (name == null || name.isBlank()) return null;
        String trimmed = name.trim();

        String exact = lookupKnownMob(trimmed, dict);
        if (exact != null) return exact;

        int firstSpace = trimmed.indexOf(' ');
        if (firstSpace > 0 && firstSpace < trimmed.length() - 1) {
            String mod1 = MOB_MODIFIERS.get(trimmed.substring(0, firstSpace).toLowerCase(Locale.ROOT));
            if (mod1 != null) {
                String rest1 = trimmed.substring(firstSpace + 1).trim();
                String rest1Mob = lookupKnownMob(rest1, dict);
                if (rest1Mob != null) {
                    return mod1 + rest1Mob;
                }
                int secondSpace = rest1.indexOf(' ');
                if (secondSpace > 0 && secondSpace < rest1.length() - 1) {
                    String mod2 = MOB_MODIFIERS.get(rest1.substring(0, secondSpace).toLowerCase(Locale.ROOT));
                    if (mod2 != null) {
                        String rest2 = rest1.substring(secondSpace + 1).trim();
                        String rest2Mob = lookupKnownMob(rest2, dict);
                        if (rest2Mob != null) {
                            String mod1Stem = mod1.endsWith("的") ? mod1.substring(0, mod1.length() - 1) : mod1;
                            return mod1Stem + mod2 + rest2Mob;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static String lookupKnownMob(String englishName, TokenDictionary dict) {
        if (dict != null) {
            String tok = dict.lookupMobOrBoss(englishName);
            if (tok != null) return tok;
        }
        return ENTITY_ONLY_MOBS.get(englishName.toLowerCase(Locale.ROOT));
    }

    /**
     * Translates a nametag or floating hologram Component.
     *
     * @param component The original nametag component.
     * @param entity The entity being rendered (optional context, may be null).
     * @return The translated component.
     */
    public static Component translate(Component component, Object entity) {
        if (component == null) return null;

        TranslationCore core = TranslationCore.getInstance();
        TokenDictionary dict = core != null ? core.getTokenDictionary() : null;
        DialogueDictionary dialogueDict = core != null ? core.getDialogueDictionary() : null;
        ItemDictionary itemDict = core != null ? core.getItemDictionary() : null;
        TextTraverser traverser = TextTraverser.getInstance();
        MenuDictionary menu = core != null ? core.getMenuDictionary() : null;
        String plain = component.getString();
        if (menu != null && !menu.translatePerson(plain).equals(plain)) {
            return DynamicItemCombiner.translateStyledLine(component, menu::translatePerson);
        }
        if (!component.getSiblings().isEmpty() && !plain.contains("[Lv") && !plain.contains("/")) {
            String wholeMob = translateMobString(plain, dict);
            if (!wholeMob.equals(plain)) {
                return DynamicItemCombiner.translateStyledLine(component, s -> s.equals(plain) ? wholeMob : translateMobString(s, dict));
            }
        }
        if (dialogueDict != null) {
            String dialogueTranslated = dialogueDict.translate(plain);
            if (!dialogueTranslated.equals(plain)) {
                if (ModConfig.getInstance().isUntranslatedCapture()
                        && TranslationCore.hasUntranslatedNpcBody(plain, dialogueTranslated)
                        && TranslationCore.shouldCaptureUntranslated(plain, ComponentCategory.ENTITY_TAGS)) {
                    UntranslatedCaptureQueue queue = core != null ? core.getUntranslatedQueue() : null;
                    if (queue != null) {
                        queue.capture(plain, "hologram");
                    }
                }
                return DynamicItemCombiner.translateStyledLine(
                        component, s -> s.equals(plain) ? dialogueTranslated : dialogueDict.translate(s));
            }
        }

        return traverser.translateRecursive(component, s -> {
            if (s == null || s.trim().isEmpty()) return s;

            String translated = s;
            // Apply composite hologram action phrases first (longest phrases first)
            if (translated.contains("RIGHT CLICK") || translated.contains("LEFT CLICK")
                    || translated.contains("CLICK TO TALK") || translated.contains("CLICK")
                    || translated.contains("TALK") || translated.contains("[NPC]")) {
                translated = translated.replace("RIGHT CLICK", "右鍵點擊")
                                       .replace("LEFT CLICK", "左鍵點擊")
                                       .replace("CLICK TO TALK", "點擊交談")
                                       .replace("CLICK", "點擊")
                                       .replace("TALK", "交談");
            }

            if (dialogueDict != null) {
                String dlg = dialogueDict.translate(translated);
                if (!dlg.equals(translated)) {
                    return dlg;
                }
            }

            // Translate mob nametags (including Dungeon/SkyBlock modifier prefixes and entity-only mobs)
            // before generic token replacement so "Healthy Crypt Lurker" never half-translates.
            String mobTranslated = translateMobString(translated, dict);
            if (!mobTranslated.equals(translated)) {
                return mobTranslated;
            }

            if (dict != null && (menu == null || !menu.hasEnglishReference(translated))) {
                translated = dict.translateText(translated);
            }

            // Fallback lookup for bare NPC nametags stored as *_NPC in ItemDictionary
            if (translated.equals(s) && itemDict != null) {
                Matcher om = OUTER_FORMAT.matcher(s);
                if (om.matches() && !om.group(2).isEmpty()) {
                    String coreName = om.group(2).replaceAll("§[0-9a-fk-orA-FK-OR]", "").trim();
                    ItemTranslationRecord npcRec = itemDict.get(coreName.toUpperCase(Locale.ROOT).replace(' ', '_') + "_NPC");
                    if (npcRec == null) {
                        ItemTranslationRecord byEn = itemDict.getByEnglishName(coreName);
                        if (byEn != null && ("NPC".equalsIgnoreCase(byEn.category()) || byEn.id().endsWith("_NPC"))) {
                            npcRec = byEn;
                        }
                    }
                    if (npcRec != null && npcRec.name_zh_tw() != null && !npcRec.name_zh_tw().isBlank()
                            && !npcRec.name_zh_tw().equals(npcRec.name_en())) {
                        translated = om.group(1) + npcRec.name_zh_tw() + om.group(3);
                    }
                }
            }

            // Capture untranslated NPC/hologram strings if enabled (filtered to avoid username/counter flood)
            if (translated.equals(s) && ModConfig.getInstance().isUntranslatedCapture()
                    && TranslationCore.shouldCaptureUntranslated(s, ComponentCategory.ENTITY_TAGS)) {
                if (core != null) {
                    UntranslatedCaptureQueue queue = core.getUntranslatedQueue();
                    if (queue != null) {
                        queue.capture(s, "hologram");
                    }
                }
            }

            return translated;
        });
    }
}

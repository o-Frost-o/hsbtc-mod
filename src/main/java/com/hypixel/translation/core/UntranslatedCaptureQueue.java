package com.hypixel.translation.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hypixel.translation.config.ComponentCategory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Thread-safe bounded capture queue for collecting untranslated gameplay text.
 * Uses SHA-256 hashing for deduplication on color-stripped clean text.
 */
public class UntranslatedCaptureQueue {
    public static final int DEFAULT_CAPACITY = 5000;
    private static final Pattern COLOR_CODE_PATTERN = Pattern.compile("§[0-9a-fklmnorA-FKLMNOR]");

    private final int maxCapacity;
    private final Map<String, UntranslatedRecord> queue = new ConcurrentHashMap<>();
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public UntranslatedCaptureQueue() {
        this(DEFAULT_CAPACITY);
    }

    public UntranslatedCaptureQueue(int maxCapacity) {
        this.maxCapacity = Math.max(1, maxCapacity);
    }

    public void capture(String rawText, ComponentCategory category) {
        capture(rawText, category != null ? category.name() : "GENERAL");
    }

    public void capture(String rawText, String categoryTag) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return;
        }

        String clean = COLOR_CODE_PATTERN.matcher(rawText).replaceAll("").trim();
        if (clean.isEmpty()) {
            return;
        }

        String tag = (categoryTag != null && !categoryTag.isBlank()) ? categoryTag : "GENERAL";
        String hash = sha256(clean);
        if (queue.size() >= maxCapacity && !queue.containsKey(hash)) {
            int incomingPriority = priorityOf(tag, clean);
            if (incomingPriority <= 0 || !evictLowerPriorityEntry(incomingPriority)) {
                return; // Gracefully drop excess entries to avoid memory leaks
            }
        }

        long now = System.currentTimeMillis();

        queue.compute(hash, (k, old) -> {
            int count = old != null ? old.seenCount() + 1 : 1;
            return new UntranslatedRecord(hash, clean, rawText, tag, now, count);
        });
    }

    public int size() {
        return queue.size();
    }

    public void clear() {
        queue.clear();
    }

    public int prune(Predicate<UntranslatedRecord> keep) {
        if (keep == null) return 0;
        int removed = 0;
        for (Map.Entry<String, UntranslatedRecord> entry : queue.entrySet()) {
            UntranslatedRecord rec = entry.getValue();
            if (rec == null || !keep.test(rec)) {
                if (queue.remove(entry.getKey(), rec)) {
                    removed++;
                }
            }
        }
        return removed;
    }

    public Map<String, UntranslatedRecord> getRecords() {
        return Collections.unmodifiableMap(queue);
    }

    public void flushToJson(Path path) throws IOException {
        JsonArray arr = new JsonArray();
        for (UntranslatedRecord r : queue.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("hash", r.hash());
            o.addProperty("cleanText", r.cleanText());
            o.addProperty("rawText", r.rawText());
            o.addProperty("category", r.category());
            o.addProperty("timestamp", r.timestamp());
            o.addProperty("seenCount", r.seenCount());
            arr.add(o);
        }
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Files.writeString(path, gson.toJson(arr), StandardCharsets.UTF_8);
    }

    public int loadFromJson(Path path) throws IOException {
        if (path == null || !Files.exists(path)) {
            return 0;
        }
        String content = Files.readString(path, StandardCharsets.UTF_8);
        if (content.isBlank()) {
            return 0;
        }
        JsonElement parsed = JsonParser.parseString(content);
        if (!parsed.isJsonArray()) {
            return 0;
        }
        int loaded = 0;
        for (JsonElement el : parsed.getAsJsonArray()) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            String rawText = o.has("rawText") ? o.get("rawText").getAsString()
                    : (o.has("cleanText") ? o.get("cleanText").getAsString() : "");
            if (rawText.isBlank()) continue;
            String clean = COLOR_CODE_PATTERN.matcher(rawText).replaceAll("").trim();
            if (clean.isEmpty()) continue;

            String hash = sha256(clean);
            if (queue.size() >= maxCapacity && !queue.containsKey(hash)) {
                break;
            }
            String category = o.has("category") ? o.get("category").getAsString() : "GENERAL";
            long timestamp = o.has("timestamp") ? o.get("timestamp").getAsLong() : System.currentTimeMillis();
            int seenCount = o.has("seenCount") ? Math.max(1, o.get("seenCount").getAsInt()) : 1;

            queue.compute(hash, (k, old) -> {
                if (old == null) {
                    return new UntranslatedRecord(hash, clean, rawText, category, timestamp, seenCount);
                }
                return new UntranslatedRecord(hash, clean, old.rawText(), old.category(),
                        Math.max(old.timestamp(), timestamp), old.seenCount() + seenCount);
            });
            loaded++;
        }
        return loaded;
    }

    private static int priorityOf(String category, String cleanText) {
        if (cleanText != null && (cleanText.startsWith("[NPC]") || cleanText.startsWith("[BOSS]")
                || cleanText.startsWith("[STATUE]") || cleanText.startsWith("Select an option:")
                || cleanText.startsWith("Click an option:"))) {
            return 3;
        }
        if ("CHAT".equalsIgnoreCase(category)) {
            return 2;
        }
        if ("hologram".equalsIgnoreCase(category)
                || "scoreboard".equalsIgnoreCase(category)
                || "ENTITY_TAGS".equalsIgnoreCase(category)
                || "TAB_LIST".equalsIgnoreCase(category)) {
            return 0;
        }
        return 1;
    }

    private boolean evictLowerPriorityEntry(int incomingPriority) {
        for (int targetPriority = 0; targetPriority < incomingPriority; targetPriority++) {
            for (Map.Entry<String, UntranslatedRecord> entry : queue.entrySet()) {
                UntranslatedRecord rec = entry.getValue();
                if (rec != null && priorityOf(rec.category(), rec.cleanText()) == targetPriority) {
                    if (queue.remove(entry.getKey(), rec)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }
}

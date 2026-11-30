package com.neko.autofisher;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class FishingConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fisherfishing.json");
    private static Settings settings = read();

    private FishingConfig() { }

    public static synchronized Settings get() { return settings.copy(); }
    public static synchronized Settings reload() { settings = read(); return settings.copy(); }
    public static synchronized boolean stopWhenInventoryFull() { return settings.stopWhenInventoryFull; }

    public static synchronized void save(Settings candidate) {
        settings = sanitize(candidate);
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) { GSON.toJson(settings, writer); }
        } catch (Exception exception) {
            NekoFisherFishing.LOGGER.error("[Auto Fisher] Could not save configuration", exception);
        }
    }

    private static Settings read() {
        try {
            if (Files.exists(FILE)) try (Reader reader = Files.newBufferedReader(FILE)) {
                Settings fromFile = GSON.fromJson(reader, Settings.class);
                if (fromFile != null) return sanitize(fromFile);
            }
        } catch (Exception exception) {
            NekoFisherFishing.LOGGER.error("[Auto Fisher] Could not read configuration; using defaults", exception);
        }
        return new Settings();
    }

    private static Settings sanitize(Settings value) {
        Settings result = value.copy();
        result.waitingTimeoutSeconds = clamp(result.waitingTimeoutSeconds, 15, 3600);
        result.minigameTimeoutSeconds = clamp(result.minigameTimeoutSeconds, 5, 600);
        result.minCatchDelayMs = clamp(result.minCatchDelayMs, 500, 30000);
        result.maxCatchDelayMs = clamp(result.maxCatchDelayMs, 500, 30000);
        if (result.maxCatchDelayMs < result.minCatchDelayMs) result.maxCatchDelayMs = result.minCatchDelayMs;
        return result;
    }

    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }

    public static final class Settings {
        public int waitingTimeoutSeconds = 90;
        public int minigameTimeoutSeconds = 30;
        public boolean stopWhenInventoryFull = false;
        public int minCatchDelayMs = 1000;
        public int maxCatchDelayMs = 4000;

        public Settings copy() {
            Settings copy = new Settings();
            copy.waitingTimeoutSeconds = waitingTimeoutSeconds;
            copy.minigameTimeoutSeconds = minigameTimeoutSeconds;
            copy.stopWhenInventoryFull = stopWhenInventoryFull;
            copy.minCatchDelayMs = minCatchDelayMs;
            copy.maxCatchDelayMs = maxCatchDelayMs;
            return copy;
        }
    }
}

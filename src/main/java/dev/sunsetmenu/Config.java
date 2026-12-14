package dev.sunsetmenu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.MinecraftClient;

/** Settings, stored in config/sunsetmenu.json. */
public final class Config {
    public boolean island = true, avatar = true, fps = true, ping = true, music = true,
            notifications = true, moduleStatus = true, blur = true,
            armor = true, potions = true, cooldowns = true, keys = true, totems = true, deathPoint = true,
            warnings = true, crosshair = true, hitMarker = true, hitParticles = true, deathSound = true,
            damageNumbers = true, fixedFov = false;
    public int hitSound = 1;
    public float scale = 1, opacity = 0.82f, x = 0.40f, y = 0.02f, glow = 0.6f, duration = 3;
    public int color = 0, animation = 0, notifyAnimation = 0, key = 344; // 344 = Right Shift

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance;

    private static Path file() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("config").resolve("sunsetmenu.json");
    }

    public static Config get() {
        if (instance == null) {
            try {
                instance = GSON.fromJson(Files.readString(file()), Config.class);
            } catch (Exception e) {
                instance = null; // missing or damaged file: use defaults
            }
            if (instance == null) instance = new Config();
            instance.sanitize();
        }
        return instance;
    }

    private void sanitize() {
        scale = Math.max(0.7f, Math.min(scale, 1.8f));
        opacity = Math.max(0.2f, Math.min(opacity, 1));
        x = Ui.clamp(x);
        y = Ui.clamp(y);
        glow = Ui.clamp(glow);
        duration = Math.max(1, Math.min(duration, 10));
        color = Math.floorMod(color, 4);
        hitSound = Math.floorMod(hitSound, 4);
        animation = Math.floorMod(animation, 3);
        notifyAnimation = Math.floorMod(notifyAnimation, 2);
    }

    public static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(get()));
        } catch (Exception e) {
            System.err.println("[sunsetmenu] could not save settings: " + e);
        }
    }

    public static void reset() {
        instance = new Config();
        save();
    }
}

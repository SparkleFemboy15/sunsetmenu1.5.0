package dev.sunsetmenu;

import java.util.ArrayDeque;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import org.lwjgl.glfw.GLFW;

/** The "water island" watermark. Coordinates are physical window pixels. */
public final class Island {
    public static final int[] COLORS = {0xFF9A5C, 0xB58CFF, 0x67D5FF, 0x6FE3A1};

    private record Note(String title, String text) {}
    private static final ArrayDeque<Note> QUEUE = new ArrayDeque<>();
    private static Note note;
    private static float noteTime, width, height, vw, vh, alpha, noteAlpha, grabX, grabY;
    private static long last;
    private static boolean dragging, listening;
    private static SoundInstance track;
    private static String trackName = "";
    private static int bx, by, bw, bh;
    private static Object world;

    public static void notify(String title, String text) {
        if (!Config.get().notifications) return;
        if (QUEUE.size() >= 4) QUEUE.poll();
        QUEUE.add(new Note(title, text));
    }

    /** Called every client tick. */
    public static void tick(MinecraftClient client) {
        if (!listening && client.getSoundManager() != null) {
            listening = true;
            client.getSoundManager().registerListener((sound, set, range) -> {
                SoundCategory category = sound.getCategory();
                if ((category != SoundCategory.MUSIC && category != SoundCategory.RECORDS) || sound.getSound() == null) return;
                String path = sound.getSound().getIdentifier().getPath();
                track = sound;
                trackName = path.substring(path.lastIndexOf('/') + 1).replace('_', ' ');
                if (Config.get().music) notify("Сейчас играет", trackName);
            });
        }
        if (client.world != world) {
            world = client.world;
            if (world != null) notify("Sunset", client.isInSingleplayer() ? "Мир загружен" : "Подключено к серверу");
        }
        if (track != null && client.player != null && client.player.age % 20 == 0
                && !client.getSoundManager().isPlaying(track)) track = null;
    }

    public static boolean contains(double px, double py) {
        return px >= bx && px < bx + bw && py >= by && py < by + bh;
    }

    public static void startDrag(double px, double py) {
        dragging = true;
        grabX = (float) px - bx;
        grabY = (float) py - by;
    }

    /** Cursor position in physical pixels. */
    private static double[] cursor(MinecraftClient client) {
        var window = client.getWindow();
        return new double[]{client.mouse.getX() * window.getFramebufferWidth() / Math.max(1, window.getWidth()),
                client.mouse.getY() * window.getFramebufferHeight() / Math.max(1, window.getHeight())};
    }

    private static float spring(float value, float[] velocity, float target, float dt) {
        int mode = Config.get().animation;
        if (mode == 2) return target;
        if (mode == 1) return Ui.approach(value, target, 14, dt);
        for (int i = 0; i < 4; i++) {
            float step = dt / 4;
            velocity[0] += ((target - value) * 260 - velocity[0] * 21) * step;
            value += velocity[0] * step;
        }
        return value;
    }

    private static final float[] velW = {0}, velH = {0};

    /** Draws the island; the context must already be scaled to physical pixels. */
    public static void render(DrawContext c, int w, int h) {
        MinecraftClient client = MinecraftClient.getInstance();
        Config cfg = Config.get();
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min((now - last) / 1e9f, 0.05f);
        last = now;

        alpha = Ui.approach(alpha, cfg.island ? 1 : 0, 9, dt);
        if (note == null && !QUEUE.isEmpty()) {
            note = QUEUE.poll();
            noteTime = 0;
        }
        if (note != null) {
            noteTime += dt;
            if (noteTime > cfg.duration || !cfg.notifications) note = null;
        }
        noteAlpha = Ui.approach(noteAlpha, note != null && noteTime > 0.08f ? 1 : 0, 10, dt);
        if (alpha < 0.01f) { bw = 0; dragging = false; return; }

        float u = h * 0.044f * cfg.scale, pad = u * 0.14f, font = u * 0.42f;
        float av = cfg.avatar ? u - 2 * pad : 0;
        float left = pad + av + u * 0.3f;

        String fps = cfg.fps ? client.getCurrentFps() + " FPS" : null;
        String ping = null;
        if (cfg.ping && client.player != null && client.getNetworkHandler() != null) {
            var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) ping = entry.getLatency() + " ms";
        }
        String music = cfg.music && track != null ? "♪ " + trackName : null;
        String[] parts = {"Sunset", fps, ping, music};

        float idle = left;
        for (String s : parts) if (s != null) idle += Ui.width(s, font) + u * 0.45f;
        float targetW = idle, targetH = u;
        if (note != null) {
            targetW = Math.max(idle, left + Math.max(Ui.width(note.title(), font), Ui.width(note.text(), font)) + u * 0.6f);
            targetH = u * 1.85f;
        }
        if (width == 0) { width = targetW; height = targetH; }
        velW[0] = vw;
        width = spring(width, velW, targetW, dt);
        vw = velW[0];
        velH[0] = vh;
        height = spring(height, velH, targetH, dt);
        vh = velH[0];

        if (dragging) {
            if (GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS
                    && client.currentScreen != null) {
                double[] m = cursor(client);
                cfg.x = Ui.clamp((float) (m[0] - grabX) / w);
                cfg.y = Ui.clamp((float) (m[1] - grabY) / h);
            } else {
                dragging = false;
                Config.save();
            }
        }

        bw = Math.round(width);
        bh = Math.round(height);
        bx = Math.max(0, Math.min(Math.round(cfg.x * w), w - bw));
        by = Math.max(0, Math.min(Math.round(cfg.y * h), h - bh));
        float radius = Math.min(bh / 2f, u * 0.55f);
        int accent = COLORS[cfg.color];

        Ui.glow(c, bx, by, bw, bh, (int) radius, Math.round(u * 0.35f), Ui.color(accent, 0.45f * cfg.glow * alpha));
        Ui.rect(c, bx - 1, by - 1, bw + 2, bh + 2, radius + 1, Ui.color(accent, 0.22f * alpha));
        Ui.rect(c, bx, by, bw, bh, radius, Ui.color(0x0E0B16, cfg.opacity * alpha));
        c.fill(bx + (int) radius, by + 1, bx + bw - (int) radius, by + 2, Ui.color(0xFFFFFF, 0.16f * alpha));

        if (av > 0) {
            int size = Math.round(av), ax = bx + Math.round(pad), ay = by + Math.round(pad);
            Ui.rect(c, ax - 2, ay - 2, size + 4, size + 4, size, Ui.color(0xFFB070, 0.22f * cfg.glow * alpha));
            Ui.image(c, Ui.id("textures/avatar.png"), ax, ay, size, size, alpha);
        }

        c.enableScissor(bx, by, bx + bw, by + bh);
        float tx = bx + left, ty = by + (u - font) / 2f;
        float idleAlpha = alpha * (1 - noteAlpha);
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == null) continue;
            int tw = Ui.width(parts[i], font);
            Ui.text(c, parts[i], tx + tw / 2f, ty, font, idleAlpha * (i == 0 ? 1 : 0.82f));
            if (i > 0) c.fill((int) (tx - u * 0.23f), (int) (ty + font * 0.25f), (int) (tx - u * 0.23f) + 2,
                    (int) (ty + font * 0.8f), Ui.color(accent, 0.8f * idleAlpha));
            tx += tw + u * 0.45f;
        }
        if (note != null) {
            float slide = cfg.notifyAnimation == 0 ? (1 - Ui.ease(noteTime / 0.4f)) * u * 0.6f : 0;
            float nx = bx + left, a = alpha * noteAlpha;
            Ui.text(c, note.title(), nx + Ui.width(note.title(), font) / 2f, by + u * 0.3f + slide, font, a);
            Ui.text(c, note.text(), nx + Ui.width(note.text(), font) / 2f, by + u + slide, font * 0.9f, a * 0.72f);
            int bar = (int) ((bw - 2 * radius) * (1 - Ui.clamp(noteTime / cfg.duration)));
            c.fill(bx + (int) radius, by + bh - 3, bx + (int) radius + bar, by + bh - 1, Ui.color(accent, 0.9f * a));
        }
        c.disableScissor();
    }

    private Island() {}
}

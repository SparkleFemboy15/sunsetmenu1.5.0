package dev.sunsetmenu;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.world.level.storage.LevelSummary;

/** World list with thumbnails, loaded asynchronously. */
final class Worlds {
    record Entry(String folder, String title, Identifier icon) {}

    final List<Entry> entries = new ArrayList<>();
    boolean loading, failed;
    private int generation;

    void load(MinecraftClient client) {
        close(client);
        loading = true;
        failed = false;
        int current = generation;
        try {
            var storage = client.getLevelStorage();
            storage.loadSummaries(storage.getLevelList()).whenComplete((list, error) -> client.execute(() -> {
                if (current != generation) return;
                loading = false;
                if (error != null) { failed = true; return; }
                list.stream().sorted(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed())
                        .forEach(s -> entries.add(new Entry(s.getName(), s.getDisplayName(), icon(client, s.getIconPath()))));
            }));
        } catch (Exception e) {
            loading = false;
            failed = true;
        }
    }

    private Identifier icon(MinecraftClient client, Path path) {
        if (path == null || !Files.isRegularFile(path)) return null;
        try (InputStream in = Files.newInputStream(path)) {
            Identifier id = Ui.id("world_icon/" + entries.size());
            NativeImage image;
            try (NativeImage source = NativeImage.read(in)) {
                image = smooth(source);
            }
            client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, image));
            return id;
        } catch (Exception e) {
            return null;
        }
    }

    /** 4x bilinear upscale of the 64px icon with anti-aliased rounded corners. */
    private static NativeImage smooth(NativeImage src) {
        int w = 256, h = 229, r = 47;
        NativeImage out = new NativeImage(w, h, false);
        float crop = src.getHeight() * h / (float) w, top = (src.getHeight() - crop) / 2;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float sx = Math.max(0, (x + 0.5f) * src.getWidth() / w - 0.5f);
                float sy = Math.max(0, top + (y + 0.5f) * crop / h - 0.5f);
                int x0 = (int) sx, y0 = (int) sy;
                int x1 = Math.min(x0 + 1, src.getWidth() - 1), y1 = Math.min(y0 + 1, src.getHeight() - 1);
                float fx = sx - x0, fy = sy - y0;
                int rgb = 0;
                for (int shift = 0; shift <= 16; shift += 8) {
                    float a = (src.getColorArgb(x0, y0) >> shift & 255) * (1 - fx) + (src.getColorArgb(x1, y0) >> shift & 255) * fx;
                    float b = (src.getColorArgb(x0, y1) >> shift & 255) * (1 - fx) + (src.getColorArgb(x1, y1) >> shift & 255) * fx;
                    rgb |= (int) (a * (1 - fy) + b * fy) << shift;
                }
                float dx = Math.max(0, Math.max(r - x - 0.5f, x + 0.5f - (w - r)));
                float dy = Math.max(0, Math.max(r - y - 0.5f, y + 0.5f - (h - r)));
                float cover = Ui.clamp(r + 0.5f - (float) Math.sqrt(dx * dx + dy * dy));
                out.setColorArgb(x, y, (int) (cover * 255) << 24 | rgb);
            }
        }
        return out;
    }

    void close(MinecraftClient client) {
        generation++;
        for (Entry e : entries) if (e.icon() != null) client.getTextureManager().destroyTexture(e.icon());
        entries.clear();
    }
}

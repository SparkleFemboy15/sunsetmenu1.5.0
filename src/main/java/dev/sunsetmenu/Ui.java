package dev.sunsetmenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Drawing helpers. All coordinates are physical window pixels. */
public final class Ui {
    public static final Identifier BACKGROUND = id("textures/background.png");
    private static final float[] SIZES = {1.5f, 2, 2.5f, 3, 3.5f, 4, 5, 6, 8, 11, 14};
    private static final StyleSpriteSource[] FONTS = new StyleSpriteSource[SIZES.length];
    static { for (int i = 0; i < SIZES.length; i++) FONTS[i] = new StyleSpriteSource.Font(id("ui" + i)); }
    private static final Identifier CIRCLE = id("textures/circle.png"), CIRCLE_SMALL = id("textures/circle_small.png"),
            GLOW = id("textures/glow.png");
    /** True while the user has asked for the vanilla title screen. */
    public static boolean classic;

    public static Identifier id(String path) { return Identifier.of("sunsetmenu", path); }

    public static float clamp(float v) { return v < 0 ? 0 : Math.min(v, 1); }

    /** Ease-out quint: fast start, long soft landing. */
    public static float ease(float t) { float i = 1 - clamp(t); return 1 - i * i * i * i * i; }

    /** Frame-rate independent exponential smoothing. */
    public static float approach(float value, float target, float speed, float dt) {
        return target + (value - target) * (float) Math.exp(-speed * dt);
    }

    public static int color(int rgb, float alpha) { return ((int) (clamp(alpha) * 255) << 24) | (rgb & 0xFFFFFF); }

    /** Full-screen background covering any aspect ratio, with a very slow "breathing" zoom. */
    public static void background(DrawContext c, int w, int h, float alpha) {
        if (alpha <= 0.004f) return;
        float zoom = 1.006f + 0.006f * (float) Math.sin(System.currentTimeMillis() % 40000L / 40000.0 * Math.PI * 2);
        float scale = Math.max(w / 16f, h / 9f) * zoom;
        int tw = (int) Math.ceil(16 * scale), th = (int) Math.ceil(9 * scale);
        c.drawTexture(RenderPipelines.GUI_TEXTURED, BACKGROUND, (w - tw) / 2, (h - th) / 2, 0, 0,
                tw, th, tw, th, tw, th, color(0xFFFFFF, alpha));
    }

    private static void part(DrawContext c, Identifier tex, int x, int y, int w, int h,
                             int u, int v, int rw, int rh, int size, int argb) {
        if (w > 0 && h > 0) c.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, w, h, rw, rh, size, size, argb);
    }

    /** Smooth rounded rectangle: four textured corners and three fills. */
    public static void rect(DrawContext c, int x, int y, int w, int h, float radius, int argb) {
        if (argb >>> 24 == 0 || w <= 0 || h <= 0) return;
        int r = Math.round(Math.min(radius, Math.min(w, h) / 2f));
        r = Math.min(r, Math.min(w, h) / 2);
        if (r < 1) { c.fill(x, y, x + w, y + h, argb); return; }
        int size = r <= 24 ? 32 : 128, half = size / 2;
        Identifier tex = r <= 24 ? CIRCLE_SMALL : CIRCLE;
        part(c, tex, x, y, r, r, 0, 0, half, half, size, argb);
        part(c, tex, x + w - r, y, r, r, half, 0, half, half, size, argb);
        part(c, tex, x, y + h - r, r, r, 0, half, half, half, size, argb);
        part(c, tex, x + w - r, y + h - r, r, r, half, half, half, half, size, argb);
        if (w > 2 * r) {
            c.fill(x + r, y, x + w - r, y + r, argb);
            c.fill(x + r, y + h - r, x + w - r, y + h, argb);
        }
        if (h > 2 * r) c.fill(x, y + r, x + w, y + h - r, argb);
    }

    /** Soft halo around a rounded rectangle, nine textured quads. */
    public static void glow(DrawContext c, int x, int y, int w, int h, int radius, int spread, int argb) {
        if (argb >>> 24 == 0) return;
        int s = Math.min(radius, h / 2) + spread;
        int l = x - spread, t = y - spread, fw = w + 2 * spread, fh = h + 2 * spread;
        int[] xs = {l, l + s, l + fw - s, l + fw}, ys = {t, t + s, t + fh - s, t + fh}, uv = {0, 63, 65, 128};
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                part(c, GLOW, xs[i], ys[j], xs[i + 1] - xs[i], ys[j + 1] - ys[j],
                        uv[i], uv[j], uv[i + 1] - uv[i], uv[j + 1] - uv[j], 128, argb);
    }

    /** Whole texture stretched into a rectangle; rounding is baked into the texture. */
    public static void image(DrawContext c, Identifier tex, int x, int y, int w, int h, float alpha) {
        if (alpha > 0.004f) part(c, tex, x, y, w, h, 0, 0, 1, 1, 1, color(0xFFFFFF, alpha));
    }

    public static void icon(DrawContext c, String name, int cx, int cy, int size, float alpha) {
        if (alpha <= 0.004f) return;
        c.drawTexture(RenderPipelines.GUI_TEXTURED, id("textures/" + name + ".png"), cx - size / 2, cy - size / 2,
                0, 0, size, size, size, size, size, size, color(0xFFFFFF, alpha));
    }

    /** Picks the glyph atlas closest to the on-screen size, keeping text sharp. */
    private static Text styled(String s, float px) {
        int best = 0;
        for (int i = 1; i < SIZES.length; i++)
            if (Math.abs(SIZES[i] - px / 9f) < Math.abs(SIZES[best] - px / 9f)) best = i;
        StyleSpriteSource font = FONTS[best];
        return Text.literal(s).styled(st -> st.withFont(font));
    }

    public static String tr(String key, Object... args) { return Text.translatable("sunsetmenu." + key, args).getString(); }

    public static int width(String s, float px) {
        return (int) (MinecraftClient.getInstance().textRenderer.getWidth(styled(s, px)) * px / 9f);
    }

    /** Text centred horizontally on cx; px is the line height in window pixels. */
    public static void text(DrawContext c, String s, float cx, float y, float px, float alpha) {
        if (alpha < 0.02f) return;
        float k = px / 9f;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(Math.round(cx - width(s, px) / 2f), Math.round(y));
        c.getMatrices().scale(k, k);
        c.drawText(MinecraftClient.getInstance().textRenderer, styled(s, px), 0, 1, color(0x140A04, alpha * 0.55f), false);
        c.drawText(MinecraftClient.getInstance().textRenderer, styled(s, px), 0, 0, color(0xFFFFFF, alpha), false);
        c.getMatrices().popMatrix();
    }

    private Ui() {}
}

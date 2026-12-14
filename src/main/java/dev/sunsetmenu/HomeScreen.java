package dev.sunsetmenu;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

public final class HomeScreen extends Screen {
    /** Greeting and large clock are shown once per game launch. */
    private static boolean introPlayed;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }

    private final Worlds worlds = new Worlds();
    private final Map<String, Float> hover = new HashMap<>();
    private final Map<String, Hit> hits = new HashMap<>();
    private boolean worldsOpen, pressed;
    private Runnable leaving;
    private float time, dt, fade, dock, worldsT, scroll, scrollTarget, maxScroll;
    private long last;
    private int w, h, mx, my;

    public HomeScreen() { super(Text.literal("Sunset Menu")); }

    @Override
    protected void init() {
        last = 0;
        if (leaving != null) { leaving = null; fade = 0; }
        if (introPlayed) { time = 10; dock = 0; }
        if (worldsOpen) worlds.load(client);
    }

    @Override
    public void removed() { worlds.close(client); }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) { /* drawn in render() */ }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        dt = last == 0 ? 0 : Math.min((now - last) / 1e9f, 0.05f);
        last = now;
        double s = client.getWindow().getScaleFactor();
        w = client.getWindow().getFramebufferWidth();
        h = client.getWindow().getFramebufferHeight();
        mx = (int) (mouseX * s);
        my = (int) (mouseY * s);
        if (client.getOverlay() == null) time += dt; // wait for the loading splash to finish

        c.getMatrices().pushMatrix();
        c.getMatrices().scale((float) (1 / s), (float) (1 / s));
        hits.clear();
        Ui.background(c, w, h, 1);

        fade = Ui.approach(fade, leaving == null ? 1 : 0, leaving == null ? 9 : 16, dt);
        boolean home = introPlayed || time > 3.2f;
        dock = Ui.approach(dock, home ? 1 : 0, 6.5f, dt);
        worldsT = Ui.approach(worldsT, worldsOpen ? 1 : 0, 10, dt);
        scroll = Ui.approach(scroll, scrollTarget, 12, dt);
        if (home) introPlayed = true;

        c.fill(0, 0, w, h, Ui.color(0x140A28, 0.34f * worldsT));
        if (!introPlayed && time < 1.8f) {
            float a = Ui.ease(time / 0.6f) * Ui.clamp((1.8f - time) / 0.35f);
            Ui.text(c, Ui.tr("hello", client.getSession().getUsername()), w / 2f, h * 0.46f + (1 - a) * h * 0.015f, h * 0.038f, a);
        } else {
            clock(c);
        }
        dockBar(c);
        worldsView(c);
        c.getMatrices().popMatrix();

        if (leaving != null && fade < 0.04f) {
            Runnable next = leaving;
            leaving = () -> {};
            next.run();
        }
    }

    private void clock(DrawContext c) {
        float in = introPlayed && time >= 10 ? 1 : Ui.ease((time - 1.8f) / 0.7f);
        float a = in * fade * (1 - Ui.clamp(worldsT * 1.8f));
        float y = h * (0.40f - 0.27f * dock) + (1 - in) * h * 0.02f;
        float size = h * (0.11f - 0.035f * dock);
        Ui.text(c, Ui.tr("today"), w / 2f, y, h * 0.022f, a * 0.8f);
        Ui.text(c, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), w / 2f, y + h * 0.03f, size, a);
    }

    /** Smoothly animated 0..1 hover value for an element. */
    private float hover(String key, int x, int y, int bw, int bh) {
        boolean over = leaving == null && mx >= x && mx < x + bw && my >= y && my < y + bh;
        float v = Ui.approach(hover.getOrDefault(key, 0f), over ? 1 : 0, 14, dt);
        hover.put(key, v);
        return v;
    }

    private void dockBar(DrawContext c) {
        float base = dock * fade * (1 - Ui.clamp(worldsT * 2));
        if (base < 0.01f) return;
        String[] ids = {"single", "multi", "options", "language", "quit"};
        Runnable[] actions = {
            this::openWorlds,
            () -> leave(() -> client.setScreen(new MultiplayerScreen(this))),
            () -> leave(() -> client.setScreen(new OptionsScreen(this, client.options))),
            () -> leave(() -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager()))),
            () -> leave(client::scheduleStop)
        };
        int size = (int) (h * 0.075f), gap = (int) (h * 0.022f);
        int x = (w - ids.length * size - (ids.length - 1) * gap) / 2;
        for (int i = 0; i < ids.length; i++, x += size + gap) {
            float appear = Ui.ease(dock * 1.5f - i * 0.11f), a = base * appear;
            int y = (int) (h * 0.48f + (1 - appear) * h * 0.04f);
            float hv = hover(ids[i], x, y, size, size);
            int grow = (int) (size * (0.09f * hv - (pressed && hv > 0.5f ? 0.07f : 0)));
            Ui.rect(c, x - grow, y - grow, size + 2 * grow, size + 2 * grow, size, Ui.color(0xFFFFFF, (0.16f + 0.2f * hv) * a));
            Ui.icon(c, ids[i], x + size / 2, y + size / 2, (int) (size * 0.5f) + grow, a);
            Ui.text(c, Ui.tr(ids[i]), x + size / 2f, y + size * 1.25f - hv * h * 0.006f, h * 0.022f, a * hv);
            if (!worldsOpen) hits.put(ids[i], new Hit(x, y, size, size, actions[i]));
        }
        if (!worldsOpen) link(c, "classic", w / 2, (int) (h * 0.92f), base, () -> leave(() -> {
            Ui.classic = true;
            client.setScreen(new TitleScreen());
        }));
    }

    private void link(DrawContext c, String key, int cx, int y, float a, Runnable action) {
        int bw = Ui.width(Ui.tr(key), h * 0.024f) + (int) (h * 0.05f), bh = (int) (h * 0.052f), x = cx - bw / 2;
        float hv = hover(key, x, y, bw, bh);
        Ui.rect(c, x, y, bw, bh, bh / 2f, Ui.color(0xFFFFFF, (0.09f + 0.18f * hv) * a));
        Ui.text(c, Ui.tr(key), cx, y + bh * 0.27f, h * 0.024f, a * (0.82f + 0.18f * hv));
        hits.put(key, new Hit(x, y, bw, bh, action));
    }

    private void worldsView(DrawContext c) {
        float base = worldsT * fade;
        if (base < 0.01f) return;
        float slide = (1 - worldsT) * h * 0.035f;
        Ui.text(c, Ui.tr("single"), w / 2f, h * 0.09f + slide, h * 0.046f, base);
        Ui.text(c, Ui.tr(worlds.failed ? "error" : worlds.loading ? "loading" : "sub"), w / 2f, h * 0.155f + slide, h * 0.022f, base * 0.7f);

        int cw = (int) (h * 0.19f), ch = (int) (h * 0.17f), gap = (int) (h * 0.032f);
        int count = worlds.entries.size() + 1;
        int total = count * cw + (count - 1) * gap;
        maxScroll = Math.max(0, total - w * 0.9f);
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll));
        float start = maxScroll == 0 ? (w - total) / 2f : w * 0.05f - scroll;

        for (int i = 0; i < count; i++) {
            boolean create = i == count - 1;
            Worlds.Entry e = create ? null : worlds.entries.get(i);
            int x = (int) (start + i * (cw + gap));
            if (x + cw < 0 || x > w) continue;
            float appear = Ui.ease(worldsT * 1.35f - Math.min(i, 7) * 0.055f), a = appear * fade * worldsT;
            int y = (int) (h * 0.24f + (1 - appear) * h * 0.06f);
            String key = create ? "create" : "world:" + e.folder();
            float hv = hover(key, x, y, cw, ch);
            float k = 0.09f * hv - (pressed && hv > 0.5f ? 0.05f : 0) - 0.08f * (1 - appear);
            int dx = (int) (cw * k / 2), dy = (int) (ch * k / 2);
            int bx = x - dx, by = y - dy, bw = cw + 2 * dx, bh = ch + 2 * dy;
            float r = h * 0.035f;
            int rim = Math.max(2, h / 360);

            Ui.rect(c, bx + rim, by + rim * 5, bw, bh, r, Ui.color(0x000000, 0.22f * a));
            Ui.rect(c, bx - rim, by - rim, bw + 2 * rim, bh + 2 * rim, r + rim, Ui.color(0xFFE6D2, (0.2f + 0.65f * hv) * a));
            if (create) {
                Ui.rect(c, bx, by, bw, bh, r, Ui.color(0x6E466E, (0.72f + 0.15f * hv) * a));
                Ui.icon(c, "plus", bx + bw / 2, by + bh / 2, (int) (bh * 0.28f), a);
            } else if (e.icon() != null) {
                Ui.image(c, e.icon(), bx, by, bw, bh, a);
            } else {
                Ui.image(c, Ui.id("textures/thumb.png"), bx, by, bw, bh, a);
            }
            String label = create ? Ui.tr("create") : e.title();
            float px = h * 0.023f;
            if (Ui.width(label, px) > cw) {
                while (label.length() > 1 && Ui.width(label + "…", px) > cw) label = label.substring(0, label.length() - 1);
                label += "…";
            }
            Ui.text(c, label, x + cw / 2f, y + ch + h * 0.028f, px, a);
            if (worldsOpen) hits.put(key, new Hit(x, y, cw, ch, create
                    ? () -> leave(() -> CreateWorldScreen.show(client, () -> client.setScreen(this)))
                    : () -> leave(() -> client.createIntegratedServerLoader().start(e.folder(), () -> client.setScreen(this)))));
        }
        if (worldsOpen) {
            int y = (int) (h * 0.55f), off = (int) (h * 0.12f);
            link(c, "back", w / 2 - off, y, base, this::closeWorlds);
            link(c, "manage", w / 2 + off, y, base, () -> leave(() -> client.setScreen(new SelectWorldScreen(this))));
        }
    }

    private void openWorlds() {
        worldsOpen = true;
        scroll = scrollTarget = 0;
        worlds.load(client);
    }

    private void closeWorlds() { worldsOpen = false; }

    private void leave(Runnable next) {
        if (leaving == null) leaving = next;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0 || leaving != null) return false;
        if (!introPlayed) { introPlayed = true; time = 10; return true; }
        double s = client.getWindow().getScaleFactor();
        for (Hit hit : hits.values()) {
            if (hit.contains(click.x() * s, click.y() * s)) {
                pressed = true;
                client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1f));
                hit.action().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(Click click) {
        pressed = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (worldsOpen) scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - (float) (vertical + horizontal) * h * 0.14f));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == 256 && worldsOpen) { closeWorlds(); return true; }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }
}

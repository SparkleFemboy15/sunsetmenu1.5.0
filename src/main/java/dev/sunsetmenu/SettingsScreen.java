package dev.sunsetmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

/** Glass settings menu. Vanilla renderBackground provides the blur. */
public final class SettingsScreen extends Screen {
    private interface Row { String name(); }
    private record Toggle(String name, Supplier<Boolean> get, Consumer<Boolean> set) implements Row {}
    private record Slider(String name, float min, float max, Supplier<Float> get, Consumer<Float> set) implements Row {}
    private record Button(String name, Supplier<String> value, Runnable action) implements Row {}

    private static final String[] TABS = {"Островок", "Внешний вид", "Уведомления", "Дополнительно", "HUD", "Визуал"};

    private final Screen parent;
    private final float[] anim = new float[12];
    private int tab, w, h, px, py, pw, ph, rowH;
    private float open, tabTime, dt;
    private long last;
    private boolean closing, capturing;
    private Slider active;

    public SettingsScreen(Screen parent) {
        super(Text.literal("Sunset Settings"));
        this.parent = parent;
    }

    private List<Row> rows() {
        Config c = Config.get();
        List<Row> r = new ArrayList<>();
        if (tab == 0) {
            r.add(toggle("Dynamic Island", () -> c.island, v -> c.island = v));
            r.add(toggle("Аватарка", () -> c.avatar, v -> c.avatar = v));
            r.add(toggle("FPS", () -> c.fps, v -> c.fps = v));
            r.add(toggle("Пинг", () -> c.ping, v -> c.ping = v));
            r.add(toggle("Музыка игры", () -> c.music, v -> c.music = v));
            r.add(new Slider("Размер", 0.7f, 1.8f, () -> c.scale, v -> c.scale = v));
            r.add(new Slider("Положение X", 0, 1, () -> c.x, v -> c.x = v));
            r.add(new Slider("Положение Y", 0, 1, () -> c.y, v -> c.y = v));
        } else if (tab == 1) {
            String[] colors = {"Закат", "Фиолетовый", "Лёд", "Мята"}, anims = {"Пружина", "Плавная", "Выкл."};
            r.add(new Button("Цвет", () -> colors[c.color], () -> c.color = (c.color + 1) % 4));
            r.add(new Slider("Свечение", 0, 1, () -> c.glow, v -> c.glow = v));
            r.add(new Slider("Прозрачность фона", 0.2f, 1, () -> c.opacity, v -> c.opacity = v));
            r.add(new Button("Анимация", () -> anims[c.animation], () -> c.animation = (c.animation + 1) % 3));
        } else if (tab == 2) {
            r.add(toggle("Уведомления", () -> c.notifications, v -> c.notifications = v));
            r.add(toggle("Статус функций", () -> c.moduleStatus, v -> c.moduleStatus = v));
            r.add(new Slider("Длительность, сек", 1, 10, () -> c.duration, v -> c.duration = v));
            r.add(new Button("Появление", () -> c.notifyAnimation == 0 ? "Выезд" : "Затухание",
                    () -> c.notifyAnimation = 1 - c.notifyAnimation));
            r.add(new Button("Проверить", () -> "Показать", () -> Island.notify("Sunset", "Так выглядит уведомление")));
        } else if (tab == 4) {
            r.add(toggle("Броня", () -> c.armor, v -> c.armor = v));
            r.add(toggle("Зелья", () -> c.potions, v -> c.potions = v));
            r.add(toggle("Перезарядки", () -> c.cooldowns, v -> c.cooldowns = v));
            r.add(toggle("Клавиши", () -> c.keys, v -> c.keys = v));
            r.add(toggle("Счётчик тотемов", () -> c.totems, v -> c.totems = v));
            r.add(toggle("Точка смерти", () -> c.deathPoint, v -> c.deathPoint = v));
            r.add(toggle("Мало HP и брони", () -> c.warnings, v -> c.warnings = v));
        } else if (tab == 5) {
            String[] sounds = {"Выкл.", "Опыт", "Стрела", "Аметист"};
            r.add(toggle("Свой прицел", () -> c.crosshair, v -> c.crosshair = v));
            r.add(toggle("Маркер удара", () -> c.hitMarker, v -> c.hitMarker = v));
            r.add(toggle("Частицы", () -> c.hitParticles, v -> c.hitParticles = v));
            r.add(new Button("Звук удара", () -> sounds[c.hitSound], () -> c.hitSound = (c.hitSound + 1) % 4));
            r.add(toggle("Звук смерти цели", () -> c.deathSound, v -> c.deathSound = v));
            r.add(toggle("Цифры урона", () -> c.damageNumbers, v -> c.damageNumbers = v));
            r.add(new Slider("Угол обзора (FOV)", 30, 110, () -> (float) client.options.getFov().getValue(),
                    v -> client.options.getFov().setValue(Math.round(v))));
            r.add(toggle("FOV не меняется", () -> c.fixedFov, v -> {
                c.fixedFov = v;
                client.options.getFovEffectScale().setValue(v ? 0.0 : 1.0);
            }));
        } else {
            r.add(new Button("Клавиша меню", () -> capturing ? "Нажмите клавишу…"
                    : InputUtil.Type.KEYSYM.createFromCode(c.key).getLocalizedText().getString(), () -> capturing = true));
            r.add(toggle("Размытие фона", () -> c.blur, v -> c.blur = v));
            r.add(new Button("Настройки", () -> "Сбросить", Config::reset));
        }
        return r;
    }

    private Toggle toggle(String name, Supplier<Boolean> get, Consumer<Boolean> set) {
        return new Toggle(name, get, v -> {
            set.accept(v);
            if (Config.get().moduleStatus) Island.notify(name, v ? "Включено" : "Выключено");
        });
    }

    private void left(DrawContext c, String s, float x, float y, float size, float a) {
        Ui.text(c, s, x + Ui.width(s, size) / 2f, y, size, a);
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        if (Config.get().blur) super.renderBackground(c, mouseX, mouseY, delta);
        else if (client.world == null) Ui.background(c, width, height, 1);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        dt = last == 0 ? 0 : Math.min((now - last) / 1e9f, 0.05f);
        last = now;
        double s = client.getWindow().getScaleFactor();
        w = client.getWindow().getFramebufferWidth();
        h = client.getWindow().getFramebufferHeight();
        int mx = (int) (mouseX * s), my = (int) (mouseY * s);
        open = Ui.approach(open, closing ? 0 : 1, closing ? 18 : 11, dt);
        tabTime += dt;
        if (closing && open < 0.03f) { client.setScreen(parent); return; }

        c.getMatrices().pushMatrix();
        c.getMatrices().scale((float) (1 / s), (float) (1 / s));
        int accent = Island.COLORS[Config.get().color];
        float unit = Math.min(h, w * 0.66f);
        pw = (int) (unit * 1.2f);
        ph = (int) (unit * 0.74f);
        px = (w - pw) / 2;
        py = (int) ((h - ph) / 2 + (1 - open) * h * 0.04f);
        float r = unit * 0.035f, font = unit * 0.026f;

        Ui.rect(c, px - 1, py - 1, pw + 2, ph + 2, r + 1, Ui.color(0xFFFFFF, 0.2f * open));
        Ui.rect(c, px, py, pw, ph, r, Ui.color(0x1A1228, 0.62f * open));
        c.fill(px + (int) r, py + 1, px + pw - (int) r, py + 2, Ui.color(0xFFFFFF, 0.3f * open));
        left(c, "Sunset", px + unit * 0.04f, py + unit * 0.045f, unit * 0.045f, open);

        int side = (int) (pw * 0.24f), tabH = (int) (unit * 0.07f);
        for (int i = 0; i < TABS.length; i++) {
            int ty = py + (int) (unit * 0.14f) + i * (int) (tabH * 1.18f);
            boolean over = mx >= px + 10 && mx < px + side && my >= ty && my < ty + tabH;
            Ui.rect(c, px + (int) (unit * 0.025f), ty, side - (int) (unit * 0.03f), tabH, r * 0.7f,
                    Ui.color(i == tab ? accent : 0xFFFFFF, (i == tab ? 0.34f : over ? 0.12f : 0.04f) * open));
            left(c, TABS[i], px + unit * 0.045f, ty + (tabH - font) / 2f, font, open * (i == tab ? 1 : 0.72f));
        }

        rowH = (int) (unit * 0.072f);
        int rx = px + side + (int) (unit * 0.02f), rw = pw - side - (int) (unit * 0.045f);
        List<Row> rows = rows();
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float in = Ui.ease((tabTime - i * 0.03f) / 0.35f), a = open * in;
            int ry = rowY(i), x = rx + (int) ((1 - in) * unit * 0.03f);
            boolean over = mx >= x && mx < x + rw && my >= ry && my < ry + rowH;
            Ui.rect(c, x, ry, rw, rowH, r * 0.7f, Ui.color(0xFFFFFF, (over ? 0.13f : 0.065f) * a));
            left(c, row.name(), x + unit * 0.025f, ry + (rowH - font) / 2f, font, a);
            int end = x + rw - (int) (unit * 0.025f), mid = ry + rowH / 2;
            if (row instanceof Toggle t) {
                anim[i] = Ui.approach(anim[i], t.get().get() ? 1 : 0, 14, dt);
                int tw = (int) (unit * 0.075f), th = (int) (unit * 0.04f), knob = th - 6;
                Ui.rect(c, end - tw, mid - th / 2, tw, th, th, Ui.color(0xFFFFFF, 0.18f * a));
                Ui.rect(c, end - tw, mid - th / 2, tw, th, th, Ui.color(accent, anim[i] * a));
                Ui.rect(c, end - tw + 3 + (int) ((tw - th) * anim[i]), mid - knob / 2, knob, knob, knob, Ui.color(0xFFFFFF, a));
            } else if (row instanceof Slider sl) {
                int sw = (int) (rw * 0.38f), sx = end - sw;
                float v = Ui.clamp((sl.get().get() - sl.min()) / (sl.max() - sl.min()));
                if (active != null && active.name().equals(sl.name()))
                    sl.set().accept(sl.min() + Ui.clamp((mx - sx) / (float) sw) * (sl.max() - sl.min()));
                Ui.rect(c, sx, mid - 3, sw, 6, 3, Ui.color(0xFFFFFF, 0.2f * a));
                Ui.rect(c, sx, mid - 3, (int) (sw * v), 6, 3, Ui.color(accent, a));
                int k = (int) (unit * 0.028f);
                Ui.rect(c, sx + (int) (sw * v) - k / 2, mid - k / 2, k, k, k, Ui.color(0xFFFFFF, a));
            } else if (row instanceof Button b) {
                String value = b.value().get();
                Ui.text(c, value, end - Ui.width(value, font) / 2f, mid - font / 2f, font, a * 0.85f);
            }
        }
        Ui.text(c, "Островок можно перетащить мышью", w / 2f, py + ph - unit * 0.045f, font * 0.8f, open * 0.55f);
        Island.render(c, w, h);
        c.getMatrices().popMatrix();
    }

    private int rowY(int i) {
        return py + (int) (Math.min(h, w * 0.66f) * 0.045f) + i * (int) (rowH * 1.12f);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) return false;
        double s = client.getWindow().getScaleFactor(), x = click.x() * s, y = click.y() * s;
        if (Island.contains(x, y)) {
            if (click.button() == 0) Island.startDrag(x, y);
            else if (click.button() == 1) switchTab(0);
            return true;
        }
        if (click.button() != 0) return false;
        int side = (int) (pw * 0.24f), tabH = (int) (Math.min(h, w * 0.66f) * 0.07f);
        for (int i = 0; i < TABS.length; i++) {
            int ty = py + (int) (Math.min(h, w * 0.66f) * 0.14f) + i * (int) (tabH * 1.18f);
            if (x >= px && x < px + side && y >= ty && y < ty + tabH) { switchTab(i); return true; }
        }
        List<Row> rows = rows();
        for (int i = 0; i < rows.size(); i++) {
            if (x < px + side || x >= px + pw || y < rowY(i) || y >= rowY(i) + rowH) continue;
            Row row = rows.get(i);
            if (row instanceof Toggle t) t.set().accept(!t.get().get());
            else if (row instanceof Slider sl) active = sl;
            else if (row instanceof Button b) b.action().run();
            Config.save();
            return true;
        }
        return false;
    }

    private void switchTab(int i) {
        if (i == tab) return;
        tab = i;
        tabTime = 0;
        capturing = false;
        for (int k = 0; k < anim.length; k++) anim[k] = 0;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (active != null) {
            active = null;
            Config.save();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (capturing) {
            if (key != 256 && key != 340 && key > 0) { // Esc cancels, Left Shift is not allowed
                Config.get().key = key;
                Config.save();
            }
            capturing = false;
            return true;
        }
        if (key == 256 || key == Config.get().key) { close(); return true; }
        return super.keyPressed(input);
    }

    @Override
    public void close() { closing = true; }

    @Override
    public void removed() {
        Config.save();
        client.options.write();
    }

    @Override
    public boolean shouldPause() { return false; }
}

package ru.perry.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.nio.file.*;
import java.util.*;

public class PerryVisualsClient implements ClientModInitializer {
    static final MinecraftClient MC = MinecraftClient.getInstance();
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final Path CONFIG = Paths.get(System.getProperty("user.home"), ".perryvisuals", "perry_config.json");
    public static Settings settings;
    static KeyBinding guiKey;

    @Override
    public void onInitializeClient() {
        settings = Settings.load();
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.perryvisuals.clickgui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (guiKey.wasPressed()) client.setScreen(new PerryClickGui());
            if (settings.fullBright && client.options != null) client.options.getGamma().setValue(16.0);
            if (settings.autoSprint && client.player != null && client.player.input != null && client.player.input.hasForwardMovement()) {
                client.player.setSprinting(true);
            }
            if (settings.hitParticles && client.player != null && client.world != null && client.options.attackKey.wasPressed() && client.crosshairTarget instanceof EntityHitResult hit) {
                Entity target = hit.getEntity();
                int count = (int) (10 * settings.particleIntensity);
                for (int i = 0; i < count; i++) {
                    client.world.addParticleClient(ParticleTypes.CRIT, false, false,
                            target.getX(), target.getBodyY(.5), target.getZ(),
                            (Math.random() - .5) * .25, Math.random() * .2, (Math.random() - .5) * .25);
                }
            }
        });
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> renderHud(drawContext));
    }

    static void renderHud(DrawContext ctx) {
        if (MC.player == null) return;
        int y = 8;
        if (settings.watermark) {
            ctx.drawText(MC.textRenderer, "PERRY Visuals | FPS: " + MC.getCurrentFps(), 8, y, 0xFFFFCA28, true);
            y += 12;
        }
        if (settings.keystrokes) {
            String keys = (MC.options.forwardKey.isPressed() ? "W" : "-") + " "
                    + (MC.options.leftKey.isPressed() ? "A" : "-") + " "
                    + (MC.options.backKey.isPressed() ? "S" : "-") + " "
                    + (MC.options.rightKey.isPressed() ? "D" : "-");
            ctx.drawText(MC.textRenderer, keys, 8, y, 0xFFFFFFFF, true);
            y += 12;
        }
        if (settings.potionHud && !MC.player.getStatusEffects().isEmpty()) {
            ctx.drawText(MC.textRenderer, "Эффекты: " + MC.player.getStatusEffects().size(), 8, y, 0xFFFFCA28, true);
            y += 12;
        }
        if (settings.targetHud && MC.crosshairTarget instanceof EntityHitResult hit) {
            Entity e = hit.getEntity();
            String s = e.getName().getString();
            if (e instanceof LivingEntity living) s += "  ❤ " + String.format("%.1f", living.getHealth());
            int w = MC.textRenderer.getWidth(s);
            int cx = MC.getWindow().getScaledWidth() / 2 - w / 2;
            int cy = MC.getWindow().getScaledHeight() / 2 + 24;
            fillRound(ctx, cx - 6, cy - 4, cx + w + 6, cy + 12, 5, 0xAA15171E);
            ctx.drawText(MC.textRenderer, s, cx, cy, 0xFFFFCA28, true);
        }
        if (settings.customCrosshair) {
            int cx = MC.getWindow().getScaledWidth() / 2;
            int cy = MC.getWindow().getScaledHeight() / 2;
            ctx.fill(cx - 4, cy, cx + 5, cy + 1, 0xFFFFCA28);
            ctx.fill(cx, cy - 4, cx + 1, cy + 5, 0xFFFFCA28);
        }
    }

    /* ---------- settings ---------- */
    public static class Settings {
        public boolean hitParticles = true, jumpCircles = true, customHitboxes = false, customHand = false, aspectRatio = false,
                fullBright = false, customCrosshair = true, targetHud = true, potionHud = true, keystrokes = true, watermark = true,
                chinaHat = false, wings = false, autoReconnect = false, autoSprint = false;
        public float hitboxScale = 1.35F, handScale = 0.82F, handX = 0F, handY = 0F, handZ = 0F, aspectRatioValue = 1.7777778F, particleIntensity = 1.0F;
        public int keyHitParticles = 0, keyJumpCircles = 0, keyFullBright = 0, keyAutoSprint = 0;
        public int accentColor = 0xFFFFCA28;
        public List<String> recentNicks = new ArrayList<>();

        static Settings load() {
            try {
                if (Files.exists(CONFIG)) {
                    Settings s = GSON.fromJson(Files.readString(CONFIG), Settings.class);
                    if (s != null) { if (s.recentNicks == null) s.recentNicks = new ArrayList<>(); return s; }
                }
            } catch (Exception e) { e.printStackTrace(); }
            return new Settings();
        }

        void save() {
            try { Files.createDirectories(CONFIG.getParent()); Files.writeString(CONFIG, GSON.toJson(this)); }
            catch (Exception e) { e.printStackTrace(); }
        }

        void rememberNick(String nick) {
            if (nick == null || nick.isBlank()) return;
            recentNicks.removeIf(n -> n.equalsIgnoreCase(nick));
            recentNicks.add(0, nick);
            if (recentNicks.size() > 8) recentNicks = new ArrayList<>(recentNicks.subList(0, 8));
            save();
        }
    }

    /* ---------- module model ---------- */
    static class Module {
        final String name; final String desc; final String tab;
        boolean on; int bind;
        final List<Opt> opts = new ArrayList<>();
        Module(String tab, String name, String desc, boolean on) { this.tab = tab; this.name = name; this.desc = desc; this.on = on; }
        Module slider(String key, String label, float min, float max) { opts.add(new Opt(key, label, min, max)); return this; }
    }
    static class Opt { final String key, label; final float min, max; Opt(String k, String l, float mi, float ma){key=k;label=l;min=mi;max=ma;} }

    static List<Module> modules() {
        // Build a fresh view backed by settings each time
        List<Module> list = new ArrayList<>();
        list.add(new Module("Visuals", "Hit Particles", "Частицы при ударе по цели.", settings.hitParticles).slider("particleIntensity","Интенсивность частиц",0.2f,2.0f));
        list.add(new Module("Visuals", "Jump Circles", "Круги при прыжке.", settings.jumpCircles));
        list.add(new Module("Visuals", "Custom Hitboxes", "Увеличенный хитбокс сущностей.", settings.customHitboxes).slider("hitboxScale","Размер хитбокса",1.0f,2.5f));
        list.add(new Module("Visuals", "Custom Hand", "Настройка отображения руки.", settings.customHand).slider("handScale","Масштаб руки",0.45f,1.5f));
        list.add(new Module("Visuals", "Aspect Ratio", "Своя пропорция экрана.", settings.aspectRatio).slider("aspectRatioValue","Пропорция",1.2f,2.4f));
        list.add(new Module("Visuals", "Full Bright", "Максимальная яркость.", settings.fullBright));
        list.add(new Module("Visuals", "Custom Crosshair", "Золотой прицел PERRY.", settings.customCrosshair));
        list.add(new Module("HUD", "Target HUD", "Показывает цель и здоровье.", settings.targetHud));
        list.add(new Module("HUD", "Potion HUD", "Количество активных эффектов.", settings.potionHud));
        list.add(new Module("HUD", "Keystrokes", "Показывает нажатия WASD.", settings.keystrokes));
        list.add(new Module("HUD", "Watermark", "Вотермарка PERRY Visuals.", settings.watermark));
        list.add(new Module("Utilities", "Auto Reconnect", "Автопереподключение (заготовка).", settings.autoReconnect));
        list.add(new Module("Utilities", "Auto Sprint", "Автоматический спринт.", settings.autoSprint));
        list.add(new Module("Cosmetics", "China Hat", "Косметическая шляпа (визуал).", settings.chinaHat));
        list.add(new Module("Cosmetics", "Wings", "Косметические крылья (визуал).", settings.wings));
        // bind values
        for (Module m : list) m.bind = getBind(m.name);
        // sync on state
        for (Module m : list) m.on = getOn(m.name);
        return list;
    }

    static boolean getOn(String name) {
        switch (name) {
            case "Hit Particles": return settings.hitParticles;
            case "Jump Circles": return settings.jumpCircles;
            case "Custom Hitboxes": return settings.customHitboxes;
            case "Custom Hand": return settings.customHand;
            case "Aspect Ratio": return settings.aspectRatio;
            case "Full Bright": return settings.fullBright;
            case "Custom Crosshair": return settings.customCrosshair;
            case "Target HUD": return settings.targetHud;
            case "Potion HUD": return settings.potionHud;
            case "Keystrokes": return settings.keystrokes;
            case "Watermark": return settings.watermark;
            case "Auto Reconnect": return settings.autoReconnect;
            case "Auto Sprint": return settings.autoSprint;
            case "China Hat": return settings.chinaHat;
            case "Wings": return settings.wings;
            default: return false;
        }
    }
    static void setOn(String name, boolean v) {
        switch (name) {
            case "Hit Particles": settings.hitParticles = v; break;
            case "Jump Circles": settings.jumpCircles = v; break;
            case "Custom Hitboxes": settings.customHitboxes = v; break;
            case "Custom Hand": settings.customHand = v; break;
            case "Aspect Ratio": settings.aspectRatio = v; break;
            case "Full Bright": settings.fullBright = v; break;
            case "Custom Crosshair": settings.customCrosshair = v; break;
            case "Target HUD": settings.targetHud = v; break;
            case "Potion HUD": settings.potionHud = v; break;
            case "Keystrokes": settings.keystrokes = v; break;
            case "Watermark": settings.watermark = v; break;
            case "Auto Reconnect": settings.autoReconnect = v; break;
            case "Auto Sprint": settings.autoSprint = v; break;
            case "China Hat": settings.chinaHat = v; break;
            case "Wings": settings.wings = v; break;
        }
        settings.save();
    }
    static int getBind(String name) {
        switch (name) {
            case "Hit Particles": return settings.keyHitParticles;
            case "Jump Circles": return settings.keyJumpCircles;
            case "Full Bright": return settings.keyFullBright;
            case "Auto Sprint": return settings.keyAutoSprint;
            default: return 0;
        }
    }
    static void setBind(String name, int key) {
        switch (name) {
            case "Hit Particles": settings.keyHitParticles = key; break;
            case "Jump Circles": settings.keyJumpCircles = key; break;
            case "Full Bright": settings.keyFullBright = key; break;
            case "Auto Sprint": settings.keyAutoSprint = key; break;
            default: return;
        }
        settings.save();
    }
    static float getOpt(String key) {
        switch (key) {
            case "particleIntensity": return settings.particleIntensity;
            case "hitboxScale": return settings.hitboxScale;
            case "handScale": return settings.handScale;
            case "aspectRatioValue": return settings.aspectRatioValue;
            default: return 1f;
        }
    }
    static void setOpt(String key, float v) {
        switch (key) {
            case "particleIntensity": settings.particleIntensity = v; break;
            case "hitboxScale": settings.hitboxScale = v; break;
            case "handScale": settings.handScale = v; break;
            case "aspectRatioValue": settings.aspectRatioValue = v; break;
        }
        settings.save();
    }

    static String keyName(int key) {
        if (key <= 0) return "Нет";
        String n = GLFW.glfwGetKeyName(key, 0);
        if (n != null && !n.isBlank()) return n.toUpperCase();
        switch (key) {
            case GLFW.GLFW_KEY_LEFT_SHIFT: return "LSHIFT";
            case GLFW.GLFW_KEY_RIGHT_SHIFT: return "RSHIFT";
            case GLFW.GLFW_KEY_LEFT_CONTROL: return "LCTRL";
            case GLFW.GLFW_KEY_RIGHT_CONTROL: return "RCTRL";
            case GLFW.GLFW_KEY_LEFT_ALT: return "LALT";
            case GLFW.GLFW_KEY_RIGHT_ALT: return "RALT";
            case GLFW.GLFW_KEY_SPACE: return "SPACE";
            case GLFW.GLFW_KEY_TAB: return "TAB";
            default: return "#" + key;
        }
    }
    /* ---------- drawing helpers ---------- */
    static void fillRound(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int color) {
        // Simple rounded rect: center + edge strips (good enough, avoids extra deps)
        ctx.fill(x1 + r, y1, x2 - r, y2, color);
        ctx.fill(x1, y1 + r, x1 + r, y2 - r, color);
        ctx.fill(x2 - r, y1 + r, x2, y2 - r, color);
        // corners (stair-step)
        int rr = Math.max(1, r);
        for (int i = 0; i < rr; i++) {
            int w = (int) Math.round(rr - Math.sqrt(rr * rr - (rr - i - 1) * (rr - i - 1)));
            ctx.fill(x1 + w, y1 + i, x1 + rr, y1 + i + 1, color);
            ctx.fill(x2 - rr, y1 + i, x2 - w, y1 + i + 1, color);
            ctx.fill(x1 + w, y2 - i - 1, x1 + rr, y2 - i, color);
            ctx.fill(x2 - rr, y2 - i - 1, x2 - w, y2 - i, color);
        }
    }
    static void fillRoundBorder(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int fill, int border) {
        fillRound(ctx, x1 - 1, y1 - 1, x2 + 1, y2 + 1, r + 1, border);
        fillRound(ctx, x1, y1, x2, y2, r, fill);
    }
    static boolean in(double mx, double my, int x1, int y1, int x2, int y2) { return mx >= x1 && mx <= x2 && my >= y1 && my <= y2; }

    /* ---------- Click GUI ---------- */
    static class PerryClickGui extends Screen {
        private final String[] tabs = {"Visuals", "HUD", "Utilities", "Cosmetics"};
        private int tab = 0;
        private String search = "";
        private boolean searchFocused = false;
        private int scroll = 0;
        private int contentHeight = 0;
        private String expanded = null; // module name
        private String bindingModule = null;
        private long openedAt = System.currentTimeMillis();
        private final List<Bubble> bubbles = new ArrayList<>();

        PerryClickGui() {
            super(Text.literal("PERRY Visuals"));
            Random rnd = new Random();
            for (int i = 0; i < 18; i++) bubbles.add(new Bubble(rnd.nextFloat(), rnd.nextFloat(), 6 + rnd.nextFloat() * 18, 0.15f + rnd.nextFloat() * 0.35f, 0.0006f + rnd.nextFloat() * 0.0012f));
        }

        private int panelW() { return Math.min(520, this.width - 40); }
        private int panelH() { return Math.min(360, this.height - 40); }
        private int left() { return (this.width - panelW()) / 2; }
        private int top() { return (this.height - panelH()) / 2; }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            int l = left(), t = top(), w = panelW(), h = panelH();
            ctx.fill(0, 0, this.width, this.height, 0xAA090A0D);
            // bubbles behind panel
            float time = (System.currentTimeMillis() - openedAt) / 1000f;
            for (Bubble b : bubbles) {
                float by = (b.y - time * b.speed) % 1f; if (by < 0) by += 1f;
                float bx = b.x + (float)Math.sin(time * 0.6 + b.y * 10) * 0.015f;
                int px = l + (int)(bx * w);
                int py = t + (int)(by * h);
                int alpha = (int)(b.a * 255);
                int col = (alpha << 24) | 0xFFCA28;
                fillRound(ctx, px - (int)b.r, py - (int)b.r, px + (int)b.r, py + (int)b.r, (int)b.r, col & 0x28FFFFFF);
                // ring
                ctx.fill(px - (int)b.r, py - (int)b.r, px + (int)b.r, py - (int)b.r + 1, (alpha/3 << 24) | 0xFFCA28);
            }

            fillRound(ctx, l, t, l + w, t + h, 14, 0xF215171E);
            fillRoundBorder(ctx, l, t, l + w, t + 4, 2, 0xFFFFCA28, 0x00000000);
            // header
            ctx.drawText(MC.textRenderer, "PERRY VISUALS", l + 16, t + 14, 0xFFFFCA28, true);
            ctx.drawText(MC.textRenderer, "Меню модулей • ПКМ — настройки", l + 16, t + 26, 0xFF8A8F9A, false);

            // search box
            int sx = l + w - 190, sy = t + 12, sw = 174, sh = 24;
            fillRoundBorder(ctx, sx, sy, sx + sw, sy + sh, 8, searchFocused ? 0xFF1E2028 : 0xFF12141A, searchFocused ? 0xFFFFCA28 : 0xFF2E3340);
            String stext = search.isEmpty() && !searchFocused ? "Поиск по модулям..." : search + (searchFocused && (System.currentTimeMillis()/500)%2==0 ? "|" : "");
            ctx.drawText(MC.textRenderer, stext, sx + 10, sy + 8, search.isEmpty() && !searchFocused ? 0xFF777D8A : 0xFFF2F2F2, false);

            // tabs (hidden when searching)
            int tabsY = t + 48;
            if (search.isEmpty()) {
                int tx = l + 14;
                for (int i = 0; i < tabs.length; i++) {
                    String name = tabName(tabs[i]);
                    int tw = MC.textRenderer.getWidth(name) + 18;
                    boolean active = i == tab;
                    fillRound(ctx, tx, tabsY, tx + tw, tabsY + 24, 8, active ? 0xFFFFCA28 : 0xFF232733);
                    ctx.drawText(MC.textRenderer, name, tx + 9, tabsY + 8, active ? 0xFF14140F : 0xFFD5D7DD, false);
                    tx += tw + 8;
                }
            } else {
                ctx.drawText(MC.textRenderer, "Результаты поиска по всем вкладкам", l + 16, tabsY + 8, 0xFFB9A45A, false);
            }

            // content
            int contentTop = t + 82;
            int contentBottom = t + h - 14;
            int contentW = w - 28;
            ctx.enableScissor(l + 8, contentTop - 2, l + w - 8, contentBottom);

            List<Module> list = filteredModules();
            int y = contentTop - scroll;
            int cardHBase = 44;
            for (Module m : list) {
                boolean isExpanded = m.name.equals(expanded);
                int cardH = cardHBase;
                if (isExpanded) {
                    cardH += 10 + m.opts.size() * 28;
                    cardH += 34; // bind row
                    cardH += 8;
                }
                boolean hover = in(mouseX, mouseY, l + 14, y, l + 14 + contentW, y + cardH) && mouseY >= contentTop - 2 && mouseY <= contentBottom;
                int cardColor = hover ? 0xFF232732 : 0xFF1B1E27;
                int border = m.on ? 0x55FFCA28 : 0xFF2A2F3A;
                fillRoundBorder(ctx, l + 14, y, l + 14 + contentW, y + cardH, 10, cardColor, border);
                // glow when hover
                if (hover) fillRound(ctx, l + 14, y, l + 14 + contentW, y + 2, 1, 0x44FFCA28);

                ctx.drawText(MC.textRenderer, m.name, l + 26, y + 10, 0xFFF2F2F2, true);
                ctx.drawText(MC.textRenderer, m.desc, l + 26, y + 24, 0xFF8B909B, false);

                // toggle
                drawToggle(ctx, l + 14 + contentW - 52, y + 12, 38, 20, m.on);

                // expanded settings
                if (isExpanded) {
                    int sy2 = y + cardHBase + 6;
                    for (Opt opt : m.opts) {
                        float val = getOpt(opt.key);
                        ctx.drawText(MC.textRenderer, opt.label + ": " + String.format("%.2f", val), l + 28, sy2, 0xFFE6C96A, false);
                        drawSlider(ctx, l + 28, sy2 + 12, contentW - 120, val, opt.min, opt.max);
                        sy2 += 28;
                    }
                    // bind row
                    String bindLabel = "Клавиша: " + keyName(getBind(m.name));
                    boolean binding = m.name.equals(bindingModule);
                    fillRoundBorder(ctx, l + 28, sy2 + 4, l + 180, sy2 + 28, 7, binding ? 0xFF3A2E12 : 0xFF14161D, binding ? 0xFFFFCA28 : 0xFF3A3F4C);
                    ctx.drawText(MC.textRenderer, binding ? "Нажмите клавишу..." : bindLabel, l + 36, sy2 + 12, binding ? 0xFFFFCA28 : 0xFFD8D8D8, false);
                    // reset bind
                    fillRoundBorder(ctx, l + 188, sy2 + 4, l + 250, sy2 + 28, 7, 0xFF1A1414, 0xFF5A3030);
                    ctx.drawText(MC.textRenderer, "Сброс", l + 204, sy2 + 12, 0xFFE8A0A0, false);
                    // hint
                    ctx.drawText(MC.textRenderer, "ПКМ — свернуть", l + 260, sy2 + 12, 0xFF777D8A, false);
                }

                y += cardH + 10;
            }
            contentHeight = y - (contentTop - scroll) + scroll;
            ctx.disableScissor();

            // scroll hint
            if (contentHeight > (contentBottom - contentTop)) {
                ctx.drawText(MC.textRenderer, "Колёсико — прокрутка", l + 16, t + h - 12, 0xFF6F7684, false);
            }

            super.render(ctx, mouseX, mouseY, delta);
        }

        private List<Module> filteredModules() {
            List<Module> all = modules();
            List<Module> out = new ArrayList<>();
            String q = search.trim().toLowerCase(Locale.ROOT);
            for (Module m : all) {
                if (!q.isEmpty()) {
                    if (m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q) || tabName(m.tab).toLowerCase(Locale.ROOT).contains(q)) out.add(m);
                } else {
                    if (m.tab.equals(tabs[tab])) out.add(m);
                }
            }
            return out;
        }

        private String tabName(String t) {
            switch (t) {
                case "Visuals": return "Визуал";
                case "HUD": return "HUD";
                case "Utilities": return "Утилиты";
                case "Cosmetics": return "Косметика";
                default: return t;
            }
        }

        private void drawToggle(DrawContext ctx, int x, int y, int w, int h, boolean on) {
            int bg = on ? 0xFF2ECC71 : 0xFFE74C3C;
            fillRound(ctx, x, y, x + w, y + h, h / 2, bg);
            int knobR = h - 4;
            int kx = on ? (x + w - knobR - 2) : (x + 2);
            fillRound(ctx, kx, y + 2, kx + knobR, y + 2 + knobR, knobR / 2, 0xFFF6F6F6);
        }

        private void drawSlider(DrawContext ctx, int x, int y, int w, float v, float min, float max) {
            fillRound(ctx, x, y, x + w, y + 5, 2, 0xFF3A3F4A);
            float t = MathHelper.clamp((v - min) / (max - min), 0f, 1f);
            int fill = (int) (w * t);
            if (fill > 0) fillRound(ctx, x, y, x + fill, y + 5, 2, 0xFFFFCA28);
            fillRound(ctx, x + fill - 3, y - 2, x + fill + 3, y + 7, 3, 0xFFFFF0B8);
        }
        @Override
        public boolean mouseClicked(Click click, boolean doubled) {
            double mx = click.x(), my = click.y();
            int button = click.button();
            int l = left(), t = top(), w = panelW(), h = panelH();

            // search focus
            int sx = l + w - 190, sy = t + 12, sw = 174, sh = 24;
            if (in(mx, my, sx, sy, sx + sw, sy + sh)) { searchFocused = true; return true; } else { searchFocused = false; }

            // tabs
            if (search.isEmpty()) {
                int tx = l + 14; int tabsY = t + 48;
                for (int i = 0; i < tabs.length; i++) {
                    String name = tabName(tabs[i]);
                    int tw = MC.textRenderer.getWidth(name) + 18;
                    if (in(mx, my, tx, tabsY, tx + tw, tabsY + 24)) { tab = i; scroll = 0; expanded = null; return true; }
                    tx += tw + 8;
                }
            }

            // content
            int contentTop = t + 82;
            int contentBottom = t + h - 14;
            if (!in(mx, my, l + 14, contentTop, l + w - 14, contentBottom)) return super.mouseClicked(click, doubled);

            List<Module> list = filteredModules();
            int y = contentTop - scroll;
            int contentW = w - 28;
            for (Module m : list) {
                boolean isExpanded = m.name.equals(expanded);
                int cardH = 44;
                if (isExpanded) { cardH += 10 + m.opts.size() * 28 + 34 + 8; }

                if (in(mx, my, l + 14, y, l + 14 + contentW, y + cardH)) {
                    // toggle area
                    int tx1 = l + 14 + contentW - 52, ty1 = y + 12;
                    if (button == 0 && in(mx, my, tx1, ty1, tx1 + 38, ty1 + 20)) {
                        setOn(m.name, !getOn(m.name));
                        return true;
                    }
                    // right click -> expand/collapse
                    if (button == 1) {
                        expanded = isExpanded ? null : m.name;
                        return true;
                    }
                    // expanded interactions
                    if (isExpanded && button == 0) {
                        int sy2 = y + 44 + 6;
                        for (Opt opt : m.opts) {
                            int sliderX = l + 28; int sliderY = sy2 + 12; int sliderW = contentW - 120;
                            if (in(mx, my, sliderX, sliderY - 4, sliderX + sliderW, sliderY + 10)) {
                                float tval = MathHelper.clamp((float)(mx - sliderX) / (float)sliderW, 0f, 1f);
                                float val = opt.min + tval * (opt.max - opt.min);
                                setOpt(opt.key, val);
                                return true;
                            }
                            sy2 += 28;
                        }
                        // bind
                        if (in(mx, my, l + 28, sy2 + 4, l + 180, sy2 + 28)) { bindingModule = m.name; return true; }
                        if (in(mx, my, l + 188, sy2 + 4, l + 250, sy2 + 28)) { setBind(m.name, 0); bindingModule = null; return true; }
                    }
                    // left click on card body toggles too (nice UX)
                    if (button == 0 && !isExpanded) { setOn(m.name, !getOn(m.name)); return true; }
                    return true;
                }
                y += cardH + 10;
            }

            return super.mouseClicked(click, doubled);
        }

        @Override
        public boolean mouseDragged(Click click, double dx, double dy) {
            if (click.button() != 0) return super.mouseDragged(click, dx, dy);
            double mx = click.x(), my = click.y();
            int l = left(), t = top(), w = panelW(), h = panelH();
            int contentTop = t + 82; int contentBottom = t + h - 14;
            if (!in(mx, my, l + 14, contentTop, l + w - 14, contentBottom)) return super.mouseDragged(click, dx, dy);
            List<Module> list = filteredModules();
            int y = contentTop - scroll; int contentW = w - 28;
            for (Module m : list) {
                boolean isExpanded = m.name.equals(expanded);
                int cardH = 44;
                if (isExpanded) { cardH += 10 + m.opts.size() * 28 + 34 + 8; }
                if (isExpanded && in(mx, my, l + 14, y, l + 14 + contentW, y + cardH)) {
                    int sy2 = y + 44 + 6;
                    for (Opt opt : m.opts) {
                        int sliderX = l + 28; int sliderY = sy2 + 12; int sliderW = contentW - 120;
                        if (my >= sliderY - 8 && my <= sliderY + 14 && mx >= sliderX - 10 && mx <= sliderX + sliderW + 10) {
                            float tval = MathHelper.clamp((float)(mx - sliderX) / (float)sliderW, 0f, 1f);
                            float val = opt.min + tval * (opt.max - opt.min);
                            setOpt(opt.key, val);
                            return true;
                        }
                        sy2 += 28;
                    }
                }
                y += cardH + 10;
            }
            return super.mouseDragged(click, dx, dy);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
            int l = left(), t = top(), h = panelH();
            int contentTop = t + 82; int contentBottom = t + h - 14;
            int view = contentBottom - contentTop;
            if (contentHeight > view) {
                scroll -= (int)(verticalAmount * 18);
                scroll = MathHelper.clamp(scroll, 0, Math.max(0, contentHeight - view));
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }

        @Override
        public boolean charTyped(CharInput input) {
            if (searchFocused) {
                char c = (char) input.codepoint();
                if (!Character.isISOControl(c) && search.length() < 32) { search += c; scroll = 0; return true; }
            }
            return super.charTyped(input);
        }

        @Override
        public boolean keyPressed(KeyInput input) {
            int keyCode = input.key();
            if (bindingModule != null) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) { bindingModule = null; return true; }
                if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) { setBind(bindingModule, 0); bindingModule = null; return true; }
                setBind(bindingModule, keyCode);
                bindingModule = null;
                return true;
            }
            if (searchFocused) {
                if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) { search = search.substring(0, search.length() - 1); scroll = 0; return true; }
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) { searchFocused = false; return true; }
                if (keyCode == GLFW.GLFW_KEY_ENTER) { searchFocused = false; return true; }
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { this.close(); return true; }
            return super.keyPressed(input);
        }

        @Override
        public boolean shouldPause() { return false; }
    }

    static class Bubble { float x,y,r,a,speed; Bubble(float x,float y,float r,float a,float speed){this.x=x;this.y=y;this.r=r;this.a=a;this.speed=speed;} }
}

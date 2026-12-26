package ru.perry.visuals;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.Session;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Identifier;

import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.UUID;

/** Custom black-and-gold PERRY Visuals main menu for 1.16.5. */
public class PerryTitleScreen extends Screen {
    private static final String VERSION = "1.3.10";
    private static final int GOLD = 0xFFFFCA28;
    private static final int GOLD_LIGHT = 0xFFFFE08A;
    private static final int GOLD_PALE = 0xFFFFD45A;
    private static final int GOLD_DIM = 0xFFB9A45A;
    private static final int DARK = 0xFF0D0E12;
    private static final int PANEL = 0xFF15171E;
    private static final int PANEL_HOVER = 0xFF232833;
    private static final int TEXT = 0xFFF2F2F2;
    private static final int MUTED = 0xFF8D93A0;
    private static final int INK = 0xFF14140F;

    private static final String[] ICON_LABELS = {
        "Настройки", "Язык", "Смена аккаунта", "Выйти из игры"
    };

    private final Particle[] particles = new Particle[44];
    private String profileName = "Player";
    private UUID profileUuid;
    private String profileKey = "";
    private Identifier skinTexture;

    public PerryTitleScreen() {
        super(new LiteralText("PERRY Visuals"));
        Random random = new Random(0x5045525259L);
        for (int i = 0; i < particles.length; i++) particles[i] = new Particle(random);
    }

    @Override
    protected void init() {
        refreshProfile();
    }

    private void refreshProfile() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        Session session = mc.getSession();
        String name = session != null && session.getUsername() != null && !session.getUsername().isEmpty()
            ? session.getUsername() : "Player";
        UUID uuid = null;
        try {
            if (session != null && session.getProfile() != null) uuid = session.getProfile().getId();
        } catch (Throwable ignored) {
        }
        if (uuid == null) {
            uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        }
        String key = uuid + ":" + name;
        if (key.equals(profileKey)) return;
        profileKey = key;
        profileName = name;
        profileUuid = uuid;
        try {
            skinTexture = DefaultSkinHelper.getTexture(profileUuid);
            final String requestedName = profileName;
            mc.getSkinProvider().loadSkin(new GameProfile(profileUuid, profileName),
                (type, id, texture) -> {
                    if (type == MinecraftProfileTexture.Type.SKIN) {
                        mc.execute(() -> {
                            if (requestedName.equals(profileName)) skinTexture = id;
                        });
                    }
                }, true);
        } catch (Throwable ignored) {
            if (skinTexture == null) skinTexture = DefaultSkinHelper.getTexture(profileUuid);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        drawBackdrop(matrices);
        Layout l = layout();

        int btnHover = buttonAt(mouseX, mouseY, l);
        drawProfileCard(matrices, mouseX, mouseY, l);
        drawLogo(matrices, l);
        drawButton(matrices, l.btnX, l.btnY, l.btnW, l.btnH, "Одиночная игра", btnHover == 0, false);
        drawButton(matrices, l.btnX, l.btnY + (l.btnH + l.btnGap), l.btnW, l.btnH, "Сетевая игра",
            btnHover == 1, false);
        drawButton(matrices, l.btnX, l.btnY + 2 * (l.btnH + l.btnGap), l.btnW, l.btnH,
            "Конфиги и Настройки", btnHover == 2, true);

        int iconHover = iconAt(mouseX, mouseY, l);
        for (int i = 0; i < 4; i++) {
            int x = l.iconX + i * (l.iconSize + l.iconGap);
            drawIconButton(matrices, x, l.iconY, l.iconSize, i, iconHover == i);
        }
        if (iconHover >= 0) {
            int x = l.iconX + iconHover * (l.iconSize + l.iconGap);
            drawTooltip(matrices, ICON_LABELS[iconHover], x + l.iconSize / 2, l.iconY - 24);
        }

        SmoothGui.drawText(matrices, "PERRY Visuals " + VERSION, 16, this.height - 24, GOLD_DIM);
        super.render(matrices, mouseX, mouseY, delta);
    }

    private void drawBackdrop(MatrixStack matrices) {
        SmoothGui.fillRect(matrices, 0, 0, this.width, this.height, DARK);
        int bands = 24;
        for (int i = 0; i < bands; i++) {
            int y1 = this.height * i / bands;
            int y2 = this.height * (i + 1) / bands;
            int r = 0x12 - 9 * i / bands;
            int g = 0x14 - 10 * i / bands;
            int b = 0x1B - 13 * i / bands;
            SmoothGui.fillRect(matrices, 0, y1, this.width, y2, 0xFF000000 | (r << 16) | (g << 8) | b);
        }

        int glowR = Math.max(130, Math.min(this.width, this.height) / 2);
        SmoothGui.drawCircle(matrices, this.width / 2, this.height / 2 - 34, glowR, 0x08FFCA28);
        SmoothGui.drawCircle(matrices, this.width / 2, this.height / 2 - 34, glowR * 2 / 3, 0x0AFFCA28);
        SmoothGui.drawCircle(matrices, this.width / 2, this.height - 10, Math.max(80, this.width / 3), 0x08000000);

        float time = (System.currentTimeMillis() % 1000000L) / 1000f;
        for (Particle p : particles) {
            float y = p.y - time * p.speed;
            y = y - (float) Math.floor(y);
            float x = p.x + (float) Math.sin(time * p.sway + p.phase) * 0.018f;
            x = x - (float) Math.floor(x);
            int px = (int) (x * this.width);
            int py = (int) (y * this.height);
            int alpha = (int) (34 + 48 * (0.5f + 0.5f * (float) Math.sin(time * 1.7f + p.phase)));
            int color = (alpha << 24) | 0xFFCA28;
            SmoothGui.drawCircle(matrices, px, py, p.radius, color);
            if (p.radius >= 2) {
                SmoothGui.drawCircle(matrices, px, py, p.radius + 1, ((alpha / 3) << 24) | 0xFFCA28);
            }
        }
    }

    private Layout layout() {
        Layout l = new Layout();
        boolean compact = this.height < 300;
        int btnH = compact ? 28 : 38;
        int btnGap = compact ? 4 : 10;
        int iconSize = compact ? 25 : 36;
        int iconGap = compact ? 8 : 12;
        int logoR = compact ? 17 : 31;
        float titleScale = compact ? 1.4f : (this.width < 620 ? 2.0f : 2.35f);
        int titleH = Math.max(1, Math.round(20 * titleScale));
        int secGap = compact ? 5 : 18;
        int rowGap = compact ? 16 : 30;

        int total = logoR * 2 + 4 + titleH + 20 + secGap + 3 * btnH + 2 * btnGap + rowGap + iconSize;
        int top = Math.max(compact ? 4 : 8, (this.height - total) / 2);
        l.logoR = logoR;
        l.logoCx = this.width / 2;
        l.logoCy = top + logoR;

        int y = top + logoR * 2 + 4;
        l.titleY = y;
        l.titleScale = titleScale;
        y += titleH;
        l.subtitleY = y;
        y += 20 + secGap;

        l.btnW = Math.min(360, Math.max(140, this.width - 80));
        l.btnH = btnH;
        l.btnGap = btnGap;
        l.btnX = (this.width - l.btnW) / 2;
        l.btnY = y;
        y += 3 * btnH + 2 * btnGap;

        l.iconSize = iconSize;
        l.iconGap = iconGap;
        int rowW = 4 * iconSize + 3 * iconGap;
        l.iconX = (this.width - rowW) / 2;
        l.iconY = y + rowGap;

        l.profileX = 18;
        l.profileY = 16;
        l.profileH = 52;
        int switchW = SmoothGui.textWidth("Сменить");
        int nickW = SmoothGui.textWidth(profileName);
        l.profileW = Math.min(Math.max(170, this.width - 36),
            Math.max(202, 52 + Math.max(68, nickW) + 12 + switchW + 14));
        return l;
    }

    private void drawProfileCard(MatrixStack matrices, int mouseX, int mouseY, Layout l) {
        refreshProfile();
        boolean hover = in(mouseX, mouseY, l.profileX, l.profileY,
            l.profileX + l.profileW, l.profileY + l.profileH);
        if (hover) {
            SmoothGui.drawRound(matrices, l.profileX - 2, l.profileY - 2,
                l.profileX + l.profileW + 2, l.profileY + l.profileH + 2, 15, 0x18FFCA28);
        }
        SmoothGui.drawRoundBorder(matrices, l.profileX, l.profileY,
            l.profileX + l.profileW, l.profileY + l.profileH,
            13, hover ? PANEL_HOVER : PANEL, hover ? GOLD_PALE : 0x99FFCA28);

        int size = 32;
        int hx = l.profileX + 10;
        int hy = l.profileY + 10;
        SmoothGui.drawRoundBorder(matrices, hx - 3, hy - 3, hx + size + 3, hy + size + 3, 8, DARK,
            hover ? GOLD_PALE : GOLD_DIM);
        drawSkin(matrices, hx, hy, size);

        SmoothGui.drawText(matrices, "ПРОФИЛЬ", l.profileX + 52, l.profileY + 7, GOLD_DIM);
        SmoothGui.drawText(matrices, profileName, l.profileX + 52, l.profileY + 22, hover ? GOLD_LIGHT : TEXT);
        String action = "Сменить";
        int aw = SmoothGui.textWidth(action);
        if (l.profileW > 52 + SmoothGui.textWidth(profileName) + 12 + aw + 8) {
            SmoothGui.drawText(matrices, action, l.profileX + l.profileW - aw - 12, l.profileY + 17,
                hover ? GOLD : MUTED);
        } else {
            SmoothGui.drawText(matrices, ">", l.profileX + l.profileW - 16, l.profileY + 17, hover ? GOLD : MUTED);
        }
    }

    private void drawSkin(MatrixStack matrices, int x, int y, int size) {
        Identifier tex = skinTexture != null ? skinTexture : DefaultSkinHelper.getTexture(profileUuid);
        try {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.color4f(1f, 1f, 1f, 1f);
            MinecraftClient.getInstance().getTextureManager().bindTexture(tex);
            DrawableHelper.drawTexture(matrices, x, y, size, size, 8f, 8f, 8, 8, 64, 64);
            DrawableHelper.drawTexture(matrices, x, y, size, size, 40f, 8f, 8, 8, 64, 64);
            return;
        } catch (Throwable ignored) {
        }
        SmoothGui.drawRound(matrices, x, y, x + size, y + size, 6, PANEL_HOVER);
        SmoothGui.drawCircle(matrices, x + size / 2, y + size / 2 - 3, size / 6, GOLD);
        SmoothGui.drawRound(matrices, x + size / 4, y + size / 2 + size / 8, x + size * 3 / 4,
            y + size - size / 7, 5, GOLD);
    }

    private void drawLogo(MatrixStack matrices, Layout l) {
        int cx = l.logoCx;
        int cy = l.logoCy;
        int r = l.logoR;
        SmoothGui.drawCircle(matrices, cx, cy, r + Math.max(6, r / 3), 0x14FFCA28);
        SmoothGui.drawCircle(matrices, cx, cy, r + Math.max(3, r / 6), 0x20FFCA28);
        SmoothGui.drawCircle(matrices, cx, cy, r + 2, GOLD);
        SmoothGui.drawCircle(matrices, cx, cy, r, 0xFF14161D);
        SmoothGui.drawCircle(matrices, cx, cy, Math.max(1, r - 3), 0x33FFE08A);
        SmoothGui.drawCircle(matrices, cx, cy, Math.max(1, r - 4), 0xFF14161D);

        float logoScale = Math.max(1.0f, r / 13f);
        String mark = "P";
        int mw = SmoothGui.scaledTextWidth(mark, logoScale);
        int mh = Math.round(20 * logoScale);
        SmoothGui.drawTextScaled(matrices, mark, cx - mw / 2 + 1, cy - mh / 2 + 2, 0xFF14140F, logoScale);
        SmoothGui.drawTextScaled(matrices, mark, cx - mw / 2, cy - mh / 2 + 1, GOLD_LIGHT, logoScale);

        String title = "PERRY Visuals";
        int tw = SmoothGui.scaledTextWidth(title, l.titleScale);
        int tx = cx - tw / 2;
        SmoothGui.drawTextScaled(matrices, title, tx + 2, l.titleY + 2, 0xFF14140F, l.titleScale);
        SmoothGui.drawTextScaled(matrices, title, tx, l.titleY, GOLD, l.titleScale);

        String subtitle = "BLACK & GOLD CLIENT";
        int sw = SmoothGui.textWidth(subtitle);
        SmoothGui.drawText(matrices, subtitle, cx - sw / 2, l.subtitleY, GOLD_DIM);
        int lineY = l.subtitleY + 22;
        SmoothGui.drawRound(matrices, cx - 42, lineY, cx + 42, lineY + 2, 1, 0x66FFCA28);
    }

    private void drawButton(MatrixStack matrices, int x, int y, int w, int h, String label,
                            boolean hover, boolean gold) {
        if (gold) {
            if (hover) SmoothGui.drawRound(matrices, x - 2, y - 2, x + w + 2, y + h + 2, 15, 0x24FFCA28);
            SmoothGui.drawRoundBorder(matrices, x, y, x + w, y + h, 12,
                hover ? GOLD_PALE : GOLD, hover ? 0xFFFFF0B8 : GOLD_LIGHT);
            drawCenteredText(matrices, label, x + w / 2, y + (h - 20) / 2, INK);
        } else {
            if (hover) SmoothGui.drawRound(matrices, x - 2, y - 2, x + w + 2, y + h + 2, 15, 0x18FFCA28);
            SmoothGui.drawRoundBorder(matrices, x, y, x + w, y + h, 12,
                hover ? PANEL_HOVER : PANEL, hover ? GOLD_PALE : 0xFF343944);
            drawCenteredText(matrices, label, x + w / 2, y + (h - 20) / 2, hover ? GOLD_LIGHT : TEXT);
        }
    }

    private void drawIconButton(MatrixStack matrices, int x, int y, int size, int index, boolean hover) {
        int fill = hover ? PANEL_HOVER : PANEL;
        SmoothGui.drawRoundBorder(matrices, x, y, x + size, y + size, 10, fill,
            hover ? GOLD_PALE : 0x88FFCA28);
        int col = hover ? GOLD_LIGHT : GOLD;
        int cx = x + size / 2;
        int cy = y + size / 2;

        if (index == 0) {
            SmoothGui.drawCircle(matrices, cx, cy, 6, col);
            SmoothGui.drawCircle(matrices, cx, cy, 4, fill);
            SmoothGui.drawRound(matrices, cx - 1, cy - 9, cx + 1, cy - 4, 1, col);
            SmoothGui.drawRound(matrices, cx - 1, cy + 4, cx + 1, cy + 9, 1, col);
            SmoothGui.drawRound(matrices, cx - 9, cy - 1, cx - 4, cy + 1, 1, col);
            SmoothGui.drawRound(matrices, cx + 4, cy - 1, cx + 9, cy + 1, 1, col);
        } else if (index == 1) {
            SmoothGui.drawCircle(matrices, cx, cy, 7, col);
            SmoothGui.drawCircle(matrices, cx, cy, 5, fill);
            SmoothGui.drawRound(matrices, cx - 6, cy - 1, cx + 7, cy + 1, 1, col);
            SmoothGui.drawRound(matrices, cx - 1, cy - 6, cx + 1, cy + 7, 1, col);
        } else if (index == 2) {
            SmoothGui.drawCircle(matrices, cx, cy - 4, 4, col);
            SmoothGui.drawRound(matrices, cx - 7, cy + 2, cx + 7, cy + 11, 7, col);
        } else {
            SmoothGui.drawRound(matrices, cx - 9, cy - 8, cx - 7, cy + 8, 1, col);
            SmoothGui.drawRound(matrices, cx - 9, cy - 8, cx + 1, cy - 6, 1, col);
            SmoothGui.drawRound(matrices, cx - 9, cy + 6, cx + 1, cy + 8, 1, col);
            SmoothGui.drawRound(matrices, cx - 2, cy - 1, cx - 1, cy + 1, 1, col);
            SmoothGui.drawRound(matrices, cx - 1, cy - 1, cx + 7, cy + 1, 1, col);
            SmoothGui.drawRound(matrices, cx + 3, cy - 5, cx + 5, cy - 3, 1, col);
            SmoothGui.drawRound(matrices, cx + 5, cy - 3, cx + 7, cy - 1, 1, col);
            SmoothGui.drawRound(matrices, cx + 3, cy + 3, cx + 5, cy + 5, 1, col);
            SmoothGui.drawRound(matrices, cx + 5, cy + 1, cx + 7, cy + 3, 1, col);
            SmoothGui.drawRound(matrices, cx + 7, cy - 1, cx + 9, cy + 1, 1, col);
        }
    }

    private void drawTooltip(MatrixStack matrices, String label, int centerX, int y) {
        int w = SmoothGui.textWidth(label) + 18;
        int x = Math.max(8, Math.min(this.width - w - 8, centerX - w / 2));
        SmoothGui.drawRoundBorder(matrices, x, y, x + w, y + 20, 7, 0xF215171E, 0xCCFFCA28);
        SmoothGui.drawText(matrices, label, x + 9, y, GOLD_LIGHT);
    }

    private void drawCenteredText(MatrixStack matrices, String s, int centerX, int y, int color) {
        SmoothGui.drawText(matrices, s, centerX - SmoothGui.textWidth(s) / 2, y, color);
    }

    private int buttonAt(double mx, double my, Layout l) {
        for (int i = 0; i < 3; i++) {
            int y = l.btnY + i * (l.btnH + l.btnGap);
            if (in(mx, my, l.btnX, y, l.btnX + l.btnW, y + l.btnH)) return i;
        }
        return -1;
    }

    private int iconAt(double mx, double my, Layout l) {
        for (int i = 0; i < 4; i++) {
            int x = l.iconX + i * (l.iconSize + l.iconGap);
            if (in(mx, my, x, l.iconY, x + l.iconSize, l.iconY + l.iconSize)) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        Layout l = layout();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return false;

        if (in(mouseX, mouseY, l.profileX, l.profileY, l.profileX + l.profileW, l.profileY + l.profileH)) {
            mc.openScreen(new PerryAccountScreen(this));
            return true;
        }
        int btn = buttonAt(mouseX, mouseY, l);
        if (btn == 0) {
            mc.openScreen(new SelectWorldScreen(this));
            return true;
        }
        if (btn == 1) {
            mc.openScreen(new MultiplayerScreen(this));
            return true;
        }
        if (btn == 2) {
            mc.openScreen(new PerryVisualsClient.PerryClickGui(3));
            return true;
        }
        int icon = iconAt(mouseX, mouseY, l);
        if (icon == 0) {
            mc.openScreen(new OptionsScreen(this, mc.options));
            return true;
        }
        if (icon == 1) {
            mc.openScreen(new LanguageOptionsScreen(this, mc.options, mc.getLanguageManager()));
            return true;
        }
        if (icon == 2) {
            mc.openScreen(new PerryAccountScreen(this));
            return true;
        }
        if (icon == 3) {
            mc.scheduleStop();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static boolean in(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx <= x2 && my >= y1 && my <= y2;
    }

    private static final class Particle {
        final float x, y, speed, sway, phase;
        final int radius;

        Particle(Random random) {
            this.x = random.nextFloat();
            this.y = random.nextFloat();
            this.speed = 0.008f + random.nextFloat() * 0.023f;
            this.sway = 0.35f + random.nextFloat() * 0.95f;
            this.phase = random.nextFloat() * 6.2831855f;
            this.radius = 1 + random.nextInt(3);
        }
    }

    private static final class Layout {
        int logoCx, logoCy, logoR;
        int titleY;
        float titleScale;
        int subtitleY;
        int btnX, btnY, btnW, btnH, btnGap;
        int iconX, iconY, iconSize, iconGap;
        int profileX, profileY, profileW, profileH;
    }
}

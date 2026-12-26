package ru.perry.visuals;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.Session;
import net.minecraft.text.LiteralText;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;


/** Custom black-and-gold PERRY Visuals main menu for 1.16.5. */
public class PerryTitleScreen extends Screen {
    private static final String GAME_VERSION = "1.16.5";
    private static final int GOLD = 0xFFFFCA28;
    private static final int GOLD_LIGHT = 0xFFFFE08A;
    private static final int GOLD_PALE = 0xFFFFD45A;
    private static final int GOLD_DIM = 0xFFB9A45A;
    private static final int DARK = 0xFF0D0E12;
    private static final int PANEL = 0xFF15171E;
    private static final int PANEL_HOVER = 0xFF232833;
    private static final int DARK_BTN = 0xE6161821;
    private static final int TEXT = 0xFFF2F2F2;
    private static final int MUTED = 0xFF8D93A0;
    private static final int INK = 0xFF14140F;
    private static final int ERROR = 0xFFE86A6A;

    private static final String[] ICON_LABELS = {
        "Настройки игры", "Язык", "Меню PERRY Visuals", "Аккаунты", "Выйти из игры"
    };
    private static final String[] GIFT_TITLES = {
        "Золотой старт", "Ночной PvP", "Кристальный минимал", "Королевский HUD"
    };
    private static final String[] GIFT_CODES = {
        "PERRY-GIFT-7K2M", "PERRY-START-GOLD", "PERRY-PVP-9X4Q", "PERRY-HUD-2026"
    };

    private final Particle[] particles = new Particle[36];
    private final List<String> nickHistory = new ArrayList<String>();
    private boolean historyLoaded = false;
    private String profileName = "Player";
    private UUID profileUuid;
    private String profileKey = "";
private Identifier skinTexture;

    private boolean profileModalOpen = false;
    private boolean giftModalOpen = false;
    private String nickInput = "";
    private String profileNotice = "";
    private int profileNoticeColor = MUTED;
    private String giftTitle = "";
    private String giftCode = "";
    private String toastText = "";
    private long toastUntil = 0L;

    public PerryTitleScreen() {
        super(new LiteralText("PERRY Visuals"));
        Random random = new Random(0x5045525259L);
        for (int i = 0; i < particles.length; i++) particles[i] = new Particle(random);
    }

    @Override
    protected void init() {
        refreshProfile();
        loadHistory();
        if (!profileName.isEmpty() && !nickHistory.contains(profileName)) nickHistory.add(0, profileName);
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
        if (uuid == null) uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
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

    private void loadHistory() {
        if (historyLoaded) return;
        historyLoaded = true;
        try {
            Path file = MinecraftClient.getInstance().runDirectory.toPath().resolve("config").resolve("perryvisuals_nicks.txt");
            if (Files.exists(file)) {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    String nick = line.trim();
                    if (validNick(nick) && !nickHistory.contains(nick)) nickHistory.add(nick);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void rememberNick(String nick) {
        if (!validNick(nick)) return;
        nickHistory.remove(nick);
        nickHistory.add(0, nick);
        while (nickHistory.size() > 8) nickHistory.remove(nickHistory.size() - 1);
        try {
            Path dir = MinecraftClient.getInstance().runDirectory.toPath().resolve("config");
            Files.createDirectories(dir);
            Files.write(dir.resolve("perryvisuals_nicks.txt"), nickHistory, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static boolean validNick(String nick) {
        return nick != null && nick.matches("[A-Za-z0-9_]{3,16}");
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
        drawUi(matrices, mouseX, mouseY);
        super.render(matrices, mouseX, mouseY, delta);
    }

private void drawSkin(MatrixStack g, int x, int y, int size) {
        Identifier tex = skinTexture != null ? skinTexture : DefaultSkinHelper.getTexture(profileUuid);
        try {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.color4f(1f, 1f, 1f, 1f);
            MinecraftClient.getInstance().getTextureManager().bindTexture(tex);
            DrawableHelper.drawTexture(g, x, y, size, size, 8f, 8f, 8, 8, 64, 64);
            DrawableHelper.drawTexture(g, x, y, size, size, 40f, 8f, 8, 8, 64, 64);
            return;
        } catch (Throwable ignored) {
        }
        SmoothGui.drawRound(g, x, y, x + size, y + size, 6, PANEL_HOVER);
        SmoothGui.drawCircle(g, x + size / 2, y + size / 2 - 3, size / 6, GOLD);
        SmoothGui.drawRound(g, x + size / 4, y + size / 2 + size / 8, x + size * 3 / 4,
            y + size - size / 7, 5, GOLD);
    }

    private void drawBackdrop(MatrixStack g) {
        SmoothGui.fillRect(g, 0, 0, this.width, this.height, DARK);
        int bands = 24;
        for (int i = 0; i < bands; i++) {
            int y1 = this.height * i / bands;
            int y2 = this.height * (i + 1) / bands;
            int r = 0x11 - 9 * i / bands;
            int gg = 0x13 - 10 * i / bands;
            int b = 0x1A - 13 * i / bands;
            SmoothGui.fillRect(g, 0, y1, this.width, y2, 0xFF000000 | (r << 16) | (gg << 8) | b);
        }
        int glowR = Math.max(130, Math.min(this.width, this.height) / 2);
        SmoothGui.drawCircle(g, this.width / 2, this.height / 2 - 24, glowR, 0x0AFFCA28);
        SmoothGui.drawCircle(g, this.width / 2, this.height / 2 - 24, glowR * 2 / 3, 0x0AFFCA28);
        SmoothGui.drawCircle(g, this.width / 4, this.height / 3, Math.max(90, this.width / 5), 0x0C1D2A44);
        SmoothGui.drawCircle(g, this.width * 3 / 4, this.height * 2 / 3, Math.max(100, this.width / 4), 0x0A2A2412);
        SmoothGui.drawCircle(g, this.width / 2, this.height - 10, Math.max(80, this.width / 3), 0x08000000);
        SmoothGui.drawCircle(g, 0, 0, Math.max(150, this.width / 4), 0x0B1B2030);
        SmoothGui.drawCircle(g, this.width, this.height, Math.max(150, this.width / 4), 0x0A101522);

        float time = (System.currentTimeMillis() % 1000000L) / 1000f;
        for (Particle p : particles) {
            float y = p.y - time * p.speed;
            y = y - (float) Math.floor(y);
            float x = p.x + (float) Math.sin(time * p.sway + p.phase) * 0.018f;
            x = x - (float) Math.floor(x);
            int px = (int) (x * this.width);
            int py = (int) (y * this.height);
            int alpha = (int) (22 + 34 * (0.5f + 0.5f * (float) Math.sin(time * 1.7f + p.phase)));
            int color = (alpha << 24) | 0xFFCA28;
            SmoothGui.drawCircle(g, px, py, p.radius, color);
            if (p.radius >= 2) SmoothGui.drawCircle(g, px, py, p.radius + 1, ((alpha / 3) << 24) | 0xFFCA28);
        }
    }

    private void drawUi(MatrixStack g, int mouseX, int mouseY) {
        Layout l = layout();
        boolean modal = profileModalOpen || giftModalOpen;
        int btnHover = modal ? -1 : buttonAt(mouseX, mouseY, l);
        int iconHover = modal ? -1 : iconAt(mouseX, mouseY, l);
        int widgetHover = modal ? -1 : widgetAt(mouseX, mouseY, l);
        boolean profileHover = !modal && in(mouseX, mouseY, l.profileX, l.profileY,
            l.profileX + l.profileW, l.profileY + l.profileH);
        boolean giftHover = !modal && in(mouseX, mouseY, l.giftX, l.giftY, l.giftX + l.giftW, l.giftY + l.giftH);

        drawProfileCard(g, l, profileHover);
        drawTopWidget(g, l, widgetHover);
        drawLogo(g, l);
        drawActionButton(g, l.btnX, l.btnY, l.btnW, l.btnH, "Одиночная игра", 0, btnHover == 0, false);
        drawActionButton(g, l.btnX, l.btnY + (l.btnH + l.btnGap), l.btnW, l.btnH, "Сетевая игра", 1, btnHover == 1, false);
        drawActionButton(g, l.btnX, l.btnY + 2 * (l.btnH + l.btnGap), l.btnW, l.btnH,
            "Конфиги / Магазин", 2, btnHover == 2, true);
        for (int i = 0; i < 5; i++) {
            int x = l.iconX + i * (l.iconSize + l.iconGap);
            drawToolbarIcon(g, x, l.iconY, l.iconSize, i, iconHover == i);
        }
        if (iconHover >= 0) {
            int x = l.iconX + iconHover * (l.iconSize + l.iconGap);
            drawTooltip(g, ICON_LABELS[iconHover], x + l.iconSize / 2, l.iconY - 25);
        }
        SmoothGui.drawText(g, "PERRY Visuals " + gameVersionText(), 14, this.height - 27, 0xA6D5D7DD);
        drawGiftButton(g, l, giftHover);
        drawToast(g);

        if (profileModalOpen) drawProfileModal(g, mouseX, mouseY);
        if (giftModalOpen) drawGiftModal(g, mouseX, mouseY);
    }

    private String gameVersionText() {
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.getGameVersion() != null && !mc.getGameVersion().isEmpty()) return mc.getGameVersion();
        } catch (Throwable ignored) {
        }
        return GAME_VERSION;
    }

    private Layout layout() {
        Layout l = new Layout();
        int giftH = this.height < 256 ? 26 : 30;
        int safeTop = 50;
        int safeBottom = this.height - 14 - giftH - 8;
        int avail = Math.max(80, safeBottom - safeTop);

        int logoSize, btnH, btnGap, iconSize, iconGap, gapLogoBtn, gapBtnIcons;
        float titleScale;
        if (avail >= 217) {
            titleScale = 2.45f;
            logoSize = 30;
            btnH = 30;
            btnGap = 8;
            iconSize = 28;
            iconGap = 8;
            gapLogoBtn = 20;
            gapBtnIcons = 14;
        } else if (avail >= 167) {
            titleScale = 1.65f;
            logoSize = 22;
            btnH = 28;
            btnGap = 5;
            iconSize = 24;
            iconGap = 7;
            gapLogoBtn = 8;
            gapBtnIcons = 8;
        } else {
            titleScale = 1.4f;
            logoSize = 20;
            btnH = 23;
            btnGap = 4;
            iconSize = 22;
            iconGap = 6;
            gapLogoBtn = 6;
            gapBtnIcons = 6;
        }

        int maxTitleW = Math.max(60, this.width - 24 - logoSize - Math.max(8, logoSize / 3));
        while (titleScale > 1.0f && SmoothGui.scaledTextWidth("PERRY Visuals", titleScale) > maxTitleW) {
            titleScale -= 0.05f;
        }
        int titleH = Math.max(1, Math.round(20 * titleScale));
        int logoRowH = Math.max(logoSize, titleH);
        int total = logoRowH + gapLogoBtn + 3 * btnH + 2 * btnGap + gapBtnIcons + iconSize;
        int top = safeTop + Math.max(0, (avail - total) / 2);

        l.titleScale = titleScale;
        l.titleH = titleH;
        l.logoSize = logoSize;
        l.logoRowH = logoRowH;
        l.logoRowY = top;

        int y = top + logoRowH + gapLogoBtn;
        l.btnW = Math.min(260, Math.max(140, this.width - 40));
        l.btnH = btnH;
        l.btnGap = btnGap;
        l.btnX = (this.width - l.btnW) / 2;
        l.btnY = y;
        y += 3 * btnH + 2 * btnGap + gapBtnIcons;

        l.iconSize = iconSize;
        l.iconGap = iconGap;
        int rowW = 5 * iconSize + 4 * iconGap;
        l.iconX = (this.width - rowW) / 2;
        l.iconY = y;

        l.profileX = 14;
        l.profileY = 14;
        l.profileH = 32;
        int nickW = SmoothGui.textWidth(profileName);
        l.profileW = Math.min(Math.max(88, 33 + nickW + 12), Math.max(88, this.width - 28 - 116));

        l.capsuleY = 14;
        l.capsuleH = 28;
        l.capsuleW = 110;
        l.capsuleX = this.width - 14 - l.capsuleW;

        l.giftH = giftH;
        String giftLabel = "Откройте подарок!";
        l.giftW = 42 + SmoothGui.textWidth(giftLabel);
        l.giftX = this.width - 14 - l.giftW;
        l.giftY = this.height - 14 - l.giftH;
        return l;
    }

    private void drawProfileCard(MatrixStack g, Layout l, boolean hover) {
        refreshProfile();
        SmoothGui.drawRoundBorder(g, l.profileX, l.profileY, l.profileX + l.profileW, l.profileY + l.profileH,
            10, hover ? 0xFF1B1E27 : 0xE615171E, hover ? GOLD : 0x40FFCA28);
        int hs = 22;
        int hx = l.profileX + 5;
        int hy = l.profileY + 5;
        SmoothGui.drawRoundBorder(g, hx - 2, hy - 2, hx + hs + 2, hy + hs + 2, 7, DARK, hover ? GOLD_PALE : 0xFF5F6572);
        drawSkin(g, hx, hy, hs);
        SmoothGui.drawText(g, profileName, l.profileX + 33, l.profileY + 6, hover ? GOLD_LIGHT : TEXT);
    }

    private void drawTopWidget(MatrixStack g, Layout l, int hover) {
        SmoothGui.drawRoundBorder(g, l.capsuleX, l.capsuleY, l.capsuleX + l.capsuleW, l.capsuleY + l.capsuleH,
            14, 0xE615171E, 0x33FFCA28);
        int cy = l.capsuleY + l.capsuleH / 2;
        int coinCx = l.capsuleX + 14;
        if (hover == 0) SmoothGui.drawCircle(g, coinCx + 4, cy, 13, 0x1AFFCA28);
        SmoothGui.drawCircle(g, coinCx, cy, 6, GOLD);
        SmoothGui.drawCircle(g, coinCx, cy, 4, 0xFFE6B022);
        SmoothGui.drawCircle(g, coinCx, cy, 2, 0xFFFFE08A);
        SmoothGui.drawText(g, "0", l.capsuleX + 24, l.capsuleY + 4, hover == 0 ? GOLD_LIGHT : TEXT);

        int rc = l.capsuleX + 56;
        if (hover == 1) SmoothGui.drawCircle(g, rc, cy, 13, 0x1AFFCA28);
        drawRefreshIcon(g, rc, cy, hover == 1 ? GOLD_LIGHT : 0xFFD5D7DD, 0xFF15171E);

        int pc = l.capsuleX + 88;
        if (hover == 2) SmoothGui.drawCircle(g, pc, cy, 13, 0x1AFFCA28);
        drawPencilIcon(g, pc, cy, hover == 2 ? GOLD_LIGHT : 0xFFD5D7DD);
    }

    private void drawLogo(MatrixStack g, Layout l) {
        String title = "PERRY Visuals";
        int tw = SmoothGui.scaledTextWidth(title, l.titleScale);
        int gap = Math.max(8, l.logoSize / 3);
        int totalW = l.logoSize + gap + tw;
        int startX = (this.width - totalW) / 2;
        int rowCy = l.logoRowY + l.logoRowH / 2;
        drawCrownIcon(g, startX + l.logoSize / 2, rowCy, l.logoSize);
        int tx = startX + l.logoSize + gap;
        int ty = rowCy - l.titleH / 2 + 1;
        SmoothGui.drawTextScaled(g, title, tx + 2, ty + 2, 0xB008090D, l.titleScale);
        SmoothGui.drawTextScaled(g, title, tx, ty, TEXT, l.titleScale);
    }

    private void drawCrownIcon(MatrixStack g, int cx, int cy, int size) {
        int h = Math.max(9, size / 2);
        SmoothGui.drawCircle(g, cx, cy, h + 7, 0x16FFCA28);
        SmoothGui.drawCircle(g, cx, cy, h + 3, 0x24FFCA28);
        SmoothGui.drawRound(g, cx - h + 2, cy + h - 8, cx + h - 2, cy + h - 3, 2, GOLD);
        SmoothGui.drawRound(g, cx - 3, cy - h + 1, cx + 3, cy + h - 4, 2, GOLD);
        SmoothGui.drawRound(g, cx - h + 3, cy - h + 8, cx - h + 7, cy + h - 4, 2, GOLD);
        SmoothGui.drawRound(g, cx + h - 7, cy - h + 8, cx + h - 3, cy + h - 4, 2, GOLD);
        SmoothGui.drawCircle(g, cx, cy - h + 2, Math.max(2, size / 10), GOLD_LIGHT);
        SmoothGui.drawCircle(g, cx - h + 5, cy - h + 9, Math.max(1, size / 13), GOLD_LIGHT);
        SmoothGui.drawCircle(g, cx + h - 5, cy - h + 9, Math.max(1, size / 13), GOLD_LIGHT);
        SmoothGui.drawRound(g, cx - h + 5, cy + h - 6, cx + h - 5, cy + h - 5, 1, 0x66FFF2C0);
    }

    private void drawActionButton(MatrixStack g, int x, int y, int w, int h, String label, int icon,
                                  boolean hover, boolean gold) {
        if (hover) SmoothGui.drawRound(g, x - 2, y - 2, x + w + 2, y + h + 2, 10, gold ? 0x22FFCA28 : 0x1AFFCA28);
        int fill = gold ? (hover ? 0x5CFFCA28 : 0x40FFCA28) : (hover ? 0xF2202330 : DARK_BTN);
        int border = gold ? (hover ? 0xFFFFF0B8 : 0xCCFFCA28) : (hover ? GOLD : 0xFF2A2E3A);
        SmoothGui.drawRoundBorder(g, x, y, x + w, y + h, 8, fill, border);
        int textCol = gold ? (hover ? 0xFFFFF5D0 : GOLD_LIGHT) : TEXT;
        int iconCol = gold ? textCol : (hover ? GOLD_LIGHT : GOLD);
        int tw = SmoothGui.textWidth(label);
        int contentW = 16 + 7 + tw;
        int sx = x + (w - contentW) / 2;
        int cy = y + h / 2;
        int bg = gold ? 0xFF2A2416 : (hover ? 0xFF202330 : 0xFF161821);
        if (icon == 0) {
            SmoothGui.drawCircle(g, sx + 8, cy - 3, 3, iconCol);
            SmoothGui.drawRound(g, sx + 3, cy + 1, sx + 13, cy + 6, 3, iconCol);
        } else if (icon == 1) {
            SmoothGui.drawCircle(g, sx + 8, cy, 6, iconCol);
            SmoothGui.drawCircle(g, sx + 8, cy, 4, bg);
            SmoothGui.drawRound(g, sx + 3, cy - 1, sx + 13, cy + 1, 1, iconCol);
            SmoothGui.drawRound(g, sx + 7, cy - 4, sx + 9, cy + 4, 1, iconCol);
        } else {
            SmoothGui.drawRound(g, sx + 2, cy - 5, sx + 14, cy - 3, 1, iconCol);
            SmoothGui.drawRound(g, sx + 2, cy + 4, sx + 14, cy + 6, 1, iconCol);
            SmoothGui.drawRound(g, sx + 2, cy - 1, sx + 14, cy + 1, 1, iconCol);
            SmoothGui.drawCircle(g, sx + 5, cy - 4, 2, iconCol);
            SmoothGui.drawCircle(g, sx + 11, cy, 2, iconCol);
            SmoothGui.drawCircle(g, sx + 7, cy + 5, 2, iconCol);
        }
        SmoothGui.drawText(g, label, sx + 23, y + (h - 20) / 2, textCol);
    }

    private void drawToolbarIcon(MatrixStack g, int x, int y, int size, int index, boolean hover) {
        int fill = hover ? 0xFF202330 : DARK_BTN;
        SmoothGui.drawRoundBorder(g, x, y, x + size, y + size, 7, fill,
            hover ? GOLD : 0xFF2A2E3A);
        int col = hover ? GOLD_LIGHT : 0xFFD5D7DD;
        int bg = hover ? 0xFF202330 : 0xFF161821;
        int cx = x + size / 2;
        int cy = y + size / 2;
        if (index == 0) {
            SmoothGui.drawCircle(g, cx, cy, 6, col);
            SmoothGui.drawCircle(g, cx, cy, 4, bg);
            SmoothGui.drawRound(g, cx - 1, cy - 9, cx + 1, cy - 4, 1, col);
            SmoothGui.drawRound(g, cx - 1, cy + 4, cx + 1, cy + 9, 1, col);
            SmoothGui.drawRound(g, cx - 9, cy - 1, cx - 4, cy + 1, 1, col);
            SmoothGui.drawRound(g, cx + 4, cy - 1, cx + 9, cy + 1, 1, col);
        } else if (index == 1) {
            SmoothGui.drawCircle(g, cx, cy, 6, col);
            SmoothGui.drawCircle(g, cx, cy, 4, bg);
            SmoothGui.drawRound(g, cx - 5, cy - 1, cx + 5, cy + 1, 1, col);
            SmoothGui.drawRound(g, cx - 1, cy - 5, cx + 1, cy + 5, 1, col);
        } else if (index == 2) {
            SmoothGui.drawCircle(g, cx - 6, cy - 5, 1, col);
            SmoothGui.drawRound(g, cx - 3, cy - 6, cx + 7, cy - 4, 1, col);
            SmoothGui.drawCircle(g, cx - 6, cy, 1, col);
            SmoothGui.drawRound(g, cx - 3, cy - 1, cx + 5, cy + 1, 1, col);
            SmoothGui.drawCircle(g, cx - 6, cy + 5, 1, col);
            SmoothGui.drawRound(g, cx - 3, cy + 4, cx + 7, cy + 6, 1, col);
        } else if (index == 3) {
            SmoothGui.drawCircle(g, cx - 1, cy - 4, 3, col);
            SmoothGui.drawRound(g, cx - 6, cy, cx + 4, cy + 6, 3, col);
            SmoothGui.drawRound(g, cx + 4, cy - 7, cx + 9, cy - 5, 1, GOLD);
            SmoothGui.drawRound(g, cx + 6, cy - 9, cx + 8, cy - 3, 1, GOLD);
        } else {
            SmoothGui.drawRound(g, cx - 6, cy - 6, cx - 4, cy + 6, 1, col);
            SmoothGui.drawRound(g, cx - 6, cy - 6, cx - 1, cy - 4, 1, col);
            SmoothGui.drawRound(g, cx - 6, cy + 4, cx - 1, cy + 6, 1, col);
            SmoothGui.drawRound(g, cx - 2, cy - 1, cx + 5, cy + 1, 1, col);
            SmoothGui.drawRound(g, cx + 3, cy - 4, cx + 4, cy + 4, 0, col);
            SmoothGui.drawRound(g, cx + 4, cy - 3, cx + 5, cy + 3, 0, col);
            SmoothGui.drawRound(g, cx + 5, cy - 2, cx + 6, cy + 2, 0, col);
            SmoothGui.drawRound(g, cx + 6, cy - 1, cx + 7, cy + 1, 0, col);
        }
    }

    private void drawRefreshIcon(MatrixStack g, int cx, int cy, int col, int bg) {
        SmoothGui.drawCircle(g, cx, cy, 6, col);
        SmoothGui.drawCircle(g, cx, cy, 4, bg);
        SmoothGui.drawRound(g, cx + 1, cy - 8, cx + 8, cy - 1, 2, bg);
        SmoothGui.drawRound(g, cx + 2, cy - 6, cx + 8, cy - 4, 1, col);
        SmoothGui.drawRound(g, cx + 5, cy - 6, cx + 7, cy - 2, 1, col);
    }

    private void drawPencilIcon(MatrixStack g, int cx, int cy, int col) {
        SmoothGui.drawRound(g, cx - 7, cy - 2, cx + 3, cy + 2, 2, col);
        SmoothGui.drawRound(g, cx - 9, cy - 2, cx - 6, cy + 2, 1, col);
        SmoothGui.drawRound(g, cx - 6, cy - 1, cx - 5, cy + 1, 0, GOLD);
        SmoothGui.drawRound(g, cx + 3, cy - 1, cx + 6, cy + 1, 1, col);
        SmoothGui.drawRound(g, cx + 6, cy - 1, cx + 8, cy + 1, 1, col);
        SmoothGui.drawRound(g, cx - 8, cy + 5, cx + 8, cy + 6, 1, 0xAAFFCA28);
    }

    private void drawGiftButton(MatrixStack g, Layout l, boolean hover) {
        if (hover) SmoothGui.drawRound(g, l.giftX - 2, l.giftY - 2, l.giftX + l.giftW + 2, l.giftY + l.giftH + 2, 12, 0x33FFCA28);
        SmoothGui.drawRoundBorder(g, l.giftX, l.giftY, l.giftX + l.giftW, l.giftY + l.giftH, 9,
            hover ? 0xFFFFDA61 : GOLD, hover ? 0xFFFFF2C0 : GOLD_LIGHT);
        int cy = l.giftY + l.giftH / 2;
        int cx = l.giftX + 16;
        drawGiftIcon(g, cx, cy, INK);
        String label = "Откройте подарок!";
        drawBoldText(g, label, l.giftX + 28, l.giftY + (l.giftH - 20) / 2, INK);
    }

    private void drawGiftIcon(MatrixStack g, int cx, int cy, int col) {
        SmoothGui.drawRound(g, cx - 7, cy - 2, cx + 7, cy + 7, 2, col);
        SmoothGui.drawRound(g, cx - 8, cy - 5, cx + 8, cy - 2, 1, col);
        SmoothGui.drawRound(g, cx - 1, cy - 3, cx + 1, cy + 7, 0, GOLD);
        SmoothGui.drawCircle(g, cx - 2, cy - 6, 2, col);
        SmoothGui.drawCircle(g, cx + 2, cy - 6, 2, col);
        SmoothGui.drawCircle(g, cx - 2, cy - 6, 1, GOLD);
        SmoothGui.drawCircle(g, cx + 2, cy - 6, 1, GOLD);
    }

    private void drawTooltip(MatrixStack g, String label, int centerX, int y) {
        int w = SmoothGui.textWidth(label) + 18;
        int x = Math.max(8, Math.min(this.width - w - 8, centerX - w / 2));
        SmoothGui.drawRoundBorder(g, x, y, x + w, y + 22, 7, 0xF215171E, 0xCCFFCA28);
        SmoothGui.drawText(g, label, x + 9, y + 1, GOLD_LIGHT);
    }

    private void drawToast(MatrixStack g) {
        if (toastText.isEmpty() || System.currentTimeMillis() >= toastUntil || profileModalOpen || giftModalOpen) return;
        int w = SmoothGui.textWidth(toastText) + 24;
        int x = (this.width - w) / 2;
        int y = 52;
        SmoothGui.drawRoundBorder(g, x, y, x + w, y + 24, 8, 0xF215171E, 0xBBFFCA28);
        SmoothGui.drawText(g, toastText, x + 12, y + 2, GOLD_LIGHT);
    }

    private void showToast(String text) {
        toastText = text == null ? "" : text;
        toastUntil = System.currentTimeMillis() + 2400L;
    }

    private void drawOverlay(MatrixStack g) {
        SmoothGui.fillRect(g, 0, 0, this.width, this.height, 0xA8000000);
    }

    private void drawProfileModal(MatrixStack g, int mouseX, int mouseY) {
        drawOverlay(g);
        int mw = profileModalW();
        int mh = profileModalH();
        int mx = (this.width - mw) / 2;
        int my = Math.max(8, (this.height - mh) / 2);
        SmoothGui.drawRoundBorder(g, mx, my, mx + mw, my + mh, 14, 0xFF15171E, 0xCCFFCA28);
        SmoothGui.drawRound(g, mx + 1, my + 1, mx + mw - 1, my + 4, 2, GOLD);
        SmoothGui.drawText(g, "Смена ника", mx + 16, my + 13, GOLD);
        int closeX = mx + mw - 30, closeY = my + 12;
        boolean closeHover = in(mouseX, mouseY, closeX, closeY, closeX + 18, closeY + 18);
        SmoothGui.drawRound(g, closeX, closeY, closeX + 18, closeY + 18, 6, closeHover ? PANEL_HOVER : 0xFF1A1D26);
        drawCenteredText(g, "x", closeX + 9, closeY - 1, closeHover ? GOLD_LIGHT : MUTED);

        int hs = 24;
        int hx = mx + 16, hy = my + 44;
        SmoothGui.drawRoundBorder(g, hx - 2, hy - 2, hx + hs + 2, hy + hs + 2, 7, DARK, GOLD_DIM);
        drawSkin(g, hx, hy, hs);
        int fx = mx + 50, fy = my + 42, fw = mw - 66, fh = 28;
        SmoothGui.drawRoundBorder(g, fx, fy, fx + fw, fy + fh, 7, 0xFF0E1015, GOLD);
        String shown = nickInput.isEmpty() ? "Введите ник" : nickInput;
        SmoothGui.drawText(g, shown, fx + 9, fy + (fh - 20) / 2, nickInput.isEmpty() ? MUTED : TEXT);
        if (((System.currentTimeMillis() / 500L) & 1L) == 0L && nickInput.length() < 16) {
            int cx = fx + 9 + SmoothGui.textWidth(nickInput) + 1;
            if (cx < fx + fw - 5) SmoothGui.drawRound(g, cx, fy + 7, cx + 1, fy + 21, 0, GOLD);
        }
        String hint = profileNotice.isEmpty() ? "3-16 символов: A-Z, 0-9, _" : profileNotice;
        SmoothGui.drawText(g, hint, mx + 16, my + 76, profileNotice.isEmpty() ? MUTED : profileNoticeColor);

        int ax1 = mx + 16, ay1 = my + 102, ax2 = mx + mw - 16, ay2 = my + 130;
        boolean applyHover = in(mouseX, mouseY, ax1, ay1, ax2, ay2);
        SmoothGui.drawRoundBorder(g, ax1, ay1, ax2, ay2, 8,
            applyHover ? 0xFFFFDA61 : GOLD, applyHover ? 0xFFFFF2C0 : GOLD_LIGHT);
        drawCenteredText(g, "Применить", (ax1 + ax2) / 2, ay1 + 5, INK);

        SmoothGui.drawText(g, "Прошлые ники", mx + 16, my + 140, GOLD_DIM);
        int rows = profileHistoryRows(mh);
        int startY = my + 160;
        for (int i = 0; i < rows && i < nickHistory.size(); i++) {
            String nick = nickHistory.get(i);
            int ry = startY + i * 26;
            boolean rh = in(mouseX, mouseY, mx + 16, ry, mx + mw - 16, ry + 22);
            SmoothGui.drawRoundBorder(g, mx + 16, ry, mx + mw - 16, ry + 22, 7,
                rh ? PANEL_HOVER : 0xFF1B1E27, rh ? GOLD : 0xFF2A2E3A);
            SmoothGui.drawText(g, nick, mx + 26, ry + 1, rh ? GOLD_LIGHT : TEXT);
            if (nick.equals(profileName)) {
                String cur = "Сейчас";
                SmoothGui.drawText(g, cur, mx + mw - 16 - SmoothGui.textWidth(cur) - 10, ry + 1, GOLD_DIM);
            }
        }
    }

    private void drawGiftModal(MatrixStack g, int mouseX, int mouseY) {
        drawOverlay(g);
        int mw = Math.min(300, Math.max(240, this.width - 40));
        int mh = 214;
        int mx = (this.width - mw) / 2;
        int my = Math.max(8, (this.height - mh) / 2);
        SmoothGui.drawRoundBorder(g, mx, my, mx + mw, my + mh, 14, 0xFF15171E, 0xFFFFCA28);
        SmoothGui.drawRound(g, mx + 1, my + 1, mx + mw - 1, my + 4, 2, GOLD);
        SmoothGui.drawCircle(g, this.width / 2, my + 32, 22, 0x20FFCA28);
        SmoothGui.drawCircle(g, this.width / 2, my + 32, 15, GOLD);
        SmoothGui.drawCircle(g, this.width / 2, my + 32, 11, 0xFF1A1812);
        drawGiftIcon(g, this.width / 2, my + 32, GOLD);
        String opened = "Подарок открыт!";
        int titW = SmoothGui.scaledTextWidth(opened, 1.15f);
        SmoothGui.drawTextScaled(g, opened, (this.width - titW) / 2, my + 58, GOLD_LIGHT, 1.15f);
        drawCenteredText(g, "Ваш стартовый пресет:", this.width / 2, my + 86, MUTED);
        drawCenteredText(g, giftTitle, this.width / 2, my + 106, TEXT);
        int bx1 = mx + 22, by1 = my + 130, bx2 = mx + mw - 22, by2 = my + 160;
        SmoothGui.drawRoundBorder(g, bx1, by1, bx2, by2, 8, 0xFF0E1015, 0x99FFCA28);
        drawCenteredText(g, giftCode, (bx1 + bx2) / 2, by1 + 5, GOLD_LIGHT);
        int ax1 = mx + 54, ay1 = my + 170, ax2 = mx + mw - 54, ay2 = my + 198;
        boolean hov = in(mouseX, mouseY, ax1, ay1, ax2, ay2);
        SmoothGui.drawRoundBorder(g, ax1, ay1, ax2, ay2, 8,
            hov ? 0xFFFFDA61 : GOLD, hov ? 0xFFFFF2C0 : GOLD_LIGHT);
        drawCenteredText(g, "Забрать", (ax1 + ax2) / 2, ay1 + 4, INK);
    }

    private void drawCenteredText(MatrixStack g, String s, int centerX, int y, int color) {
        SmoothGui.drawText(g, s, centerX - SmoothGui.textWidth(s) / 2, y, color);
    }

    private void drawBoldText(MatrixStack g, String s, int x, int y, int color) {
        SmoothGui.drawText(g, s, x, y, color);
        SmoothGui.drawText(g, s, x + 1, y, color);
    }

    private int profileModalW() {
        return Math.min(320, Math.max(250, this.width - 40));
    }

    private int profileModalH() {
        int rows = Math.min(4, Math.max(1, nickHistory.size()));
        int needed = 168 + rows * 26;
        return Math.min(Math.max(224, needed), Math.max(190, this.height - 20));
    }

    private int profileHistoryRows(int mh) {
        int avail = mh - 164;
        return Math.max(0, Math.min(4, avail / 26));
    }

    private int buttonAt(double mx, double my, Layout l) {
        for (int i = 0; i < 3; i++) {
            int y = l.btnY + i * (l.btnH + l.btnGap);
            if (in(mx, my, l.btnX, y, l.btnX + l.btnW, y + l.btnH)) return i;
        }
        return -1;
    }

    private int iconAt(double mx, double my, Layout l) {
        for (int i = 0; i < 5; i++) {
            int x = l.iconX + i * (l.iconSize + l.iconGap);
            if (in(mx, my, x, l.iconY, x + l.iconSize, l.iconY + l.iconSize)) return i;
        }
        return -1;
    }

    private int widgetAt(double mx, double my, Layout l) {
        if (!in(mx, my, l.capsuleX, l.capsuleY, l.capsuleX + l.capsuleW, l.capsuleY + l.capsuleH)) return -1;
        double rel = mx - l.capsuleX;
        if (rel < 43) return 0;
        if (rel < 74) return 1;
        return 2;
    }

    private void openProfileModal() {
        profileModalOpen = true;
        giftModalOpen = false;
        nickInput = profileName == null ? "" : profileName;
        profileNotice = "";
        profileNoticeColor = MUTED;
        loadHistory();
        if (!nickHistory.contains(profileName)) nickHistory.add(0, profileName);
    }

    private void openGiftModal() {
        int idx = new Random().nextInt(GIFT_TITLES.length);
        giftTitle = GIFT_TITLES[idx];
        giftCode = GIFT_CODES[idx];
        giftModalOpen = true;
        profileModalOpen = false;
    }

    private void applyNick() {
        String candidate = nickInput == null ? "" : nickInput.trim();
        if (!validNick(candidate)) {
            profileNotice = "Ник: 3-16 символов (A-Z, 0-9, _)";
            profileNoticeColor = ERROR;
            return;
        }
        boolean ok = OfflineSessionSwitcher.apply(candidate);
        if (ok) {
            profileKey = "";
            refreshProfile();
            rememberNick(candidate);
            profileModalOpen = false;
            showToast("Ник изменён: " + candidate);
        } else {
            profileNotice = "Не удалось применить ник";
            profileNoticeColor = ERROR;
        }
    }

    private void appendNickChar(char c) {
        if (!profileModalOpen) return;
        if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_') {
            if (nickInput.length() < 16) {
                nickInput += c;
                profileNotice = "";
            }
        }
    }

    private boolean handleModalKey(int key) {
        if (giftModalOpen) {
            if (key == 256 || key == 257 || key == 335) { giftModalOpen = false; return true; }
            return true;
        }
        if (!profileModalOpen) return false;
        if (key == 256) {
            profileModalOpen = false;
            return true;
        }
        if (key == 257 || key == 335) {
            applyNick();
            return true;
        }
        if (key == 259) {
            if (!nickInput.isEmpty()) nickInput = nickInput.substring(0, nickInput.length() - 1);
            profileNotice = "";
            return true;
        }
        return true;
    }

    private boolean handleClick(double mx, double my, int button) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return false;
        if (profileModalOpen) {
            if (button == 0) {
                int mw = profileModalW();
                int mh = profileModalH();
                int px = (this.width - mw) / 2;
                int py = Math.max(8, (this.height - mh) / 2);
                if (in(mx, my, px + mw - 30, py + 12, px + mw - 12, py + 30)) {
                    profileModalOpen = false;
                    return true;
                }
                if (in(mx, my, px + 16, py + 102, px + mw - 16, py + 130)) {
                    applyNick();
                    return true;
                }
                int rows = profileHistoryRows(mh);
                int startY = py + 160;
                for (int i = 0; i < rows && i < nickHistory.size(); i++) {
                    int ry = startY + i * 26;
                    if (in(mx, my, px + 16, ry, px + mw - 16, ry + 22)) {
                        nickInput = nickHistory.get(i);
                        applyNick();
                        return true;
                    }
                }
                if (!in(mx, my, px, py, px + mw, py + mh)) profileModalOpen = false;
            }
            return true;
        }
        if (giftModalOpen) {
            if (button == 0) {
                int mw = Math.min(300, Math.max(240, this.width - 40));
                int mh = 214;
                int px = (this.width - mw) / 2;
                int py = Math.max(8, (this.height - mh) / 2);
                if (in(mx, my, px + 54, py + 170, px + mw - 54, py + 198)
                    || !in(mx, my, px, py, px + mw, py + mh)) {
                    giftModalOpen = false;
                }
            }
            return true;
        }
        if (button != 0) return false;
        Layout l = layout();
        if (in(mx, my, l.profileX, l.profileY, l.profileX + l.profileW, l.profileY + l.profileH)) {
            openProfileModal();
            return true;
        }
        int wdg = widgetAt(mx, my, l);
        if (wdg == 0) {
            showToast("Баланс: 0 монет");
            return true;
        }
        if (wdg == 1) {
            try {
                PerryVisualsClient.settings = PerryVisualsClient.Settings.load();
                showToast("Конфиг обновлён");
            } catch (Throwable t) {
                showToast("Не удалось обновить конфиг");
            }
            return true;
        }
        if (wdg == 2) {
            mc.openScreen(new PerryVisualsClient.PerryClickGui(3));
            return true;
        }
        int btn = buttonAt(mx, my, l);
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
        int icon = iconAt(mx, my, l);
        if (icon == 0) {
            mc.openScreen(new OptionsScreen(this, mc.options));
            return true;
        }
        if (icon == 1) {
            mc.openScreen(new LanguageOptionsScreen(this, mc.options, mc.getLanguageManager()));
            return true;
        }
        if (icon == 2) {
            mc.openScreen(new PerryVisualsClient.PerryClickGui(0));
            return true;
        }
        if (icon == 3) {
            openProfileModal();
            return true;
        }
        if (icon == 4) {
            mc.scheduleStop();
            return true;
        }
        if (in(mx, my, l.giftX, l.giftY, l.giftX + l.giftW, l.giftY + l.giftH)) {
            openGiftModal();
            return true;
        }
        return false;
    }

@Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (handleModalKey(keyCode)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (profileModalOpen) {
            appendNickChar(chr);
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleClick(mouseX, mouseY, button)) return true;
        if (button != 0 && (profileModalOpen || giftModalOpen)) return true;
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
        int logoRowY, logoRowH, logoSize, titleH;
        float titleScale;
        int btnX, btnY, btnW, btnH, btnGap;
        int iconX, iconY, iconSize, iconGap;
        int profileX, profileY, profileW, profileH;
        int capsuleX, capsuleY, capsuleW, capsuleH;
        int giftX, giftY, giftW, giftH;
    }
}

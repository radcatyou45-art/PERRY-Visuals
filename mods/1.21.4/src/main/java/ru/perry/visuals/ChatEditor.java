package ru.perry.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;

/** In-chat HUD drag overlay and live hand editor panel. */
public final class ChatEditor {
    private static final int PANEL_W = 178, PANEL_H = 178;
    private static final String[] KEYS = {"handX", "handY", "handZ", "handScale"};
    private static final String[] LABELS = {"Hand X", "Hand Y", "Hand Z", "Scale"};
    private static final float[] MINS = {-1f, -1f, -1f, 0.45f};
    private static final float[] MAXS = {1f, 1f, 1f, 1.5f};
    private static String draggingHud = null, draggingSlider = null;
    private static double dragOffX = 0, dragOffY = 0;

    private ChatEditor() {}

    private static int panelX() { return Math.max(8, PerryVisualsClient.MC.getWindow().getScaledWidth() - PANEL_W - 12); }
    private static int panelY() { return 12; }
    private static int rowY(int i) { return panelY() + 38 + i * 31; }
    private static float value(int i) {
        switch (i) {
            case 0: return PerryVisualsClient.settings.handX;
            case 1: return PerryVisualsClient.settings.handY;
            case 2: return PerryVisualsClient.settings.handZ;
            default: return PerryVisualsClient.settings.handScale;
        }
    }

    private static void setValue(int i, double mouseX) {
        int sx = panelX() + 12, sw = PANEL_W - 24;
        float t = MathHelper.clamp((float) ((mouseX - sx) / sw), 0f, 1f);
        float v = MINS[i] + (MAXS[i] - MINS[i]) * t;
        PerryVisualsClient.settings.customHand = true;
        switch (i) {
            case 0: PerryVisualsClient.settings.handX = v; break;
            case 1: PerryVisualsClient.settings.handY = v; break;
            case 2: PerryVisualsClient.settings.handZ = v; break;
            default: PerryVisualsClient.settings.handScale = v; break;
        }
    }

    public static void render(DrawContext ctx) {
        if (PerryVisualsClient.settings == null) return;
        int screenW = PerryVisualsClient.MC.getWindow().getScaledWidth();
        int screenH = PerryVisualsClient.MC.getWindow().getScaledHeight();
        for (String name : PerryVisualsClient.HUD_NAMES) {
            if (!PerryVisualsClient.isHudActive(name)) continue;
            int[] b = PerryVisualsClient.hudBox(name);
            boolean active = name.equals(draggingHud);
            SmoothGui.drawRoundBorder(ctx, b[0] - 3, b[1] - 3, b[0] + b[2] + 3, b[1] + b[3] + 3, 6,
                active ? 0x44FFCA28 : 0x2615171E, active ? 0xFFFFCA28 : 0x99FFCA28);
            int ly = b[1] >= 15 ? b[1] - 15 : b[1] + 3;
            SmoothGui.drawText(ctx, name, MathHelper.clamp(b[0], 2, Math.max(2, screenW - SmoothGui.textWidth(name) - 2)),
                MathHelper.clamp(ly, 1, Math.max(1, screenH - 22)), 0xFFFFCA28);
        }
        int x = panelX(), y = panelY();
        SmoothGui.drawRoundBorder(ctx, x, y, x + PANEL_W, y + PANEL_H, 12, 0xE615171E, 0xB3FFCA28);
        SmoothGui.drawRound(ctx, x + 1, y + 1, x + PANEL_W - 1, y + 4, 2, 0xFFFFCA28);
        SmoothGui.drawText(ctx, "HAND EDITOR", x + 12, y + 9, 0xFFFFCA28);
        boolean on = PerryVisualsClient.settings.customHand;
        SmoothGui.drawText(ctx, on ? "ON" : "OFF", x + PANEL_W - 38, y + 9, on ? 0xFF7BE38A : 0xFF8D93A0);
        for (int i = 0; i < KEYS.length; i++) {
            int ry = rowY(i);
            float v = value(i);
            SmoothGui.drawText(ctx, LABELS[i], x + 12, ry + 1, 0xFFE8D7A0);
            String val = String.format(Locale.ROOT, "%.2f", v);
            SmoothGui.drawText(ctx, val, x + PANEL_W - 12 - SmoothGui.textWidth(val), ry + 1, 0xFFF2F2F2);
            int sx = x + 12, sw = PANEL_W - 24, sy = ry + 17;
            SmoothGui.drawRound(ctx, sx, sy, sx + sw, sy + 5, 2, 0xFF2B303C);
            float t = MathHelper.clamp((v - MINS[i]) / (MAXS[i] - MINS[i]), 0f, 1f);
            int fill = (int) (sw * t);
            if (fill > 1) SmoothGui.drawRound(ctx, sx, sy, sx + fill, sy + 5, 2, 0xFFFFCA28);
            int kx = sx + fill;
            SmoothGui.drawRound(ctx, Math.max(sx, kx - 3), sy - 3, Math.min(sx + sw, kx + 3), sy + 8, 3, 0xFFFFE08A);
        }
        SmoothGui.drawText(ctx, "drag HUD / tune hand", x + 12, y + PANEL_H - 16, 0xFF7C8290);
    }

    public static boolean mouseClicked(double mx, double my, int button) {
        if (PerryVisualsClient.settings == null || button != 0) return false;
        int x = panelX(), y = panelY();
        if (mx >= x && mx <= x + PANEL_W && my >= y && my <= y + PANEL_H) {
            if (mx >= x + PANEL_W - 54 && mx <= x + PANEL_W - 8 && my >= y + 4 && my <= y + 26) {
                PerryVisualsClient.settings.customHand = !PerryVisualsClient.settings.customHand;
                PerryVisualsClient.settings.save();
                return true;
            }
            for (int i = 0; i < KEYS.length; i++) {
                int ry = rowY(i);
                if (mx >= x + 8 && mx <= x + PANEL_W - 8 && my >= ry - 2 && my <= ry + 27) {
                    draggingSlider = KEYS[i];
                    setValue(i, mx);
                    return true;
                }
            }
            return true;
        }
        for (String name : PerryVisualsClient.HUD_NAMES) {
            if (!PerryVisualsClient.isHudActive(name)) continue;
            int[] b = PerryVisualsClient.hudBox(name);
            if (mx >= b[0] - 5 && mx <= b[0] + b[2] + 5 && my >= b[1] - 5 && my <= b[1] + b[3] + 5) {
                draggingHud = name;
                dragOffX = mx - b[0];
                dragOffY = my - b[1];
                return true;
            }
        }
        return false;
    }

    public static boolean mouseDragged(double mx, double my) {
        if (PerryVisualsClient.settings == null) return false;
        if (draggingSlider != null) {
            for (int i = 0; i < KEYS.length; i++) {
                if (KEYS[i].equals(draggingSlider)) { setValue(i, mx); return true; }
            }
        }
        if (draggingHud != null) {
            int[] b = PerryVisualsClient.hudBox(draggingHud);
            int screenW = PerryVisualsClient.MC.getWindow().getScaledWidth();
            int screenH = PerryVisualsClient.MC.getWindow().getScaledHeight();
            int nx = MathHelper.clamp((int) (mx - dragOffX), 0, Math.max(0, screenW - b[2]));
            int ny = MathHelper.clamp((int) (my - dragOffY), 0, Math.max(0, screenH - b[3]));
            PerryVisualsClient.moveHud(draggingHud, nx, ny);
            return true;
        }
        return false;
    }

    public static boolean mouseReleased() {
        boolean handled = draggingHud != null || draggingSlider != null;
        if (handled) {
            draggingHud = null;
            draggingSlider = null;
            if (PerryVisualsClient.settings != null) PerryVisualsClient.settings.save();
        }
        return handled;
    }
}

package ru.perry.visuals;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Anti-aliased GUI drawing using an embedded TrueType font (Montserrat) and
 * pre-rendered rounded shapes. All textures are rendered at 4x supersampling
 * and uploaded once with linear filtering, so fonts and rounded corners stay
 * crisp without per-frame allocations or texture uploads.
 */
public final class SmoothGui {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final Identifier FONT_TEX = new Identifier("perryvisuals", "smooth_font_atlas");
    private static final Identifier ROUND_TEX = new Identifier("perryvisuals", "smooth_round");

    static final int[] PALETTE = {
        0xFFFFCA28, 0xFFFFE08A, 0xFFFFD45A, 0xFFE8D27A, 0xFFFFD27A, 0xFFE6C96A, 0xFFB9A45A,
        0xFFF3F3F3, 0xFFF2F2F2, 0xFFEDEDED, 0xFFECECEC, 0xFFE6E6E6, 0xFFD8D8D8,
        0xFFD5D7DD, 0xFFCFCFCF, 0xFFC9CED8, 0xFFBFC6D3, 0xFFB9BDC8, 0xFF9AA0AA, 0xFF8D93A0,
        0xFF8A8F9A, 0xFF7C8290, 0xFF777D8A, 0xFF6F7684, 0xFF5F6572,
        0xFF14140F, 0xFF15171E, 0xFF1B1E27, 0xFF232833,
        0xFF7BE38A, 0xFF2ECC71, 0xFFE86A6A, 0xFFE74C3C, 0xFFE8A0A0, 0xFFFFFFFF
    };
    private static final int SS = 4;
    private static final int CELL_W = 16, CELL_H = 20;
    private static final int ROUND_SIZE = 64, CORNER = 16;
    private static final int GLYPH_COLS = 64;
    private static final int GLYPH_ROWS = 4;
    private static final int ATLAS_W = GLYPH_COLS * CELL_W * SS;
    private static final int ATLAS_H = GLYPH_ROWS * CELL_H * SS;
    private static final int ROUND_TEX_SIZE = ROUND_SIZE * SS;
    private static final char[] CHARS = buildChars();
    private static final Map<Character, Integer> CHAR_INDEX = new HashMap<Character, Integer>();
    private static final int[] ADVANCE = new int[CHARS.length];
    private static boolean ready = false;

    private SmoothGui() {}

    private static char[] buildChars() {
        StringBuilder sb = new StringBuilder();
        for (int c = 32; c <= 126; c++) sb.append((char) c);
        for (int c = 0x400; c <= 0x45F; c++) sb.append((char) c);
        sb.append('\u2116').append('\u2014').append('\u00B7').append('\u2022');
        char[] out = new char[sb.length()];
        sb.getChars(0, sb.length(), out, 0);
        return out;
    }

    public static synchronized void init() {
        if (ready) return;
        BufferedImage fontImg = new BufferedImage(ATLAS_W, ATLAS_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = fontImg.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        Font base = loadFont();
        g.setFont(base.deriveFont(13.0f * SS));
        g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        int baseline = 15 * SS;
        for (int i = 0; i < CHARS.length; i++) {
            char c = CHARS[i];
            CHAR_INDEX.put(Character.valueOf(c), Integer.valueOf(i));
            ADVANCE[i] = Math.max(3, Math.min(CELL_W - 2, Math.round(fm.charWidth(c) / (float) SS)));
            int col = i % GLYPH_COLS, row = i / GLYPH_COLS;
            g.drawString(String.valueOf(c), col * CELL_W * SS + SS, row * CELL_H * SS + baseline);
        }
        g.dispose();
        upload(FONT_TEX, fontImg);

        BufferedImage roundImg = new BufferedImage(ROUND_TEX_SIZE, ROUND_TEX_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D r = roundImg.createGraphics();
        r.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        r.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        r.setColor(Color.WHITE);
        r.fillRoundRect(0, 0, ROUND_TEX_SIZE, ROUND_TEX_SIZE, CORNER * 2 * SS, CORNER * 2 * SS);
        r.dispose();
        upload(ROUND_TEX, roundImg);
        ready = true;
    }

    private static Font loadFont() {
        InputStream in = null;
        try {
            in = SmoothGui.class.getResourceAsStream("/assets/perryvisuals/font/Montserrat.ttf");
            if (in != null) return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(13.0f);
        } catch (Exception ignored) {
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
        return new Font("SansSerif", Font.PLAIN, 13);
    }

    private static void upload(Identifier id, BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        NativeImage ni = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                int a = (argb >>> 24) & 255;
                int r = (argb >> 16) & 255;
                int g = (argb >> 8) & 255;
                int b = argb & 255;
                // NativeImage in 1.16.5 stores pixels as ABGR.
                ni.setPixelColor(x, y, (a << 24) | (b << 16) | (g << 8) | r);
            }
        }
        NativeImageBackedTexture tex = new NativeImageBackedTexture(ni);
        tex.setFilter(true, false);
        MC.getTextureManager().registerTexture(id, tex);
    }

    public static int textWidth(String s) {
        if (s == null || s.isEmpty()) return 0;
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            Integer idx = CHAR_INDEX.get(Character.valueOf(s.charAt(i)));
            w += idx == null ? 6 : ADVANCE[idx.intValue()] + 1;
        }
        return w;
    }

    private static void drawGlyph(MatrixStack ms, int gi, int x, int y, int dw, int dh, int color) {
        int col = gi % GLYPH_COLS, row = gi / GLYPH_COLS;
        DrawableHelper.drawTexture(ms, x, y, dw, dh,
            (float) (col * CELL_W * SS), (float) (row * CELL_H * SS),
            CELL_W * SS, CELL_H * SS, ATLAS_W, ATLAS_H);
    }

    public static void drawText(MatrixStack ms, String s, int x, int y, int color) {
        if (!ready) init();
        if (s == null || s.isEmpty()) return;
        float a = ((color >>> 24) & 255) / 255f;
        if (a <= 0f) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f,
            (color & 255) / 255f, a);
        MC.getTextureManager().bindTexture(FONT_TEX);
        int pen = 0;
        for (int i = 0; i < s.length(); i++) {
            Integer gi = CHAR_INDEX.get(Character.valueOf(s.charAt(i)));
            if (gi == null) gi = CHAR_INDEX.get(Character.valueOf('?'));
            if (gi == null) continue;
            int adv = ADVANCE[gi.intValue()];
            drawGlyph(ms, gi.intValue(), x + pen - 1, y, CELL_W, CELL_H, color);
            pen += adv + 1;
        }
        RenderSystem.color4f(1f, 1f, 1f, 1f);
    }

    public static int scaledTextWidth(String s, float scale) {
        return (int) Math.ceil(textWidth(s) * scale);
    }

    public static void drawTextScaled(MatrixStack ms, String s, int x, int y, int color, float scale) {
        if (!ready) init();
        if (s == null || s.isEmpty()) return;
        float a = ((color >>> 24) & 255) / 255f;
        if (a <= 0f) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f,
            (color & 255) / 255f, a);
        MC.getTextureManager().bindTexture(FONT_TEX);
        float pen = 0f;
        int glyphW = Math.max(1, Math.round(CELL_W * scale));
        int glyphH = Math.max(1, Math.round(CELL_H * scale));
        for (int i = 0; i < s.length(); i++) {
            Integer gi = CHAR_INDEX.get(Character.valueOf(s.charAt(i)));
            if (gi == null) gi = CHAR_INDEX.get(Character.valueOf('?'));
            if (gi == null) continue;
            int adv = ADVANCE[gi.intValue()];
            drawGlyph(ms, gi.intValue(), x + Math.round(pen) - 1, y, glyphW, glyphH, color);
            pen += (adv + 1) * scale;
        }
        RenderSystem.color4f(1f, 1f, 1f, 1f);
    }

    private static void rawSlice(MatrixStack ms, int dx, int dy, int dw, int dh,
                                 int su, int sv, int rw, int rh) {
        DrawableHelper.drawTexture(ms, dx, dy, dw, dh, (float) (su * SS), (float) (sv * SS),
            rw * SS, rh * SS, ROUND_TEX_SIZE, ROUND_TEX_SIZE);
    }

    public static void drawRound(MatrixStack ms, int x1, int y1, int x2, int y2, int r, int color) {
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        int c = Math.max(0, Math.min(r, Math.min(w / 2, h / 2)));
        drawRoundCorner(ms, x1, y1, x2, y2, c, color);
    }

    private static void drawRoundCorner(MatrixStack ms, int x1, int y1, int x2, int y2, int c, int color) {
        if (!ready) init();
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        int alpha = (color >>> 24) & 255;
        if (alpha == 0) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f,
            (color & 255) / 255f, alpha / 255f);
        MC.getTextureManager().bindTexture(ROUND_TEX);
        if (c <= 0) {
            rawSlice(ms, x1, y1, w, h, 16, 16, 32, 32);
        } else {
            rawSlice(ms, x1, y1, c, c, 0, 0, CORNER, CORNER);
            rawSlice(ms, x2 - c, y1, c, c, ROUND_SIZE - CORNER, 0, CORNER, CORNER);
            rawSlice(ms, x1, y2 - c, c, c, 0, ROUND_SIZE - CORNER, CORNER, CORNER);
            rawSlice(ms, x2 - c, y2 - c, c, c, ROUND_SIZE - CORNER, ROUND_SIZE - CORNER, CORNER, CORNER);
            if (w > 2 * c) {
                rawSlice(ms, x1 + c, y1, w - 2 * c, c, CORNER, 0, 32, CORNER);
                rawSlice(ms, x1 + c, y2 - c, w - 2 * c, c, CORNER, ROUND_SIZE - CORNER, 32, CORNER);
            }
            if (h > 2 * c) {
                rawSlice(ms, x1, y1 + c, c, h - 2 * c, 0, CORNER, CORNER, 32);
                rawSlice(ms, x2 - c, y1 + c, c, h - 2 * c, ROUND_SIZE - CORNER, CORNER, CORNER, 32);
            }
            if (w > 2 * c && h > 2 * c) {
                rawSlice(ms, x1 + c, y1 + c, w - 2 * c, h - 2 * c, CORNER, CORNER, 32, 32);
            }
        }
        RenderSystem.color4f(1f, 1f, 1f, 1f);
    }

    public static void drawRoundBorder(MatrixStack ms, int x1, int y1, int x2, int y2, int r, int fill, int border) {
        drawRound(ms, x1 - 1, y1 - 1, x2 + 1, y2 + 1, r + 1, border);
        drawRound(ms, x1, y1, x2, y2, r, fill);
    }

    public static void drawCircle(MatrixStack ms, int cx, int cy, int radius, int color) {
        int r = Math.max(0, radius);
        if (r <= 0) return;
        drawRoundCorner(ms, cx - r, cy - r, cx + r, cy + r, r, color);
    }

    public static void fillRect(MatrixStack ms, int x1, int y1, int x2, int y2, int color) {
        DrawableHelper.fill(ms, x1, y1, x2, y2, color);
    }

    public static void enableScissor(int x1, int y1, int x2, int y2) {
        double scale = MC.getWindow().getScaleFactor();
        int fbHeight = MC.getWindow().getFramebufferHeight();
        RenderSystem.enableScissor((int) (x1 * scale), (int) (fbHeight - y2 * scale),
            (int) ((x2 - x1) * scale), (int) ((y2 - y1) * scale));
    }

    public static void disableScissor() {
        RenderSystem.disableScissor();
    }
}

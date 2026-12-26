package ru.perry.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Anti-aliased GUI drawing using an embedded TrueType font (Montserrat) and
 * pre-rendered rounded shapes. Text and shapes are rasterised with Java2D
 * (RenderingHints.VALUE_TEXT_ANTIALIAS_ON / VALUE_ANTIALIAS_ON) and uploaded
 * to the GPU as textures, so fonts and borders are genuinely smooth on every GUI scale.
 *
 * Rounded shapes use one white 9-slice texture tinted per draw-call, which keeps
 * exact ARGB colours and alpha values without creating extra textures during rendering.
 */
public final class SmoothGui {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final Identifier FONT_TEX = Identifier.of("perryvisuals", "smooth_font_atlas");
    private static final Identifier ROUND_TEX = Identifier.of("perryvisuals", "smooth_round");

    static final int[] PALETTE = {
        0xFFFFCA28, 0xFFFFE08A, 0xFFFFD45A, 0xFFE8D27A, 0xFFFFD27A, 0xFFE6C96A, 0xFFB9A45A,
        0xFFF3F3F3, 0xFFF2F2F2, 0xFFEDEDED, 0xFFECECEC, 0xFFE6E6E6, 0xFFD8D8D8,
        0xFFD5D7DD, 0xFFCFCFCF, 0xFFC9CED8, 0xFFBFC6D3, 0xFFB9BDC8, 0xFF9AA0AA, 0xFF8D93A0,
        0xFF8A8F9A, 0xFF7C8290, 0xFF777D8A, 0xFF6F7684, 0xFF5F6572,
        0xFF14140F, 0xFF15171E, 0xFF1B1E27, 0xFF232833,
        0xFF7BE38A, 0xFF2ECC71, 0xFFE86A6A, 0xFFE74C3C, 0xFFE8A0A0, 0xFFFFFFFF
    };
    private static final int CELL_W = 16, CELL_H = 20;
    private static final int ROUND_SIZE = 64, CORNER = 16;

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
        int fontW = CHARS.length * CELL_W;
        int fontH = PALETTE.length * CELL_H;
        BufferedImage fontImg = new BufferedImage(fontW, fontH, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = fontImg.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        Font base = loadFont();
        g.setFont(base);
        FontMetrics fm = g.getFontMetrics();
        int baseline = 15;
        for (int i = 0; i < CHARS.length; i++) {
            char c = CHARS[i];
            CHAR_INDEX.put(c, i);
            ADVANCE[i] = Math.max(3, Math.min(CELL_W - 2, fm.charWidth(c)));
            for (int ci = 0; ci < PALETTE.length; ci++) {
                g.setColor(new Color(PALETTE[ci], true));
                g.drawString(String.valueOf(c), i * CELL_W + 1, ci * CELL_H + baseline);
            }
        }
        g.dispose();
        upload(FONT_TEX, fontImg);

        // White rounded square with an anti-aliased alpha mask. Tinted per draw-call,
        // so borders/shadows keep any ARGB colour and any opacity (including fades).
        BufferedImage roundImg = new BufferedImage(ROUND_SIZE, ROUND_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D r = roundImg.createGraphics();
        r.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        r.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        r.setColor(Color.WHITE);
        r.fillRoundRect(0, 0, ROUND_SIZE, ROUND_SIZE, CORNER * 2, CORNER * 2);
        r.dispose();
        upload(ROUND_TEX, roundImg);
        ready = true;
    }

    private static Font loadFont() {
        try (InputStream in = SmoothGui.class.getResourceAsStream("/assets/perryvisuals/font/Montserrat.ttf")) {
            if (in != null) return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(13.0f);
        } catch (Exception ignored) {}
        return new Font("SansSerif", Font.PLAIN, 13);
    }

    private static void upload(Identifier id, BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        NativeImage ni = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                ni.setColorArgb(x, y, img.getRGB(x, y));
            }
        }
        MC.getTextureManager().registerTexture(id, new NativeImageBackedTexture(ni));
    }

    private static void blit(DrawContext ctx, Identifier id, int dx, int dy, int u, int v,
                             int dw, int dh, int regionW, int regionH, int texW, int texH, int tint) {
        if (dw <= 0 || dh <= 0) return;
        ctx.drawTexture(RenderLayer::getGuiTextured, id, dx, dy, (float) u, (float) v,
            dw, dh, regionW, regionH, texW, texH, tint);
    }

    private static int colorIndex(int argb) {
        int best = 0, bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < PALETTE.length; i++) {
            int p = PALETTE[i];
            int dr = ((argb >> 16) & 255) - ((p >> 16) & 255);
            int dg = ((argb >> 8) & 255) - ((p >> 8) & 255);
            int db = (argb & 255) - (p & 255);
            int da = ((argb >>> 24) & 255) - ((p >>> 24) & 255);
            int d = dr * dr + dg * dg + db * db + da * da;
            if (d < bestDist) { bestDist = d; best = i; }
        }
        return best;
    }

    public static int textWidth(String s) {
        if (s == null || s.isEmpty()) return 0;
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            Integer idx = CHAR_INDEX.get(s.charAt(i));
            w += idx == null ? 6 : ADVANCE[idx] + 1;
        }
        return w;
    }

    public static void drawText(DrawContext ctx, String s, int x, int y, int color) {
        if (!ready) init();
        if (s == null || s.isEmpty()) return;
        int ci = colorIndex(color);
        int pen = 0;
        int fontW = CHARS.length * CELL_W, fontH = PALETTE.length * CELL_H;
        for (int i = 0; i < s.length(); i++) {
            Integer gi = CHAR_INDEX.get(s.charAt(i));
            if (gi == null) gi = CHAR_INDEX.get('?');
            if (gi == null) continue;
            int adv = ADVANCE[gi];
            blit(ctx, FONT_TEX, x + pen - 1, y, gi * CELL_W, ci * CELL_H,
                CELL_W, CELL_H, CELL_W, CELL_H, fontW, fontH, 0xFFFFFFFF);
            pen += adv + 1;
        }
    }

    public static int scaledTextWidth(String s, float scale) {
        return (int) Math.ceil(textWidth(s) * scale);
    }

    public static void drawTextScaled(DrawContext ctx, String s, int x, int y, int color, float scale) {
        if (!ready) init();
        if (s == null || s.isEmpty()) return;
        int ci = colorIndex(color);
        float pen = 0f;
        int fontW = CHARS.length * CELL_W, fontH = PALETTE.length * CELL_H;
        int glyphW = Math.max(1, Math.round(CELL_W * scale));
        int glyphH = Math.max(1, Math.round(CELL_H * scale));
        for (int i = 0; i < s.length(); i++) {
            Integer gi = CHAR_INDEX.get(s.charAt(i));
            if (gi == null) gi = CHAR_INDEX.get('?');
            if (gi == null) continue;
            int adv = ADVANCE[gi];
            blit(ctx, FONT_TEX, x + Math.round(pen) - 1, y, gi * CELL_W, ci * CELL_H,
                glyphW, glyphH, CELL_W, CELL_H, fontW, fontH, 0xFFFFFFFF);
            pen += (adv + 1) * scale;
        }
    }

    private static void slice(DrawContext ctx, int dx, int dy, int dw, int dh,
                              int su, int sv, int rw, int rh, int color) {
        blit(ctx, ROUND_TEX, dx, dy, su, sv, dw, dh, rw, rh, ROUND_SIZE, ROUND_SIZE, color);
    }

    public static void drawRound(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int color) {
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        int c = Math.min(CORNER, Math.min(w / 2, h / 2));
        drawRoundCorner(ctx, x1, y1, x2, y2, c, color);
    }

    private static void drawRoundCorner(DrawContext ctx, int x1, int y1, int x2, int y2, int c, int color) {
        if (!ready) init();
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        if ((color >>> 24) == 0) return;
        if (c <= 0) {
            slice(ctx, x1, y1, w, h, 16, 16, 32, 32, color);
            return;
        }
        slice(ctx, x1, y1, c, c, 0, 0, CORNER, CORNER, color);
        slice(ctx, x2 - c, y1, c, c, ROUND_SIZE - CORNER, 0, CORNER, CORNER, color);
        slice(ctx, x1, y2 - c, c, c, 0, ROUND_SIZE - CORNER, CORNER, CORNER, color);
        slice(ctx, x2 - c, y2 - c, c, c, ROUND_SIZE - CORNER, ROUND_SIZE - CORNER, CORNER, CORNER, color);
        if (w > 2 * c) {
            slice(ctx, x1 + c, y1, w - 2 * c, c, CORNER, 0, 32, CORNER, color);
            slice(ctx, x1 + c, y2 - c, w - 2 * c, c, CORNER, ROUND_SIZE - CORNER, 32, CORNER, color);
        }
        if (h > 2 * c) {
            slice(ctx, x1, y1 + c, c, h - 2 * c, 0, CORNER, CORNER, 32, color);
            slice(ctx, x2 - c, y1 + c, c, h - 2 * c, ROUND_SIZE - CORNER, CORNER, CORNER, 32, color);
        }
        if (w > 2 * c && h > 2 * c) {
            slice(ctx, x1 + c, y1 + c, w - 2 * c, h - 2 * c, CORNER, CORNER, 32, 32, color);
        }
    }

    public static void drawRoundBorder(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int fill, int border) {
        drawRound(ctx, x1 - 1, y1 - 1, x2 + 1, y2 + 1, r + 1, border);
        drawRound(ctx, x1, y1, x2, y2, r, fill);
    }

    public static void drawCircle(DrawContext ctx, int cx, int cy, int radius, int color) {
        int r = Math.max(0, radius);
        if (r <= 0) return;
        drawRoundCorner(ctx, cx - r, cy - r, cx + r, cy + r, r, color);
    }
}

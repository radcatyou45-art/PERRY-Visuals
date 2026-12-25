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
 * pre-rendered rounded shapes. Both are rasterised with Java2D
 * (RenderingHints.VALUE_TEXT_ANTIALIASING_ON / VALUE_ANTIALIAS_ON) and uploaded
 * to the GPU as textures, so text and rounded borders are genuinely smooth.
 */
public final class SmoothGui {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final Identifier FONT_TEX = new Identifier("perryvisuals", "smooth_font_atlas");
    private static final Identifier ROUND_TEX = new Identifier("perryvisuals", "smooth_round_atlas");

    static final int[] PALETTE = {
        0xFFFFCA28, 0xFFFFE08A, 0xFFE8D27A, 0xFFFFD27A, 0xFFE6C96A, 0xFFB9A45A, // gold family
        0xFFF3F3F3, 0xFFF2F2F2, 0xFFEDEDED, 0xFFECECEC, 0xFFE6E6E6, 0xFFD8D8D8, // near white
        0xFFD5D7DD, 0xFFCFCFCF, 0xFFBFC6D3, 0xFFB9BDC8, 0xFF9AA0AA, 0xFF8D93A0, // grey text
        0xFF7C8290, 0xFF777D8A, 0xFF6F7684, 0xFF14140F, 0xFF1B1E27, 0xFF232833, // dark + hover
        0xFF7BE38A, 0xFF2ECC71, 0xFFE86A6A, 0xFFE74C3C, 0xFFE8A0A0, 0xFF1F2A1F, // status colors
        0xFFFFFFFF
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
        sb.append('№').append('—').append('·').append('•');
        char[] out = new char[sb.length()];
        sb.getChars(0, sb.length(), out, 0);
        return out;
    }

    public static synchronized void init() {
        if (ready) return;
        int fontW = CHARS.length * CELL_W;
        int fontH = PALETTE.length * CELL_H;
        int roundW = PALETTE.length * ROUND_SIZE;
        int roundH = ROUND_SIZE;
        BufferedImage fontImg = new BufferedImage(fontW, fontH, BufferedImage.TYPE_INT_ARGB);
        BufferedImage roundImg = new BufferedImage(roundW, roundH, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = fontImg.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIASING_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        Font base = loadFont();
        g.setFont(base);
        FontMetrics fm = g.getFontMetrics();
        int baseline = 15;
        for (int i = 0; i < CHARS.length; i++) {
            char c = CHARS[i];
            CHAR_INDEX.put(c, i);
            ADVANCE[i] = Math.max(3, Math.min(CELL_W - 2, fm.charWidth(c)));
            for (int ci = 0; ci < PALETTE.length; ci++) {
                int argb = PALETTE[ci];
                g.setColor(new Color(argb, true));
                g.drawString(String.valueOf(c), i * CELL_W + 1, ci * CELL_H + baseline);
            }
        }
        g.dispose();

        Graphics2D r = roundImg.createGraphics();
        r.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        r.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        for (int ci = 0; ci < PALETTE.length; ci++) {
            int x = ci * ROUND_SIZE;
            r.setColor(new Color(PALETTE[ci], true));
            r.fillRoundRect(x, 0, ROUND_SIZE - 1, ROUND_SIZE - 1, CORNER * 2, CORNER * 2);
        }
        r.dispose();

        upload(FONT_TEX, fontImg);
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
            for (int x = 0; x < w; x++) ni.setColorArgb(x, y, img.getRGB(x, y));
        }
        MC.getTextureManager().registerTexture(id, new NativeImageBackedTexture(ni));
    }

    static void blit(DrawContext ctx, Identifier id, int dx, int dy, int u, int v, int dw, int dh, int texW, int texH) {
        if (dw <= 0 || dh <= 0) return;
        ctx.drawTexture(RenderLayer::getGuiTextured, id, dx, dy, (float) u, (float) v, dw, dh, texW, texH);
    }

    static int colorIndex(int argb) {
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
        for (int i = 0; i < s.length(); i++) {
            Integer gi = CHAR_INDEX.get(s.charAt(i));
            if (gi == null) gi = CHAR_INDEX.get('?');
            if (gi == null) continue;
            int adv = ADVANCE[gi];
            blit(ctx, FONT_TEX, x + pen, y, gi * CELL_W, ci * CELL_H, adv + 2, CELL_H,
                 CHARS.length * CELL_W, PALETTE.length * CELL_H);
            pen += adv + 1;
        }
    }

    private static void slice(DrawContext ctx, int ci, int dx, int dy, int dw, int dh, int su, int sv, int sw, int sh) {
        blit(ctx, ROUND_TEX, dx, dy, ci * ROUND_SIZE + su, sv, dw, dh,
             PALETTE.length * ROUND_SIZE, ROUND_SIZE);
    }

    public static void drawRound(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int color) {
        if (!ready) init();
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        int ci = colorIndex(color);
        int c = Math.min(CORNER, Math.min(w / 2, h / 2));
        if (c <= 0) { slice(ctx, ci, x1, y1, w, h, 24, 24, 16, 16); return; }
        int mid = CORNER * 2;
        slice(ctx, ci, x1, y1, c, c, 0, 0, CORNER, CORNER);
        slice(ctx, ci, x2 - c, y1, c, c, ROUND_SIZE - CORNER, 0, CORNER, CORNER);
        slice(ctx, ci, x1, y2 - c, c, c, 0, ROUND_SIZE - CORNER, CORNER, CORNER);
        slice(ctx, ci, x2 - c, y2 - c, c, c, ROUND_SIZE - CORNER, ROUND_SIZE - CORNER, CORNER, CORNER);
        if (w > 2 * c) {
            slice(ctx, ci, x1 + c, y1, w - 2 * c, c, CORNER, 0, mid, CORNER);
            slice(ctx, ci, x1 + c, y2 - c, w - 2 * c, c, CORNER, ROUND_SIZE - CORNER, mid, CORNER);
        }
        if (h > 2 * c) {
            slice(ctx, ci, x1, y1 + c, c, h - 2 * c, 0, CORNER, CORNER, mid);
            slice(ctx, ci, x2 - c, y1 + c, c, h - 2 * c, ROUND_SIZE - CORNER, CORNER, CORNER, mid);
        }
        if (w > 2 * c && h > 2 * c) {
            slice(ctx, ci, x1 + c, y1 + c, w - 2 * c, h - 2 * c, CORNER, CORNER, mid, mid);
        }
    }

    public static void drawRoundBorder(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int fill, int border) {
        drawRound(ctx, x1 - 1, y1 - 1, x2 + 1, y2 + 1, r + 1, border);
        drawRound(ctx, x1, y1, x2, y2, r, fill);
    }
}

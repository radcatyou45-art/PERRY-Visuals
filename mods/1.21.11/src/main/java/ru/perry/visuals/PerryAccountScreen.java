package ru.perry.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Modal nickname changer with smooth PERRY styling and in-place offline session replacement. */
public class PerryAccountScreen extends Screen {
    private final Screen parent;
    private String input = "";
    private String status = "";
    private int statusColor = 0xFF9AA0AA;
    private List<String> recent = new ArrayList<String>();
    private int scroll = 0;

    public PerryAccountScreen(Screen parent) {
        super(Text.literal("PERRY | Смена ника"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (PerryVisualsClient.settings == null) PerryVisualsClient.settings = new PerryVisualsClient.Settings();
        recent = new ArrayList<String>(PerryVisualsClient.settings.recentNicks);
        MinecraftClient mc = MinecraftClient.getInstance();
        input = mc != null && mc.getSession() != null && mc.getSession().getUsername() != null
            ? mc.getSession().getUsername() : "";
    }

    private int[] panel() {
        int w = Math.min(390, this.width - 40);
        int h = Math.min(330, this.height - 40);
        return new int[]{(this.width - w) / 2, (this.height - h) / 2, w, h};
    }

    private void applyNick() {
        String nick = input.trim();
        if (!nick.matches("[A-Za-z0-9_]{3,16}")) {
            status = "Ник: 3-16 символов (буквы, цифры, _)";
            statusColor = 0xFFE86A6A;
            return;
        }
        boolean ok = OfflineSessionSwitcher.apply(nick);
        if (ok) {
            input = nick;
            if (PerryVisualsClient.settings != null) PerryVisualsClient.settings.rememberNick(nick);
            recent = new ArrayList<String>(PerryVisualsClient.settings.recentNicks);
            status = "Ник изменён: " + nick;
            statusColor = 0xFF7BE38A;
        } else {
            status = "Не удалось применить ник.";
            statusColor = 0xFFE86A6A;
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // 1.21.11 calls renderBackground once from Screen.renderWithTooltip before render().
        // Never blur or call renderBackground again from render(), otherwise the frame blur guard throws.
        ctx.fill(0, 0, this.width, this.height, 0xFF0D0E12);
        ctx.fillGradient(0, 0, this.width, this.height, 0xFF12141B, 0xFF090A0E);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int[] p = panel();
        int l = p[0], t = p[1], w = p[2], h = p[3];
        SmoothGui.drawRoundBorder(ctx, l, t, l + w, t + h, 16, 0xF215171E, 0xCCFFCA28);
        SmoothGui.drawRound(ctx, l + 1, t + 1, l + w - 1, t + 5, 4, 0xFFFFCA28);
        int ix = l + 20, iy = t + 14;
        SmoothGui.drawRound(ctx, ix, iy + 5, ix + 4, iy + 14, 2, 0xFFFFCA28);
        SmoothGui.drawRound(ctx, ix + 5, iy + 1, ix + 9, iy + 14, 2, 0xFFFFD45A);
        SmoothGui.drawRound(ctx, ix + 10, iy + 5, ix + 14, iy + 14, 2, 0xFFFFCA28);
        SmoothGui.drawRound(ctx, ix, iy + 12, ix + 14, iy + 16, 2, 0xFFFFE08A);
        SmoothGui.drawText(ctx, "СМЕНА НИКА", l + 42, t + 15, 0xFFFFCA28);
        SmoothGui.drawText(ctx, "Офлайн-профиль • PERRY Visuals", l + 22, t + 36, 0xFF8D93A0);

        boolean closeHover = in(mouseX, mouseY, l + w - 36, t + 14, l + w - 12, t + 34);
        SmoothGui.drawRoundBorder(ctx, l + w - 36, t + 14, l + w - 12, t + 34, 7,
            closeHover ? 0xFF3A2A2A : 0xFF1B1E27, closeHover ? 0xFFE86A6A : 0xFF3A3F4C);
        SmoothGui.drawText(ctx, "X", l + w - 28, t + 17, 0xFFE8A0A0);

        SmoothGui.drawText(ctx, "Новый ник", l + 22, t + 60, 0xFFE8D27A);
        int fieldX1 = l + 22, fieldY1 = t + 75, fieldX2 = l + w - 22, fieldY2 = t + 101;
        SmoothGui.drawRoundBorder(ctx, fieldX1, fieldY1, fieldX2, fieldY2, 9, 0xFF12141A, 0xCCFFCA28);
        String shown = input;
        if (((System.currentTimeMillis() / 500) % 2 == 0)) shown = shown + "|";
        SmoothGui.drawText(ctx, shown, fieldX1 + 10, fieldY1 + 3,
            input.isEmpty() ? 0xFF777D8A : 0xFFF2F2F2);
        SmoothGui.drawText(ctx, "3-16 символов: A-Z, a-z, 0-9, _", l + 22, t + 106, 0xFF6F7684);

        SmoothGui.drawText(ctx, "Прошлые ники:", l + 22, t + 130, 0xFFB9BDC8);
        int listTop = t + 146;
        int listBottom = t + h - 78;
        int rows = Math.max(1, (listBottom - listTop) / 24);
        int maxScroll = Math.max(0, recent.size() - rows);
        scroll = MathHelper.clamp(scroll, 0, maxScroll);
        int y = listTop;
        if (recent.isEmpty()) {
            SmoothGui.drawText(ctx, "Пока нет сохранённых ников.", l + 26, listTop + 4, 0xFF6F7684);
        } else {
            for (int i = scroll; i < recent.size() && i < scroll + rows; i++) {
                String n = recent.get(i);
                boolean hover = in(mouseX, mouseY, l + 22, y, l + w - 22, y + 20);
                SmoothGui.drawRoundBorder(ctx, l + 22, y, l + w - 22, y + 20, 6,
                    hover ? 0xFF2A2A22 : 0xFF1B1E27, hover ? 0x99FFCA28 : 0xFF2B303C);
                SmoothGui.drawText(ctx, n, l + 32, y + 1, hover ? 0xFFFFE08A : 0xFFECECEC);
                SmoothGui.drawText(ctx, "выбрать", l + w - 74, y + 1, 0xFF6F7684);
                y += 24;
            }
        }

        if (!status.isEmpty()) {
            SmoothGui.drawText(ctx, status, l + 22, t + h - 66, statusColor);
        }
        boolean applyHover = in(mouseX, mouseY, l + 22, t + h - 48, l + w - 22, t + h - 20);
        SmoothGui.drawRoundBorder(ctx, l + 22, t + h - 48, l + w - 22, t + h - 20, 10,
            applyHover ? 0xFFFFD45A : 0xFFFFCA28, applyHover ? 0xFFFFF0B8 : 0xFFFFE08A);
        String apply = "Применить";
        SmoothGui.drawText(ctx, apply, l + (w - SmoothGui.textWidth(apply)) / 2, t + h - 44, 0xFF14140F);
    }

    private static boolean in(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx <= x2 && my >= y1 && my <= y2;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x(), mouseY = click.y();
        int button = click.button();
        if (button != 0) return super.mouseClicked(click, doubled);
        int[] p = panel();
        int l = p[0], t = p[1], w = p[2], h = p[3];
        if (in(mouseX, mouseY, l + w - 36, t + 14, l + w - 12, t + 34)) {
            close();
            return true;
        }
        if (in(mouseX, mouseY, l + 22, t + h - 48, l + w - 22, t + h - 20)) {
            applyNick();
            return true;
        }
        int listTop = t + 146, listBottom = t + h - 78;
        int rows = Math.max(1, (listBottom - listTop) / 24);
        if (mouseX >= l + 22 && mouseX <= l + w - 22 && mouseY >= listTop && mouseY <= listBottom) {
            int idx = scroll + (int) ((mouseY - listTop) / 24);
            if (idx >= 0 && idx < recent.size()) {
                input = recent.get(idx);
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int[] p = panel();
        int listTop = p[1] + 146, listBottom = p[1] + p[3] - 78;
        int rows = Math.max(1, (listBottom - listTop) / 24);
        scroll = MathHelper.clamp(scroll - (int) Math.signum(verticalAmount), 0, Math.max(0, recent.size() - rows));
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        int cp = input.codepoint();
        if ((cp == '_' || (cp >= 'a' && cp <= 'z') || (cp >= 'A' && cp <= 'Z') || (cp >= '0' && cp <= '9'))
            && this.input.length() < 16) {
            this.input += (char) cp;
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { applyNick(); return true; }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!this.input.isEmpty()) this.input = this.input.substring(0, this.input.length() - 1);
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return false; }
}

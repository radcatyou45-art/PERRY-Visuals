package ru.perry.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

public class PerryAccountScreen extends Screen {
    private final Screen parent;
    private TextFieldWidget nickField;
    private String status = "";
    private int statusColor = 0xFF9AA0AA;
    private List<String> recent = new ArrayList<>();
    private int scroll = 0;

    public PerryAccountScreen(Screen parent) {
        super(Text.literal("Аккаунт PERRY"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        recent = new ArrayList<>(PerryVisualsClient.settings.recentNicks);
        int panelW = Math.min(360, this.width - 40);
        int panelH = Math.min(300, this.height - 40);
        int l = (this.width - panelW) / 2;
        int t = (this.height - panelH) / 2;

        nickField = new TextFieldWidget(this.textRenderer, l + 20, t + 68, panelW - 40, 22, Text.literal("Ник"));
        nickField.setMaxLength(16);
        nickField.setPlaceholder(Text.literal("Введите офлайн-ник"));
        String current = MinecraftClient.getInstance().getSession() != null ? MinecraftClient.getInstance().getSession().getUsername() : "";
        nickField.setText(current);
        addSelectableChild(nickField);
        setInitialFocus(nickField);
        nickField.setFocused(true);

        addDrawableChild(ButtonWidget.builder(Text.literal("Применить"), btn -> applyNick())
                .dimensions(l + 20, t + panelH - 44, panelW - 40, 24)
                .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), btn -> close())
                .dimensions(l + panelW - 70, t + 10, 54, 18)
                .build());
    }

    private void applyNick() {
        String nick = nickField.getText().trim();
        if (!nick.matches("[A-Za-z0-9_]{3,16}")) {
            status = "Ник: 3-16 символов (латиница, цифры, _)";
            statusColor = 0xFFE86A6A;
            return;
        }
        boolean ok = OfflineSessionSwitcher.apply(nick);
        if (ok) {
            PerryVisualsClient.settings.rememberNick(nick);
            recent = new ArrayList<>(PerryVisualsClient.settings.recentNicks);
            status = "Ник применён: " + nick + ". Можно заходить в игру.";
            statusColor = 0xFF7BE38A;
        } else {
            status = "Не удалось применить ник (несовместимая версия).";
            statusColor = 0xFFE86A6A;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        this.renderBackground(ctx, mouseX, mouseY, delta);
        int panelW = Math.min(360, this.width - 40);
        int panelH = Math.min(300, this.height - 40);
        int l = (this.width - panelW) / 2;
        int t = (this.height - panelH) / 2;

        PerryVisualsClient.fillRound(ctx, l, t, l + panelW, t + panelH, 12, 0xF215171E);
        PerryVisualsClient.fillRound(ctx, l, t, l + panelW, t + 3, 2, 0xFFFFCA28);
        ctx.drawText(this.textRenderer, "Аккаунт PERRY", l + 20, t + 16, 0xFFFFCA28, true);
        ctx.drawText(this.textRenderer, "Офлайн-ник для сетевой игры", l + 20, t + 30, 0xFF8A8F9A, false);
        ctx.drawText(this.textRenderer, "Никнейм", l + 20, t + 56, 0xFFE6C96A, false);

        nickField.render(ctx, mouseX, mouseY, delta);

        ctx.drawText(this.textRenderer, "Недавние ники:", l + 20, t + 100, 0xFFB9BDC8, false);
        int listTop = t + 114;
        int listBottom = t + panelH - 56;
        int y = listTop - scroll;
        ctx.enableScissor(l + 16, listTop, l + panelW - 16, listBottom);
        if (recent.isEmpty()) {
            ctx.drawText(this.textRenderer, "Пока пусто", l + 24, listTop + 4, 0xFF6F7684, false);
        } else {
            for (String n : recent) {
                boolean hover = mouseX >= l + 20 && mouseX <= l + panelW - 20 && mouseY >= y && mouseY <= y + 18 && mouseY >= listTop && mouseY <= listBottom;
                PerryVisualsClient.fillRound(ctx, l + 20, y, l + panelW - 20, y + 18, 6, hover ? 0xFF2A2A22 : 0xFF1B1E27);
                ctx.drawText(this.textRenderer, n, l + 28, y + 5, 0xFFECECEC, false);
                y += 22;
            }
        }
        ctx.disableScissor();

        if (!status.isEmpty()) {
            ctx.drawText(this.textRenderer, status, l + 20, t + panelH - 60, statusColor, false);
        }

        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int panelW = Math.min(360, this.width - 40);
        int panelH = Math.min(300, this.height - 40);
        int l = (this.width - panelW) / 2;
        int t = (this.height - panelH) / 2;
        int listTop = t + 114;
        int listBottom = t + panelH - 56;
        if (mx >= l + 20 && mx <= l + panelW - 20 && my >= listTop && my <= listBottom) {
            int y = listTop - scroll;
            for (String n : recent) {
                if (my >= y && my <= y + 18) {
                    nickField.setText(n);
                    return true;
                }
                y += 22;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int max = Math.max(0, recent.size() * 22 - 90);
        scroll = MathHelper.clamp(scroll - (int)(verticalAmount * 12), 0, max);
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return false; }
}

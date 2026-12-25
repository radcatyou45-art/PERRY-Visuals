package ru.perry.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.math.MathHelper;
import java.util.ArrayList;
import java.util.List;

public class PerryAccountScreen extends Screen {
    private final Screen parent;
    private TextFieldWidget nickField;
    private String status = "";
    private int statusColor = 0xFF9AA0AA;
    private List<String> recent = new ArrayList<String>();
    private int scroll = 0;
    public PerryAccountScreen(Screen parent) { super(new LiteralText("Аккаунт PERRY")); this.parent = parent; }
    @Override protected void init() {
        recent = new ArrayList<String>(PerryVisualsClient.settings.recentNicks);
        int panelW = Math.min(360, this.width - 40), panelH = Math.min(300, this.height - 40);
        int l = (this.width - panelW) / 2, t = (this.height - panelH) / 2;
        nickField = new TextFieldWidget(this.textRenderer, l + 20, t + 68, panelW - 40, 22, new LiteralText("Ник"));
        nickField.setMaxLength(16);
        String current = MinecraftClient.getInstance().getSession() != null ? MinecraftClient.getInstance().getSession().getUsername() : "";
        nickField.setText(current);
        this.children.add(nickField);
        this.addButton(new ButtonWidget(l + 20, t + panelH - 44, panelW - 40, 24, new LiteralText("Применить"), btn -> applyNick()));
        this.addButton(new ButtonWidget(l + panelW - 70, t + 10, 54, 18, new LiteralText("Назад"), btn -> onClose()));
    }
    private void applyNick() {
        String nick = nickField.getText().trim();
        if (!nick.matches("[A-Za-z0-9_]{3,16}")) { status = "Ник: 3-16 символов (латиница, цифры, _)"; statusColor = 0xFFE86A6A; return; }
        boolean ok = OfflineSessionSwitcher.apply(nick);
        if (ok) { PerryVisualsClient.settings.rememberNick(nick); recent = new ArrayList<String>(PerryVisualsClient.settings.recentNicks); status = "Ник применён: " + nick; statusColor = 0xFF7BE38A; }
        else { status = "Не удалось применить ник."; statusColor = 0xFFE86A6A; }
    }
    @Override public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        this.renderBackground(matrices);
        int panelW = Math.min(360, this.width - 40), panelH = Math.min(300, this.height - 40);
        int l = (this.width - panelW) / 2, t = (this.height - panelH) / 2;
        PerryVisualsClient.fillRound(matrices, l, t, l + panelW, t + panelH, 12, 0xF215171E);
        PerryVisualsClient.fillRound(matrices, l, t, l + panelW, t + 3, 2, 0xFFFFCA28);
        textRenderer.drawWithShadow(matrices, "Аккаунт PERRY", l + 20, t + 16, 0xFFFFCA28);
        textRenderer.drawWithShadow(matrices, "Офлайн-ник для сетевой игры", l + 20, t + 30, 0xFF8A8F9A);
        textRenderer.drawWithShadow(matrices, "Никнейм", l + 20, t + 56, 0xFFE6C96A);
        nickField.render(matrices, mouseX, mouseY, delta);
        textRenderer.drawWithShadow(matrices, "Недавние ники:", l + 20, t + 100, 0xFFB9BDC8);
        int listTop = t + 114, listBottom = t + panelH - 56; int y = listTop - scroll;
        if (recent.isEmpty()) textRenderer.drawWithShadow(matrices, "Пока пусто", l + 24, listTop + 4, 0xFF6F7684);
        else for (String n : recent) { if (y+18 < listTop || y > listBottom) { y+=22; continue; } boolean hover = mouseX>=l+20&&mouseX<=l+panelW-20&&mouseY>=y&&mouseY<=y+18&&mouseY>=listTop&&mouseY<=listBottom; PerryVisualsClient.fillRound(matrices,l+20,y,l+panelW-20,y+18,6,hover?0xFF2A2A22:0xFF1B1E27); textRenderer.drawWithShadow(matrices,n,l+28,y+5,0xFFECECEC); y+=22; }
        if (!status.isEmpty()) textRenderer.drawWithShadow(matrices, status, l + 20, t + panelH - 60, statusColor);
        super.render(matrices, mouseX, mouseY, delta);
    }
    @Override public boolean mouseClicked(double mouseX,double mouseY,int button){
        nickField.mouseClicked(mouseX,mouseY,button);
        int panelW=Math.min(360,this.width-40), panelH=Math.min(300,this.height-40); int l=(this.width-panelW)/2,t=(this.height-panelH)/2;
        int listTop=t+114,listBottom=t+panelH-56; if(mouseX>=l+20&&mouseX<=l+panelW-20&&mouseY>=listTop&&mouseY<=listBottom){ int y=listTop-scroll; for(String n:recent){ if(mouseY>=y&&mouseY<=y+18){ nickField.setText(n); return true;} y+=22; } }
        return super.mouseClicked(mouseX,mouseY,button);
    }
    @Override public boolean mouseScrolled(double mouseX,double mouseY,double amount){ int max=Math.max(0,recent.size()*22-90); scroll=MathHelper.clamp(scroll-(int)(amount*12),0,max); return super.mouseScrolled(mouseX,mouseY,amount); }
    @Override public boolean charTyped(char chr,int keyCode){ if(nickField.charTyped(chr,keyCode)) return true; return super.charTyped(chr,keyCode); }
    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers){ if(nickField.keyPressed(keyCode,scanCode,modifiers)) return true; return super.keyPressed(keyCode,scanCode,modifiers); }
    @Override public void onClose(){ this.client.openScreen(parent); }
    @Override public boolean isPauseScreen(){ return false; }
}

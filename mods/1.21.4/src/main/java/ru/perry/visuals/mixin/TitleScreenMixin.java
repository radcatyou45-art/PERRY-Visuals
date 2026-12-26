package ru.perry.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.perry.visuals.PerryAccountScreen;
import ru.perry.visuals.SmoothGui;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Text title) { super(title); }

    @Inject(method = "init", at = @At("RETURN"))
    private void perry$addAccountButton(CallbackInfo ci) {
        String nick = "Игрок";
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSession() != null && mc.getSession().getUsername() != null) {
            nick = mc.getSession().getUsername();
        }
        int x = 12, y = 12;
        int w = Math.max(96, SmoothGui.textWidth(nick) + 38);
        this.addDrawableChild(new AccountButton(x, y, w, 22, nick));
    }

    private static final class AccountButton extends ClickableWidget {
        private final String nick;
        AccountButton(int x, int y, int w, int h, String nick) {
            super(x, y, w, h, Text.literal("PERRY " + nick));
            this.nick = nick;
        }
        @Override
        protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            boolean hover = this.isHovered();
            int x = this.getX(), y = this.getY(), w = this.getWidth(), h = this.getHeight();
            SmoothGui.drawRoundBorder(ctx, x, y, x + w, y + h, 10,
                hover ? 0xF2232833 : 0xF215171E, hover ? 0xFFFFD45A : 0xB3FFCA28);
            // Custom gold crown/profile icon.
            int ix = x + 7, iy = y + 4;
            SmoothGui.drawRound(ctx, ix, iy + 5, ix + 4, iy + 13, 2, 0xFFFFCA28);
            SmoothGui.drawRound(ctx, ix + 5, iy + 1, ix + 9, iy + 13, 2, 0xFFFFD45A);
            SmoothGui.drawRound(ctx, ix + 10, iy + 5, ix + 14, iy + 13, 2, 0xFFFFCA28);
            SmoothGui.drawRound(ctx, ix, iy + 11, ix + 14, iy + 15, 2, 0xFFFFE08A);
            SmoothGui.drawRound(ctx, ix + 5, iy + 14, ix + 9, iy + 17, 1, 0xFFFFE08A);
            SmoothGui.drawText(ctx, nick, x + 27, y + 2, hover ? 0xFFFFE08A : 0xFFF2F2F2);
        }
        @Override
        public void onClick(double mouseX, double mouseY) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null) mc.setScreen(new PerryAccountScreen(mc.currentScreen));
        }
        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            this.appendDefaultNarrations(builder);
        }
    }
}

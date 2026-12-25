package ru.perry.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.perry.visuals.PerryAccountScreen;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Text title) { super(title); }

    @Inject(method = "init", at = @At("RETURN"), remap = false)
    private void perry$addAccountButton(CallbackInfo ci) {
        // Safe top-left corner: does not overlap language/accessibility/quit buttons.
        int x = 12;
        int y = 12;
        String nick = MinecraftClient.getInstance().getSession() != null ? MinecraftClient.getInstance().getSession().getUsername() : "Игрок";
        String label = "PERRY | " + nick;
        int w = Math.max(86, this.textRenderer.getWidth(label) + 14);
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> {
            if (this.client != null) this.client.setScreen(new PerryAccountScreen((Screen)(Object)this));
        }).dimensions(x, y, w, 20).build());
    }
}

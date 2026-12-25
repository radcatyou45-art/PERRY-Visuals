package ru.perry.visuals.mixin;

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
        // Place a small square button near the bottom-left of the main button column,
        // roughly where the language button sits in vanilla layouts.
        int centerX = this.width / 2;
        int y = this.height / 4 + 48 + 72 + 12; // same row as options/quit area
        int x = centerX - 124; // left of the main buttons
        this.addDrawableChild(ButtonWidget.builder(Text.literal("P"), btn -> {
            if (this.client != null) this.client.setScreen(new PerryAccountScreen((Screen)(Object)this));
        }).dimensions(x, y, 20, 20).build());
    }
}

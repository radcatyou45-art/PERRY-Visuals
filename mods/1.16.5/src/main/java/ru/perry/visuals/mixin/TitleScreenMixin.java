package ru.perry.visuals.mixin;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.perry.visuals.PerryAccountScreen;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Text title) { super(title); }

    @Inject(method = "init", at = @At("RETURN"))
    private void perry$addAccountButton(CallbackInfo ci) {
        int centerX = this.width / 2;
        int y = this.height / 4 + 48 + 72 + 12;
        int x = centerX - 124;
        this.addButton(new ButtonWidget(x, y, 20, 20, new LiteralText("P"), btn -> {
            if (this.client != null) this.client.openScreen(new PerryAccountScreen((Screen)(Object)this));
        }));
    }
}

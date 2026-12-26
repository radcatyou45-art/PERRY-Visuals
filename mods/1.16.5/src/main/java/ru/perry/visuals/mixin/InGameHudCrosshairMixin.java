package ru.perry.visuals.mixin;

import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.perry.visuals.PerryVisualsClient;

@Mixin(InGameHud.class)
public abstract class InGameHudCrosshairMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void perry$hideVanillaCrosshair(MatrixStack matrices, CallbackInfo ci) {
        if (PerryVisualsClient.settings != null && PerryVisualsClient.settings.customCrosshair) ci.cancel();
    }
}

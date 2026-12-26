package ru.perry.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.perry.visuals.PerryTitleScreen;

/** Replaces every vanilla TitleScreen with the PERRY Visuals main menu. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientScreenMixin {
    @Shadow public ClientWorld world;
    @Shadow private boolean disconnecting;

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void perry$replaceTitleScreen(Screen screen, CallbackInfo ci) {
        MinecraftClient self = (MinecraftClient) (Object) this;
        if (screen instanceof TitleScreen) {
            self.setScreen(new PerryTitleScreen());
            ci.cancel();
        } else if (screen == null && this.world == null && !this.disconnecting) {
            // MinecraftClient.setScreen(null) creates a vanilla TitleScreen internally when no world is loaded.
            self.setScreen(new PerryTitleScreen());
            ci.cancel();
        }
    }
}

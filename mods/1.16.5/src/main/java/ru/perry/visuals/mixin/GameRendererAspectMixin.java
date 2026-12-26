package ru.perry.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.util.math.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.perry.visuals.PerryVisualsClient;

@Mixin(GameRenderer.class)
public abstract class GameRendererAspectMixin {
    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void perry$applyAspectRatio(Camera camera, float fovDegrees, boolean thickFog,
                                        CallbackInfoReturnable<Matrix4f> cir) {
        if (PerryVisualsClient.settings == null || !PerryVisualsClient.settings.aspectRatio) return;
        MinecraftClient client = MinecraftClient.getInstance();
        int height = client.getWindow().getFramebufferHeight();
        if (height <= 0) return;
        float actual = (float) client.getWindow().getFramebufferWidth() / (float) height;
        float desired = Math.max(1.0F, Math.min(3.0F, PerryVisualsClient.settings.aspectRatioValue));
        Matrix4f projection = cir.getReturnValue().copy();
        projection.multiply(Matrix4f.scale(actual / desired, 1.0F, 1.0F));
        cir.setReturnValue(projection);
    }
}

package ru.perry.visuals.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.perry.visuals.PerryVisualsClient;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
        at = @At("HEAD"))
    private void perry$transformFirstPersonItem(float tickProgress, MatrixStack matrices,
                                                VertexConsumerProvider.Immediate vertexConsumers,
                                                ClientPlayerEntity player, int light, CallbackInfo ci) {
        if (PerryVisualsClient.settings != null && PerryVisualsClient.settings.customHand) {
            float scale = Math.max(0.45F, Math.min(1.5F, PerryVisualsClient.settings.handScale));
            matrices.push();
            matrices.translate(PerryVisualsClient.settings.handX, PerryVisualsClient.settings.handY,
                PerryVisualsClient.settings.handZ);
            matrices.scale(scale, scale, scale);
        }
    }

    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
        at = @At("RETURN"))
    private void perry$restoreFirstPersonItem(float tickProgress, MatrixStack matrices,
                                              VertexConsumerProvider.Immediate vertexConsumers,
                                              ClientPlayerEntity player, int light, CallbackInfo ci) {
        if (PerryVisualsClient.settings != null && PerryVisualsClient.settings.customHand) matrices.pop();
    }
}

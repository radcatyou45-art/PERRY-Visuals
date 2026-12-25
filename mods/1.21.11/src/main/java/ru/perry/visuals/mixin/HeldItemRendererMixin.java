package ru.perry.visuals.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.perry.visuals.PerryVisualsClient;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), remap = false)
    private void perry$scaleFirstPersonItem(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices, net.minecraft.client.render.command.OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (PerryVisualsClient.settings != null && PerryVisualsClient.settings.customHand) {
            float scale = Math.max(0.45F, Math.min(1.5F, PerryVisualsClient.settings.handScale));
            matrices.push();
            matrices.translate(PerryVisualsClient.settings.handX, PerryVisualsClient.settings.handY, PerryVisualsClient.settings.handZ);
            matrices.scale(scale, scale, scale);
        }
    }
    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"), remap = false)
    private void perry$restoreFirstPersonItem(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices, net.minecraft.client.render.command.OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (PerryVisualsClient.settings != null && PerryVisualsClient.settings.customHand) matrices.pop();
    }
}

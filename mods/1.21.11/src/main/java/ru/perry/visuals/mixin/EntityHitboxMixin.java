package ru.perry.visuals.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.perry.visuals.PerryVisualsClient;

@Mixin(Entity.class)
public abstract class EntityHitboxMixin {
    @Inject(method = "getBoundingBox", at = @At("RETURN"), cancellable = true, remap = false)
    private void perry$scaleEntityHitbox(CallbackInfoReturnable<Box> cir) {
        if (PerryVisualsClient.settings == null || !PerryVisualsClient.settings.customHitboxes) return;
        float scale = Math.max(1.0F, Math.min(2.5F, PerryVisualsClient.settings.hitboxScale));
        if (scale <= 1.001F) return;
        Box original = cir.getReturnValue();
        double cx = (original.minX + original.maxX) * 0.5D;
        double cy = (original.minY + original.maxY) * 0.5D;
        double cz = (original.minZ + original.maxZ) * 0.5D;
        double hx = (original.maxX - original.minX) * scale * 0.5D;
        double hy = (original.maxY - original.minY) * scale * 0.5D;
        double hz = (original.maxZ - original.minZ) * scale * 0.5D;
        cir.setReturnValue(new Box(cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz));
    }
}

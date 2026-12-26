package ru.perry.visuals.mixin;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.perry.visuals.ChatEditor;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Inject(method = "render", at = @At("RETURN"))
    private void perry$renderChatEditor(MatrixStack matrices, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ChatEditor.render(matrices);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void perry$chatEditorClick(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (ChatEditor.mouseClicked(mouseX, mouseY, button)) cir.setReturnValue(true);
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        return button == 0 && ChatEditor.mouseDragged(mouseX, mouseY);
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return button == 0 && ChatEditor.mouseReleased();
    }
}

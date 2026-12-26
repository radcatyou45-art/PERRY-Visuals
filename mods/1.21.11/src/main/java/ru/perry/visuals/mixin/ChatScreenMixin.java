package ru.perry.visuals.mixin;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.perry.visuals.ChatEditor;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Inject(method = "render", at = @At("RETURN"))
    private void perry$renderChatEditor(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ChatEditor.render(ctx);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void perry$chatEditorClick(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (ChatEditor.mouseClicked(click.x(), click.y(), click.button())) cir.setReturnValue(true);
    }

    public boolean mouseDragged(Click click, double dx, double dy) {
        return ChatEditor.mouseDragged(click.x(), click.y());
    }

    public boolean mouseReleased(Click click) {
        return ChatEditor.mouseReleased();
    }
}

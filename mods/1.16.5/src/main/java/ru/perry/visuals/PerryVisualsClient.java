package ru.perry.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.LiteralText;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.nio.file.*;
import java.util.Arrays;

public class PerryVisualsClient implements ClientModInitializer {
    static final MinecraftClient MC = MinecraftClient.getInstance();
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final Path CONFIG = Paths.get(System.getProperty("user.home"), ".perryvisuals", "perry_config.json");
    public static Settings settings;
    static KeyBinding guiKey;
    @Override public void onInitializeClient() {
        settings = Settings.load();
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.perryvisuals.clickgui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.perryvisuals"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (guiKey.wasPressed()) client.openScreen(new PerryClickGui());
            if (settings.fullBright && client.options != null) client.options.gamma = 16.0D;
            if (settings.hitParticles && client.player != null && client.world != null && client.options.keyAttack.wasPressed()) {
                if (client.crosshairTarget instanceof EntityHitResult) {
                    Entity target = ((EntityHitResult)client.crosshairTarget).getEntity();
                    for (int i=0;i<8;i++) client.world.addParticle(ParticleTypes.CRIT, target.getX(), target.getBodyY(0.5), target.getZ(), (Math.random()-.5)*.25, Math.random()*.2, (Math.random()-.5)*.25);
                }
            }
        });
        HudRenderCallback.EVENT.register((matrices, tickDelta) -> renderHud(matrices));
    }
    static void renderHud(MatrixStack matrices) {
        if (MC.player == null) return;
        int y=8;
        if (settings.watermark) { MC.textRenderer.drawWithShadow(matrices, "PERRY Visuals | FPS: "+MC.fpsDebugString.split(" ")[0], 8, y, 0xFFFFCA28); y+=12; }
        if (settings.keystrokes) {
            String keys=(MC.options.keyForward.isPressed()?"W":"-")+" "+(MC.options.keyLeft.isPressed()?"A":"-")+" "+(MC.options.keyBack.isPressed()?"S":"-")+" "+(MC.options.keyRight.isPressed()?"D":"-");
            MC.textRenderer.drawWithShadow(matrices, keys, 8, y, 0xFFFFFFFF); y+=12;
        }
        if (settings.potionHud && !MC.player.getStatusEffects().isEmpty()) {
            MC.textRenderer.drawWithShadow(matrices, "Effects: "+MC.player.getStatusEffects().size(), 8, y, 0xFFFFCA28); y+=12;
        }
        if (settings.targetHud && MC.crosshairTarget instanceof EntityHitResult) {
            Entity entity=((EntityHitResult)MC.crosshairTarget).getEntity();
            String label=entity.getDisplayName().asString();
            if (entity instanceof LivingEntity) label += "  ❤ "+String.format("%.1f", ((LivingEntity)entity).getHealth());
            MC.textRenderer.drawWithShadow(matrices, label, MC.getWindow().getScaledWidth()/2-40, MC.getWindow().getScaledHeight()/2+24, 0xFFFFCA28);
        }
        if (settings.customCrosshair) MC.textRenderer.drawWithShadow(matrices, "+", MC.getWindow().getScaledWidth()/2-3, MC.getWindow().getScaledHeight()/2-4, 0xFFFFCA28);
    }
    public static class Settings {
        public boolean hitParticles=true, customHitboxes=false, customHand=false, aspectRatio=false, fullBright=false, customCrosshair=true, targetHud=true, potionHud=true, keystrokes=true, watermark=true;
        public float hitboxScale=1.35F, handScale=0.82F, aspectRatioValue=1.7777778F;
        static Settings load() { try { if(Files.exists(CONFIG)) return GSON.fromJson(new String(Files.readAllBytes(CONFIG)), Settings.class); } catch(Exception ignored){} return new Settings(); }
        void save() { try { Files.createDirectories(CONFIG.getParent()); Files.write(CONFIG,GSON.toJson(this).getBytes()); } catch(IOException e){ e.printStackTrace(); } }
    }
    static class PerryClickGui extends Screen {
        PerryClickGui(){ super(new LiteralText("PERRY Visuals")); }
        @Override public void render(net.minecraft.client.util.math.MatrixStack matrices,int mouseX,int mouseY,float delta) {
            fill(matrices,0,0,width,height,0xCC0D0E12); fill(matrices,width/2-125,height/2-145,width/2+125,height/2+145,0xFF15171E);
            drawCenteredText(matrices,textRenderer,"PERRY VISUALS",width/2,height/2-130,0xFFFFCA28);
            String[] names={"Hit Particles","Custom Hitboxes","Custom Hand","Aspect Ratio","Full Bright","Custom Crosshair","Target HUD","Potion HUD","Keystrokes","Watermark"};
            boolean[] vals={settings.hitParticles,settings.customHitboxes,settings.customHand,settings.aspectRatio,settings.fullBright,settings.customCrosshair,settings.targetHud,settings.potionHud,settings.keystrokes,settings.watermark};
            for(int i=0;i<names.length;i++){ int yy=height/2-100+i*22; drawTextWithShadow(matrices,textRenderer,names[i],width/2-105,yy,0xFFFFFFFF); drawTextWithShadow(matrices,textRenderer,vals[i]?"ON":"OFF",width/2+65,yy,vals[i]?0xFFFFCA28:0xFF888888); }
            super.render(matrices,mouseX,mouseY,delta);
        }
        @Override public boolean mouseClicked(double x,double y,int button){ if(button==0){int i=((int)y-(height/2-100))/22; if(i>=0&&i<10){ switch(i){case 0:settings.hitParticles=!settings.hitParticles;break;case 1:settings.customHitboxes=!settings.customHitboxes;break;case 2:settings.customHand=!settings.customHand;break;case 3:settings.aspectRatio=!settings.aspectRatio;break;case 4:settings.fullBright=!settings.fullBright;break;case 5:settings.customCrosshair=!settings.customCrosshair;break;case 6:settings.targetHud=!settings.targetHud;break;case 7:settings.potionHud=!settings.potionHud;break;case 8:settings.keystrokes=!settings.keystrokes;break;case 9:settings.watermark=!settings.watermark;break;} settings.save(); return true; }} return super.mouseClicked(x,y,button); }
        @Override public boolean isPauseScreen(){return false;}
    }
}

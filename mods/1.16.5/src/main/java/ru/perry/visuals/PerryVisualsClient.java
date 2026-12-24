package ru.perry.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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
        public boolean hitParticles=true, jumpCircles=true, customHitboxes=false, customHand=false, aspectRatio=false, fullBright=false, customCrosshair=true, targetHud=true, potionHud=true, keystrokes=true, watermark=true, chinaHat=false, wings=false, autoReconnect=false, autoSprint=false;
        public float hitboxScale=1.35F, handScale=0.82F, handX=0F, handY=0F, handZ=0F, aspectRatioValue=1.7777778F, particleIntensity=1.0F;
        public int keyHitParticles=0, keyJumpCircles=0, keyFullBright=0, keyAutoSprint=0;
        static Settings load() { try { if(Files.exists(CONFIG)) return GSON.fromJson(new String(Files.readAllBytes(CONFIG)), Settings.class); } catch(Exception ignored){} return new Settings(); }
        void save() { try { Files.createDirectories(CONFIG.getParent()); Files.write(CONFIG,GSON.toJson(this).getBytes(java.nio.charset.StandardCharsets.UTF_8)); } catch(IOException ignored){} }
    }
    static class PerryClickGui extends Screen {
        private final String[] tabs = {"Visuals", "HUD", "Utilities", "Cosmetics", "Binds", "Account"};
        private int tab = 0, bindTarget = -1;
        private String nickname = "";
        private boolean editingNickname = false, applyMessage = false;
        private long openedAt = System.currentTimeMillis();
        PerryClickGui(){ super(new LiteralText("PERRY Visuals")); }
        
        private int left(){ return width/2-190; } private int top(){ return height/2-150; }
        private String[] names(){ switch(tab){
            case 0:return new String[]{"Hit Particles","Jump Circles","Custom Hitboxes","Custom Hand","Aspect Ratio","Full Bright","Custom Crosshair"};
            case 1:return new String[]{"Target HUD","Potion HUD","Keystrokes","Watermark"};
            case 2:return new String[]{"Auto Reconnect","Auto Sprint"};
            case 3:return new String[]{"China Hat","Wings"};
            case 4:return new String[]{"Click a feature, then press a key","Hit Particles bind","Jump Circles bind","Full Bright bind","Auto Sprint bind"};
            default:return new String[]{"Offline nickname","Apply nickname"};
        }}
        private boolean value(int i){ switch(tab){case 0:switch(i){case 0:return settings.hitParticles;case 1:return settings.jumpCircles;case 2:return settings.customHitboxes;case 3:return settings.customHand;case 4:return settings.aspectRatio;case 5:return settings.fullBright;default:return settings.customCrosshair;}case 1:switch(i){case 0:return settings.targetHud;case 1:return settings.potionHud;case 2:return settings.keystrokes;default:return settings.watermark;}case 2:return i==0?settings.autoReconnect:settings.autoSprint;case 3:return i==0?settings.chinaHat:settings.wings;default:return false;}}
        private void toggle(int i){switch(tab){case 0:switch(i){case 0:settings.hitParticles=!settings.hitParticles;break;case 1:settings.jumpCircles=!settings.jumpCircles;break;case 2:settings.customHitboxes=!settings.customHitboxes;break;case 3:settings.customHand=!settings.customHand;break;case 4:settings.aspectRatio=!settings.aspectRatio;break;case 5:settings.fullBright=!settings.fullBright;break;case 6:settings.customCrosshair=!settings.customCrosshair;break;}break;case 1:switch(i){case 0:settings.targetHud=!settings.targetHud;break;case 1:settings.potionHud=!settings.potionHud;break;case 2:settings.keystrokes=!settings.keystrokes;break;case 3:settings.watermark=!settings.watermark;break;}break;case 2:if(i==0)settings.autoReconnect=!settings.autoReconnect;else settings.autoSprint=!settings.autoSprint;break;case 3:if(i==0)settings.chinaHat=!settings.chinaHat;else settings.wings=!settings.wings;break;}settings.save();}
        @Override public void render(MatrixStack matrices,int mouseX,int mouseY,float delta){
            float anim=Math.min(1F,(System.currentTimeMillis()-openedAt)/180F); int l=left(),t=top();
            fill(matrices,0,0,width,height,0xCC0D0E12); fill(matrices,l,t,l+380,t+300,0xFF15171E); fill(matrices,l,t,l+380,t+3,0xFFFFCA28);
            drawTitle(matrices,"PERRY VISUALS",width/2,t+12,0xFFFFCA28);
            for(int i=0;i<tabs.length;i++){int x=l+8+i*61; boolean active=i==tab; fill(matrices,x,t+37,x+58,t+58,active?0xFFFFCA28:0xFF242833); drawText(matrices,tabs[i],x+4,t+43,active?0xFF0D0E12:0xFFE6E6E6);}
            String[] rows=names(); for(int i=0;i<rows.length;i++){int yy=t+75+i*25; boolean hover=mouseX>=l+12&&mouseX<=l+368&&mouseY>=yy-4&&mouseY<=yy+17; fill(matrices,l+10,yy-5,l+370,yy+17,hover?0xFF252A35:0xFF1B1E26); drawText(matrices,rows[i],l+18,yy,0xFFF1F1F1);
                if(tab!=4&&tab!=5){boolean on=value(i);drawText(matrices,on?"ON":"OFF",l+326,yy,on?0xFFFFCA28:0xFF858585);} }
            if(tab==0){drawText(matrices,"Hand scale",l+18,t+263,0xFFFFCA28); drawText(matrices,String.format("%.2f",settings.handScale),l+326,t+263,0xFFFFFFFF);drawSlider(matrices,l+125,t+263,settings.handScale,0.45F,1.5F);drawText(matrices,"Particle intensity",l+18,t+281,0xFFFFCA28);drawSlider(matrices,l+125,t+281,settings.particleIntensity,0.2F,2.0F);}
            if(tab==5){fill(matrices,l+15,t+135,l+365,t+160,0xFF0D0E12);drawText(matrices,(editingNickname?"> ":"")+nickname,l+22,t+143,0xFFFFFFFF);drawText(matrices,"Nickname is local offline identity",l+18,t+178,0xFFAAAAAA);if(applyMessage)drawText(matrices,"Applied (reconnect to server)",l+18,t+205,0xFFFFCA28);}
            if(tab==4&&bindTarget>=0)drawText(matrices,"Press any key... (ESC cancels)",l+18,t+225,0xFFFFCA28);
            super.render(matrices,mouseX,mouseY,delta);
        }
        private void fillBackground(MatrixStack m,int x1,int y1,int x2,int y2,int color){fill(m,x1,y1,x2,y2,color);}
        private void drawText(MatrixStack m,String s,int x,int y,int color){textRenderer.drawWithShadow(m,s,x,y,color);}
        private void drawTitle(MatrixStack m,String s,int x,int y,int color){drawCenteredText(m,textRenderer,s,x,y,color);}
        private void drawSlider(MatrixStack m,int x,int y,float v,float min,float max){int w=220;fillBackground(m,x,y+5,x+w,y+9,0xFF393E49);fillBackground(m,x,y+5,x+(int)(w*(v-min)/(max-min)),y+9,0xFFFFCA28);}
        @Override public boolean mouseClicked(double x,double y,int button){if(button!=0)return super.mouseClicked(x,y,button);int l=left(),t=top();if(y>=t+37&&y<=t+60){int idx=((int)x-l-8)/61;if(idx>=0&&idx<tabs.length){tab=idx;editingNickname=false;return true;}}
            if(tab==5&&y>=t+135&&y<=t+160){editingNickname=true;return true;} if(tab==5&&y>=t+165&&y<=t+194){if(!nickname.trim().isEmpty()){boolean ok=OfflineSessionSwitcher.apply(nickname.trim());applyMessage=ok;}return true;}
            if(tab==4){int idx=((int)y-(t+70))/25;if(idx>=1&&idx<=4){bindTarget=idx-1;return true;}return true;}
            if(tab==0&&y>=t+252){float v=Math.max(0,Math.min(1,(float)(x-(l+125))/220));if(y<t+275)settings.handScale=.45F+v*1.05F;else settings.particleIntensity=.2F+v*1.8F;settings.save();return true;}
            int idx=((int)y-(t+70))/25;if(idx>=0&&idx<names().length){toggle(idx);return true;}return super.mouseClicked(x,y,button);}
        @Override public boolean charTyped(char c,int modifiers){if(tab==5&&editingNickname&&!Character.isISOControl(c)&&nickname.length()<16){nickname+=c;return true;}return super.charTyped(c,modifiers);}
        @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers){if(tab==5&&editingNickname){if(keyCode==GLFW.GLFW_KEY_BACKSPACE&&!nickname.isEmpty()){nickname=nickname.substring(0,nickname.length()-1);return true;}if(keyCode==GLFW.GLFW_KEY_ENTER){editingNickname=false;return true;}}
            if(tab==4&&bindTarget>=0){if(keyCode==GLFW.GLFW_KEY_ESCAPE){bindTarget=-1;return true;}switch(bindTarget){case 0:settings.keyHitParticles=keyCode;break;case 1:settings.keyJumpCircles=keyCode;break;case 2:settings.keyFullBright=keyCode;break;case 3:settings.keyAutoSprint=keyCode;break;}settings.save();bindTarget=-1;return true;}return super.keyPressed(keyCode,scanCode,modifiers);}
        @Override public boolean isPauseScreen(){return false;}
    }
}


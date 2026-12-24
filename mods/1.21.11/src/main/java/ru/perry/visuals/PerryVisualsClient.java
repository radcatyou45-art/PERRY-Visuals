package ru.perry.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;

public class PerryVisualsClient implements ClientModInitializer {
    static final MinecraftClient MC=MinecraftClient.getInstance();
    static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    static final Path CONFIG=Paths.get(System.getProperty("user.home"),".perryvisuals","perry_config.json");
    public static Settings settings;
    static KeyBinding guiKey;
    @Override public void onInitializeClient(){
        settings=Settings.load();
        guiKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.perryvisuals.clickgui",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_RIGHT_SHIFT,KeyBinding.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            while(guiKey.wasPressed()) client.setScreen(new PerryClickGui());
            if(settings.fullBright && client.options!=null) client.options.getGamma().setValue(16.0);
            if(settings.hitParticles && client.player!=null && client.world!=null && client.options.attackKey.wasPressed() && client.crosshairTarget instanceof EntityHitResult hit){
                Entity target=hit.getEntity();
                for(int i=0;i<10;i++) client.world.addParticleClient(ParticleTypes.CRIT,false,false,target.getX(),target.getBodyY(.5),target.getZ(),(Math.random()-.5)*.25,Math.random()*.2,(Math.random()-.5)*.25);
            }
        });
        HudRenderCallback.EVENT.register((drawContext,tickCounter)->renderHud(drawContext));
    }
    static void renderHud(DrawContext ctx){
        if(MC.player==null)return; int y=8;
        if(settings.watermark){ctx.drawText(MC.textRenderer,"PERRY Visuals | FPS: "+MC.getCurrentFps(),8,y,0xFFFFCA28,true);y+=12;}
        if(settings.keystrokes){String keys=(MC.options.forwardKey.isPressed()?"W":"-")+" "+(MC.options.leftKey.isPressed()?"A":"-")+" "+(MC.options.backKey.isPressed()?"S":"-")+" "+(MC.options.rightKey.isPressed()?"D":"-");ctx.drawText(MC.textRenderer,keys,8,y,0xFFFFFFFF,true);y+=12;}
        if(settings.potionHud&&!MC.player.getStatusEffects().isEmpty()){ctx.drawText(MC.textRenderer,"Effects: "+MC.player.getStatusEffects().size(),8,y,0xFFFFCA28,true);y+=12;}
        if(settings.targetHud&&MC.crosshairTarget instanceof EntityHitResult hit){Entity e=hit.getEntity();String s=e.getName().getString();if(e instanceof LivingEntity living)s+="  ❤ "+String.format("%.1f",living.getHealth());ctx.drawText(MC.textRenderer,s,MC.getWindow().getScaledWidth()/2-40,MC.getWindow().getScaledHeight()/2+24,0xFFFFCA28,true);}
        if(settings.customCrosshair){int cx=MC.getWindow().getScaledWidth()/2,cy=MC.getWindow().getScaledHeight()/2;ctx.drawText(MC.textRenderer,"+",cx-3,cy-4,0xFFFFCA28,true);}
    }
    public static class Settings{
        public boolean hitParticles=true,customHitboxes=false,customHand=false,aspectRatio=false,fullBright=false,customCrosshair=true,targetHud=true,potionHud=true,keystrokes=true,watermark=true;
        public float hitboxScale=1.35F, handScale=0.82F, aspectRatioValue=1.7777778F;
        static Settings load(){try{if(Files.exists(CONFIG))return GSON.fromJson(Files.readString(CONFIG),Settings.class);}catch(Exception e){e.printStackTrace();}return new Settings();}
        void save(){try{Files.createDirectories(CONFIG.getParent());Files.writeString(CONFIG,GSON.toJson(this));}catch(Exception e){e.printStackTrace();}}
    }
    static class PerryClickGui extends Screen{
        PerryClickGui(){super(Text.literal("PERRY Visuals"));}
        @Override public void render(DrawContext ctx,int mouseX,int mouseY,float delta){
            ctx.fill(0,0,width,height,0xCC0D0E12);int l=width/2-130,t=height/2-150;ctx.fill(l,t,l+260,t+300,0xFF15171E);ctx.drawCenteredTextWithShadow(textRenderer,"PERRY VISUALS",width/2,t+14,0xFFFFCA28);
            String[] n={"Hit Particles","Custom Hitboxes","Custom Hand","Aspect Ratio","Full Bright","Custom Crosshair","Target HUD","Potion HUD","Keystrokes","Watermark"};boolean[] v={settings.hitParticles,settings.customHitboxes,settings.customHand,settings.aspectRatio,settings.fullBright,settings.customCrosshair,settings.targetHud,settings.potionHud,settings.keystrokes,settings.watermark};
            for(int i=0;i<n.length;i++){int yy=t+48+i*23;ctx.drawText(textRenderer,n[i],l+18,yy,0xFFFFFFFF,true);ctx.drawText(textRenderer,v[i]?"ON":"OFF",l+205,yy,v[i]?0xFFFFCA28:0xFF888888,true);}
            super.render(ctx,mouseX,mouseY,delta);
        }
        @Override public boolean mouseClicked(Click click,boolean doubled){double x=click.x(),y=click.y();int button=click.button();if(button==0){int top=height/2-102;int i=((int)y-top)/23;if(i>=0&&i<10){switch(i){case 0:settings.hitParticles=!settings.hitParticles;break;case 1:settings.customHitboxes=!settings.customHitboxes;break;case 2:settings.customHand=!settings.customHand;break;case 3:settings.aspectRatio=!settings.aspectRatio;break;case 4:settings.fullBright=!settings.fullBright;break;case 5:settings.customCrosshair=!settings.customCrosshair;break;case 6:settings.targetHud=!settings.targetHud;break;case 7:settings.potionHud=!settings.potionHud;break;case 8:settings.keystrokes=!settings.keystrokes;break;case 9:settings.watermark=!settings.watermark;break;}settings.save();return true;}}return super.mouseClicked(click,doubled);}
        @Override public boolean shouldPause(){return false;}
    }
}

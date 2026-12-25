package ru.perry.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.nio.file.*;
import java.util.*;

public class PerryVisualsClient implements ClientModInitializer {
    static final MinecraftClient MC = MinecraftClient.getInstance();
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final Path CONFIG = Paths.get(System.getProperty("user.home"), ".perryvisuals", "perry_config.json");
    public static Settings settings;
    static KeyBinding guiKey;
    static boolean wasOnGround = true;
    static int fastExpCooldown = 0;
    static int getFps(){ try { String f = MC.fpsDebugString.split(" ")[0].replaceAll("[^0-9]",""); return f.isEmpty()?0:Integer.parseInt(f);} catch(Exception e){ return 0; } }
    static final List<Ring> RINGS = new ArrayList<>();
    static final List<TrailPoint> TRAIL = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        settings = Settings.load();
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.perryvisuals.clickgui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.perryvisuals"
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (guiKey.wasPressed()) client.openScreen(new PerryClickGui());
            if (settings.fullBright && client.options != null) client.options.gamma = 16.0D;
            if (settings.autoSprint && client.player != null && client.player.input != null && client.player.input.hasForwardMovement()) {
                client.player.setSprinting(true);
            }
            if (settings.hitParticles && client.player != null && client.world != null && client.options.keyAttack.wasPressed() && client.crosshairTarget instanceof EntityHitResult) { EntityHitResult hit = (EntityHitResult) client.crosshairTarget;
                spawnHitParticles(client.world, hit.getEntity());
            }
            tickJumpCircles(client);
            tickTrail(client);
            tickFastExp(client);
        });
        HudRenderCallback.EVENT.register((matrices, tickDelta) -> renderHud(matrices));
    }

    static void spawnHitParticles(net.minecraft.world.World world, Entity target) {
        if (world == null || target == null) return;
        int count = (int) (10 * MathHelper.clamp(settings.particleIntensity, 0.2f, 3.0f));
        for (int i = 0; i < count; i++) {
            double ox = (Math.random() - .5) * 0.6;
            double oy = target.getHeight() * Math.random();
            double oz = (Math.random() - .5) * 0.6;
            double vx = (Math.random() - .5) * .25;
            double vy = Math.random() * .2;
            double vz = (Math.random() - .5) * .25;
            DefaultParticleType p;
            switch (settings.hitParticleMode) {
                case 1: p = ParticleTypes.HEART; break;
                case 2: p = ParticleTypes.ELECTRIC_SPARK; break;
                case 3: p = ParticleTypes.END_ROD; break;
                case 4: p = ParticleTypes.ENCHANTED_HIT; break;
                default: p = ParticleTypes.CRIT; break;
            }
            world.addParticle(p, target.getX() + ox, target.getY() + oy, target.getZ() + oz, vx, vy, vz);
        }
    }

    static void tickJumpCircles(MinecraftClient client) {
        if (client.player == null || client.world == null) { wasOnGround = true; return; }
        boolean onGround = client.player.isOnGround();
        if (settings.jumpCircles && wasOnGround && !onGround && client.player.getVelocity().y > 0.05) {
            RINGS.add(new Ring(client.player.getX(), client.player.getY() + 0.05, client.player.getZ(), 0f, 1f, settings.jumpCircleMode));
        }
        wasOnGround = onGround;
        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext();) {
            Ring r = it.next();
            r.radius += 0.07f; r.alpha -= 0.035f;
            spawnRingParticles(client, r);
            if (r.alpha <= 0f) it.remove();
        }
    }

    static void spawnRingParticles(MinecraftClient client, Ring r) {
        if (client.world == null) return;
        int points = 24;
        for (int i=0;i<points;i++) {
            double ang = (Math.PI * 2 * i) / points;
            double x = r.x + Math.cos(ang) * r.radius;
            double z = r.z + Math.sin(ang) * r.radius;
            client.world.addParticle(ParticleTypes.END_ROD, x, r.y, z, 0, 0.002, 0);
            if (r.mode == 1) {
                client.world.addParticle(ParticleTypes.END_ROD, r.x + Math.cos(ang) * r.radius * 0.6, r.y + 0.02, r.z + Math.sin(ang) * r.radius * 0.6, 0, 0.002, 0);
            }
        }
    }

    static void tickTrail(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        if (settings.trails) {
            double x=client.player.getX(), y=client.player.getY()+0.1, z=client.player.getZ();
            TRAIL.add(new TrailPoint(x,y,z,1f));
            // draw as particles immediately for reliability
            for (int i=0;i<2;i++) client.world.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.0, 0);
        }
        if (settings.chinaHat) {
            drawChinaHatParticles(client);
        }
        for (Iterator<TrailPoint> it = TRAIL.iterator(); it.hasNext();) { TrailPoint tp = it.next(); tp.alpha -= 0.04f; if(tp.alpha<=0) it.remove(); }
        while (TRAIL.size()>40) TRAIL.remove(0);
        // render fading trail points
        if (settings.trails && client.world!=null) {
            for (TrailPoint tp : TRAIL) {
                if (tp.alpha > 0.2f && Math.random() < 0.3) client.world.addParticle(ParticleTypes.ELECTRIC_SPARK, tp.x, tp.y, tp.z, 0, 0.001, 0);
            }
        }
    }

    static void drawChinaHatParticles(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        if (MC.options.getPerspective().isFirstPerson()) return;
        double px = client.player.getX(), py = client.player.getY() + client.player.getHeight() + 0.15, pz = client.player.getZ();
        int seg = 18; float radius = 0.55f;
        for (int i=0;i<seg;i++) {
            double a1 = (Math.PI*2*i)/seg;
            double a2 = (Math.PI*2*((i+1)%seg))/seg;
            double x1 = px + Math.cos(a1)*radius, z1 = pz + Math.sin(a1)*radius;
            double x2 = px + Math.cos(a2)*radius, z2 = pz + Math.sin(a2)*radius;
            // edge
            if (Math.random() < 0.35) client.world.addParticle(ParticleTypes.END_ROD, x1, py, z1, 0,0,0);
            // spokes to tip
            if (i % 3 == 0 && Math.random() < 0.5) {
                double t = Math.random();
                client.world.addParticle(ParticleTypes.CRIT, px + (x1-px)*t, py + 0.28*(1-t), pz + (z1-pz)*t, 0,0,0);
            }
        }
    }

    static void tickFastExp(MinecraftClient client) {
        if (fastExpCooldown > 0) fastExpCooldown--;
        if (!settings.fastExp || client.player == null || client.interactionManager == null) return;
        if (!client.options.useKey.isPressed()) return;
        boolean hasBottle = client.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE) || client.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE);
        if (!hasBottle || fastExpCooldown > 0) return;
        Hand hand = client.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE) ? Hand.MAIN_HAND : Hand.OFF_HAND;
        client.interactionManager.interactItem(client.player, client.world, hand);
        fastExpCooldown = 2;
    }

    static void renderHud(MatrixStack ctx) {
        if (MC.player == null) return;
        if (settings.watermark) {
            String text = "PERRY Visuals | FPS: " + getFps();
            drawHudBox(ctx, settings.hudWatermarkX, settings.hudWatermarkY, MC.textRenderer.getWidth(text) + 10, 14);
            MC.textRenderer.drawWithShadow(ctx, text, settings.hudWatermarkX + 5, settings.hudWatermarkY + 3, 0xFFFFCA28);
        }
        if (settings.keystrokes) {
            int x = settings.hudKeystrokesX, y = settings.hudKeystrokesY;
            drawKey(ctx, x + 18, y, 16, 16, "W", MC.options.keyForward.isPressed());
            drawKey(ctx, x, y + 18, 16, 16, "A", MC.options.keyLeft.isPressed());
            drawKey(ctx, x + 18, y + 18, 16, 16, "S", MC.options.keyBack.isPressed());
            drawKey(ctx, x + 36, y + 18, 16, 16, "D", MC.options.keyRight.isPressed());
            drawKey(ctx, x, y + 36, 52, 14, "SPACE", MC.options.keyJump.isPressed());
            drawKey(ctx, x, y + 52, 25, 14, "LMB", MC.options.keyAttack.isPressed());
            drawKey(ctx, x + 27, y + 52, 25, 14, "RMB", MC.options.keyUse.isPressed());
        }
        if (settings.potionHud && !MC.player.getStatusEffects().isEmpty()) {
            int x = settings.hudPotionX, y = settings.hudPotionY; int i = 0;
            for (Object o : MC.player.getStatusEffects()) { net.minecraft.entity.effect.StatusEffectInstance inst = (net.minecraft.entity.effect.StatusEffectInstance) o;
                String n = inst.getEffectType().getName().getString();
                int sec = inst.getDuration() / 20; String line = n + " " + (sec/60) + ":" + String.format("%02d", sec%60);
                drawHudBox(ctx, x, y + i*14, MC.textRenderer.getWidth(line)+10, 13);
                MC.textRenderer.drawWithShadow(ctx, line, x+5, y+3+i*14, 0xFFFFE08A);
                i++; if (i>6) break;
            }
        }
        if (settings.coordinatesHud) {
            String c = String.format(Locale.ROOT, "XYZ: %.0f %.0f %.0f", MC.player.getX(), MC.player.getY(), MC.player.getZ());
            drawHudBox(ctx, settings.hudCoordsX, settings.hudCoordsY, MC.textRenderer.getWidth(c)+10, 14);
            MC.textRenderer.drawWithShadow(ctx, c, settings.hudCoordsX+5, settings.hudCoordsY+3, 0xFFEDEDED);
        }
        if (settings.armorHud) {
            int x = settings.hudArmorX, y = settings.hudArmorY; int ox = 0;
            for (net.minecraft.item.ItemStack stack : MC.player.getArmorItems()) { if (!stack.isEmpty()) MC.getItemRenderer().renderGuiItemIcon(stack, x + ox, y); ox += 18; }
        }
        if (settings.targetHud && MC.crosshairTarget instanceof EntityHitResult && ((EntityHitResult)MC.crosshairTarget).getEntity() instanceof LivingEntity) { LivingEntity living = (LivingEntity)((EntityHitResult)MC.crosshairTarget).getEntity();
            String name = living.getName().getString(); float hp = living.getHealth(); float max = Math.max(1f, living.getMaxHealth());
            int w = Math.max(130, MC.textRenderer.getWidth(name) + 50); int x = settings.hudTargetX; int y = settings.hudTargetY;
            fillRoundBorder(ctx, x, y, x+w, y+44, 8, 0xCC15171E, 0x66FFCA28);
            MC.textRenderer.drawWithShadow(ctx, name, x+8, y+7, 0xFFFFCA28);
            MC.textRenderer.drawWithShadow(ctx, String.format(Locale.ROOT, "HP: %.1f", hp), x+8, y+20, 0xFFF2F2F2);
            int barW = w-16; int fill = (int)(barW * MathHelper.clamp(hp/max,0,1));
            fillRound(ctx, x+8, y+32, x+8+barW, y+38, 3, 0xFF2A2A2A);
            fillRound(ctx, x+8, y+32, x+8+Math.max(2,fill), y+38, 3, 0xFF2ECC71);
        }
        if (settings.customCrosshair) {
            int cx = MC.getWindow().getScaledWidth() / 2; int cy = MC.getWindow().getScaledHeight() / 2; int col = settings.crosshairColor;
            DrawableHelper.fill(ctx, cx - 5, cy, cx + 6, cy + 1, col); DrawableHelper.fill(ctx, cx, cy - 5, cx + 1, cy + 6, col); DrawableHelper.fill(ctx, cx, cy, cx + 1, cy + 1, 0xFF0D0E12);
        }
    }

    static void drawHudBox(MatrixStack ctx, int x, int y, int w, int h) { fillRoundBorder(ctx, x, y, x+w, y+h, 5, 0xAA15171E, 0x55FFCA28); }
    static void drawKey(MatrixStack ctx, int x, int y, int w, int h, String label, boolean down) {
        int bg = down ? 0xFFFFCA28 : 0xCC1B1E27; int fg = down ? 0xFF14140F : 0xFFECECEC;
        fillRoundBorder(ctx, x, y, x+w, y+h, 4, bg, down ? 0xFFFFE28A : 0xFF3A3F4C);
        int tw = MC.textRenderer.getWidth(label); MC.textRenderer.drawWithShadow(ctx, label, x + (w-tw)/2, y + (h-8)/2, fg);
    }


    public static class Settings {
        public boolean hitParticles=true,jumpCircles=true,customHitboxes=false,customHand=false,aspectRatio=false,fullBright=false,customCrosshair=true,targetHud=true,potionHud=true,keystrokes=true,watermark=true,chinaHat=false,trails=false,autoReconnect=false,autoSprint=false,fastExp=false,armorHud=false,coordinatesHud=false;
        public float hitboxScale=1.35F,handScale=0.82F,handX=0F,handY=0F,handZ=0F,aspectRatioValue=1.7777778F,particleIntensity=1.0F;
        public int keyHitParticles=0,keyJumpCircles=0,keyFullBright=0,keyAutoSprint=0;
        public int hitParticleMode=0; // 0 crit,1 hearts,2 lightning,3 gold,4 enchant
        public int jumpCircleMode=0;  // 0 ring,1 double,2 pulse
        public int crosshairColor=0xFFFFCA28;
        public List<String> recentNicks = new ArrayList<>();
        public int hudWatermarkX=8,hudWatermarkY=8;
        public int hudKeystrokesX=10,hudKeystrokesY=70;
        public int hudPotionX=8,hudPotionY=170;
        public int hudCoordsX=8,hudCoordsY=220;
        public int hudArmorX=8,hudArmorY=240;
        public int hudTargetX=220,hudTargetY=220;
        static Settings load(){ try{ if(Files.exists(CONFIG)){ Settings s=GSON.fromJson(new String(Files.readAllBytes(CONFIG), java.nio.charset.StandardCharsets.UTF_8),Settings.class); if(s!=null){ if(s.recentNicks==null)s.recentNicks=new ArrayList<>(); return s;} } }catch(Exception e){e.printStackTrace();} return new Settings(); }
        void save(){ try{Files.createDirectories(CONFIG.getParent());Files.write(CONFIG,GSON.toJson(this).getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(Exception e){e.printStackTrace();} }
        void rememberNick(String nick){ if(nick==null||nick.trim().isEmpty())return; recentNicks.removeIf(n->n.equalsIgnoreCase(nick)); recentNicks.add(0,nick); if(recentNicks.size()>8) recentNicks=new ArrayList<>(recentNicks.subList(0,8)); save(); }
    }

    static class Module { final String name,desc,tab; final List<Opt> opts=new ArrayList<>(); Module(String tab,String name,String desc){this.tab=tab;this.name=name;this.desc=desc;} Module slider(String key,String label,float min,float max){opts.add(new Opt(key,label,min,max));return this;} }
    static class Opt { final String key,label; final float min,max; Opt(String k,String l,float mi,float ma){key=k;label=l;min=mi;max=ma;} }
    static class Ring { double x,y,z; float radius,alpha; int mode; Ring(double x,double y,double z,float r,float a,int m){this.x=x;this.y=y;this.z=z;this.radius=r;this.alpha=a;this.mode=m;} }
    static class TrailPoint { double x,y,z; float alpha; TrailPoint(double x,double y,double z,float a){this.x=x;this.y=y;this.z=z;this.alpha=a;} }

    static List<Module> modules(){ List<Module> list=new ArrayList<>();
        list.add(new Module("Visuals","Hit Particles","??????? ??? ????? ?? ????.").slider("particleIntensity","????????????? ??????",0.2f,3.0f).slider("hitParticleMode","??? (0-???? 1-?????? 2-?????? 3-?????? 4-?????)",0,4));
        list.add(new Module("Visuals","Jump Circles","????? ??? ??????.").slider("jumpCircleMode","????? (0-?????? 1-??????? 2-?????)",0,2));
        list.add(new Module("Visuals","China Hat","3D-????? ??? ??????? (??? ?? 3-?? ????)."));
        list.add(new Module("Visuals","Trails","?????????? ???? ?? ???????."));
        list.add(new Module("Visuals","Custom Hitboxes","??????????? ??????? ?????????.").slider("hitboxScale","?????? ????????",1.0f,2.5f));
        list.add(new Module("Visuals","Custom Hand","????????? ???? ?? 1-?? ????.").slider("handScale","??????? ????",0.45f,1.5f).slider("handX","???????? X",-1.0f,1.0f).slider("handY","???????? Y",-1.0f,1.0f).slider("handZ","???????? Z",-1.0f,1.0f));
        list.add(new Module("Visuals","Aspect Ratio","???? ????????? ??????.").slider("aspectRatioValue","?????????",1.2f,2.4f));
        list.add(new Module("Visuals","Full Bright","???????????? ???????."));
        list.add(new Module("Visuals","Custom Crosshair","??????? ?????? PERRY."));
        list.add(new Module("HUD","Target HUD","????: ???, HP, ??????."));
        list.add(new Module("HUD","Potion HUD","???????? ??????? ????? ? ????????."));
        list.add(new Module("HUD","Keystrokes","?????????? ??????? ??????."));
        list.add(new Module("HUD","Watermark","?????????? PERRY Visuals."));
        list.add(new Module("HUD","Armor HUD","????? ?????."));
        list.add(new Module("HUD","Coordinates HUD","?????????? XYZ."));
        list.add(new Module("Utilities","Auto Sprint","?????????????? ??????."));
        list.add(new Module("Utilities","Fast EXP","??????? ????????????? ?????."));
        list.add(new Module("Utilities","Auto Reconnect","??????????????????? (?????????)."));
        return list;
    }
    static boolean getOn(String name){ switch(name){case"Hit Particles":return settings.hitParticles;case"Jump Circles":return settings.jumpCircles;case"China Hat":return settings.chinaHat;case"Trails":return settings.trails;case"Custom Hitboxes":return settings.customHitboxes;case"Custom Hand":return settings.customHand;case"Aspect Ratio":return settings.aspectRatio;case"Full Bright":return settings.fullBright;case"Custom Crosshair":return settings.customCrosshair;case"Target HUD":return settings.targetHud;case"Potion HUD":return settings.potionHud;case"Keystrokes":return settings.keystrokes;case"Watermark":return settings.watermark;case"Armor HUD":return settings.armorHud;case"Coordinates HUD":return settings.coordinatesHud;case"Auto Sprint":return settings.autoSprint;case"Fast EXP":return settings.fastExp;case"Auto Reconnect":return settings.autoReconnect;default:return false;} }
    static void setOn(String name, boolean v){ switch(name){case"Hit Particles":settings.hitParticles=v;break;case"Jump Circles":settings.jumpCircles=v;break;case"China Hat":settings.chinaHat=v;break;case"Trails":settings.trails=v;break;case"Custom Hitboxes":settings.customHitboxes=v;break;case"Custom Hand":settings.customHand=v;break;case"Aspect Ratio":settings.aspectRatio=v;break;case"Full Bright":settings.fullBright=v;break;case"Custom Crosshair":settings.customCrosshair=v;break;case"Target HUD":settings.targetHud=v;break;case"Potion HUD":settings.potionHud=v;break;case"Keystrokes":settings.keystrokes=v;break;case"Watermark":settings.watermark=v;break;case"Armor HUD":settings.armorHud=v;break;case"Coordinates HUD":settings.coordinatesHud=v;break;case"Auto Sprint":settings.autoSprint=v;break;case"Fast EXP":settings.fastExp=v;break;case"Auto Reconnect":settings.autoReconnect=v;break;} settings.save(); }
    static int getBind(String name){ switch(name){case"Hit Particles":return settings.keyHitParticles;case"Jump Circles":return settings.keyJumpCircles;case"Full Bright":return settings.keyFullBright;case"Auto Sprint":return settings.keyAutoSprint;default:return 0;} }
    static void setBind(String name,int key){ switch(name){case"Hit Particles":settings.keyHitParticles=key;break;case"Jump Circles":settings.keyJumpCircles=key;break;case"Full Bright":settings.keyFullBright=key;break;case"Auto Sprint":settings.keyAutoSprint=key;break;default:return;} settings.save(); }
    static float getOpt(String key){ switch(key){case"particleIntensity":return settings.particleIntensity;case"hitboxScale":return settings.hitboxScale;case"handScale":return settings.handScale;case"handX":return settings.handX;case"handY":return settings.handY;case"handZ":return settings.handZ;case"aspectRatioValue":return settings.aspectRatioValue;case"hitParticleMode":return settings.hitParticleMode;case"jumpCircleMode":return settings.jumpCircleMode;default:return 1f;} }
    static void setOpt(String key,float v){ switch(key){case"particleIntensity":settings.particleIntensity=v;break;case"hitboxScale":settings.hitboxScale=v;break;case"handScale":settings.handScale=v;break;case"handX":settings.handX=v;break;case"handY":settings.handY=v;break;case"handZ":settings.handZ=v;break;case"aspectRatioValue":settings.aspectRatioValue=v;break;case"hitParticleMode":settings.hitParticleMode=Math.round(v);break;case"jumpCircleMode":settings.jumpCircleMode=Math.round(v);break;} settings.save(); }
    static String keyName(int key){ if(key<=0) return "???"; String n=GLFW.glfwGetKeyName(key,0); if(n!=null&&!n.trim().isEmpty()) return n.toUpperCase(); switch(key){case GLFW.GLFW_KEY_LEFT_SHIFT:return "LSHIFT";case GLFW.GLFW_KEY_RIGHT_SHIFT:return "RSHIFT";case GLFW.GLFW_KEY_LEFT_CONTROL:return "LCTRL";case GLFW.GLFW_KEY_RIGHT_CONTROL:return "RCTRL";case GLFW.GLFW_KEY_LEFT_ALT:return "LALT";case GLFW.GLFW_KEY_RIGHT_ALT:return "RALT";case GLFW.GLFW_KEY_SPACE:return "SPACE";case GLFW.GLFW_KEY_TAB:return "TAB";default:return "#"+key;} }

    static void fillRound(MatrixStack ctx,int x1,int y1,int x2,int y2,int r,int color){
        DrawableHelper.fill(ctx,x1+r,y1,x2-r,y2,color); DrawableHelper.fill(ctx,x1,y1+r,x1+r,y2-r,color); DrawableHelper.fill(ctx,x2-r,y1+r,x2,y2-r,color);
        int rr=Math.max(1,r); for(int i=0;i<rr;i++){ int w=(int)Math.round(rr-Math.sqrt((double)rr*rr-(double)(rr-i-1)*(rr-i-1))); DrawableHelper.fill(ctx,x1+w,y1+i,x1+rr,y1+i+1,color); DrawableHelper.fill(ctx,x2-rr,y1+i,x2-w,y1+i+1,color); DrawableHelper.fill(ctx,x1+w,y2-i-1,x1+rr,y2-i,color); DrawableHelper.fill(ctx,x2-rr,y2-i-1,x2-w,y2-i,color); }
    }
    static void fillRoundBorder(MatrixStack ctx,int x1,int y1,int x2,int y2,int r,int fillC,int border){ fillRound(ctx,x1-1,y1-1,x2+1,y2+1,r+1,border); fillRound(ctx,x1,y1,x2,y2,r,fillC); }
    static boolean in(double mx,double my,int x1,int y1,int x2,int y2){ return mx>=x1&&mx<=x2&&my>=y1&&my<=y2; }

    static class PerryClickGui extends Screen {
        private final String[] tabs = {"Visuals","HUD","Utilities","Cosmetics","???????"};
        private int tab=0; private String search=""; private boolean searchFocused=false;
        private float scroll=0f,targetScroll=0f; private int contentHeight=0; private String expanded=null; private String bindingModule=null;
        private long openedAt=System.currentTimeMillis(); private final List<Bubble> bubbles=new ArrayList<>();
        private String configName="myconfig"; private String cloudCodeInput=""; private int shareUses=2; // -1 unlimited
        private String configStatus=""; private int configStatusColor=0xFF9AA0AA;
        private boolean configNameFocused=false, codeFocused=false;
        private String draggingHud=null; private double dragOffX=0, dragOffY=0;
        PerryClickGui(){ super(new LiteralText("PERRY Visuals")); Random rnd=new Random(); for(int i=0;i<20;i++) bubbles.add(new Bubble(rnd.nextFloat(),rnd.nextFloat(),8+rnd.nextFloat()*20,0.10f+rnd.nextFloat()*0.25f,0.0005f+rnd.nextFloat()*0.0010f)); }
        private int panelW(){ return Math.min(560,this.width-30); } private int panelH(){ return Math.min(390,this.height-30); } private int left(){ return (this.width-panelW())/2; } private int top(){ return (this.height-panelH())/2; }
        private float openProgress(){ float t=(System.currentTimeMillis()-openedAt)/220f; return MathHelper.clamp((float)(1-Math.pow(1-Math.min(1,t),3)),0,1); }
        @Override public void render(MatrixStack ctx,int mouseX,int mouseY,float delta){
            float p=openProgress(); float scale=0.92f+0.08f*p; int alpha=(int)(220*p);
            scroll += (targetScroll-scroll)*0.25f;
            int l=left(),t=top(),w=panelW(),h=panelH();
            DrawableHelper.fill(ctx,0,0,this.width,this.height,((int)(120*p)<<24)|0x090A0D);
            ctx.push(); ctx.translate(l+w/2f, t+h/2f, 0); ctx.scale(scale,scale,1); ctx.translate(-(l+w/2f), -(t+h/2f), 0);
            float time=(System.currentTimeMillis()-openedAt)/1000f;
            for(Bubble b:bubbles){ float by=(b.y-time*b.speed)%1f; if(by<0)by+=1f; float bx=b.x+(float)Math.sin(time*0.6+b.y*10)*0.015f; int px=l+(int)(bx*w); int py=t+(int)(by*h); int a=(int)(b.a*alpha); fillRound(ctx,px-(int)b.r,py-(int)b.r,px+(int)b.r,py+(int)b.r,(int)b.r,(a<<24)|0x12FFCA28); }
            fillRoundBorder(ctx,l,t,l+w,t+h,16,((alpha)<<24)|0x15171E,0x66FFCA28);
            fillRound(ctx,l+1,t+1,l+w-1,t+5,4,0xFFFFCA28);
            MC.textRenderer.drawWithShadow(ctx,"PERRY VISUALS",l+18,t+14,0xFFFFCA28,true);
            MC.textRenderer.drawWithShadow(ctx,"??????? ???? ? ??? ?? ?????? = ?????????",l+18,t+27,0xFF9AA0AA,false);
            // search
            int sx=l+w-210, sy=t+12, sw=190, sh=24;
            fillRoundBorder(ctx,sx,sy,sx+sw,sy+sh,10,searchFocused?0xFF1F232D:0xFF12141A,searchFocused?0xFFFFCA28:0xFF333845);
            String stext=search.isEmpty()&&!searchFocused?"????? ?? ???? ???????...":search+(searchFocused&&((System.currentTimeMillis()/500)%2==0)?"|":"");
            MC.textRenderer.drawWithShadow(ctx,stext,sx+10,sy+8,search.isEmpty()&&!searchFocused?0xFF777D8A:0xFFF2F2F2,false);
            int tabsY=t+52;
            if(search.isEmpty()){ int tx=l+16; for(int i=0;i<tabs.length;i++){ String name=tabName(tabs[i]); int tw=MC.textRenderer.getWidth(name)+20; boolean active=i==tab; fillRoundBorder(ctx,tx,tabsY,tx+tw,tabsY+24,10,active?0xFFFFCA28:0xFF232733,active?0xFFFFE08A:0xFF343944); MC.textRenderer.drawWithShadow(ctx,name,tx+10,tabsY+8,active?0xFF14140F:0xFFD5D7DD,false); tx+=tw+8; } }
            else { MC.textRenderer.drawWithShadow(ctx,"?????????? ?????? ?? ???? ????????",l+18,tabsY+8,0xFFB9A45A,false); }
            int contentTop=t+86, contentBottom=t+h-16, contentW=w-32;
            
            if(!search.isEmpty() || tab < 4) renderModules(ctx,mouseX,mouseY,l,contentTop,contentBottom,contentW);
            else renderConfigs(ctx,mouseX,mouseY,l,contentTop,contentBottom,contentW);
            
            if(contentHeight>(contentBottom-contentTop)) {
                // scrollbar
                int view=contentBottom-contentTop; int barH=Math.max(24,(int)(view*(view/(float)contentHeight))); int maxScroll=Math.max(1,contentHeight-view); int barY=contentTop+(int)((view-barH)*(scroll/maxScroll));
                fillRound(ctx,l+w-10,contentTop,l+w-6,contentBottom,2,0xFF1A1D25); fillRound(ctx,l+w-10,barY,l+w-6,barY+barH,2,0xFFFFCA28);
            }
            if(tab==1 && search.isEmpty()) renderHudDragOverlay(ctx,mouseX,mouseY,l,t,w,h);
            ctx.pop();
            super.render(ctx,mouseX,mouseY,delta);
        }

        private void renderModules(MatrixStack ctx,int mouseX,int mouseY,int l,int contentTop,int contentBottom,int contentW){
            List<Module> list=filteredModules(); int y=contentTop-(int)scroll; int cardHBase=46;
            for(Module m:list){ boolean isExpanded=m.name.equals(expanded); int cardH=cardHBase; if(isExpanded){ cardH+=12 + m.opts.size()*30 + 36 + 8; }
                boolean hover=in(mouseX,mouseY,l+16,y,l+16+contentW,y+cardH)&&mouseY>=contentTop-2&&mouseY<=contentBottom;
                fillRoundBorder(ctx,l+16,y,l+16+contentW,y+cardH,12,hover?0xFF232833:0xFF1B1F28,getOn(m.name)?0x77FFCA28:0xFF2B303C);
                if(hover) fillRound(ctx,l+17,y+1,l+16+contentW-1,y+3,1,0x33FFCA28);
                MC.textRenderer.drawWithShadow(ctx,m.name,l+28,y+11,0xFFF3F3F3,true);
                MC.textRenderer.drawWithShadow(ctx,m.desc,l+28,y+25,0xFF8D93A0,false);
                drawToggle(ctx,l+16+contentW-56,y+12,42,22,getOn(m.name));
                if(isExpanded){
                    int sy2=y+cardHBase+8;
                    for(Opt opt:m.opts){ float val=getOpt(opt.key); String vtxt = (opt.key.equals("hitParticleMode")||opt.key.equals("jumpCircleMode")) ? (opt.label+" : "+(int)val) : (opt.label+": "+String.format(Locale.ROOT,"%.2f",val)); MC.textRenderer.drawWithShadow(ctx,vtxt,l+30,sy2,0xFFE8D27A,false); drawSlider(ctx,l+30,sy2+13,contentW-150,val,opt.min,opt.max); sy2+=30; }
                    String bindLabel="???????: "+keyName(getBind(m.name)); boolean binding=m.name.equals(bindingModule);
                    fillRoundBorder(ctx,l+30,sy2+4,l+190,sy2+30,8,binding?0xFF3A2E12:0xFF141720,binding?0xFFFFCA28:0xFF3A3F4C);
                    MC.textRenderer.drawWithShadow(ctx,binding?"??????? ???????...":bindLabel,l+38,sy2+13,binding?0xFFFFCA28:0xFFD8D8D8,false);
                    fillRoundBorder(ctx,l+198,sy2+4,l+264,sy2+30,8,0xFF1A1414,0xFF6A3636); MC.textRenderer.drawWithShadow(ctx,"?????",l+214,sy2+13,0xFFE8A0A0,false);
                    MC.textRenderer.drawWithShadow(ctx,"??? ? ????????",l+276,sy2+13,0xFF7C8290,false);
                }
                y+=cardH+10;
            }
            contentHeight=y-(contentTop-(int)scroll)+(int)scroll;
        }

        private void renderConfigs(MatrixStack ctx,int mouseX,int mouseY,int l,int contentTop,int contentBottom,int contentW){
            int y=contentTop-(int)scroll; int x=l+16; int w=contentW;
            // local configs card
            fillRoundBorder(ctx,x,y,x+w,y+170,12,0xFF1B1F28,0xFF3A3320);
            MC.textRenderer.drawWithShadow(ctx,"????????? ???????",x+14,y+12,0xFFFFCA28,true);
            MC.textRenderer.drawWithShadow(ctx,"??????????/???????? ???????? ?? ???? ??",x+14,y+26,0xFF8D93A0,false);
            fillRoundBorder(ctx,x+14,y+42,x+w-180,y+66,8,configNameFocused?0xFF222733:0xFF12141A,configNameFocused?0xFFFFCA28:0xFF3A3F4C);
            MC.textRenderer.drawWithShadow(ctx,(configName.isEmpty()&&!configNameFocused?"??? ???????...":configName)+(configNameFocused&&((System.currentTimeMillis()/500)%2==0)?"|":""),x+22,y+50,configName.isEmpty()&&!configNameFocused?0xFF777D8A:0xFFF2F2F2,false);
            drawBtn(ctx,x+w-170,y+42,x+w-14,y+66,"?????????",0xFF2A2416,0xFFFFCA28);
            List<String> locals = ConfigManager.listLocal();
            int ly=y+76; int shown=0;
            for(String name: locals){ if(shown>=4) break; fillRound(ctx,x+14,ly,x+w-14,ly+20,6,0xFF141720); MC.textRenderer.drawWithShadow(ctx,name,x+22,ly+6,0xFFE6E6E6,false);
                drawSmallBtn(ctx,x+w-210,ly+2,x+w-150,ly+18,"?????????"); drawSmallBtn(ctx,x+w-146,ly+2,x+w-92,ly+18,"????????"); drawSmallBtn(ctx,x+w-88,ly+2,x+w-20,ly+18,"???????",0xFF5A3030);
                ly+=24; shown++; }
            if(locals.isEmpty()) MC.textRenderer.drawWithShadow(ctx,"???? ??? ??????????? ????????.",x+22,ly+4,0xFF7A808C,false);
            y += 184;
            // cloud share
            fillRoundBorder(ctx,x,y,x+w,y+126,12,0xFF1B1F28,0xFF3A3320);
            MC.textRenderer.drawWithShadow(ctx,"?????????? ???????? (??????? ???)",x+14,y+12,0xFFFFCA28,true);
            MC.textRenderer.drawWithShadow(ctx,"????? ?????????:",x+14,y+32,0xFFCFCFCF,false);
            int bx=x+120; int[] limits={1,2,5,10,-1}; String[] labels={"1 ???","2 ????","5 ???","10 ???","????????"};
            for(int i=0;i<limits.length;i++){ boolean sel=shareUses==limits[i]; int bw=MC.textRenderer.getWidth(labels[i])+16; fillRoundBorder(ctx,bx,y+28,bx+bw,y+44,7,sel?0xFFFFCA28:0xFF1A1D25,sel?0xFFFFE08A:0xFF3A3F4C); MC.textRenderer.drawWithShadow(ctx,labels[i],bx+8,y+32,sel?0xFF14140F:0xFFD5D7DD,false); bx+=bw+6; }
            drawBtn(ctx,x+14,y+56,x+220,y+82,"??????? ???????? ???",0xFF2A2416,0xFFFFCA28);
            MC.textRenderer.drawWithShadow(ctx,"????? ???????? ??????? 6-??????? ??? ? ??????? ?????????.",x+14,y+92,0xFF8D93A0,false);
            y += 140;
            // cloud apply
            fillRoundBorder(ctx,x,y,x+w,y+120,12,0xFF1B1F28,0xFF3A3320);
            MC.textRenderer.drawWithShadow(ctx,"???????????? ?????? ?????",x+14,y+12,0xFFFFCA28,true);
            MC.textRenderer.drawWithShadow(ctx,"??????? 6-??????? ???:",x+14,y+32,0xFFCFCFCF,false);
            fillRoundBorder(ctx,x+14,y+48,x+170,y+72,8,codeFocused?0xFF222733:0xFF12141A,codeFocused?0xFFFFCA28:0xFF3A3F4C);
            MC.textRenderer.drawWithShadow(ctx,(cloudCodeInput.isEmpty()&&!codeFocused?"000000":cloudCodeInput)+(codeFocused&&((System.currentTimeMillis()/500)%2==0)?"|":""),x+24,y+56,cloudCodeInput.isEmpty()&&!codeFocused?0xFF777D8A:0xFFF2F2F2,false);
            drawBtn(ctx,x+180,y+48,x+310,y+72,"????????? ???",0xFF1F2A1F,0xFF7BE38A);
            drawBtn(ctx,x+318,y+48,x+430,y+72,"??????????? ???",0xFF20232C,0xFFBFC6D3);
            if(!configStatus.isEmpty()) MC.textRenderer.drawWithShadow(ctx,configStatus,x+14,y+86,configStatusColor,false);
            y += 134;
            contentHeight = y - (contentTop-(int)scroll) + (int)scroll;
        }

        private void renderHudDragOverlay(MatrixStack ctx,int mouseX,int mouseY,int l,int t,int w,int h){
            // draw draggable outlines around HUD widgets on the game screen
            drawHudOutline(ctx,"Watermark",settings.hudWatermarkX,settings.hudWatermarkY,110,14);
            drawHudOutline(ctx,"Keystrokes",settings.hudKeystrokesX,settings.hudKeystrokesY,52,66);
            drawHudOutline(ctx,"Potion HUD",settings.hudPotionX,settings.hudPotionY,110,42);
            drawHudOutline(ctx,"Coordinates",settings.hudCoordsX,settings.hudCoordsY,120,14);
            drawHudOutline(ctx,"Armor HUD",settings.hudArmorX,settings.hudArmorY,72,20);
            drawHudOutline(ctx,"Target HUD",settings.hudTargetX,settings.hudTargetY,130,44);
        }
        private void drawHudOutline(MatrixStack ctx,String name,int x,int y,int w,int h){
            boolean active=name.equals(draggingHud);
            fillRoundBorder(ctx,x-2,y-2,x+w+2,y+h+2,5,0x3315171E,active?0xFFFFCA28:0x55FFCA28);
            MC.textRenderer.drawWithShadow(ctx,name,x,y-11,0xFFFFCA28);
        }
        private void drawBtn(MatrixStack ctx,int x1,int y1,int x2,int y2,String label,int bg,int border){ fillRoundBorder(ctx,x1,y1,x2,y2,8,bg,border); int tw=MC.textRenderer.getWidth(label); MC.textRenderer.drawWithShadow(ctx,label,x1+((x2-x1)-tw)/2,y1+((y2-y1)-8)/2,0xFFF2F2F2,false); }
        private void drawSmallBtn(MatrixStack ctx,int x1,int y1,int x2,int y2,String label){ drawSmallBtn(ctx,x1,y1,x2,y2,label,0xFF3A3F4C); }
        private void drawSmallBtn(MatrixStack ctx,int x1,int y1,int x2,int y2,String label,int border){ fillRoundBorder(ctx,x1,y1,x2,y2,5,0xFF1A1D25,border); int tw=MC.textRenderer.getWidth(label); MC.textRenderer.drawWithShadow(ctx,label,x1+((x2-x1)-tw)/2,y1+4,0xFFE6E6E6,false); }
        private List<Module> filteredModules(){ List<Module> all=modules(); List<Module> out=new ArrayList<>(); String q=search.trim().toLowerCase(Locale.ROOT); for(Module m:all){ if(!q.isEmpty()){ if(m.name.toLowerCase(Locale.ROOT).contains(q)||m.desc.toLowerCase(Locale.ROOT).contains(q)||tabName(m.tab).toLowerCase(Locale.ROOT).contains(q)) out.add(m);} else { if(tab < 4 && m.tab.equals(tabs[tab])) out.add(m);} } return out; }
        private String tabName(String t){ switch(t){case"Visuals":return"??????";case"HUD":return"HUD";case"Utilities":return"???????";case"Cosmetics":return"?????????";case"???????":return"???????";default:return t;} }
        private void drawToggle(MatrixStack ctx,int x,int y,int w,int h,boolean on){ int bg=on?0xFF2ECC71:0xFFE74C3C; fillRound(ctx,x,y,x+w,y+h,h/2,bg); int knob=h-4; float t=on?1f:0f; int kx=x+2+(int)((w-knob-4)*t); fillRound(ctx,kx,y+2,kx+knob,y+2+knob,knob/2,0xFFF7F7F7); }
        private void drawSlider(MatrixStack ctx,int x,int y,int w,float v,float min,float max){ fillRound(ctx,x,y,x+w,y+6,3,0xFF343A47); float t=MathHelper.clamp((v-min)/(max-min),0f,1f); int fill=(int)(w*t); if(fill>0) fillRound(ctx,x,y,x+fill,y+6,3,0xFFFFCA28); fillRound(ctx,x+fill-4,y-2,x+fill+4,y+8,4,0xFFFFF0B8); }

        @Override public boolean mouseClicked(double mouseX,double mouseY,int button){
            double mx=mouseX,my=mouseY; int l=left(),t=top(),w=panelW(),h=panelH();
            int sx=l+w-210, sy=t+12, sw=190, sh=24; searchFocused=in(mx,my,sx,sy,sx+sw,sy+sh);
            // tabs
            if(search.isEmpty()){ int tx=l+16; int tabsY=t+52; for(int i=0;i<tabs.length;i++){ String name=tabName(tabs[i]); int tw=MC.textRenderer.getWidth(name)+20; if(in(mx,my,tx,tabsY,tx+tw,tabsY+24)){tab=i;targetScroll=0;scroll=0;expanded=null;return true;} tx+=tw+8; } }
            if(tab==1 && search.isEmpty() && button==0 && !in(mx,my,l,t,l+w,t+h)){
                int[][] boxes={{settings.hudWatermarkX,settings.hudWatermarkY,110,14},{settings.hudKeystrokesX,settings.hudKeystrokesY,52,66},{settings.hudPotionX,settings.hudPotionY,110,42},{settings.hudCoordsX,settings.hudCoordsY,120,14},{settings.hudArmorX,settings.hudArmorY,72,20},{settings.hudTargetX,settings.hudTargetY,130,44}};
                String[] names={"Watermark","Keystrokes","Potion HUD","Coordinates","Armor HUD","Target HUD"};
                for(int i=0;i<names.length;i++){ if(in(mx,my,boxes[i][0]-4,boxes[i][1]-14,boxes[i][0]+boxes[i][2]+4,boxes[i][1]+boxes[i][3]+4)){ draggingHud=names[i]; dragOffX=mx-boxes[i][0]; dragOffY=my-boxes[i][1]; return true; } }
            }
            int contentTop=t+86, contentBottom=t+h-16; if(!in(mx,my,l+16,contentTop,l+w-16,contentBottom)) return super.mouseClicked(mouseX,mouseY,button);
            if(!search.isEmpty() || tab < 4) return clickModules(mx,my,button,l,contentTop,contentW);
            return clickConfigs(mx,my,button,l,contentTop,contentW);
        }

        private boolean clickModules(double mx,double my,int button,int l,int contentTop,int contentW){
            List<Module> list=filteredModules(); int y=contentTop-(int)scroll;
            for(Module m:list){ boolean isExpanded=m.name.equals(expanded); int cardH=46; if(isExpanded){cardH+=12+m.opts.size()*30+36+8;}
                if(in(mx,my,l+16,y,l+16+contentW,y+cardH)){
                    int tx1=l+16+contentW-56, ty1=y+12; if(button==0 && in(mx,my,tx1,ty1,tx1+42,ty1+22)){ setOn(m.name,!getOn(m.name)); return true; }
                    if(button==1){ expanded=isExpanded?null:m.name; return true; }
                    if(isExpanded && button==0){ int sy2=y+46+8; for(Opt opt:m.opts){ int sliderX=l+30; int sliderY=sy2+13; int sliderW=contentW-150; if(in(mx,my,sliderX,sliderY-4,sliderX+sliderW,sliderY+10)){ float tval=MathHelper.clamp((float)(mx-sliderX)/(float)sliderW,0f,1f); float val=opt.min+tval*(opt.max-opt.min); if(opt.key.equals("hitParticleMode")||opt.key.equals("jumpCircleMode")) val=Math.round(val); setOpt(opt.key,val); return true;} sy2+=30; }
                        if(in(mx,my,l+30,sy2+4,l+190,sy2+30)){ bindingModule=m.name; return true; } if(in(mx,my,l+198,sy2+4,l+264,sy2+30)){ setBind(m.name,0); bindingModule=null; return true; } }
                    if(button==0 && !isExpanded){ setOn(m.name,!getOn(m.name)); return true; } return true;
                } y+=cardH+10; }
            return false;
        }

        private boolean clickConfigs(double mx,double my,int button,int l,int contentTop,int contentW){
            if(button!=0) return false; int y=contentTop-(int)scroll; int x=l+16; int w=contentW;
            configNameFocused = in(mx,my,x+14,y+42,x+w-180,y+66);
            // save local
            if(in(mx,my,x+w-170,y+42,x+w-14,y+66)){
                try { ConfigManager.saveLocal(configName, settings); configStatus="?????? ????????: "+configName; configStatusColor=0xFF7BE38A; } catch(Exception e){ configStatus="?????? ??????????: "+e.getMessage(); configStatusColor=0xFFE86A6A; }
                return true;
            }
            // list buttons
            List<String> locals = ConfigManager.listLocal(); int ly=y+76; int shown=0;
            for(String name: locals){ if(shown>=4) break;
                if(in(mx,my,x+w-210,ly+2,x+w-150,ly+18)){ try { settings = ConfigManager.loadLocal(name); PerryVisualsClient.settings = settings; settings.save(); configStatus="?????? ????????: "+name; configStatusColor=0xFF7BE38A; } catch(Exception e){ configStatus="?????? ????????"; configStatusColor=0xFFE86A6A; } return true; }
                if(in(mx,my,x+w-146,ly+2,x+w-92,ly+18)){ try { ConfigManager.saveLocal(name, settings); configStatus="?????? ???????????: "+name; configStatusColor=0xFF7BE38A; } catch(Exception e){ configStatus="?????? ??????????"; configStatusColor=0xFFE86A6A; } return true; }
                if(in(mx,my,x+w-88,ly+2,x+w-20,ly+18)){ try { ConfigManager.deleteLocal(name); configStatus="??????: "+name; configStatusColor=0xFFFFD27A; } catch(Exception e){ configStatus="?????? ????????"; configStatusColor=0xFFE86A6A; } return true; }
                ly+=24; shown++; }
            y += 184;
            // share limits
            int bx=x+120; int[] limits={1,2,5,10,-1}; String[] labels={"1 ???","2 ????","5 ???","10 ???","????????"};
            for(int i=0;i<limits.length;i++){ int bw=MC.textRenderer.getWidth(labels[i])+16; if(in(mx,my,bx,y+28,bx+bw,y+44)){ shareUses=limits[i]; return true; } bx+=bw+6; }
            if(in(mx,my,x+14,y+56,x+220,y+82)){
                configStatus="??????? ???..."; configStatusColor=0xFFFFD27A;
                final int uses=shareUses; final PerryVisualsClient.Settings snap = GSON.fromJson(GSON.toJson(settings), PerryVisualsClient.Settings.class);
                new Thread(() -> {
                    try {
                        ConfigManager.CloudResult r = ConfigManager.createCloudCode(snap, uses);
                        MC.execute(() -> { cloudCodeInput = r.code; configStatus = "???: " + r.code + " ? ???????? ?????????: " + (r.usesLeft<0?"????????":r.usesLeft); configStatusColor=0xFF7BE38A; });
                    } catch(Exception e) { MC.execute(() -> { configStatus = "?????? ???????? ????: " + e.getClass().getSimpleName(); configStatusColor=0xFFE86A6A; }); }
                }, "perry-config-upload").start();
                return true;
            }
            y += 140;
            codeFocused = in(mx,my,x+14,y+48,x+170,y+72);
            if(in(mx,my,x+180,y+48,x+310,y+72)){
                final String code = cloudCodeInput.trim();
                if(!code.matches("\\d{6}")){ configStatus="??????? ?????????? 6-??????? ???."; configStatusColor=0xFFE86A6A; return true; }
                configStatus="????????? ???..."; configStatusColor=0xFFFFD27A;
                new Thread(() -> {
                    try {
                        ConfigManager.CloudResult r = ConfigManager.applyCloudCode(code);
                        MC.execute(() -> {
                            if("LIMIT".equals(r.message)) { configStatus="????? ????????????? ????? ???? ????????!"; configStatusColor=0xFFE86A6A; }
                            else { configStatus="?????? ????????! ???????? ?????????: " + (r.usesLeft<0?"????????":r.usesLeft); configStatusColor=0xFF7BE38A; }
                        });
                    } catch(Exception e) { MC.execute(() -> { configStatus="??????: " + (e.getMessage()!=null?e.getMessage():"?? ??????? ????????? ???"); configStatusColor=0xFFE86A6A; }); }
                }, "perry-config-apply").start();
                return true;
            }
            if(in(mx,my,x+318,y+48,x+430,y+72)){
                try { MC.keyboard.setClipboard(cloudCodeInput.trim()); configStatus="??? ??????????!"; configStatusColor=0xFF7BE38A; } catch(Exception e){ configStatus="?? ??????? ???????????."; configStatusColor=0xFFE86A6A; }
                return true;
            }
            return false;
        }

        @Override public boolean mouseDragged(double mouseX,double mouseY,int button,double dx,double dy){ if(button!=0) return super.mouseDragged(mouseX,mouseY,button,dx,dy);
            if(draggingHud!=null){ int nx=(int)(mouseX-dragOffX), ny=(int)(mouseY-dragOffY); switch(draggingHud){case"Watermark":settings.hudWatermarkX=nx;settings.hudWatermarkY=ny;break;case"Keystrokes":settings.hudKeystrokesX=nx;settings.hudKeystrokesY=ny;break;case"Potion HUD":settings.hudPotionX=nx;settings.hudPotionY=ny;break;case"Coordinates":settings.hudCoordsX=nx;settings.hudCoordsY=ny;break;case"Armor HUD":settings.hudArmorX=nx;settings.hudArmorY=ny;break;case"Target HUD":settings.hudTargetX=nx;settings.hudTargetY=ny;break;} settings.save(); return true; } double mx=mouseX,my=mouseY; int l=left(),t=top(),w=panelW(),h=panelH(); int contentTop=t+86, contentBottom=t+h-16; if(!in(mx,my,l+16,contentTop,l+w-16,contentBottom)) return super.mouseDragged(mouseX,mouseY,button,dx,dy); if(tab==4 && search.isEmpty()) return false; List<Module> list=filteredModules(); int y=contentTop-(int)scroll; int contentW=w-32; for(Module m:list){ boolean isExpanded=m.name.equals(expanded); int cardH=46; if(isExpanded){cardH+=12+m.opts.size()*30+36+8;} if(isExpanded && in(mx,my,l+16,y,l+16+contentW,y+cardH)){ int sy2=y+46+8; for(Opt opt:m.opts){ int sliderX=l+30; int sliderY=sy2+13; int sliderW=contentW-150; if(my>=sliderY-8&&my<=sliderY+14&&mx>=sliderX-10&&mx<=sliderX+sliderW+10){ float tval=MathHelper.clamp((float)(mx-sliderX)/(float)sliderW,0f,1f); float val=opt.min+tval*(opt.max-opt.min); if(opt.key.equals("hitParticleMode")||opt.key.equals("jumpCircleMode")) val=Math.round(val); setOpt(opt.key,val); return true; } sy2+=30; } } y+=cardH+10; } return super.mouseDragged(mouseX,mouseY,button,dx,dy); }
        @Override public boolean mouseReleased(double mouseX,double mouseY,int button){ if(draggingHud!=null){ draggingHud=null; return true; } return super.mouseReleased(mouseX,mouseY,button); }
        @Override public boolean mouseScrolled(double mouseX,double mouseY,double amount){ int l=left(),t=top(),h=panelH(); int contentTop=t+86, contentBottom=t+h-16; int view=contentBottom-contentTop; if(contentHeight>view){ targetScroll -= (float)(amount*26); targetScroll=MathHelper.clamp(targetScroll,0,Math.max(0,contentHeight-view)); return true; } return super.mouseScrolled(mouseX,mouseY,amount); }
        @Override public boolean charTyped(char chr,int keyCode){ if(searchFocused){ if(!Character.isISOControl(chr)&&search.length()<40){ search+=chr; targetScroll=0; scroll=0; return true; } }
            if(configNameFocused){ if((Character.isLetterOrDigit(chr)||chr=='_'||chr=='-'||chr==' ') && configName.length()<24){ configName+=chr; return true; } }
            if(codeFocused){ if(Character.isDigit(chr) && cloudCodeInput.length()<6){ cloudCodeInput+=chr; return true; } }
            return super.charTyped(chr,keyCode); }
        @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers){ if(bindingModule!=null){ if(keyCode==GLFW.GLFW_KEY_ESCAPE){bindingModule=null;return true;} if(keyCode==GLFW.GLFW_KEY_DELETE||keyCode==GLFW.GLFW_KEY_BACKSPACE){setBind(bindingModule,0);bindingModule=null;return true;} setBind(bindingModule,keyCode); bindingModule=null; return true; } if(searchFocused){ if(keyCode==GLFW.GLFW_KEY_BACKSPACE&&!search.isEmpty()){search=search.substring(0,search.length()-1);targetScroll=0;scroll=0;return true;} if(keyCode==GLFW.GLFW_KEY_ESCAPE||keyCode==GLFW.GLFW_KEY_ENTER){searchFocused=false;return true;} }
            if(configNameFocused){ if(keyCode==GLFW.GLFW_KEY_BACKSPACE&&!configName.isEmpty()){configName=configName.substring(0,configName.length()-1);return true;} if(keyCode==GLFW.GLFW_KEY_ESCAPE||keyCode==GLFW.GLFW_KEY_ENTER){configNameFocused=false;return true;} }
            if(codeFocused){ if(keyCode==GLFW.GLFW_KEY_BACKSPACE&&!cloudCodeInput.isEmpty()){cloudCodeInput=cloudCodeInput.substring(0,cloudCodeInput.length()-1);return true;} if(keyCode==GLFW.GLFW_KEY_ESCAPE||keyCode==GLFW.GLFW_KEY_ENTER){codeFocused=false;return true;} }
            if(keyCode==GLFW.GLFW_KEY_ESCAPE){this.onClose();return true;} return super.keyPressed(keyCode,scanCode,modifiers); }
        @Override public boolean isPauseScreen(){ return false; }
    }
    static class Bubble { float x,y,r,a,speed; Bubble(float x,float y,float r,float a,float speed){this.x=x;this.y=y;this.r=r;this.a=a;this.speed=speed;} }
}

package ru.perry.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/** PERRY Visuals — black & gold visual client with smooth ClickGUI and working modules. */
public class PerryVisualsClient implements ClientModInitializer {
    static final MinecraftClient MC = MinecraftClient.getInstance();
    static final Gson GSON = new GsonBuilder().create();
    static final Path CONFIG = Paths.get(System.getProperty("user.home"), ".perryvisuals", "perry_config.json");
    public static Settings settings;

    static final int[] COLORS = {
        0xFFFFCA28, 0xFFF2F2F2, 0xFF7BE38A, 0xFFE86A6A,
        0xFFE8D27A, 0xFF2ECC71, 0xFFFFE08A, 0xFFB9BDC8
    };
    static final String[] COLOR_NAMES = {"Золото", "Белый", "Зелёный", "Красный", "Янтарь", "Лайм", "Кремовый", "Серебро"};

    static final List<Ring> RINGS = new ArrayList<Ring>();
    static final List<TrailPoint> TRAIL = new ArrayList<TrailPoint>();
    static KeyBinding guiKey;
    static boolean wasOnGround = true;
    static int fastExpCooldown = 0;
    static double originalGamma = -1;
    static String lastServerAddress = null;
    static long reconnectAt = 0;

    @Override
    public void onInitializeClient() {
        settings = Settings.load();
        SmoothGui.init();
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.perryvisuals.clickgui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.perryvisuals"
        ));
        ClientTickEvents.END_CLIENT_TICK.register(PerryVisualsClient::onTick);
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> renderHud(ctx));
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> renderWorld(ctx.matrixStack(), ctx.consumers(), ctx.camera()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            lastServerAddress = readServerAddress(handler);
            reconnectAt = 0;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (lastServerAddress == null) lastServerAddress = readServerAddress(handler);
            if (settings != null && settings.autoReconnect && lastServerAddress != null && !lastServerAddress.isEmpty()) {
                reconnectAt = System.currentTimeMillis() + 2500L;
            }
        });
    }

    private static String readServerAddress(Object handler) {
        try {
            for (String name : new String[]{"getServerInfo", "getServer"}) {
                try {
                    Method m = handler.getClass().getMethod(name);
                    Object info = m.invoke(handler);
                    if (info == null) continue;
                    try {
                        java.lang.reflect.Field f = info.getClass().getField("address");
                        return String.valueOf(f.get(info));
                    } catch (Exception ignored) {}
                    try {
                        return String.valueOf(info.getClass().getMethod("getAddress").invoke(info));
                    } catch (Exception ignored) {}
                } catch (NoSuchMethodException ignored) {}
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static void reconnect() {
        reconnectAt = 0;
        if (lastServerAddress == null || lastServerAddress.isEmpty()) return;
        try {
            Class<?> connect = Class.forName("net.minecraft.client.gui.screen.multiplayer.ConnectScreen");
            Class<?> addrClass = Class.forName("net.minecraft.client.network.ServerAddress");
            Object addr = addrClass.getMethod("parse", String.class).invoke(null, lastServerAddress);
            for (Method m : connect.getMethods()) {
                if (!m.getName().equals("connect")) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length < 4) continue;
                Object[] args = new Object[p.length];
                for (int i = 0; i < p.length; i++) {
                    if (p[i] == Screen.class) args[i] = null;
                    else if (p[i] == MinecraftClient.class) args[i] = MC;
                    else if (p[i].getName().equals("net.minecraft.client.network.ServerAddress")) args[i] = addr;
                    else if (p[i] == boolean.class) args[i] = Boolean.FALSE;
                    else if (p[i] == String.class) args[i] = "";
                }
                m.invoke(null, args);
                return;
            }
        } catch (Exception ignored) {}
    }

    static void onTick(MinecraftClient client) {
        if (settings == null || client == null) return;
        long now = System.currentTimeMillis();
        if (reconnectAt > 0 && now >= reconnectAt && client.world == null && client.getServer() == null) reconnect();

        while (guiKey.wasPressed()) client.setScreen(new PerryClickGui());

        // bind toggles
        checkBind(client, settings.keyHitParticles, "Hit Particles");
        checkBind(client, settings.keyJumpCircles, "Jump Circles");
        checkBind(client, settings.keyFullBright, "Full Bright");
        checkBind(client, settings.keyAutoSprint, "Auto Sprint");

        if (client.options != null) {
            if (settings.fullBright) {
                if (originalGamma < 0) originalGamma = client.options.getGamma().getValue();
                client.options.getGamma().setValue(16.0);
            } else if (originalGamma >= 0) {
                client.options.getGamma().setValue(originalGamma);
                originalGamma = -1;
            }
            if (settings.autoSprint && client.player != null && client.player.input != null
                && client.player.input.hasForwardMovement() && !client.player.isSneaking()) {
                client.player.setSprinting(true);
            }
            if (settings.hitParticles && client.player != null && client.world != null
                && client.options.attackKey.wasPressed() && client.crosshairTarget instanceof EntityHitResult) {
                spawnHitParticles(client.world, ((EntityHitResult) client.crosshairTarget).getEntity());
            }
        }
        tickJumpCircles(client);
        tickTrail(client);
        tickFastExp(client);
    }

    private static void checkBind(MinecraftClient client, int key, String module) {
        if (key > 0 && InputUtil.isKeyPressed(client.getWindow().getHandle(), key)) {
            if (!BOUND_HELD.contains(module + ":" + key)) {
                BOUND_HELD.add(module + ":" + key);
                setOn(module, !getOn(module));
            }
        } else {
            BOUND_HELD.removeIf(s -> s.startsWith(module + ":"));
        }
    }
    private static final Set<String> BOUND_HELD = new HashSet<String>();

    static void spawnHitParticles(net.minecraft.world.World world, Entity target) {
        if (world == null || target == null) return;
        int count = (int) (12 * MathHelper.clamp(settings.particleIntensity, 0.2f, 3.0f));
        ParticleEffect p;
        switch (settings.hitParticleMode) {
            case 1: p = ParticleTypes.HEART; break;
            case 2: p = ParticleTypes.ELECTRIC_SPARK; break;
            case 3: p = ParticleTypes.END_ROD; break;
            case 4: p = ParticleTypes.ENCHANTED_HIT; break;
            default: p = ParticleTypes.CRIT; break;
        }
        for (int i = 0; i < count; i++) {
            double ox = (Math.random() - 0.5) * 0.6;
            double oy = target.getHeight() * Math.random();
            double oz = (Math.random() - 0.5) * 0.6;
            world.addParticle(p, target.getX() + ox, target.getY() + oy, target.getZ() + oz,
                (Math.random() - 0.5) * 0.3, Math.random() * 0.25, (Math.random() - 0.5) * 0.3);
        }
    }

    static void tickJumpCircles(MinecraftClient client) {
        if (client.player == null || client.world == null) { wasOnGround = true; return; }
        boolean onGround = client.player.isOnGround();
        if (settings.jumpCircles && wasOnGround && !onGround && client.player.getVelocity().y > 0.05) {
            RINGS.add(new Ring(client.player.getX(), client.player.getY() + 0.06, client.player.getZ(), 0.25f, 1f,
                settings.jumpCircleMode, settings.jumpCircleSize));
        }
        wasOnGround = onGround;
        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext();) {
            Ring r = it.next();
            r.radius += 0.06f * settings.jumpCircleSpeed * 5f;
            r.alpha -= 0.025f;
            if (r.alpha <= 0f || r.radius > 3.5f * r.size) it.remove();
        }
    }

    static void tickTrail(MinecraftClient client) {
        if (client.player == null || client.world == null) { TRAIL.clear(); return; }
        if (settings.trails) {
            long now = System.currentTimeMillis();
            if (TRAIL.isEmpty() || now - TRAIL.get(TRAIL.size() - 1).at > (long) (60 * settings.trailSpeed)) {
                TRAIL.add(new TrailPoint(client.player.getX(), client.player.getY() + 0.12, client.player.getZ(), 1f, now));
            }
        }
        for (Iterator<TrailPoint> it = TRAIL.iterator(); it.hasNext();) {
            TrailPoint tp = it.next();
            tp.alpha -= 0.012f;
            if (tp.alpha <= 0f) it.remove();
        }
        while (TRAIL.size() > (int) settings.trailLength) TRAIL.remove(0);
    }

    static void tickFastExp(MinecraftClient client) {
        if (fastExpCooldown > 0) fastExpCooldown--;
        if (!settings.fastExp || client.player == null || client.interactionManager == null) return;
        if (!client.options.useKey.isPressed()) return;
        boolean main = client.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE);
        boolean off = client.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE);
        if ((!main && !off) || fastExpCooldown > 0) return;
        client.interactionManager.interactItem(client.player, main ? Hand.MAIN_HAND : Hand.OFF_HAND);
        fastExpCooldown = Math.max(1, (int) settings.fastExpDelay);
    }

    /** Real 3D world geometry: jump rings, china hat, trails, hitbox wireframes. */
    static void renderWorld(MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider consumers,
                            net.minecraft.client.render.Camera camera) {
        if (settings == null || MC.player == null || matrices == null || consumers == null || camera == null) return;
        Vec3d cam = camera.getPos();
        VertexConsumer line = consumers.getBuffer(RenderLayer.getLines());
        MatrixStack.Entry e = matrices.peek();
        if (settings.chinaHat) {
            double px = MC.player.getX() - cam.x;
            double py = MC.player.getY() + MC.player.getHeight() + 0.12 - cam.y;
            double pz = MC.player.getZ() - cam.z;
            float r = 0.58f * settings.hatSize;
            float peak = 0.42f * settings.hatSize;
            int col = COLORS[colorIdx(settings.hatColor)];
            float cr = ((col >> 16) & 255) / 255f, cg = ((col >> 8) & 255) / 255f, cb = (col & 255) / 255f;
            int seg = 24;
            for (int i = 0; i < seg; i++) {
                double a1 = Math.PI * 2 * i / seg;
                double a2 = Math.PI * 2 * (i + 1) / seg;
                float x1 = (float) (px + Math.cos(a1) * r), z1 = (float) (pz + Math.sin(a1) * r);
                float x2 = (float) (px + Math.cos(a2) * r), z2 = (float) (pz + Math.sin(a2) * r);
                line.vertex(e, x1, (float) py, z1).color(cr, cg, cb, 0.95f).next();
                line.vertex(e, x2, (float) py, z2).color(cr, cg, cb, 0.95f).next();
                if (i % 3 == 0) {
                    line.vertex(e, (float) px, (float) (py + peak), (float) pz).color(cr, cg, cb, 0.85f).next();
                    line.vertex(e, x1, (float) py, z1).color(cr, cg, cb, 0.85f).next();
                }
            }
        }
        if (settings.jumpCircles && !RINGS.isEmpty()) {
            int col = COLORS[colorIdx(settings.jumpCircleColor)];
            float cr = ((col >> 16) & 255) / 255f, cg = ((col >> 8) & 255) / 255f, cb = (col & 255) / 255f;
            for (Ring ring : RINGS) {
                int rings = ring.mode == 1 ? 2 : 1;
                for (int k = 0; k < rings; k++) {
                    float rad = ring.radius * (k == 0 ? 1f : 0.58f);
                    float a = MathHelper.clamp(ring.alpha * (k == 0 ? 1f : 0.7f), 0f, 1f);
                    int seg = 32;
                    for (int i = 0; i < seg; i++) {
                        double a1 = Math.PI * 2 * i / seg, a2 = Math.PI * 2 * (i + 1) / seg;
                        line.vertex(e, (float) (ring.x - cam.x + Math.cos(a1) * rad), (float) (ring.y - cam.y),
                            (float) (ring.z - cam.z + Math.sin(a1) * rad)).color(cr, cg, cb, a).next();
                        line.vertex(e, (float) (ring.x - cam.x + Math.cos(a2) * rad), (float) (ring.y - cam.y),
                            (float) (ring.z - cam.z + Math.sin(a2) * rad)).color(cr, cg, cb, a).next();
                    }
                }
            }
        }
        if (settings.trails && TRAIL.size() > 1) {
            int col = COLORS[colorIdx(settings.trailColor)];
            float cr = ((col >> 16) & 255) / 255f, cg = ((col >> 8) & 255) / 255f, cb = (col & 255) / 255f;
            for (int i = 1; i < TRAIL.size(); i++) {
                TrailPoint a = TRAIL.get(i - 1), b = TRAIL.get(i);
                line.vertex(e, (float) (a.x - cam.x), (float) (a.y - cam.y), (float) (a.z - cam.z))
                    .color(cr, cg, cb, MathHelper.clamp(a.alpha, 0f, 1f)).next();
                line.vertex(e, (float) (b.x - cam.x), (float) (b.y - cam.y), (float) (b.z - cam.z))
                    .color(cr, cg, cb, MathHelper.clamp(b.alpha, 0f, 1f)).next();
            }
        }
        if (settings.customHitboxes && MC.world != null) {
            int col = COLORS[colorIdx(settings.hitboxColor)];
            float cr = ((col >> 16) & 255) / 255f, cg = ((col >> 8) & 255) / 255f, cb = (col & 255) / 255f;
            float pad = (settings.hitboxScale - 1f) * 0.2f;
            for (Entity ent : MC.world.getEntities()) {
                if (ent == MC.player || ent.distanceTo(MC.player) > 24f) continue;
                net.minecraft.util.math.Box b = ent.getBoundingBox().expand(pad);
                float x1 = (float) (b.minX - cam.x), y1 = (float) (b.minY - cam.y), z1 = (float) (b.minZ - cam.z);
                float x2 = (float) (b.maxX - cam.x), y2 = (float) (b.maxY - cam.y), z2 = (float) (b.maxZ - cam.z);
                drawWire(line, e, x1, y1, z1, x2, y2, z2, cr, cg, cb, 0.85f);
            }
        }
    }

    private static void drawWire(VertexConsumer line, MatrixStack.Entry e,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 float r, float g, float b, float a) {
        float[][] corners = {{x1,y1,z1},{x2,y1,z1},{x2,y1,z2},{x1,y1,z2},{x1,y2,z1},{x2,y2,z1},{x2,y2,z2},{x1,y2,z2}};
        int[][] edges = {{0,1},{1,2},{2,3},{3,0},{4,5},{5,6},{6,7},{7,4},{0,4},{1,5},{2,6},{3,7}};
        for (int[] edge : edges) {
            float[] p = corners[edge[0]], q = corners[edge[1]];
            line.vertex(e, p[0], p[1], p[2]).color(r, g, b, a).next();
            line.vertex(e, q[0], q[1], q[2]).color(r, g, b, a).next();
        }
    }

    static void renderHud(DrawContext ctx) {
        if (MC.player == null || settings == null) return;
        if (settings.watermark) {
            String text = "PERRY Visuals | FPS: " + MC.getCurrentFps() + " | " + MC.getSession().getUsername();
            int w = SmoothGui.textWidth(text) + 14;
            SmoothGui.drawRoundBorder(ctx, settings.hudWatermarkX, settings.hudWatermarkY,
                settings.hudWatermarkX + w, settings.hudWatermarkY + 18, 6, 0xF215171E, 0x66FFCA28);
            SmoothGui.drawText(ctx, text, settings.hudWatermarkX + 7, settings.hudWatermarkY + 2, 0xFFFFCA28);
        }
        if (settings.keystrokes) {
            int x = settings.hudKeystrokesX, y = settings.hudKeystrokesY;
            drawKey(ctx, x + 18, y, 16, 16, "W", MC.options.forwardKey.isPressed());
            drawKey(ctx, x, y + 18, 16, 16, "A", MC.options.leftKey.isPressed());
            drawKey(ctx, x + 18, y + 18, 16, 16, "S", MC.options.backKey.isPressed());
            drawKey(ctx, x + 36, y + 18, 16, 16, "D", MC.options.rightKey.isPressed());
            drawKey(ctx, x, y + 36, 52, 16, "SPACE", MC.options.jumpKey.isPressed());
            drawKey(ctx, x, y + 54, 25, 16, "LMB", MC.options.attackKey.isPressed());
            drawKey(ctx, x + 27, y + 54, 25, 16, "RMB", MC.options.useKey.isPressed());
        }
        if (settings.potionHud && !MC.player.getStatusEffects().isEmpty()) {
            int x = settings.hudPotionX, y = settings.hudPotionY, i = 0;
            for (net.minecraft.entity.effect.StatusEffectInstance inst : MC.player.getStatusEffects()) {
                String n = inst.getEffectType().value().getName().getString();
                int sec = inst.getDuration() / 20;
                String line = n + " " + (sec / 60) + ":" + String.format(Locale.ROOT, "%02d", sec % 60);
                SmoothGui.drawRoundBorder(ctx, x, y + i * 19, x + SmoothGui.textWidth(line) + 14, y + i * 19 + 17,
                    5, 0xDD15171E, 0x55FFCA28);
                SmoothGui.drawText(ctx, line, x + 7, y + i * 19 + 2, 0xFFE8D27A);
                if (++i > 6) break;
            }
        }
        if (settings.coordinatesHud) {
            String c = String.format(Locale.ROOT, "XYZ: %.0f %.0f %.0f", MC.player.getX(), MC.player.getY(), MC.player.getZ());
            SmoothGui.drawRoundBorder(ctx, settings.hudCoordsX, settings.hudCoordsY,
                settings.hudCoordsX + SmoothGui.textWidth(c) + 14, settings.hudCoordsY + 18, 6, 0xDD15171E, 0x55FFCA28);
            SmoothGui.drawText(ctx, c, settings.hudCoordsX + 7, settings.hudCoordsY + 2, 0xFFF2F2F2);
        }
        if (settings.armorHud) {
            int ox = 0;
            for (ItemStack stack : MC.player.getArmorItems()) {
                if (!stack.isEmpty()) {
                    SmoothGui.drawRound(ctx, settings.hudArmorX + ox, settings.hudArmorY,
                        settings.hudArmorX + ox + 18, settings.hudArmorY + 18, 4, 0xCC15171E);
                    ctx.drawItem(stack, settings.hudArmorX + ox, settings.hudArmorY);
                }
                ox += 20;
            }
        }
        if (settings.targetHud && MC.crosshairTarget instanceof EntityHitResult
            && ((EntityHitResult) MC.crosshairTarget).getEntity() instanceof LivingEntity) {
            LivingEntity living = (LivingEntity) ((EntityHitResult) MC.crosshairTarget).getEntity();
            String name = living.getName().getString();
            float hp = living.getHealth(), max = Math.max(1f, living.getMaxHealth());
            int w = Math.max(132, SmoothGui.textWidth(name) + 30);
            int x = settings.hudTargetX, y = settings.hudTargetY;
            SmoothGui.drawRoundBorder(ctx, x, y, x + w, y + 48, 8, 0xDD15171E, 0x77FFCA28);
            SmoothGui.drawText(ctx, name, x + 8, y + 6, 0xFFFFCA28);
            SmoothGui.drawText(ctx, String.format(Locale.ROOT, "HP: %.1f", hp), x + 8, y + 22, 0xFFF2F2F2);
            int barW = w - 16, fill = (int) (barW * MathHelper.clamp(hp / max, 0f, 1f));
            SmoothGui.drawRound(ctx, x + 8, y + 38, x + 8 + barW, y + 43, 2, 0xFF2A2A2A);
            if (fill > 1) SmoothGui.drawRound(ctx, x + 8, y + 38, x + 8 + fill, y + 43, 2, 0xFF7BE38A);
        }
        if (settings.customCrosshair) {
            int cx = MC.getWindow().getScaledWidth() / 2, cy = MC.getWindow().getScaledHeight() / 2;
            int col = COLORS[colorIdx(settings.crosshairColor)], size = (int) settings.crosshairSize;
            ctx.fill(cx - size, cy, cx + size + 1, cy + 1, col);
            ctx.fill(cx, cy - size, cx + 1, cy + size + 1, col);
            ctx.fill(cx, cy, cx + 1, cy + 1, 0xFF0D0E12);
        }
    }

    private static void drawKey(DrawContext ctx, int x, int y, int w, int h, String label, boolean down) {
        int bg = down ? 0xFFFFCA28 : 0xF21B1E27, fg = down ? 0xFF14140F : 0xFFF2F2F2;
        SmoothGui.drawRoundBorder(ctx, x, y, x + w, y + h, 4, bg, down ? 0xFFFFE08A : 0xFF3A3F4C);
        SmoothGui.drawText(ctx, label, x + (w - SmoothGui.textWidth(label)) / 2, y + (h - 16) / 2 + 1, fg);
    }

    public static void fillRound(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int color) {
        SmoothGui.drawRound(ctx, x1, y1, x2, y2, r, color);
    }
    public static void fillRoundBorder(DrawContext ctx, int x1, int y1, int x2, int y2, int r, int fill, int border) {
        SmoothGui.drawRoundBorder(ctx, x1, y1, x2, y2, r, fill, border);
    }
    static int colorIdx(int value) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == value) return i;
        return 0;
    }
    static boolean in(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx <= x2 && my >= y1 && my <= y2;
    }

    public static class Settings {
        public boolean hitParticles = true, jumpCircles = true, customHitboxes = false, customHand = false;
        public boolean aspectRatio = false, fullBright = false, customCrosshair = true, targetHud = true;
        public boolean potionHud = true, keystrokes = true, watermark = true, chinaHat = false, trails = false;
        public boolean autoReconnect = false, autoSprint = false, fastExp = false, armorHud = false, coordinatesHud = false;
        public float hitboxScale = 1.35f, handScale = 0.82f, handX = 0f, handY = 0f, handZ = 0f;
        public float aspectRatioValue = 1.7777778f, particleIntensity = 1.0f, jumpCircleSize = 1.0f;
        public float jumpCircleSpeed = 1.0f, hatSize = 1.0f, trailSpeed = 1.0f, trailLength = 30f;
        public float crosshairSize = 5f, fastExpDelay = 2f;
        public int hitParticleMode = 0, jumpCircleMode = 0;
        public int particleColor = 0xFFFFCA28, jumpCircleColor = 0xFFFFCA28, hatColor = 0xFFFFCA28;
        public int trailColor = 0xFFFFCA28, hitboxColor = 0xFFFFCA28, crosshairColor = 0xFFFFCA28;
        public int keyHitParticles = 0, keyJumpCircles = 0, keyFullBright = 0, keyAutoSprint = 0;
        public List<String> recentNicks = new ArrayList<String>();
        public int hudWatermarkX = 8, hudWatermarkY = 8;
        public int hudKeystrokesX = 10, hudKeystrokesY = 70;
        public int hudPotionX = 8, hudPotionY = 170;
        public int hudCoordsX = 8, hudCoordsY = 220;
        public int hudArmorX = 8, hudArmorY = 240;
        public int hudTargetX = 220, hudTargetY = 220;

        static Settings load() {
            try {
                if (Files.exists(CONFIG)) {
                    Settings s = GSON.fromJson(new String(Files.readAllBytes(CONFIG), StandardCharsets.UTF_8), Settings.class);
                    if (s != null) {
                        if (s.recentNicks == null) s.recentNicks = new ArrayList<String>();
                        return s;
                    }
                }
            } catch (Exception e) { e.printStackTrace(); }
            return new Settings();
        }
        void save() {
            try {
                Files.createDirectories(CONFIG.getParent());
                Files.write(CONFIG, GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) { e.printStackTrace(); }
        }
        void rememberNick(String nick) {
            if (nick == null || nick.trim().isEmpty()) return;
            recentNicks.removeIf(n -> n.equalsIgnoreCase(nick));
            recentNicks.add(0, nick);
            if (recentNicks.size() > 8) recentNicks = new ArrayList<String>(recentNicks.subList(0, 8));
            save();
        }
    }

    static class Opt {
        final String key, label;
        final float min, max;
        final int type; // 0 slider, 1 mode, 2 color
        Opt(String key, String label, float min, float max, int type) {
            this.key = key; this.label = label; this.min = min; this.max = max; this.type = type;
        }
    }
    static class Module {
        final String tab, name, desc;
        final List<Opt> opts = new ArrayList<Opt>();
        Module(String tab, String name, String desc) { this.tab = tab; this.name = name; this.desc = desc; }
        Module opt(Opt o) { opts.add(o); return this; }
    }
    static class Ring {
        double x, y, z; float radius, alpha, size; int mode;
        Ring(double x, double y, double z, float r, float a, int mode, float size) {
            this.x = x; this.y = y; this.z = z; this.radius = r; this.alpha = a; this.mode = mode; this.size = size;
        }
    }
    static class TrailPoint {
        double x, y, z; float alpha; long at;
        TrailPoint(double x, double y, double z, float a, long at) { this.x = x; this.y = y; this.z = z; this.alpha = a; this.at = at; }
    }

    static List<Module> modules() {
        List<Module> list = new ArrayList<Module>();
        list.add(new Module("Visuals", "Hit Particles", "Частицы при ударе по сущности")
            .opt(new Opt("hitParticleMode", "Тип (0-криты 1-сердца 2-искры 3-стрелы 4-чары)", 0, 4, 1))
            .opt(new Opt("particleIntensity", "Интенсивность", 0.2f, 3.0f, 0))
            .opt(new Opt("particleColor", "Цвет", 0, 7, 2)));
        list.add(new Module("Visuals", "Jump Circles", "3D-кольца при прыжке с земли")
            .opt(new Opt("jumpCircleMode", "Стиль (0-одно 1-двойное 2-импульс)", 0, 2, 1))
            .opt(new Opt("jumpCircleSize", "Размер", 0.5f, 2.5f, 0))
            .opt(new Opt("jumpCircleSpeed", "Скорость", 0.2f, 3.0f, 0))
            .opt(new Opt("jumpCircleColor", "Цвет", 0, 7, 2)));
        list.add(new Module("Visuals", "China Hat", "3D-шляпа над игроком в мире")
            .opt(new Opt("hatSize", "Размер", 0.4f, 1.6f, 0))
            .opt(new Opt("hatColor", "Цвет", 0, 7, 2)));
        list.add(new Module("Visuals", "Trails", "3D-след за игроком")
            .opt(new Opt("trailLength", "Длина", 10, 60, 0))
            .opt(new Opt("trailSpeed", "Скорость", 0.2f, 3.0f, 0))
            .opt(new Opt("trailColor", "Цвет", 0, 7, 2)));
        list.add(new Module("Visuals", "Custom Hitboxes", "Увеличенные хитбоксы и 3D-рамки")
            .opt(new Opt("hitboxScale", "Размер", 1.0f, 2.5f, 0))
            .opt(new Opt("hitboxColor", "Цвет рамок", 0, 7, 2)));
        list.add(new Module("Visuals", "Custom Hand", "Масштаб и смещение предмета в руке")
            .opt(new Opt("handScale", "Масштаб", 0.45f, 1.5f, 0))
            .opt(new Opt("handX", "Смещение X", -1.0f, 1.0f, 0))
            .opt(new Opt("handY", "Смещение Y", -1.0f, 1.0f, 0))
            .opt(new Opt("handZ", "Смещение Z", -1.0f, 1.0f, 0)));
        list.add(new Module("Visuals", "Aspect Ratio", "Изменение пропорций камеры")
            .opt(new Opt("aspectRatioValue", "Соотношение", 1.2f, 2.4f, 0)));
        list.add(new Module("Visuals", "Full Bright", "Максимальная яркость без факелов"));
        list.add(new Module("Visuals", "Custom Crosshair", "Прицел PERRY с выбором цвета")
            .opt(new Opt("crosshairSize", "Размер", 3, 12, 0))
            .opt(new Opt("crosshairColor", "Цвет", 0, 7, 2)));
        list.add(new Module("HUD", "Target HUD", "Цель: имя, HP и полоса здоровья")
            .opt(new Opt("hudColor", "Цвет акцента", 0, 7, 2)));
        list.add(new Module("HUD", "Potion HUD", "Активные эффекты с таймером"));
        list.add(new Module("HUD", "Keystrokes", "Нажатия клавиш движения"));
        list.add(new Module("HUD", "Watermark", "Водяной знак PERRY Visuals и FPS"));
        list.add(new Module("HUD", "Armor HUD", "Иконки брони"));
        list.add(new Module("HUD", "Coordinates HUD", "Координаты XYZ"));
        list.add(new Module("Utilities", "Auto Sprint", "Автоматический бег при движении вперёд"));
        list.add(new Module("Utilities", "Fast EXP", "Быстрое метание бутылок опыта")
            .opt(new Opt("fastExpDelay", "Задержка (тиков)", 1, 10, 0)));
        list.add(new Module("Utilities", "Auto Reconnect", "Автоподключение к последнему серверу"));
        return list;
    }

    static boolean getOn(String name) {
        switch (name) {
            case "Hit Particles": return settings.hitParticles;
            case "Jump Circles": return settings.jumpCircles;
            case "China Hat": return settings.chinaHat;
            case "Trails": return settings.trails;
            case "Custom Hitboxes": return settings.customHitboxes;
            case "Custom Hand": return settings.customHand;
            case "Aspect Ratio": return settings.aspectRatio;
            case "Full Bright": return settings.fullBright;
            case "Custom Crosshair": return settings.customCrosshair;
            case "Target HUD": return settings.targetHud;
            case "Potion HUD": return settings.potionHud;
            case "Keystrokes": return settings.keystrokes;
            case "Watermark": return settings.watermark;
            case "Armor HUD": return settings.armorHud;
            case "Coordinates HUD": return settings.coordinatesHud;
            case "Auto Sprint": return settings.autoSprint;
            case "Fast EXP": return settings.fastExp;
            case "Auto Reconnect": return settings.autoReconnect;
            default: return false;
        }
    }
    static void setOn(String name, boolean v) {
        switch (name) {
            case "Hit Particles": settings.hitParticles = v; break;
            case "Jump Circles": settings.jumpCircles = v; break;
            case "China Hat": settings.chinaHat = v; break;
            case "Trails": settings.trails = v; break;
            case "Custom Hitboxes": settings.customHitboxes = v; break;
            case "Custom Hand": settings.customHand = v; break;
            case "Aspect Ratio": settings.aspectRatio = v; break;
            case "Full Bright": settings.fullBright = v; break;
            case "Custom Crosshair": settings.customCrosshair = v; break;
            case "Target HUD": settings.targetHud = v; break;
            case "Potion HUD": settings.potionHud = v; break;
            case "Keystrokes": settings.keystrokes = v; break;
            case "Watermark": settings.watermark = v; break;
            case "Armor HUD": settings.armorHud = v; break;
            case "Coordinates HUD": settings.coordinatesHud = v; break;
            case "Auto Sprint": settings.autoSprint = v; break;
            case "Fast EXP": settings.fastExp = v; break;
            case "Auto Reconnect": settings.autoReconnect = v; break;
            default: return;
        }
        settings.save();
    }
    static int getBind(String name) {
        switch (name) {
            case "Hit Particles": return settings.keyHitParticles;
            case "Jump Circles": return settings.keyJumpCircles;
            case "Full Bright": return settings.keyFullBright;
            case "Auto Sprint": return settings.keyAutoSprint;
            default: return 0;
        }
    }
    static void setBind(String name, int key) {
        switch (name) {
            case "Hit Particles": settings.keyHitParticles = key; break;
            case "Jump Circles": settings.keyJumpCircles = key; break;
            case "Full Bright": settings.keyFullBright = key; break;
            case "Auto Sprint": settings.keyAutoSprint = key; break;
            default: return;
        }
        settings.save();
    }
    static float getOpt(String key) {
        switch (key) {
            case "particleIntensity": return settings.particleIntensity;
            case "hitParticleMode": return settings.hitParticleMode;
            case "jumpCircleMode": return settings.jumpCircleMode;
            case "jumpCircleSize": return settings.jumpCircleSize;
            case "jumpCircleSpeed": return settings.jumpCircleSpeed;
            case "hatSize": return settings.hatSize;
            case "trailLength": return settings.trailLength;
            case "trailSpeed": return settings.trailSpeed;
            case "hitboxScale": return settings.hitboxScale;
            case "handScale": return settings.handScale;
            case "handX": return settings.handX;
            case "handY": return settings.handY;
            case "handZ": return settings.handZ;
            case "aspectRatioValue": return settings.aspectRatioValue;
            case "crosshairSize": return settings.crosshairSize;
            case "fastExpDelay": return settings.fastExpDelay;
            case "particleColor": return colorIdx(settings.particleColor);
            case "jumpCircleColor": return colorIdx(settings.jumpCircleColor);
            case "hatColor": return colorIdx(settings.hatColor);
            case "trailColor": return colorIdx(settings.trailColor);
            case "hitboxColor": return colorIdx(settings.hitboxColor);
            case "crosshairColor": return colorIdx(settings.crosshairColor);
            case "hudColor": return colorIdx(0xFFFFCA28);
            default: return 0f;
        }
    }
    static void setOpt(String key, float v) {
        switch (key) {
            case "particleIntensity": settings.particleIntensity = v; break;
            case "hitParticleMode": settings.hitParticleMode = Math.round(v); break;
            case "jumpCircleMode": settings.jumpCircleMode = Math.round(v); break;
            case "jumpCircleSize": settings.jumpCircleSize = v; break;
            case "jumpCircleSpeed": settings.jumpCircleSpeed = v; break;
            case "hatSize": settings.hatSize = v; break;
            case "trailLength": settings.trailLength = Math.round(v); break;
            case "trailSpeed": settings.trailSpeed = v; break;
            case "hitboxScale": settings.hitboxScale = v; break;
            case "handScale": settings.handScale = v; break;
            case "handX": settings.handX = v; break;
            case "handY": settings.handY = v; break;
            case "handZ": settings.handZ = v; break;
            case "aspectRatioValue": settings.aspectRatioValue = v; break;
            case "crosshairSize": settings.crosshairSize = Math.round(v); break;
            case "fastExpDelay": settings.fastExpDelay = Math.round(v); break;
            case "particleColor": settings.particleColor = COLORS[colorIdx(v)]; break;
            case "jumpCircleColor": settings.jumpCircleColor = COLORS[colorIdx(v)]; break;
            case "hatColor": settings.hatColor = COLORS[colorIdx(v)]; break;
            case "trailColor": settings.trailColor = COLORS[colorIdx(v)]; break;
            case "hitboxColor": settings.hitboxColor = COLORS[colorIdx(v)]; break;
            case "crosshairColor": settings.crosshairColor = COLORS[colorIdx(v)]; break;
            default: return;
        }
        settings.save();
    }
    static int colorIdx(float v) { return Math.max(0, Math.min(COLORS.length - 1, Math.round(v))); }
    static String keyName(int key) {
        if (key <= 0) return "НЕТ";
        String n = GLFW.glfwGetKeyName(key, 0);
        if (n != null && !n.trim().isEmpty()) return n.toUpperCase();
        switch (key) {
            case GLFW.GLFW_KEY_LEFT_SHIFT: return "LSHIFT";
            case GLFW.GLFW_KEY_RIGHT_SHIFT: return "RSHIFT";
            case GLFW.GLFW_KEY_LEFT_CONTROL: return "LCTRL";
            case GLFW.GLFW_KEY_RIGHT_CONTROL: return "RCTRL";
            case GLFW.GLFW_KEY_LEFT_ALT: return "LALT";
            case GLFW.GLFW_KEY_RIGHT_ALT: return "RALT";
            case GLFW.GLFW_KEY_SPACE: return "SPACE";
            case GLFW.GLFW_KEY_TAB: return "TAB";
            default: return "#" + key;
        }
    }

    static class PerryClickGui extends Screen {
        private final String[] tabs = {"Визуал", "HUD", "Утилиты", "Конфиги"};
        private int tab = 0;
        private float tabAnim = 0f;
        private String search = "";
        private boolean searchFocused = false;
        private float scroll = 0f, targetScroll = 0f, scrollVel = 0f;
        private int contentHeight = 0;
        private String expanded = null;
        private String bindingModule = null;
        private final Map<String, Float> toggleAnim = new HashMap<String, Float>();
        private long openedAt = System.currentTimeMillis();
        private boolean closing = false;
        private final List<Bubble> bubbles = new ArrayList<Bubble>();
        private String configName = "myconfig";
        private String cloudCodeInput = "";
        private int shareUses = 2; // -1 unlimited
        private String configStatus = "";
        private int configStatusColor = 0xFF9AA0AA;
        private boolean configNameFocused = false, codeFocused = false;
        private String draggingHud = null;
        private double dragOffX = 0, dragOffY = 0;

        PerryClickGui() {
            super(Text.literal("PERRY Visuals"));
            Random rnd = new Random();
            for (int i = 0; i < 22; i++) {
                bubbles.add(new Bubble(rnd.nextFloat(), rnd.nextFloat(), 8 + rnd.nextFloat() * 18,
                    0.08f + rnd.nextFloat() * 0.20f, 0.008f + rnd.nextFloat() * 0.022f));
            }
        }
        private int panelW() { return Math.min(580, this.width - 30); }
        private int panelH() { return Math.min(400, this.height - 30); }
        private int left() { return (this.width - panelW()) / 2; }
        private int top() { return (this.height - panelH()) / 2; }
        private int contentW() { return panelW() - 34; }
        private float openProgress() {
            float t = (System.currentTimeMillis() - openedAt) / 220f;
            if (closing) t = 1f - (System.currentTimeMillis() - openedAt + 220f) / 180f;
            if (closing && t <= 0f) return 0f;
            t = MathHelper.clamp(t, 0f, 1f);
            return (float) (1 - Math.pow(1 - t, 3)); // cubic ease-out
        }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            if (closing && openProgress() <= 0f) {
                MC.execute(() -> MC.setScreen(null));
                return;
            }
            float p = openProgress();
            float scale = 0.90f + 0.10f * p;
            int alpha = (int) (210 * p);
            scrollVel += (targetScroll - scroll) * 0.22f;
            scrollVel *= 0.72f;
            scroll += scrollVel;
            tabAnim += (tab - tabAnim) * 0.28f;
            int l = left(), t = top(), w = panelW(), h = panelH();
            ctx.fill(0, 0, this.width, this.height, ((int) (120 * p) << 24) | 0x090A0D);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(l + w / 2f, t + h / 2f, 0);
            ctx.getMatrices().scale(scale, scale, 1);
            ctx.getMatrices().translate(-(l + w / 2f), -(t + h / 2f), 0);
            float time = (System.currentTimeMillis() - openedAt) / 1000f;
            for (Bubble b : bubbles) {
                float by = (b.y - time * b.speed) % 1f; if (by < 0) by += 1f;
                float bx = b.x + (float) Math.sin(time * 0.6 + b.y * 10) * 0.015f;
                int px = l + (int) (bx * w), py = t + (int) (by * h);
                SmoothGui.drawRound(ctx, px - (int) b.r, py - (int) b.r, px + (int) b.r, py + (int) b.r,
                    (int) b.r, 0x12FFCA28);
            }
            SmoothGui.drawRoundBorder(ctx, l, t, l + w, t + h, 16,
                (Math.min(255, alpha + 40) << 24) | 0x15171E, 0x66FFCA28);
            SmoothGui.drawRound(ctx, l + 1, t + 1, l + w - 1, t + 5, 4, 0xFFFFCA28);
            SmoothGui.drawText(ctx, "PERRY VISUALS", l + 18, t + 13, 0xFFFFCA28);
            SmoothGui.drawText(ctx, "Чёрно-золотой клиент • ПКМ по модулю — настройки", l + 18, t + 30, 0xFF9AA0AA);

            int sx = l + w - 210, sy = t + 11, sw = 190, sh = 24;
            SmoothGui.drawRoundBorder(ctx, sx, sy, sx + sw, sy + sh, 9,
                searchFocused ? 0xFF1F232D : 0xFF12141A, searchFocused ? 0xFFFFCA28 : 0xFF3A3F4C);
            String stext = search.isEmpty() && !searchFocused ? "Поиск модулей..."
                : search + (searchFocused && ((System.currentTimeMillis() / 500) % 2 == 0) ? "|" : "");
            SmoothGui.drawText(ctx, stext, sx + 9, sy + 4, search.isEmpty() && !searchFocused ? 0xFF777D8A : 0xFFF2F2F2);

            int tabsY = t + 52, tx = l + 16;
            for (int i = 0; i < tabs.length; i++) {
                int tw = SmoothGui.textWidth(tabs[i]) + 22;
                boolean active = i == tab;
                SmoothGui.drawRoundBorder(ctx, tx, tabsY, tx + tw, tabsY + 24, 9,
                    active ? 0xFFFFCA28 : 0xFF232733, active ? 0xFFFFE08A : 0xFF343944);
                SmoothGui.drawText(ctx, tabs[i], tx + 11, tabsY + 4, active ? 0xFF14140F : 0xFFD5D7DD);
                if (i == (int) tabAnim) SmoothGui.drawRound(ctx, tx + 4, tabsY + 26, tx + tw - 4, tabsY + 28, 1, 0xFFFFCA28);
                tx += tw + 8;
            }
            int contentTop = t + 86, contentBottom = t + h - 16, contentW = contentW();
            ctx.enableScissor(l + 10, contentTop - 2, l + w - 10, contentBottom);
            if (!search.isEmpty() || tab < 3) renderModules(ctx, mouseX, mouseY, l, contentTop, contentBottom, contentW);
            else renderConfigs(ctx, mouseX, mouseY, l, contentTop, contentBottom, contentW);
            ctx.disableScissor();
            if (contentHeight > contentBottom - contentTop) {
                int view = contentBottom - contentTop;
                int barH = Math.max(26, (int) (view * (view / (float) contentHeight)));
                int maxScroll = Math.max(1, contentHeight - view);
                int barY = contentTop + (int) ((view - barH) * (scroll / maxScroll));
                SmoothGui.drawRound(ctx, l + w - 10, contentTop, l + w - 6, contentBottom, 2, 0xFF1A1D25);
                SmoothGui.drawRound(ctx, l + w - 10, barY, l + w - 6, barY + barH, 2, 0xFFFFCA28);
            }
            if (tab == 1 && search.isEmpty()) renderHudDragOverlay(ctx);
            ctx.getMatrices().pop();
            super.render(ctx, mouseX, mouseY, delta);
        }

        private void renderModules(DrawContext ctx, int mouseX, int mouseY, int l, int contentTop, int contentBottom, int contentW) {
            List<Module> list = filteredModules();
            int y = contentTop - (int) scroll;
            for (Module m : list) {
                boolean isExpanded = m.name.equals(expanded);
                int cardH = 46 + (isExpanded ? 18 + m.opts.size() * 30 + 42 : 0);
                boolean hover = in(mouseX, mouseY, l + 16, y, l + 16 + contentW, y + cardH)
                    && mouseY >= contentTop - 2 && mouseY <= contentBottom;
                SmoothGui.drawRoundBorder(ctx, l + 16, y, l + 16 + contentW, y + cardH, 12,
                    hover ? 0xFF232833 : 0xFF1B1F28, getOn(m.name) ? 0x77FFCA28 : 0xFF2B303C);
                if (hover) SmoothGui.drawRound(ctx, l + 17, y + 1, l + 16 + contentW - 1, y + 3, 1, 0x33FFCA28);
                SmoothGui.drawText(ctx, m.name, l + 28, y + 8, 0xFFF3F3F3);
                SmoothGui.drawText(ctx, m.desc, l + 28, y + 25, 0xFF8D93A0);
                drawToggle(ctx, l + 16 + contentW - 54, y + 11, 40, 22, getOn(m.name));
                if (isExpanded) {
                    int sy = y + 62;
                    for (Opt opt : m.opts) {
                        String label = opt.label;
                        if (opt.type == 2) label += ": " + COLOR_NAMES[colorIdx(getOpt(opt.key))];
                        else if (opt.type == 1) label += ": " + (int) getOpt(opt.key);
                        else label += ": " + String.format(Locale.ROOT, "%.2f", getOpt(opt.key));
                        SmoothGui.drawText(ctx, label, l + 30, sy, 0xFFE8D27A);
                        drawSlider(ctx, l + 30, sy + 17, contentW - 176, getOpt(opt.key), opt.min, opt.max);
                        sy += 30;
                    }
                    boolean binding = m.name.equals(bindingModule);
                    SmoothGui.drawRoundBorder(ctx, l + 30, sy + 2, l + 196, sy + 26, 8,
                        binding ? 0xFF3A2E12 : 0xFF141720, binding ? 0xFFFFCA28 : 0xFF3A3F4C);
                    SmoothGui.drawText(ctx, binding ? "Нажмите клавишу..." : "Бинд: " + keyName(getBind(m.name)),
                        l + 38, sy + 7, binding ? 0xFFFFCA28 : 0xFFD8D8D8);
                    SmoothGui.drawRoundBorder(ctx, l + 204, sy + 2, l + 278, sy + 26, 8, 0xFF1A1414, 0xFF6A3636);
                    SmoothGui.drawText(ctx, "Сброс", l + 222, sy + 7, 0xFFE8A0A0);
                    SmoothGui.drawText(ctx, "ПКМ — свернуть", l + 292, sy + 8, 0xFF7C8290);
                }
                y += cardH + 10;
            }
            contentHeight = y - contentTop + (int) scroll;
        }

        private void renderConfigs(DrawContext ctx, int mouseX, int mouseY, int l, int contentTop, int contentBottom, int contentW) {
            int y = contentTop - (int) scroll, x = l + 16, w = contentW;
            SmoothGui.drawRoundBorder(ctx, x, y, x + w, y + 170, 12, 0xFF1B1F28, 0xFF3A3320);
            SmoothGui.drawText(ctx, "Локальные конфиги", x + 14, y + 10, 0xFFFFCA28);
            SmoothGui.drawText(ctx, "Хранятся в ~/.perryvisuals/configs/", x + 14, y + 27, 0xFF8D93A0);
            SmoothGui.drawRoundBorder(ctx, x + 14, y + 42, x + w - 180, y + 66, 8,
                configNameFocused ? 0xFF222733 : 0xFF12141A, configNameFocused ? 0xFFFFCA28 : 0xFF3A3F4C);
            SmoothGui.drawText(ctx, (configName.isEmpty() && !configNameFocused ? "Имя конфига..." : configName)
                + (configNameFocused && ((System.currentTimeMillis() / 500) % 2 == 0) ? "|" : ""),
                x + 22, y + 48, configName.isEmpty() && !configNameFocused ? 0xFF777D8A : 0xFFF2F2F2);
            drawBtn(ctx, x + w - 170, y + 42, x + w - 14, y + 66, "Сохранить", 0xFF2A2416, 0xFFFFCA28);
            List<String> locals = ConfigManager.listLocal();
            int ly = y + 76, shown = 0;
            for (String name : locals) {
                if (shown >= 4) break;
                SmoothGui.drawRound(ctx, x + 14, ly, x + w - 14, ly + 20, 6, 0xFF141720);
                SmoothGui.drawText(ctx, name, x + 22, ly + 3, 0xFFE6E6E6);
                drawSmallBtn(ctx, x + w - 210, ly + 2, x + w - 150, ly + 18, "Загрузить");
                drawSmallBtn(ctx, x + w - 146, ly + 2, x + w - 92, ly + 18, "Перезап.");
                drawSmallBtn(ctx, x + w - 88, ly + 2, x + w - 20, ly + 18, "Удалить", 0xFF5A3030);
                ly += 24; shown++;
            }
            if (locals.isEmpty()) SmoothGui.drawText(ctx, "Пока нет сохранённых конфигов.", x + 22, ly + 3, 0xFF7C8290);

            y += 184;
            SmoothGui.drawRoundBorder(ctx, x, y, x + w, y + 128, 12, 0xFF1B1F28, 0xFF3A3320);
            SmoothGui.drawText(ctx, "Облачный код (лимит активаций)", x + 14, y + 10, 0xFFFFCA28);
            SmoothGui.drawText(ctx, "Лимит:", x + 14, y + 32, 0xFFCFCFCF);
            int bx = x + 80; int[] limits = {1, 2, 5, 10, -1};
            String[] labels = {"1 раз", "2 раза", "5 раз", "10 раз", "Безлимит"};
            for (int i = 0; i < limits.length; i++) {
                boolean sel = shareUses == limits[i];
                int bw = SmoothGui.textWidth(labels[i]) + 16;
                SmoothGui.drawRoundBorder(ctx, bx, y + 28, bx + bw, y + 46, 7,
                    sel ? 0xFFFFCA28 : 0xFF1A1D25, sel ? 0xFFFFE08A : 0xFF3A3F4C);
                SmoothGui.drawText(ctx, labels[i], bx + 8, y + 32, sel ? 0xFF14140F : 0xFFD5D7DD);
                bx += bw + 6;
            }
            drawBtn(ctx, x + 14, y + 58, x + 220, y + 84, "Создать 6-значный код", 0xFF2A2416, 0xFFFFCA28);
            SmoothGui.drawText(ctx, "Код действует на всех компьютерах: 6 цифр → облачный конфиг.", x + 14, y + 98, 0xFF8D93A0);

            y += 140;
            SmoothGui.drawRoundBorder(ctx, x, y, x + w, y + 122, 12, 0xFF1B1F28, 0xFF3A3320);
            SmoothGui.drawText(ctx, "Активация по коду", x + 14, y + 10, 0xFFFFCA28);
            SmoothGui.drawText(ctx, "Введите 6-значный код:", x + 14, y + 32, 0xFFCFCFCF);
            SmoothGui.drawRoundBorder(ctx, x + 14, y + 48, x + 170, y + 72, 8,
                codeFocused ? 0xFF222733 : 0xFF12141A, codeFocused ? 0xFFFFCA28 : 0xFF3A3F4C);
            SmoothGui.drawText(ctx, (cloudCodeInput.isEmpty() && !codeFocused ? "000000" : cloudCodeInput)
                + (codeFocused && ((System.currentTimeMillis() / 500) % 2 == 0) ? "|" : ""),
                x + 24, y + 54, cloudCodeInput.isEmpty() && !codeFocused ? 0xFF777D8A : 0xFFF2F2F2);
            drawBtn(ctx, x + 180, y + 48, x + 310, y + 72, "Активировать", 0xFF1F2A1F, 0xFF7BE38A);
            drawBtn(ctx, x + 318, y + 48, x + 430, y + 72, "Копировать код", 0xFF20232C, 0xFFBFC6D3);
            if (!configStatus.isEmpty()) SmoothGui.drawText(ctx, configStatus, x + 14, y + 90, configStatusColor);
            y += 136;
            contentHeight = y - contentTop + (int) scroll;
        }

        private void renderHudDragOverlay(DrawContext ctx) {
            drawHudOutline(ctx, "Watermark", settings.hudWatermarkX, settings.hudWatermarkY, 130, 18);
            drawHudOutline(ctx, "Keystrokes", settings.hudKeystrokesX, settings.hudKeystrokesY, 52, 70);
            drawHudOutline(ctx, "Potion HUD", settings.hudPotionX, settings.hudPotionY, 110, 48);
            drawHudOutline(ctx, "Coordinates", settings.hudCoordsX, settings.hudCoordsY, 120, 18);
            drawHudOutline(ctx, "Armor HUD", settings.hudArmorX, settings.hudArmorY, 76, 18);
            drawHudOutline(ctx, "Target HUD", settings.hudTargetX, settings.hudTargetY, 132, 48);
        }
        private void drawHudOutline(DrawContext ctx, String name, int x, int y, int w, int h) {
            boolean active = name.equals(draggingHud);
            SmoothGui.drawRoundBorder(ctx, x - 3, y - 3, x + w + 3, y + h + 3, 6,
                0x3315171E, active ? 0xFFFFCA28 : 0x55FFCA28);
            SmoothGui.drawText(ctx, name, x, y - 16, 0xFFFFCA28);
        }
        private void drawBtn(DrawContext ctx, int x1, int y1, int x2, int y2, String label, int bg, int border) {
            SmoothGui.drawRoundBorder(ctx, x1, y1, x2, y2, 8, bg, border);
            SmoothGui.drawText(ctx, label, x1 + ((x2 - x1) - SmoothGui.textWidth(label)) / 2, y1 + 5, 0xFFF2F2F2);
        }
        private void drawSmallBtn(DrawContext ctx, int x1, int y1, int x2, int y2, String label) {
            drawSmallBtn(ctx, x1, y1, x2, y2, label, 0xFF3A3F4C);
        }
        private void drawSmallBtn(DrawContext ctx, int x1, int y1, int x2, int y2, String label, int border) {
            SmoothGui.drawRoundBorder(ctx, x1, y1, x2, y2, 5, 0xFF1A1D25, border);
            SmoothGui.drawText(ctx, label, x1 + ((x2 - x1) - SmoothGui.textWidth(label)) / 2, y1 + 3, 0xFFE6E6E6);
        }
        private void drawToggle(DrawContext ctx, int x, int y, int w, int h, boolean on) {
            float anim = toggleAnim.containsKey("toggle") ? toggleAnim.get("toggle") : 0f;
            float t = toggleAnim.computeIfAbsent("toggle", k -> on ? 1f : 0f);
            t += ((on ? 1f : 0f) - t) * 0.25f;
            toggleAnim.put("toggle", t);
            int bg = t > 0.5f ? 0xFF2ECC71 : 0xFFE74C3C;
            SmoothGui.drawRound(ctx, x, y, x + w, y + h, h / 2, bg);
            int knob = h - 4;
            int kx = x + 2 + (int) ((w - knob - 4) * t);
            SmoothGui.drawRound(ctx, kx, y + 2, kx + knob, y + 2 + knob, knob / 2, 0xFFF7F7F7);
        }
        private void drawSlider(DrawContext ctx, int x, int y, int w, float v, float min, float max) {
            SmoothGui.drawRound(ctx, x, y, x + w, y + 6, 3, 0xFF343A47);
            float t = MathHelper.clamp((v - min) / (max - min), 0f, 1f);
            int fill = (int) (w * t);
            if (fill > 0) SmoothGui.drawRound(ctx, x, y, x + fill, y + 6, 3, 0xFFFFCA28);
            SmoothGui.drawRound(ctx, x + Math.max(0, fill - 4), y - 2, x + fill + 4, y + 8, 4, 0xFFFFE08A);
        }
        private List<Module> filteredModules() {
            List<Module> out = new ArrayList<Module>();
            String q = search.trim().toLowerCase(Locale.ROOT);
            for (Module m : modules()) {
                if (!q.isEmpty()) {
                    if (m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q)
                        || m.tab.toLowerCase(Locale.ROOT).contains(q)) out.add(m);
                } else if (tab < 3) {
                    String[] keys = {"Visuals", "HUD", "Utilities"};
                    if (m.tab.equals(keys[tab])) out.add(m);
                }
            }
            return out;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            double mx = mouseX, my = mouseY;
            int l = left(), t = top(), w = panelW(), h = panelH();
            int sx = l + w - 210, sy = t + 11, sw = 190, sh = 24;
            searchFocused = in(mx, my, sx, sy, sx + sw, sy + sh);
            if (search.isEmpty()) {
                int tabsY = t + 52, tx = l + 16;
                for (int i = 0; i < tabs.length; i++) {
                    int tw = SmoothGui.textWidth(tabs[i]) + 22;
                    if (in(mx, my, tx, tabsY, tx + tw, tabsY + 24)) {
                        tab = i; targetScroll = 0; scroll = 0; scrollVel = 0; expanded = null; return true;
                    }
                    tx += tw + 8;
                }
            }
            if (tab == 1 && search.isEmpty() && button == 0 && !in(mx, my, l, t, l + w, t + h)) {
                int[][] boxes = {
                    {settings.hudWatermarkX, settings.hudWatermarkY, 130, 18},
                    {settings.hudKeystrokesX, settings.hudKeystrokesY, 52, 70},
                    {settings.hudPotionX, settings.hudPotionY, 110, 48},
                    {settings.hudCoordsX, settings.hudCoordsY, 120, 18},
                    {settings.hudArmorX, settings.hudArmorY, 76, 18},
                    {settings.hudTargetX, settings.hudTargetY, 132, 48}
                };
                String[] names = {"Watermark", "Keystrokes", "Potion HUD", "Coordinates", "Armor HUD", "Target HUD"};
                for (int i = 0; i < names.length; i++) {
                    if (in(mx, my, boxes[i][0] - 4, boxes[i][1] - 18,
                        boxes[i][0] + boxes[i][2] + 4, boxes[i][1] + boxes[i][3] + 4)) {
                        draggingHud = names[i]; dragOffX = mx - boxes[i][0]; dragOffY = my - boxes[i][1];
                        return true;
                    }
                }
            }
            int contentTop = t + 86, contentBottom = t + h - 16;
            if (!in(mx, my, l + 16, contentTop, l + w - 16, contentBottom)) return super.mouseClicked(mouseX, mouseY, button);
            if (!search.isEmpty() || tab < 3) return clickModules(mx, my, button, l, contentTop, contentW());
            return clickConfigs(mx, my, button, l, contentTop, contentW());
        }

        private boolean clickModules(double mx, double my, int button, int l, int contentTop, int contentW) {
            int y = contentTop - (int) scroll;
            for (Module m : filteredModules()) {
                boolean isExpanded = m.name.equals(expanded);
                int cardH = 46 + (isExpanded ? 18 + m.opts.size() * 30 + 42 : 0);
                if (in(mx, my, l + 16, y, l + 16 + contentW, y + cardH)) {
                    int tx1 = l + 16 + contentW - 54, ty1 = y + 11;
                    if (button == 0 && in(mx, my, tx1, ty1, tx1 + 40, ty1 + 22)) {
                        setOn(m.name, !getOn(m.name)); return true;
                    }
                    if (button == 1) { expanded = isExpanded ? null : m.name; return true; }
                    if (isExpanded && button == 0) {
                        int sy = y + 62;
                        for (Opt opt : m.opts) {
                            int sliderX = l + 30, sliderY = sy + 17, sliderW = contentW - 176;
                            if (in(mx, my, sliderX, sliderY - 4, sliderX + sliderW, sliderY + 10)) {
                                float tval = MathHelper.clamp((float) (mx - sliderX) / (float) sliderW, 0f, 1f);
                                setOpt(opt.key, opt.min + tval * (opt.max - opt.min));
                                return true;
                            }
                            sy += 30;
                        }
                        if (in(mx, my, l + 30, sy + 2, l + 196, sy + 26)) { bindingModule = m.name; return true; }
                        if (in(mx, my, l + 204, sy + 2, l + 278, sy + 26)) { setBind(m.name, 0); return true; }
                        return true;
                    }
                    if (button == 0 && !isExpanded) { setOn(m.name, !getOn(m.name)); return true; }
                    return true;
                }
                y += cardH + 10;
            }
            return false;
        }

        private boolean clickConfigs(double mx, double my, int button, int l, int contentTop, int contentW) {
            if (button != 0) return false;
            int y = contentTop - (int) scroll, x = l + 16, w = contentW;
            configNameFocused = in(mx, my, x + 14, y + 42, x + w - 180, y + 66);
            if (in(mx, my, x + w - 170, y + 42, x + w - 14, y + 66)) {
                try {
                    ConfigManager.saveLocal(configName.trim(), settings);
                    configStatus = "Конфиг сохранён: " + configName.trim(); configStatusColor = 0xFF7BE38A;
                } catch (Exception e) { configStatus = "Ошибка сохранения: " + e.getMessage(); configStatusColor = 0xFFE86A6A; }
                return true;
            }
            List<String> locals = ConfigManager.listLocal();
            int ly = y + 76, shown = 0;
            for (String name : locals) {
                if (shown >= 4) break;
                if (in(mx, my, x + w - 210, ly + 2, x + w - 150, ly + 18)) {
                    try {
                        settings = ConfigManager.loadLocal(name);
                        PerryVisualsClient.settings = settings; settings.save();
                        configStatus = "Конфиг загружен: " + name; configStatusColor = 0xFF7BE38A;
                    } catch (Exception e) { configStatus = "Не удалось загрузить конфиг"; configStatusColor = 0xFFE86A6A; }
                    return true;
                }
                if (in(mx, my, x + w - 146, ly + 2, x + w - 92, ly + 18)) {
                    try {
                        ConfigManager.saveLocal(name, settings);
                        configStatus = "Конфиг перезаписан: " + name; configStatusColor = 0xFF7BE38A;
                    } catch (Exception e) { configStatus = "Не удалось перезаписать конфиг"; configStatusColor = 0xFFE86A6A; }
                    return true;
                }
                if (in(mx, my, x + w - 88, ly + 2, x + w - 20, ly + 18)) {
                    try {
                        ConfigManager.deleteLocal(name);
                        configStatus = "Конфиг удалён: " + name; configStatusColor = 0xFFFFD27A;
                    } catch (Exception e) { configStatus = "Не удалось удалить конфиг"; configStatusColor = 0xFFE86A6A; }
                    return true;
                }
                ly += 24; shown++;
            }
            y += 184;
            int bx = x + 80;
            for (int i = 0; i < limits(); i++) {
                int bw = SmoothGui.textWidth(limitLabels()[i]) + 16;
                if (in(mx, my, bx, y + 28, bx + bw, y + 46)) { shareUses = limits()[i]; return true; }
                bx += bw + 6;
            }
            if (in(mx, my, x + 14, y + 58, x + 220, y + 84)) {
                configStatus = "Создаём код..."; configStatusColor = 0xFFFFD27A;
                final int uses = shareUses;
                final Settings snap = GSON.fromJson(GSON.toJson(settings), Settings.class);
                new Thread(() -> {
                    try {
                        ConfigManager.CloudResult r = ConfigManager.createCloudCode(snap, uses);
                        MC.execute(() -> {
                            cloudCodeInput = r.code;
                            configStatus = "Код: " + r.code + " • осталось активаций: "
                                + (r.usesLeft < 0 ? "безлимит" : r.usesLeft);
                            configStatusColor = 0xFF7BE38A;
                        });
                    } catch (Exception e) {
                        MC.execute(() -> { configStatus = "Ошибка создания кода: " + e.getMessage(); configStatusColor = 0xFFE86A6A; });
                    }
                }, "perry-config-upload").start();
                return true;
            }
            y += 140;
            codeFocused = in(mx, my, x + 14, y + 48, x + 170, y + 72);
            if (in(mx, my, x + 180, y + 48, x + 310, y + 72)) {
                final String code = cloudCodeInput.trim();
                if (!code.matches("\\d{6}")) {
                    configStatus = "Код должен содержать ровно 6 цифр."; configStatusColor = 0xFFE86A6A;
                    return true;
                }
                configStatus = "Проверяем код..."; configStatusColor = 0xFFFFD27A;
                new Thread(() -> {
                    try {
                        ConfigManager.CloudResult r = ConfigManager.applyCloudCode(code);
                        MC.execute(() -> {
                            if ("LIMIT".equals(r.message)) {
                                configStatus = "Лимит активаций этого кода исчерпан!"; configStatusColor = 0xFFE86A6A;
                            } else {
                                configStatus = "Конфиг применён! Осталось активаций: "
                                    + (r.usesLeft < 0 ? "безлимит" : r.usesLeft);
                                configStatusColor = 0xFF7BE38A;
                            }
                        });
                    } catch (Exception e) {
                        MC.execute(() -> {
                            configStatus = "Код не найден или срок действия истёк.";
                            configStatusColor = 0xFFE86A6A;
                        });
                    }
                }, "perry-config-apply").start();
                return true;
            }
            if (in(mx, my, x + 318, y + 48, x + 430, y + 72)) {
                try {
                    MC.keyboard.setClipboard(cloudCodeInput.trim());
                    configStatus = "Код скопирован!"; configStatusColor = 0xFF7BE38A;
                } catch (Exception e) { configStatus = "Не удалось скопировать код."; configStatusColor = 0xFFE86A6A; }
                return true;
            }
            return false;
        }
        private static int[] limits() { return new int[]{1, 2, 5, 10, -1}; }
        private static String[] limitLabels() { return new String[]{"1 раз", "2 раза", "5 раз", "10 раз", "Безлимит"}; }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
            if (button != 0) return super.mouseDragged(mouseX, mouseY, button, dx, dy);
            if (draggingHud != null) {
                int nx = (int) (mouseX - dragOffX), ny = (int) (mouseY - dragOffY);
                switch (draggingHud) {
                    case "Watermark": settings.hudWatermarkX = nx; settings.hudWatermarkY = ny; break;
                    case "Keystrokes": settings.hudKeystrokesX = nx; settings.hudKeystrokesY = ny; break;
                    case "Potion HUD": settings.hudPotionX = nx; settings.hudPotionY = ny; break;
                    case "Coordinates": settings.hudCoordsX = nx; settings.hudCoordsY = ny; break;
                    case "Armor HUD": settings.hudArmorX = nx; settings.hudArmorY = ny; break;
                    case "Target HUD": settings.hudTargetX = nx; settings.hudTargetY = ny; break;
                }
                settings.save();
                return true;
            }
            double mx = mouseX, my = mouseY;
            int l = left(), t = top(), w = panelW(), h = panelH(), contentTop = t + 86, contentBottom = t + h - 16;
            if (!in(mx, my, l + 16, contentTop, l + w - 16, contentBottom)) return super.mouseDragged(mouseX, mouseY, button, dx, dy);
            if (tab == 3 && search.isEmpty()) return false;
            int y = contentTop - (int) scroll, contentW = contentW();
            for (Module m : filteredModules()) {
                boolean isExpanded = m.name.equals(expanded);
                int cardH = 46 + (isExpanded ? 18 + m.opts.size() * 30 + 42 : 0);
                if (isExpanded && in(mx, my, l + 16, y, l + 16 + contentW, y + cardH)) {
                    int sy = y + 62;
                    for (Opt opt : m.opts) {
                        int sliderX = l + 30, sliderY = sy + 17, sliderW = contentW - 176;
                        if (my >= sliderY - 8 && my <= sliderY + 14 && mx >= sliderX - 10 && mx <= sliderX + sliderW + 10) {
                            float tval = MathHelper.clamp((float) (mx - sliderX) / (float) sliderW, 0f, 1f);
                            setOpt(opt.key, opt.min + tval * (opt.max - opt.min));
                            return true;
                        }
                        sy += 30;
                    }
                }
                y += cardH + 10;
            }
            return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        }
        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            if (draggingHud != null) { draggingHud = null; return true; }
            return super.mouseReleased(mouseX, mouseY, button);
        }
        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
            int t = top(), h = panelH(), contentTop = t + 86, contentBottom = t + h - 16;
            int view = contentBottom - contentTop;
            if (contentHeight > view) {
                targetScroll = MathHelper.clamp(targetScroll - (float) (verticalAmount * 26), 0, Math.max(0, contentHeight - view));
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        @Override
        public boolean charTyped(char chr, int modifiers) {
            if (searchFocused && !Character.isISOControl(chr) && search.length() < 40) {
                search += chr; targetScroll = 0; scroll = 0; return true;
            }
            if (configNameFocused && (Character.isLetterOrDigit(chr) || chr == '_' || chr == '-' || chr == ' ') && configName.length() < 24) {
                configName += chr; return true;
            }
            if (codeFocused && Character.isDigit(chr) && cloudCodeInput.length() < 6) {
                cloudCodeInput += chr; return true;
            }
            return super.charTyped(chr, modifiers);
        }
        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (bindingModule != null) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) { bindingModule = null; return true; }
                if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                    setBind(bindingModule, 0); bindingModule = null; return true;
                }
                setBind(bindingModule, keyCode); bindingModule = null; return true;
            }
            if (searchFocused) {
                if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                    search = search.substring(0, search.length() - 1); targetScroll = 0; scroll = 0; return true;
                }
                if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) { searchFocused = false; return true; }
            }
            if (configNameFocused) {
                if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !configName.isEmpty()) {
                    configName = configName.substring(0, configName.length() - 1); return true;
                }
                if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) { configNameFocused = false; return true; }
            }
            if (codeFocused) {
                if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !cloudCodeInput.isEmpty()) {
                    cloudCodeInput = cloudCodeInput.substring(0, cloudCodeInput.length() - 1); return true;
                }
                if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) { codeFocused = false; return true; }
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
                closing = true;
                openedAt = System.currentTimeMillis() - 220L;
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        @Override
        public boolean shouldPause() { return false; }
    }
    static class Bubble { float x, y, r, a, speed; Bubble(float x, float y, float r, float a, float speed) {
        this.x = x; this.y = y; this.r = r; this.a = a; this.speed = speed; } }
}

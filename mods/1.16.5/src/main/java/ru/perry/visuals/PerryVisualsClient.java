package ru.perry.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.LiteralText;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** PERRY Visuals - black & gold visual client with smooth ClickGUI and working modules. */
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
    static final String[] HIT_PARTICLE_NAMES = {"Звёздочки", "Сердечки", "Молнии", "Золотые искры", "Криты"};
    static final String[] JUMP_CIRCLE_NAMES = {"Обычное кольцо", "Двойная волна", "Пульсирующий"};
    static final String[] HUD_NAMES = {"Watermark", "Keystrokes", "Potion HUD", "Coordinates", "Armor HUD", "Target HUD"};

    static final List<Ring> RINGS = new ArrayList<Ring>();
    static final List<TrailPoint> TRAIL = new ArrayList<TrailPoint>();
    static KeyBinding guiKey;
    static boolean wasOnGround = true;
    static int fastExpCooldown = 0;
    static double originalGamma = -1;
    static String lastServerAddress = null;
    static long reconnectAt = 0;
    static LivingEntity lastTarget = null;
    static long lastTargetAt = 0;
    static double lastTrailX, lastTrailY, lastTrailZ;
    static long lastTrailAt = 0;
    static boolean hasTrailPoint = false;
    static final Set<String> BOUND_HELD = new HashSet<String>();
    static int fpsValue = 0, fpsFrames = 0;
    static long fpsWindowStart = 0;

    @Override
    public void onInitializeClient() {
        settings = Settings.load();
        SmoothGui.init();
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.perryvisuals.clickgui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.perryvisuals"
        ));
        ClientTickEvents.END_CLIENT_TICK.register(PerryVisualsClient::onTick);
        HudRenderCallback.EVENT.register((matrices, tickDelta) -> renderHud(matrices));
        WorldRenderEvents.AFTER_ENTITIES.register(PerryVisualsClient::renderWorld);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (settings != null && entity != null) {
                if (settings.hitParticles) spawnHitParticles(world, entity);
                if (entity instanceof LivingEntity) {
                    lastTarget = (LivingEntity) entity;
                    lastTargetAt = System.currentTimeMillis();
                }
            }
            return ActionResult.PASS;
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            lastServerAddress = currentServerAddress(client);
            reconnectAt = 0;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            String addr = currentServerAddress(client);
            if (addr != null && !addr.isEmpty()) lastServerAddress = addr;
            if (settings != null && settings.autoReconnect && lastServerAddress != null && !lastServerAddress.isEmpty()) {
                reconnectAt = System.currentTimeMillis() + 2500L;
            }
        });
    }

    private static String currentServerAddress(MinecraftClient client) {
        if (client == null) return null;
        try {
            ServerInfo info = client.getCurrentServerEntry();
            if (info != null && info.address != null) return info.address;
        } catch (Throwable ignored) {}
        return null;
    }

    private static void reconnect() {
        reconnectAt = 0;
        if (lastServerAddress == null || lastServerAddress.isEmpty()) return;
        try {
            MC.openScreen(new ConnectScreen(new PerryTitleScreen(), MC,
                new ServerInfo("PERRY Reconnect", lastServerAddress, false)));
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    static void onTick(MinecraftClient client) {
        if (settings == null || client == null) return;
        long now = System.currentTimeMillis();
        if (reconnectAt > 0 && now >= reconnectAt && client.world == null && client.currentScreen == null) reconnect();
        if (guiKey != null) {
            while (guiKey.wasPressed()) client.openScreen(new PerryClickGui());
        }

        for (Module m : modules()) {
            int key = getBind(m.name);
            if (key > 0) checkBind(client, key, m.name);
        }

        if (client.options != null) {
            if (settings.fullBright) {
                if (originalGamma < 0) originalGamma = client.options.gamma;
                client.options.gamma = 16.0;
            } else if (originalGamma >= 0) {
                client.options.gamma = originalGamma;
                originalGamma = -1;
            }
            if (settings.autoSprint && client.player != null && client.currentScreen == null
                && client.player.input != null && client.player.input.hasForwardMovement()
                && !client.player.isSneaking()) {
                client.player.setSprinting(true);
            }
        }
        tickJumpCircles(client);
        tickTrail(client);
        tickFastExp(client);
        if (lastTarget != null && (now - lastTargetAt > 3500 || !lastTarget.isAlive())) lastTarget = null;
    }

    private static void checkBind(MinecraftClient client, int key, String module) {
        if (key > 0 && client.getWindow() != null && InputUtil.isKeyPressed(client.getWindow().getHandle(), key)) {
            if (!BOUND_HELD.contains(module + ":" + key)) {
                BOUND_HELD.add(module + ":" + key);
                setOn(module, !getOn(module));
            }
        } else {
            BOUND_HELD.removeIf(s -> s.startsWith(module + ":"));
        }
    }

    static void spawnHitParticles(net.minecraft.world.World world, Entity target) {
        if (!(world instanceof ClientWorld) || target == null || settings == null) return;
        ClientWorld worldClient = (ClientWorld) world;
        int count = Math.max(4, (int) (14 * MathHelper.clamp(settings.particleIntensity, 0.2f, 3.0f)));
        int mode = MathHelper.clamp(settings.hitParticleMode, 0, 4);
        ParticleEffect p;
        switch (mode) {
            case 1: p = ParticleTypes.HEART; break;
            case 2: p = ParticleTypes.END_ROD; break;
            case 3: p = ParticleTypes.FIREWORK; break;
            case 4: p = ParticleTypes.ENCHANTED_HIT; break;
            default: p = ParticleTypes.FIREWORK; break;
        }
        for (int i = 0; i < count; i++) {
            double ox = (Math.random() - 0.5) * 0.7;
            double oy = target.getHeight() * (0.15 + Math.random() * 0.85);
            double oz = (Math.random() - 0.5) * 0.7;
            double vx = (Math.random() - 0.5) * 0.36;
            double vy = 0.08 + Math.random() * 0.32;
            double vz = (Math.random() - 0.5) * 0.36;
            worldClient.addParticle(p, target.getX() + ox, target.getY() + oy, target.getZ() + oz, vx, vy, vz);
            // Golden / custom coloured physical dust added to the main particle effect.
            if (mode == 3 || mode == 0 || mode == 4) {
                worldClient.addParticle(new DustParticleEffect(cr(settings.particleColor), cg(settings.particleColor),
                    cb(settings.particleColor), mode == 3 ? 1.55f : 1.0f),
                    target.getX() + ox, target.getY() + oy, target.getZ() + oz,
                    vx * 0.85, vy * 0.65 - 0.06, vz * 0.85);
            }
        }
    }

    static void tickJumpCircles(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            wasOnGround = true;
            RINGS.clear();
            return;
        }
        boolean onGround = client.player.isOnGround();
        if (settings.jumpCircles && wasOnGround && !onGround && client.player.getVelocity().y > 0.05) {
            RINGS.add(new Ring(client.player.getX(), client.player.getY() + 0.06, client.player.getZ(),
                0.28f, 1f, settings.jumpCircleMode, settings.jumpCircleSize));
        }
        wasOnGround = onGround;
        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext();) {
            Ring r = it.next();
            r.age++;
            r.radius += 0.055f * MathHelper.clamp(settings.jumpCircleSpeed, 0.2f, 3f) * 5f;
            r.alpha -= 0.023f;
            if (r.alpha <= 0f || r.radius > 3.7f * Math.max(0.4f, r.size)) it.remove();
        }
        if (!settings.jumpCircles && RINGS.isEmpty()) return;
    }

    static void tickTrail(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            TRAIL.clear();
            hasTrailPoint = false;
            return;
        }
        long now = System.currentTimeMillis();
        if (settings.trails) {
            double px = client.player.getX(), py = client.player.getY() + 0.25, pz = client.player.getZ();
            double dx = px - lastTrailX, dy = py - lastTrailY, dz = pz - lastTrailZ;
            long interval = (long) Math.max(12, 55 / Math.max(0.2f, settings.trailSpeed));
            if (!hasTrailPoint || (dx * dx + dy * dy + dz * dz > 0.008 && now - lastTrailAt >= interval)) {
                TRAIL.add(new TrailPoint(px, py, pz, 1f, now));
                lastTrailX = px; lastTrailY = py; lastTrailZ = pz;
                lastTrailAt = now;
                hasTrailPoint = true;
            }
        } else {
            hasTrailPoint = false;
        }
        float fade = 0.012f * MathHelper.clamp(settings.trailSpeed, 0.2f, 3f);
        for (Iterator<TrailPoint> it = TRAIL.iterator(); it.hasNext();) {
            TrailPoint tp = it.next();
            tp.alpha -= fade;
            if (tp.alpha <= 0f) it.remove();
        }
        int maxLen = Math.max(6, Math.round(settings.trailLength));
        while (TRAIL.size() > maxLen) TRAIL.remove(0);
    }

    static void tickFastExp(MinecraftClient client) {
        if (fastExpCooldown > 0) fastExpCooldown--;
        if (!settings.fastExp || client.player == null || client.interactionManager == null) return;
        if (client.currentScreen != null || !client.options.keyUse.isPressed()) return;
        boolean main = client.player.getMainHandStack().getItem() == Items.EXPERIENCE_BOTTLE;
        boolean off = client.player.getOffHandStack().getItem() == Items.EXPERIENCE_BOTTLE;
        if ((!main && !off) || fastExpCooldown > 0) return;
        client.interactionManager.interactItem(client.player, client.world, main ? Hand.MAIN_HAND : Hand.OFF_HAND);
        fastExpCooldown = Math.max(1, Math.round(settings.fastExpDelay));
    }

    private static float cr(int col) { return ((col >> 16) & 255) / 255f; }
    private static float cg(int col) { return ((col >> 8) & 255) / 255f; }
    private static float cb(int col) { return (col & 255) / 255f; }
    private static int mixColor(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int r = (int) (ar + (br - ar) * t), g = (int) (ag + (bg - ag) * t), bl = (int) (ab + (bb - ab) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static void line(VertexConsumer v, Matrix4f e,
                             double x1, double y1, double z1, double x2, double y2, double z2,
                             int col, float alpha) {
        float r = cr(col), g = cg(col), b = cb(col);
        v.vertex(e, (float) x1, (float) y1, (float) z1).color(r, g, b, alpha).next();
        v.vertex(e, (float) x2, (float) y2, (float) z2).color(r, g, b, alpha).next();
    }

    private static void drawRing(VertexConsumer v, Matrix4f e, double cx, double cy, double cz,
                                 double rad, int col, float alpha, int seg) {
        float r = cr(col), g = cg(col), b = cb(col);
        for (int i = 0; i < seg; i++) {
            double a1 = Math.PI * 2 * i / seg;
            double a2 = Math.PI * 2 * (i + 1) / seg;
            v.vertex(e, (float) (cx + Math.cos(a1) * rad), (float) cy, (float) (cz + Math.sin(a1) * rad))
                .color(r, g, b, alpha).next();
            v.vertex(e, (float) (cx + Math.cos(a2) * rad), (float) cy, (float) (cz + Math.sin(a2) * rad))
                .color(r, g, b, alpha).next();
        }
    }

    /** Real 3D world geometry: jump rings, china hat, ribbon trail and hitbox frames. */
    static void renderWorld(WorldRenderContext context) {
        if (settings == null || MC.player == null || context == null) return;
        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        Camera camera = context.camera();
        if (matrices == null || consumers == null || camera == null) return;
        Vec3d cam = camera.getPos();
        VertexConsumer line = consumers.getBuffer(RenderLayer.getLines());
        Matrix4f e = matrices.peek().getModel();

        if (settings.chinaHat) {
            double px = MC.player.getX() - cam.x;
            double py = MC.player.getY() + MC.player.getHeight() + 0.12 - cam.y;
            double pz = MC.player.getZ() - cam.z;
            float r = Math.max(0.15f, 0.62f * settings.hatSize);
            float peak = Math.max(0.12f, 0.46f * settings.hatSize);
            int baseCol = settings.hatColor;
            int midCol = mixColor(baseCol, 0xFFFFF2C0, 0.35f);
            int topCol = mixColor(baseCol, 0xFFFFFFFF, 0.7f);
            int seg = 28;
            // base brim
            drawRing(line, e, px, py, pz, r, baseCol, 0.95f, seg);
            // middle ring of the cone
            double midY = py + peak * 0.46;
            drawRing(line, e, px, midY, pz, r * 0.52, midCol, 0.85f, seg);
            // meridian lines (real 3D cone volume)
            for (int i = 0; i < seg; i += 2) {
                double a = Math.PI * 2 * i / seg;
                double x1 = px + Math.cos(a) * r, z1 = pz + Math.sin(a) * r;
                double xm = px + Math.cos(a) * r * 0.52, zm = pz + Math.sin(a) * r * 0.52;
                Line3D(line, e, x1, py, z1, xm, midY, zm, baseCol, midCol, 0.9f);
                Line3D(line, e, xm, midY, zm, px, py + peak, pz, midCol, topCol, 0.85f);
            }
            // apex small cap ring
            drawRing(line, e, px, py + peak, pz, 0.025, topCol, 0.9f, 8);
        }

        if (settings.jumpCircles && !RINGS.isEmpty()) {
            int col = settings.jumpCircleColor;
            for (Ring ring : RINGS) {
                float a = MathHelper.clamp(ring.alpha, 0f, 1f);
                if (a <= 0f) continue;
                if (ring.mode == 1) {
                    drawRing(line, e, ring.x - cam.x, ring.y - cam.y, ring.z - cam.z, ring.radius, col, a, 32);
                    drawRing(line, e, ring.x - cam.x, ring.y - cam.y + 0.03, ring.z - cam.z, ring.radius * 0.58, col, a * 0.72f, 32);
                } else if (ring.mode == 2) {
                    float pulse = 0.5f + 0.5f * (float) Math.sin(ring.age * 0.5f);
                    drawRing(line, e, ring.x - cam.x, ring.y - cam.y, ring.z - cam.z, ring.radius, col, a, 32);
                    drawRing(line, e, ring.x - cam.x, ring.y - cam.y + 0.025, ring.z - cam.z,
                        ring.radius * (0.48 + 0.22 * pulse), mixColor(col, 0xFFFFFF, 0.35f), a * (0.45f + 0.4f * pulse), 24);
                    drawRing(line, e, ring.x - cam.x, ring.y - cam.y + 0.05, ring.z - cam.z,
                        ring.radius * (0.72 - 0.16 * pulse), col, a * 0.42f, 24);
                } else {
                    drawRing(line, e, ring.x - cam.x, ring.y - cam.y, ring.z - cam.z, ring.radius, col, a, 32);
                }
            }
        }

        if (settings.trails && TRAIL.size() > 1) {
            int col = settings.trailColor;
            int hi = mixColor(col, 0xFFFFFFFF, 0.45f);
            for (int i = 1; i < TRAIL.size(); i++) {
                TrailPoint a = TRAIL.get(i - 1), b = TRAIL.get(i);
                float aa = MathHelper.clamp(a.alpha, 0f, 1f), ba = MathHelper.clamp(b.alpha, 0f, 1f);
                if (aa <= 0f && ba <= 0f) continue;
                double ax = a.x - cam.x, az = a.z - cam.z, bx = b.x - cam.x, bz = b.z - cam.z;
                // 3-strand vertical ribbon with cross links (reads as a glowing 3D ribbon).
                Line3D(line, e, ax, a.y + 0.16 - cam.y, az, bx, b.y + 0.16 - cam.y, bz, hi, hi, aa);
                Line3D(line, e, ax, a.y - cam.y, az, bx, b.y - cam.y, bz, col, col, aa * 0.9f);
                Line3D(line, e, ax, a.y - 0.16 - cam.y, az, bx, b.y - 0.16 - cam.y, bz, hi, hi, ba);
                Line3D(line, e, ax, a.y + 0.16 - cam.y, az, ax, a.y - 0.16 - cam.y, az, col, col, aa * 0.55f);
                if (i == TRAIL.size() - 1) {
                    Line3D(line, e, bx, b.y + 0.16 - cam.y, bz, bx, b.y - 0.16 - cam.y, bz, col, col, ba * 0.55f);
                }
            }
        }

        if (settings.customHitboxes && MC.world != null) {
            int col = settings.hitboxColor;
            float pad = Math.max(0f, (settings.hitboxScale - 1f) * 0.25f);
            for (Entity ent : MC.world.getEntities()) {
                if (ent == MC.player || ent.distanceTo(MC.player) > 28f) continue;
                Box b = ent.getBoundingBox().expand(pad);
                float x1 = (float) (b.minX - cam.x), y1 = (float) (b.minY - cam.y), z1 = (float) (b.minZ - cam.z);
                float x2 = (float) (b.maxX - cam.x), y2 = (float) (b.maxY - cam.y), z2 = (float) (b.maxZ - cam.z);
                drawWire(line, e, x1, y1, z1, x2, y2, z2, col, 0.82f);
                // corner accents make the 3D frame stand out in dark scenes
                float c = Math.min(0.18f, (x2 - x1) * 0.25f);
                Line3D(line, e, x1, y1, z1, x1 + c, y1, z1, mixColor(col, 0xFFFFFF, 0.4f), col, 0.9f);
                Line3D(line, e, x2, y2, z2, x2 - c, y2, z2, mixColor(col, 0xFFFFFF, 0.4f), col, 0.9f);
            }
        }
        if (consumers instanceof VertexConsumerProvider.Immediate) {
            ((VertexConsumerProvider.Immediate) consumers).draw(RenderLayer.getLines());
        }
    }

    private static void Line3D(VertexConsumer v, Matrix4f e,
                               double x1, double y1, double z1, double x2, double y2, double z2,
                               int c1, int c2, float alpha) {
        v.vertex(e, (float) x1, (float) y1, (float) z1).color(cr(c1), cg(c1), cb(c1), alpha).next();
        v.vertex(e, (float) x2, (float) y2, (float) z2).color(cr(c2), cg(c2), cb(c2), alpha).next();
    }

    private static void drawWire(VertexConsumer line, Matrix4f e,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 int col, float a) {
        float r = cr(col), g = cg(col), b = cb(col);
        float[][] c = {{x1,y1,z1},{x2,y1,z1},{x2,y1,z2},{x1,y1,z2},{x1,y2,z1},{x2,y2,z1},{x2,y2,z2},{x1,y2,z2}};
        int[][] edges = {{0,1},{1,2},{2,3},{3,0},{4,5},{5,6},{6,7},{7,4},{0,4},{1,5},{2,6},{3,7}};
        for (int[] edge : edges) {
            float[] p = c[edge[0]], q = c[edge[1]];
            line.vertex(e, p[0], p[1], p[2]).color(r, g, b, a).next();
            line.vertex(e, q[0], q[1], q[2]).color(r, g, b, a).next();
        }
    }

    private static void updateFps() {
        long now = System.currentTimeMillis();
        if (fpsWindowStart == 0) fpsWindowStart = now;
        fpsFrames++;
        if (now - fpsWindowStart >= 500) {
            fpsValue = (int) (fpsFrames * 1000L / (now - fpsWindowStart));
            fpsFrames = 0;
            fpsWindowStart = now;
        }
    }

    static String watermarkText() {
        String nick = MC.getSession() != null ? MC.getSession().getUsername() : "Player";
        return "PERRY Visuals | FPS: " + fpsValue + " | " + nick;
    }

    static int[] hudBox(String name) {
        if (settings == null) return new int[]{0, 0, 0, 0};
        switch (name) {
            case "Watermark": return new int[]{settings.hudWatermarkX, settings.hudWatermarkY,
                Math.max(170, SmoothGui.textWidth(watermarkText()) + 14), 18};
            case "Keystrokes": return new int[]{settings.hudKeystrokesX, settings.hudKeystrokesY, 52, 70};
            case "Potion HUD": return new int[]{settings.hudPotionX, settings.hudPotionY, 130, 48};
            case "Coordinates": return new int[]{settings.hudCoordsX, settings.hudCoordsY, 160, 18};
            case "Armor HUD": return new int[]{settings.hudArmorX, settings.hudArmorY, 80, 18};
            case "Target HUD": return new int[]{settings.hudTargetX, settings.hudTargetY, 156, 70};
            default: return new int[]{0, 0, 0, 0};
        }
    }

    static void renderHud(MatrixStack matrices) {
        if (MC.player == null || settings == null) return;
        updateFps();
        if (settings.watermark) {
            String text = watermarkText();
            int w = SmoothGui.textWidth(text) + 14;
            int x = settings.hudWatermarkX, y = settings.hudWatermarkY;
            SmoothGui.drawRoundBorder(matrices, x, y, x + w, y + 18, 6, 0xF215171E, 0x66FFCA28);
            SmoothGui.drawText(matrices, text, x + 7, y + 1, 0xFFFFCA28);
        }
        if (settings.keystrokes) {
            int x = settings.hudKeystrokesX, y = settings.hudKeystrokesY;
            drawKey(matrices, x + 18, y, 16, 16, "W", MC.options.keyForward.isPressed());
            drawKey(matrices, x, y + 18, 16, 16, "A", MC.options.keyLeft.isPressed());
            drawKey(matrices, x + 18, y + 18, 16, 16, "S", MC.options.keyBack.isPressed());
            drawKey(matrices, x + 36, y + 18, 16, 16, "D", MC.options.keyRight.isPressed());
            drawKey(matrices, x, y + 36, 52, 16, "SPACE", MC.options.keyJump.isPressed());
            drawKey(matrices, x, y + 54, 25, 16, "LMB", MC.options.keyAttack.isPressed());
            drawKey(matrices, x + 27, y + 54, 25, 16, "RMB", MC.options.keyUse.isPressed());
        }
        if (settings.potionHud && !MC.player.getStatusEffects().isEmpty()) {
            int x = settings.hudPotionX, y = settings.hudPotionY, i = 0;
            for (StatusEffectInstance inst : MC.player.getStatusEffects()) {
                String n = inst.getEffectType().getName().getString();
                int sec = inst.getDuration() / 20;
                String line = n + " " + (sec / 60) + ":" + String.format(Locale.ROOT, "%02d", sec % 60);
                SmoothGui.drawRoundBorder(matrices, x, y + i * 19, x + SmoothGui.textWidth(line) + 14, y + i * 19 + 17,
                    5, 0xDD15171E, 0x55FFCA28);
                SmoothGui.drawText(matrices, line, x + 7, y + i * 19 + 1, 0xFFE8D27A);
                if (++i >= 7) break;
            }
        }
        if (settings.coordinatesHud) {
            String c = String.format(Locale.ROOT, "XYZ: %.0f %.0f %.0f",
                MC.player.getX(), MC.player.getY(), MC.player.getZ());
            int x = settings.hudCoordsX, y = settings.hudCoordsY;
            SmoothGui.drawRoundBorder(matrices, x, y, x + SmoothGui.textWidth(c) + 14, y + 18, 6, 0xDD15171E, 0x55FFCA28);
            SmoothGui.drawText(matrices, c, x + 7, y + 1, 0xFFF2F2F2);
        }
        if (settings.armorHud) {
            int ox = 0;
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (EquipmentSlot slot : slots) {
                ItemStack stack = MC.player.getEquippedStack(slot);
                if (!stack.isEmpty()) {
                    SmoothGui.drawRoundBorder(matrices, settings.hudArmorX + ox, settings.hudArmorY,
                        settings.hudArmorX + ox + 18, settings.hudArmorY + 18, 4, 0xCC15171E, 0x55FFCA28);
                    MC.getItemRenderer().renderInGuiWithOverrides(stack, settings.hudArmorX + ox + 1, settings.hudArmorY + 1);
                }
                ox += 20;
            }
        }
        LivingEntity target = null;
        if (MC.crosshairTarget instanceof EntityHitResult) {
            Entity hit = ((EntityHitResult) MC.crosshairTarget).getEntity();
            if (hit instanceof LivingEntity && hit != MC.player) target = (LivingEntity) hit;
        }
        if (target == null && lastTarget != null && lastTarget.isAlive()
            && System.currentTimeMillis() - lastTargetAt < 3500) target = lastTarget;
        if (settings.targetHud && target != null) {
            drawTargetHud(matrices, target);
        }
        if (settings.customCrosshair) {
            int cx = MC.getWindow().getScaledWidth() / 2, cy = MC.getWindow().getScaledHeight() / 2;
            int col = settings.crosshairColor;
            int size = Math.max(3, Math.round(settings.crosshairSize));
            SmoothGui.drawRound(matrices, cx - size, cy - 1, cx - 2, cy + 1, 1, col);
            SmoothGui.drawRound(matrices, cx + 2, cy - 1, cx + size, cy + 1, 1, col);
            SmoothGui.drawRound(matrices, cx - 1, cy - size, cx + 1, cy - 2, 1, col);
            SmoothGui.drawRound(matrices, cx - 1, cy + 2, cx + 1, cy + size, 1, col);
            SmoothGui.drawRound(matrices, cx - 1, cy - 1, cx + 1, cy + 1, 1, 0xFFFFE08A);
        }
    }

    private static void drawTargetHud(MatrixStack matrices, LivingEntity target) {
        String name = target.getName().getString();
        float hp = target.getHealth(), max = Math.max(1f, target.getMaxHealth());
        int armor = target.getArmor();
        int accent = settings.hudColor;
        int w = Math.max(150, Math.max(SmoothGui.textWidth(name), SmoothGui.textWidth("Броня: " + armor)) + 34);
        int x = settings.hudTargetX, y = settings.hudTargetY;
        SmoothGui.drawRoundBorder(matrices, x, y, x + w, y + 70, 8, 0xE615171E, (accent & 0xFFFFFF) | 0x99000000);
        SmoothGui.drawText(matrices, name, x + 8, y + 4, accent);
        SmoothGui.drawText(matrices, String.format(Locale.ROOT, "HP: %.1f / %.1f", hp, max), x + 8, y + 21, 0xFFF2F2F2);
        int barW = w - 16;
        int fill = (int) (barW * MathHelper.clamp(hp / max, 0f, 1f));
        SmoothGui.drawRound(matrices, x + 8, y + 39, x + 8 + barW, y + 44, 2, 0xFF2A2A2A);
        if (fill > 1) SmoothGui.drawRound(matrices, x + 8, y + 39, x + 8 + fill, y + 44, 2, 0xFF7BE38A);
        SmoothGui.drawText(matrices, "Броня: " + armor, x + 8, y + 47, 0xFFBFC6D3);
        int afill = (int) (barW * MathHelper.clamp(armor / 20f, 0f, 1f));
        SmoothGui.drawRound(matrices, x + 8, y + 62, x + 8 + barW, y + 66, 2, 0xFF2A2A2A);
        if (afill > 1) SmoothGui.drawRound(matrices, x + 8, y + 62, x + 8 + afill, y + 66, 2, accent);
    }

    private static void drawKey(MatrixStack matrices, int x, int y, int w, int h, String label, boolean down) {
        int bg = down ? 0xFFFFCA28 : 0xF21B1E27, fg = down ? 0xFF14140F : 0xFFF2F2F2;
        SmoothGui.drawRoundBorder(matrices, x, y, x + w, y + h, 4, bg, down ? 0xFFFFE08A : 0xFF3A3F4C);
        SmoothGui.drawText(matrices, label, x + (w - SmoothGui.textWidth(label)) / 2, y + (h - 16) / 2 + 1, fg);
    }

    public static void fillRound(MatrixStack matrices, int x1, int y1, int x2, int y2, int r, int color) {
        SmoothGui.drawRound(matrices, x1, y1, x2, y2, r, color);
    }
    public static void fillRoundBorder(MatrixStack matrices, int x1, int y1, int x2, int y2, int r, int fill, int border) {
        SmoothGui.drawRoundBorder(matrices, x1, y1, x2, y2, r, fill, border);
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
        public int trailColor = 0xFFFFCA28, hitboxColor = 0xFFFFCA28, crosshairColor = 0xFFFFCA28, hudColor = 0xFFFFCA28;
        public int keyHitParticles = 0, keyJumpCircles = 0, keyFullBright = 0, keyAutoSprint = 0;
        public Map<String, Integer> moduleBinds = new HashMap<String, Integer>();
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
                        if (s.moduleBinds == null) s.moduleBinds = new HashMap<String, Integer>();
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
        double x, y, z; float radius, alpha, size; int mode, age;
        Ring(double x, double y, double z, float r, float a, int mode, float size) {
            this.x = x; this.y = y; this.z = z; this.radius = r; this.alpha = a; this.mode = mode; this.size = size;
        }
    }
    static class TrailPoint {
        double x, y, z; float alpha; long at;
        TrailPoint(double x, double y, double z, float a, long at) { this.x = x; this.y = y; this.z = z; this.alpha = a; this.at = at; }
    }

    static final List<Module> MODULES = createModules();
    static List<Module> modules() { return MODULES; }
    static List<Module> createModules() {
        List<Module> list = new ArrayList<Module>();
        list.add(new Module("Visuals", "Hit Particles", "Частицы при ударе по сущности")
            .opt(new Opt("hitParticleMode", "Тип", 0, 4, 1))
            .opt(new Opt("particleIntensity", "Интенсивность", 0.2f, 3.0f, 0))
            .opt(new Opt("particleColor", "Цвет", 0, 7, 2)));
        list.add(new Module("Visuals", "Jump Circles", "3D-кольца при прыжке с земли")
            .opt(new Opt("jumpCircleMode", "Стиль", 0, 2, 1))
            .opt(new Opt("jumpCircleSize", "Размер", 0.5f, 2.5f, 0))
            .opt(new Opt("jumpCircleSpeed", "Скорость", 0.2f, 3.0f, 0))
            .opt(new Opt("jumpCircleColor", "Цвет", 0, 7, 2)));
        list.add(new Module("Visuals", "China Hat", "3D-шляпа над игроком в мире")
            .opt(new Opt("hatSize", "Размер", 0.4f, 1.6f, 0))
            .opt(new Opt("hatColor", "Цвет", 0, 7, 2)));
        list.add(new Module("Visuals", "Trails", "3D-лента за игроком при движении")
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
        list.add(new Module("HUD", "Target HUD", "Цель: имя, HP, броня и полосы")
            .opt(new Opt("hudColor", "Цвет акцента", 0, 7, 2)));
        list.add(new Module("HUD", "Potion HUD", "Активные эффекты с таймером"));
        list.add(new Module("HUD", "Keystrokes", "Нажатия клавиш движения"));
        list.add(new Module("HUD", "Watermark", "Водяной знак PERRY Visuals и FPS"));
        list.add(new Module("HUD", "Armor HUD", "Иконки брони"));
        list.add(new Module("HUD", "Coordinates HUD", "Координаты XYZ"));
        list.add(new Module("Utilities", "Auto Sprint", "Автоматический бег при движении вперёд"));
        list.add(new Module("Utilities", "Fast EXP", "Быстрое метание бутылок опыта (безопасные тики)")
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
        if (settings.moduleBinds != null) {
            Integer v = settings.moduleBinds.get(name);
            if (v != null) return v;
        }
        switch (name) {
            case "Hit Particles": return settings.keyHitParticles;
            case "Jump Circles": return settings.keyJumpCircles;
            case "Full Bright": return settings.keyFullBright;
            case "Auto Sprint": return settings.keyAutoSprint;
            default: return 0;
        }
    }
    static void setBind(String name, int key) {
        if (settings.moduleBinds == null) settings.moduleBinds = new HashMap<String, Integer>();
        settings.moduleBinds.put(name, key);
        switch (name) {
            case "Hit Particles": settings.keyHitParticles = key; break;
            case "Jump Circles": settings.keyJumpCircles = key; break;
            case "Full Bright": settings.keyFullBright = key; break;
            case "Auto Sprint": settings.keyAutoSprint = key; break;
            default: break;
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
            case "hudColor": return colorIdx(settings.hudColor);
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
            case "hudColor": settings.hudColor = COLORS[colorIdx(v)]; break;
            default: return;
        }
        settings.save();
    }
    static int colorIdx(float v) { return Math.max(0, Math.min(COLORS.length - 1, Math.round(v))); }
    static String modeName(String key, int value) {
        if ("hitParticleMode".equals(key)) return HIT_PARTICLE_NAMES[MathHelper.clamp(value, 0, HIT_PARTICLE_NAMES.length - 1)];
        if ("jumpCircleMode".equals(key)) return JUMP_CIRCLE_NAMES[MathHelper.clamp(value, 0, JUMP_CIRCLE_NAMES.length - 1)];
        return String.valueOf(value);
    }
    static String keyName(int key) {
        if (key <= 0) return "НЕТ";
        String n = GLFW.glfwGetKeyName(key, 0);
        if (n != null && !n.trim().isEmpty()) return n.toUpperCase(Locale.ROOT);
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
        private final int[] tabXs = new int[4];
        private final int[] tabWs = new int[4];
        private String search = "";
        private boolean searchFocused = false;
        private float scroll = 0f, targetScroll = 0f, scrollVel = 0f;
        private int contentHeight = 0;
        private String expanded = null;
        private String bindingModule = null;
        private final Map<String, Float> toggleAnim = new HashMap<String, Float>();
        private final long openedAt = System.currentTimeMillis();
        private long closingAt = 0;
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
            this(0);
        }

        PerryClickGui(int initialTab) {
            super(new LiteralText("PERRY Visuals"));
            if (initialTab < 0) initialTab = 0;
            if (initialTab >= tabs.length) initialTab = tabs.length - 1;
            this.tab = initialTab;
            this.tabAnim = initialTab;
            Random rnd = new Random();
            for (int i = 0; i < 22; i++) {
                bubbles.add(new Bubble(rnd.nextFloat(), rnd.nextFloat(), 8 + rnd.nextFloat() * 18,
                    0.08f + rnd.nextFloat() * 0.20f, 0.08f + rnd.nextFloat() * 0.20f));
            }
        }
        private int panelW() { return Math.min(580, this.width - 30); }
        private int panelH() { return Math.min(400, this.height - 30); }
        private int left() { return (this.width - panelW()) / 2; }
        private int top() { return (this.height - panelH()) / 2; }
        private int contentW() { return panelW() - 34; }
        private float openProgress() {
            long now = System.currentTimeMillis();
            float t = closing ? 1f - (now - closingAt) / 180f : (now - openedAt) / 220f;
            t = MathHelper.clamp(t, 0f, 1f);
            return (float) (1 - Math.pow(1 - t, 3)); // cubic ease-out
        }
        private void closeGui() {
            if (!closing) { closing = true; closingAt = System.currentTimeMillis(); }
        }

        @Override
        public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
            float p = openProgress();
            if (closing && p <= 0.001f) {
                MC.execute(() -> MC.openScreen(null));
                return;
            }
            float scale = 0.85f + 0.15f * p;
            int l = left(), t = top(), w = panelW(), h = panelH();
            int view = (t + h - 16) - (t + 86);
            float maxScroll = Math.max(0f, contentHeight - view);
            scrollVel += (targetScroll - scroll) * 0.18f;
            scrollVel *= 0.74f;
            scroll += scrollVel;
            if (scroll < 0f) { scroll = 0f; scrollVel = 0f; }
            if (scroll > maxScroll) { scroll = maxScroll; scrollVel = 0f; }
            tabAnim += (tab - tabAnim) * 0.28f;

            SmoothGui.fillRect(matrices, 0, 0, this.width, this.height, ((int) (150 * p) << 24) | 0x090A0D);
            matrices.push();
            matrices.translate(l + w / 2f, t + h / 2f, 0);
            matrices.scale(scale, scale, 1);
            matrices.translate(-(l + w / 2f), -(t + h / 2f), 0);
            float time = (System.currentTimeMillis() - openedAt) / 1000f;
            for (Bubble b : bubbles) {
                float by = (b.y - time * b.speed) % 1f; if (by < 0) by += 1f;
                float bx = b.x + (float) Math.sin(time * 0.6 + b.y * 10) * 0.015f;
                int px = l + (int) (bx * w), py = t + (int) (by * h);
                SmoothGui.drawRound(matrices, px - (int) b.r, py - (int) b.r, px + (int) b.r, py + (int) b.r,
                    (int) b.r, ((int) (22 * p) << 24) | 0xFFFFCA28);
            }
            int panelAlpha = (int) (240 * p);
            SmoothGui.drawRoundBorder(matrices, l, t, l + w, t + h, 16,
                (panelAlpha << 24) | 0x15171E, ((int) (180 * p) << 24) | 0xFFCA28);
            SmoothGui.drawRound(matrices, l + 1, t + 1, l + w - 1, t + 5, 4, ((int) (255 * p) << 24) | 0xFFCA28);
            SmoothGui.drawText(matrices, "PERRY VISUALS", l + 18, t + 11, 0xFFFFCA28);
            SmoothGui.drawText(matrices, "Чёрно-золотой клиент • ПКМ по модулю — настройки", l + 18, t + 29, 0xFF9AA0AA);

            int sx = l + w - 210, sy = t + 11, sw = 190, sh = 24;
            SmoothGui.drawRoundBorder(matrices, sx, sy, sx + sw, sy + sh, 9,
                searchFocused ? 0xFF1F232D : 0xFF12141A, searchFocused ? 0xFFFFCA28 : 0xFF3A3F4C);
            String stext = search.isEmpty() && !searchFocused ? "Поиск модулей..."
                : search + (searchFocused && ((System.currentTimeMillis() / 500) % 2 == 0) ? "|" : "");
            SmoothGui.drawText(matrices, stext, sx + 9, sy + 3, search.isEmpty() && !searchFocused ? 0xFF777D8A : 0xFFF2F2F2);

            int tabsY = t + 52, tx = l + 16;
            for (int i = 0; i < tabs.length; i++) {
                int tw = SmoothGui.textWidth(tabs[i]) + 22;
                tabXs[i] = tx; tabWs[i] = tw;
                boolean active = i == tab;
                SmoothGui.drawRoundBorder(matrices, tx, tabsY, tx + tw, tabsY + 24, 9,
                    active ? 0xFFFFCA28 : 0xFF232733, active ? 0xFFFFE08A : 0xFF343944);
                SmoothGui.drawText(matrices, tabs[i], tx + 11, tabsY + 3, active ? 0xFF14140F : 0xFFD5D7DD);
                tx += tw + 8;
            }
            int lo = MathHelper.clamp((int) Math.floor(tabAnim), 0, tabs.length - 1);
            int hi = Math.min(tabs.length - 1, lo + 1);
            float frac = MathHelper.clamp(tabAnim - lo, 0f, 1f);
            float indX = tabXs[lo] + (tabXs[hi] - tabXs[lo]) * frac;
            float indW = tabWs[lo] + (tabWs[hi] - tabWs[lo]) * frac;
            SmoothGui.drawRound(matrices, (int) indX + 6, tabsY + 25, (int) (indX + indW) - 6, tabsY + 28, 2, 0xFFFFCA28);

            int contentTop = t + 86, contentBottom = t + h - 16, contentW = contentW();
            SmoothGui.enableScissor(l + 10, contentTop - 2, l + w - 10, contentBottom);
            if (!search.isEmpty() || tab < 3) renderModules(matrices, mouseX, mouseY, l, contentTop, contentBottom, contentW);
            else renderConfigs(matrices, mouseX, mouseY, l, contentTop, contentBottom, contentW);
            SmoothGui.disableScissor();
            int viewH = contentBottom - contentTop;
            if (contentHeight > viewH) {
                int barH = Math.max(26, (int) (viewH * (viewH / (float) contentHeight)));
                int maxSc = Math.max(1, contentHeight - viewH);
                int barY = contentTop + (int) ((viewH - barH) * (scroll / maxSc));
                SmoothGui.drawRound(matrices, l + w - 10, contentTop, l + w - 6, contentBottom, 2, 0xFF1A1D25);
                SmoothGui.drawRound(matrices, l + w - 10, barY, l + w - 6, barY + barH, 2, 0xFFFFCA28);
            }
            if (tab == 1 && search.isEmpty()) renderHudDragOverlay(matrices);
            matrices.pop();
            super.render(matrices, mouseX, mouseY, delta);
        }

        private void renderModules(MatrixStack matrices, int mouseX, int mouseY, int l, int contentTop, int contentBottom, int contentW) {
            List<Module> list = filteredModules();
            int y = contentTop - (int) scroll;
            int innerR = l + 16 + contentW - 14;
            for (Module m : list) {
                boolean isExpanded = m.name.equals(expanded);
                int cardH = 46 + (isExpanded ? 18 + m.opts.size() * 30 + 42 : 0);
                boolean hover = in(mouseX, mouseY, l + 16, y, l + 16 + contentW, y + cardH)
                    && mouseY >= contentTop - 2 && mouseY <= contentBottom;
                SmoothGui.drawRoundBorder(matrices, l + 16, y, l + 16 + contentW, y + cardH, 12,
                    hover ? 0xFF232833 : 0xFF1B1F28, getOn(m.name) ? 0x77FFCA28 : 0xFF2B303C);
                if (hover) SmoothGui.drawRound(matrices, l + 17, y + 1, l + 16 + contentW - 1, y + 3, 1, 0x33FFCA28);
                SmoothGui.drawText(matrices, m.name, l + 28, y + 8, 0xFFF3F3F3);
                SmoothGui.drawText(matrices, m.desc, l + 28, y + 25, 0xFF8D93A0);
                SmoothGui.drawText(matrices, getOn(m.name) ? "ВКЛ" : "ВЫКЛ", l + 16 + contentW - 102, y + 15,
                    getOn(m.name) ? 0xFF7BE38A : 0xFF8D93A0);
                drawToggle(matrices, l + 16 + contentW - 54, y + 11, 40, 22, getOn(m.name), m.name);
                if (isExpanded) {
                    int sy = y + 62;
                    for (Opt opt : m.opts) {
                        if (opt.type == 0) {
                            SmoothGui.drawText(matrices, opt.label, l + 30, sy, 0xFFE8D27A);
                            String val = String.format(Locale.ROOT, "%.2f", getOpt(opt.key));
                            SmoothGui.drawText(matrices, val, innerR - SmoothGui.textWidth(val), sy, 0xFFCFCFCF);
                            drawSlider(matrices, l + 30, sy + 17, contentW - 190, getOpt(opt.key), opt.min, opt.max);
                        } else if (opt.type == 1) {
                            int idx = Math.round(getOpt(opt.key));
                            String label = opt.label + ": " + modeName(opt.key, idx);
                            SmoothGui.drawText(matrices, label, l + 30, sy + 6, 0xFFE8D27A);
                            int ay = sy + 7, ah = 18, aw = 22;
                            int rx2 = innerR, rx1 = rx2 - aw, lx2 = rx1 - 6, lx1 = lx2 - aw;
                            boolean hl = in(mouseX, mouseY, lx1, ay, lx2, ay + ah);
                            boolean hr = in(mouseX, mouseY, rx1, ay, rx2, ay + ah);
                            SmoothGui.drawRoundBorder(matrices, lx1, ay, lx2, ay + ah, 6,
                                hl ? 0xFF3A2E12 : 0xFF141720, hl ? 0xFFFFCA28 : 0xFF3A3F4C);
                            SmoothGui.drawText(matrices, "<", lx1 + 8, ay + 1, 0xFFFFE08A);
                            SmoothGui.drawRoundBorder(matrices, rx1, ay, rx2, ay + ah, 6,
                                hr ? 0xFF3A2E12 : 0xFF141720, hr ? 0xFFFFCA28 : 0xFF3A3F4C);
                            SmoothGui.drawText(matrices, ">", rx1 + 8, ay + 1, 0xFFFFE08A);
                        } else {
                            int idx = colorIdx(getOpt(opt.key));
                            String label = opt.label + ": " + COLOR_NAMES[idx];
                            SmoothGui.drawText(matrices, label, l + 30, sy + 6, 0xFFE8D27A);
                            int swSize = 14, gap = 4;
                            int total = COLORS.length * swSize + (COLORS.length - 1) * gap;
                            int swx = innerR - total, swy = sy + 8;
                            for (int i = 0; i < COLORS.length; i++) {
                                boolean sel = idx == i;
                                SmoothGui.drawRoundBorder(matrices, swx, swy, swx + swSize, swy + swSize, 4,
                                    COLORS[i], sel ? 0xFFFFFFFF : 0x55000000);
                                swx += swSize + gap;
                            }
                        }
                        sy += 30;
                    }
                    boolean binding = m.name.equals(bindingModule);
                    SmoothGui.drawRoundBorder(matrices, l + 30, sy + 2, l + 196, sy + 26, 8,
                        binding ? 0xFF3A2E12 : 0xFF141720, binding ? 0xFFFFCA28 : 0xFF3A3F4C);
                    SmoothGui.drawText(matrices, binding ? "Нажмите клавишу..." : "Бинд: " + keyName(getBind(m.name)),
                        l + 38, sy + 6, binding ? 0xFFFFCA28 : 0xFFD8D8D8);
                    SmoothGui.drawRoundBorder(matrices, l + 204, sy + 2, l + 278, sy + 26, 8, 0xFF1A1414, 0xFF6A3636);
                    SmoothGui.drawText(matrices, "Сброс", l + 222, sy + 6, 0xFFE8A0A0);
                    SmoothGui.drawText(matrices, "ПКМ — свернуть", l + 292, sy + 6, 0xFF7C8290);
                }
                y += cardH + 10;
            }
            contentHeight = Math.max(0, y - contentTop + (int) scroll);
        }

        private void renderConfigs(MatrixStack matrices, int mouseX, int mouseY, int l, int contentTop, int contentBottom, int contentW) {
            int x = l + 16, y = contentTop - (int) scroll, w = contentW;
            // Local configs
            SmoothGui.drawRoundBorder(matrices, x, y, x + w, y + 188, 12, 0xFF1B1F28, 0xFF3A3320);
            SmoothGui.drawText(matrices, "Локальные конфиги", x + 14, y + 8, 0xFFFFCA28);
            SmoothGui.drawText(matrices, "Хранятся в ~/.perryvisuals/configs/", x + 14, y + 25, 0xFF8D93A0);
            SmoothGui.drawRoundBorder(matrices, x + 14, y + 42, x + w - 180, y + 66, 8,
                configNameFocused ? 0xFF222733 : 0xFF12141A, configNameFocused ? 0xFFFFCA28 : 0xFF3A3F4C);
            SmoothGui.drawText(matrices, (configName.isEmpty() && !configNameFocused ? "Имя конфига..." : configName)
                + (configNameFocused && ((System.currentTimeMillis() / 500) % 2 == 0) ? "|" : ""),
                x + 22, y + 48, configName.isEmpty() && !configNameFocused ? 0xFF777D8A : 0xFFF2F2F2);
            drawBtn(matrices, x + w - 170, y + 42, x + w - 14, y + 66, "Сохранить", 0xFF2A2416, 0xFFFFCA28);
            List<String> locals = ConfigManager.listLocal();
            int innerR = x + w - 14;
            int d1 = innerR - 68, o2 = d1 - 4, o1 = o2 - 76, l2 = o1 - 4, l1 = l2 - 80;
            int ly = y + 76, shown = 0;
            for (String name : locals) {
                if (shown >= 4) break;
                SmoothGui.drawRound(matrices, x + 14, ly, x + w - 14, ly + 20, 6, 0xFF141720);
                String shortName = SmoothGui.textWidth(name) > (l1 - (x + 22) - 6)
                    ? name.substring(0, Math.max(1, Math.min(name.length(), 8))) + "..." : name;
                SmoothGui.drawText(matrices, shortName, x + 22, ly + 1, 0xFFE6E6E6);
                drawSmallBtn(matrices, l1, ly + 2, l2, ly + 18, "Загрузить");
                drawSmallBtn(matrices, o1, ly + 2, o2, ly + 18, "Перезап.");
                drawSmallBtn(matrices, d1, ly + 2, innerR, ly + 18, "Удалить", 0xFF5A3030);
                ly += 24; shown++;
            }
            if (locals.isEmpty()) SmoothGui.drawText(matrices, "Пока нет сохранённых конфигов.", x + 22, ly + 1, 0xFF7C8290);

            // Cloud share
            int sy = y + 196;
            SmoothGui.drawRoundBorder(matrices, x, sy, x + w, sy + 146, 12, 0xFF1B1F28, 0xFF3A3320);
            SmoothGui.drawText(matrices, "Поделиться конфигом (Создать код)", x + 14, sy + 8, 0xFFFFCA28);
            SmoothGui.drawText(matrices, "Лимит активаций:", x + 14, sy + 30, 0xFFCFCFCF);
            int bx = x + 142;
            int[] limits = limits();
            String[] labels = limitLabels();
            for (int i = 0; i < limits.length; i++) {
                boolean sel = shareUses == limits[i];
                int bw = SmoothGui.textWidth(labels[i]) + 18;
                SmoothGui.drawRoundBorder(matrices, bx, sy + 27, bx + bw, sy + 45, 7,
                    sel ? 0xFFFFCA28 : 0xFF1A1D25, sel ? 0xFFFFE08A : 0xFF3A3F4C);
                SmoothGui.drawText(matrices, labels[i], bx + 9, sy + 30, sel ? 0xFF14140F : 0xFFD5D7DD);
                bx += bw + 6;
            }
            int createW = Math.max(170, Math.min(236, w - 28));
            drawBtn(matrices, x + 14, sy + 55, x + 14 + createW, sy + 81, "Создать числовой код", 0xFF2A2416, 0xFFFFCA28);
            boolean hasCode = !cloudCodeInput.isEmpty();
            drawBtn(matrices, x + w - 118, sy + 55, x + w - 14, sy + 81, "Копировать", 0xFF20232C,
                hasCode ? 0xFFBFC6D3 : 0xFF3A3F4C);
            String codeShown = hasCode ? "Ваш код: " + cloudCodeInput : "Код появится здесь";
            SmoothGui.drawText(matrices, codeShown, x + 14, sy + 87, hasCode ? 0xFF7BE38A : 0xFF777D8A);
            SmoothGui.drawText(matrices, "Код действует на всех компьютерах (6 цифр — облачный конфиг).", x + 14, sy + 107, 0xFF8D93A0);

            // Apply code
            int ay = sy + 154;
            SmoothGui.drawRoundBorder(matrices, x, ay, x + w, ay + 124, 12, 0xFF1B1F28, 0xFF3A3320);
            SmoothGui.drawText(matrices, "Активировать конфиг друга", x + 14, ay + 8, 0xFFFFCA28);
            SmoothGui.drawText(matrices, "Введите 6-значный код:", x + 14, ay + 30, 0xFFCFCFCF);
            int applyW = 120, copyW = 100, gap = 6;
            int codeInputW = Math.min(150, Math.max(70, w - 28 - applyW - copyW - 2 * gap));
            int ix1 = x + 14, ix2 = ix1 + codeInputW;
            int ax1 = ix2 + gap, ax2 = ax1 + applyW;
            int cx1 = ax2 + gap, cx2 = cx1 + copyW;
            SmoothGui.drawRoundBorder(matrices, ix1, ay + 46, ix2, ay + 70, 8,
                codeFocused ? 0xFF222733 : 0xFF12141A, codeFocused ? 0xFFFFCA28 : 0xFF3A3F4C);
            SmoothGui.drawText(matrices, (cloudCodeInput.isEmpty() && !codeFocused ? "000000" : cloudCodeInput)
                + (codeFocused && ((System.currentTimeMillis() / 500) % 2 == 0) ? "|" : ""),
                ix1 + 10, ay + 52, cloudCodeInput.isEmpty() && !codeFocused ? 0xFF777D8A : 0xFFF2F2F2);
            drawBtn(matrices, ax1, ay + 46, ax2, ay + 70, "Применить код", 0xFF1F2A1F, 0xFF7BE38A);
            drawBtn(matrices, cx1, ay + 46, cx2, ay + 70, "Копировать", 0xFF20232C, 0xFFBFC6D3);
            if (!configStatus.isEmpty()) SmoothGui.drawText(matrices, configStatus, x + 14, ay + 84, configStatusColor);
            contentHeight = Math.max(0, (ay + 124) - contentTop + (int) scroll);
        }

        private void renderHudDragOverlay(MatrixStack matrices) {
            for (String name : HUD_NAMES) {
                int[] b = hudBox(name);
                boolean active = name.equals(draggingHud);
                SmoothGui.drawRoundBorder(matrices, b[0] - 3, b[1] - 3, b[0] + b[2] + 3, b[1] + b[3] + 3, 6,
                    0x3315171E, active ? 0xFFFFCA28 : 0x55FFCA28);
                SmoothGui.drawText(matrices, name, b[0], b[1] - 17, 0xFFFFCA28);
            }
        }
        private void drawBtn(MatrixStack matrices, int x1, int y1, int x2, int y2, String label, int bg, int border) {
            SmoothGui.drawRoundBorder(matrices, x1, y1, x2, y2, 8, bg, border);
            SmoothGui.drawText(matrices, label, x1 + ((x2 - x1) - SmoothGui.textWidth(label)) / 2, y1 + 4, 0xFFF2F2F2);
        }
        private void drawSmallBtn(MatrixStack matrices, int x1, int y1, int x2, int y2, String label) {
            drawSmallBtn(matrices, x1, y1, x2, y2, label, 0xFF3A3F4C);
        }
        private void drawSmallBtn(MatrixStack matrices, int x1, int y1, int x2, int y2, String label, int border) {
            SmoothGui.drawRoundBorder(matrices, x1, y1, x2, y2, 5, 0xFF1A1D25, border);
            SmoothGui.drawText(matrices, label, x1 + ((x2 - x1) - SmoothGui.textWidth(label)) / 2, y1 + 1, 0xFFE6E6E6);
        }
        private void drawToggle(MatrixStack matrices, int x, int y, int w, int h, boolean on, String key) {
            String animKey = "toggle:" + key;
            float t = toggleAnim.containsKey(animKey) ? toggleAnim.get(animKey) : (on ? 1f : 0f);
            t += ((on ? 1f : 0f) - t) * 0.25f;
            toggleAnim.put(animKey, t);
            int r = (int) (0xE7 + (0x2E - 0xE7) * t);
            int g = (int) (0x4C + (0xCC - 0x4C) * t);
            int b = (int) (0x3C + (0x71 - 0x3C) * t);
            int bg = 0xFF000000 | (r << 16) | (g << 8) | b;
            SmoothGui.drawRound(matrices, x, y, x + w, y + h, h / 2, bg);
            int knob = h - 4;
            int kx = x + 2 + (int) ((w - knob - 4) * t);
            SmoothGui.drawRound(matrices, kx, y + 2, kx + knob, y + 2 + knob, knob / 2, 0xFFF7F7F7);
        }
        private void drawSlider(MatrixStack matrices, int x, int y, int w, float v, float min, float max) {
            SmoothGui.drawRound(matrices, x, y, x + w, y + 6, 3, 0xFF343A47);
            float t = MathHelper.clamp((v - min) / (max - min), 0f, 1f);
            int fill = (int) (w * t);
            if (fill > 0) SmoothGui.drawRound(matrices, x, y, x + fill, y + 6, 3, 0xFFFFCA28);
            SmoothGui.drawRound(matrices, x + Math.max(0, fill - 4), y - 2, x + fill + 4, y + 8, 4, 0xFFFFE08A);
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
                        tab = i; targetScroll = 0; expanded = null; return true;
                    }
                    tx += tw + 8;
                }
            }
            if (tab == 1 && search.isEmpty() && button == 0) {
                for (String name : HUD_NAMES) {
                    int[] b = hudBox(name);
                    if (in(mx, my, b[0] - 4, b[1] - 18, b[0] + b[2] + 4, b[1] + b[3] + 4)) {
                        draggingHud = name; dragOffX = mx - b[0]; dragOffY = my - b[1];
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
            int innerR = l + 16 + contentW - 14;
            for (Module m : filteredModules()) {
                boolean isExpanded = m.name.equals(expanded);
                int cardH = 46 + (isExpanded ? 18 + m.opts.size() * 30 + 42 : 0);
                if (in(mx, my, l + 16, y, l + 16 + contentW, y + cardH)) {
                    int tx1 = l + 16 + contentW - 54, ty1 = y + 11;
                    if (button == 0 && in(mx, my, tx1, ty1, tx1 + 40, ty1 + 22)) {
                        setOn(m.name, !getOn(m.name)); return true;
                    }
                    if (isExpanded) {
                        int sy = y + 62;
                        for (Opt opt : m.opts) {
                            if (opt.type == 0) {
                                int sliderX = l + 30, sliderY = sy + 17, sliderW = contentW - 190;
                                if (in(mx, my, sliderX, sliderY - 4, sliderX + sliderW, sliderY + 10)) {
                                    float tval = MathHelper.clamp((float) (mx - sliderX) / (float) sliderW, 0f, 1f);
                                    setOpt(opt.key, opt.min + tval * (opt.max - opt.min));
                                    return true;
                                }
                            } else if (opt.type == 1) {
                                int idx = Math.round(getOpt(opt.key));
                                int ay = sy + 7, ah = 18, aw = 22;
                                int rx2 = innerR, rx1 = rx2 - aw, lx2 = rx1 - 6, lx1 = lx2 - aw;
                                if (in(mx, my, lx1, ay, lx2, ay + ah)) {
                                    int max = Math.round(opt.max);
                                    setOpt(opt.key, (idx - 1 + max + 1) % (max + 1));
                                    return true;
                                }
                                if (in(mx, my, rx1, ay, rx2, ay + ah)) {
                                    int max = Math.round(opt.max);
                                    setOpt(opt.key, (idx + 1) % (max + 1));
                                    return true;
                                }
                            } else {
                                int idx = colorIdx(getOpt(opt.key));
                                int swSize = 14, gap = 4;
                                int total = COLORS.length * swSize + (COLORS.length - 1) * gap;
                                int swx = innerR - total, swy = sy + 8;
                                if (in(mx, my, swx, swy, swx + total, swy + swSize)) {
                                    int chosen = (int) ((mx - swx) / (swSize + gap));
                                    chosen = MathHelper.clamp(chosen, 0, COLORS.length - 1);
                                    setOpt(opt.key, chosen);
                                    return true;
                                }
                            }
                            sy += 30;
                        }
                        if (in(mx, my, l + 30, sy + 2, l + 196, sy + 26)) { bindingModule = m.name; return true; }
                        if (in(mx, my, l + 204, sy + 2, l + 278, sy + 26)) { setBind(m.name, 0); bindingModule = null; return true; }
                        if (button == 1) { expanded = null; return true; }
                        return true;
                    }
                    if (button == 1) { expanded = m.name; return true; }
                    if (button == 0) { setOn(m.name, !getOn(m.name)); return true; }
                    return true;
                }
                y += cardH + 10;
            }
            return false;
        }

        private boolean clickConfigs(double mx, double my, int button, int l, int contentTop, int contentW) {
            if (button != 0) return false;
            int x = l + 16, y = contentTop - (int) scroll, w = contentW;
            configNameFocused = in(mx, my, x + 14, y + 42, x + w - 180, y + 66);
            codeFocused = false;
            if (in(mx, my, x + w - 170, y + 42, x + w - 14, y + 66)) {
                String name = configName.trim().isEmpty() ? "config" : configName.trim();
                try {
                    ConfigManager.saveLocal(name, settings);
                    configStatus = "Конфиг сохранён: " + name; configStatusColor = 0xFF7BE38A;
                } catch (Exception e) {
                    configStatus = "Ошибка сохранения: " + e.getMessage(); configStatusColor = 0xFFE86A6A;
                }
                return true;
            }
            List<String> locals = ConfigManager.listLocal();
            int innerR = x + w - 14;
            int d1 = innerR - 68, o2 = d1 - 4, o1 = o2 - 76, l2 = o1 - 4, l1 = l2 - 80;
            int ly = y + 76, shown = 0;
            for (String name : locals) {
                if (shown >= 4) break;
                if (in(mx, my, l1, ly + 2, l2, ly + 18)) {
                    try {
                        PerryVisualsClient.settings = ConfigManager.loadLocal(name);
                        PerryVisualsClient.settings.save();
                        configStatus = "Конфиг загружен: " + name; configStatusColor = 0xFF7BE38A;
                    } catch (Exception e) {
                        configStatus = "Не удалось загрузить конфиг"; configStatusColor = 0xFFE86A6A;
                    }
                    return true;
                }
                if (in(mx, my, o1, ly + 2, o2, ly + 18)) {
                    try {
                        ConfigManager.saveLocal(name, settings);
                        configStatus = "Конфиг перезаписан: " + name; configStatusColor = 0xFF7BE38A;
                    } catch (Exception e) {
                        configStatus = "Не удалось перезаписать конфиг"; configStatusColor = 0xFFE86A6A;
                    }
                    return true;
                }
                if (in(mx, my, d1, ly + 2, innerR, ly + 18)) {
                    try {
                        ConfigManager.deleteLocal(name);
                        configStatus = "Конфиг удалён: " + name; configStatusColor = 0xFFFFD27A;
                    } catch (Exception e) {
                        configStatus = "Не удалось удалить конфиг"; configStatusColor = 0xFFE86A6A;
                    }
                    return true;
                }
                ly += 24; shown++;
            }
            int sy = y + 196;
            int bx = x + 142;
            int[] limits = limits();
            String[] labels = limitLabels();
            for (int i = 0; i < limits.length; i++) {
                int bw = SmoothGui.textWidth(labels[i]) + 18;
                if (in(mx, my, bx, sy + 27, bx + bw, sy + 45)) { shareUses = limits[i]; return true; }
                bx += bw + 6;
            }
            int createW = Math.max(170, Math.min(236, w - 28));
            if (in(mx, my, x + 14, sy + 55, x + 14 + createW, sy + 81)) {
                if (cloudCodeInput.isEmpty()) {
                    configStatus = "Создаём код..."; configStatusColor = 0xFFFFD27A;
                } else {
                    configStatus = "Создаём новый код..."; configStatusColor = 0xFFFFD27A;
                }
                final int uses = shareUses;
                final Settings snap = GSON.fromJson(GSON.toJson(settings), Settings.class);
                new Thread(() -> {
                    try {
                        ConfigManager.CloudResult r = ConfigManager.createCloudCode(snap, uses);
                        MC.execute(() -> {
                            cloudCodeInput = r.code;
                            configStatus = "Код создан: " + r.code + " • активаций: "
                                + (r.usesLeft < 0 ? "безлимит" : r.usesLeft);
                            configStatusColor = 0xFF7BE38A;
                        });
                    } catch (Exception e) {
                        MC.execute(() -> {
                            configStatus = "Ошибка создания кода: " + e.getMessage();
                            configStatusColor = 0xFFE86A6A;
                        });
                    }
                }, "perry-config-upload").start();
                return true;
            }
            if (in(mx, my, x + w - 118, sy + 55, x + w - 14, sy + 81)) {
                if (cloudCodeInput.trim().isEmpty()) {
                    configStatus = "Сначала создайте числовой код."; configStatusColor = 0xFFE86A6A;
                } else {
                    try {
                        MC.keyboard.setClipboard(cloudCodeInput.trim());
                        configStatus = "Код скопирован!"; configStatusColor = 0xFF7BE38A;
                    } catch (Exception e) {
                        configStatus = "Не удалось скопировать код."; configStatusColor = 0xFFE86A6A;
                    }
                }
                return true;
            }
            int ay = sy + 154;
            int applyW = 120, copyW = 100, gap = 6;
            int codeInputW = Math.min(150, Math.max(70, w - 28 - applyW - copyW - 2 * gap));
            int ix1 = x + 14, ix2 = ix1 + codeInputW;
            int ax1 = ix2 + gap, ax2 = ax1 + applyW;
            int cx1 = ax2 + gap, cx2 = cx1 + copyW;
            codeFocused = in(mx, my, ix1, ay + 46, ix2, ay + 70);
            if (in(mx, my, ax1, ay + 46, ax2, ay + 70)) {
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
                                configStatus = "Лимит использований этого кода исчерпан!";
                                configStatusColor = 0xFFE86A6A;
                            } else {
                                configStatus = "Конфиг применён! Осталось активаций: "
                                    + (r.usesLeft < 0 ? "безлимит" : r.usesLeft);
                                configStatusColor = 0xFF7BE38A;
                            }
                        });
                    } catch (Exception e) {
                        MC.execute(() -> {
                            configStatus = (e.getMessage() != null && !e.getMessage().isEmpty())
                                ? e.getMessage() : "Код не найден или срок действия истёк.";
                            configStatusColor = 0xFFE86A6A;
                        });
                    }
                }, "perry-config-apply").start();
                return true;
            }
            if (in(mx, my, cx1, ay + 46, cx2, ay + 70)) {
                if (cloudCodeInput.trim().isEmpty()) {
                    configStatus = "Нет кода для копирования."; configStatusColor = 0xFFE86A6A;
                } else {
                    try {
                        MC.keyboard.setClipboard(cloudCodeInput.trim());
                        configStatus = "Код скопирован!"; configStatusColor = 0xFF7BE38A;
                    } catch (Exception e) {
                        configStatus = "Не удалось скопировать код."; configStatusColor = 0xFFE86A6A;
                    }
                }
                return true;
            }
            return false;
        }
        private static int[] limits() { return new int[]{1, 2, 5, 10, -1}; }
        private static String[] limitLabels() { return new String[]{"1 раз", "2 раза", "5 раз", "10 раз", "Безлимит"}; }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
            if (button == 0 && draggingHud != null) {
                int nx = (int) (mouseX - dragOffX), ny = (int) (mouseY - dragOffY);
                switch (draggingHud) {
                    case "Watermark": settings.hudWatermarkX = nx; settings.hudWatermarkY = ny; break;
                    case "Keystrokes": settings.hudKeystrokesX = nx; settings.hudKeystrokesY = ny; break;
                    case "Potion HUD": settings.hudPotionX = nx; settings.hudPotionY = ny; break;
                    case "Coordinates": settings.hudCoordsX = nx; settings.hudCoordsY = ny; break;
                    case "Armor HUD": settings.hudArmorX = nx; settings.hudArmorY = ny; break;
                    case "Target HUD": settings.hudTargetX = nx; settings.hudTargetY = ny; break;
                    default: break;
                }
                settings.save();
                return true;
            }
            if (button != 0) return super.mouseDragged(mouseX, mouseY, button, dx, dy);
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
                        if (opt.type == 0) {
                            int sliderX = l + 30, sliderY = sy + 17, sliderW = contentW - 190;
                            if (my >= sliderY - 8 && my <= sliderY + 14 && mx >= sliderX - 10 && mx <= sliderX + sliderW + 10) {
                                float tval = MathHelper.clamp((float) (mx - sliderX) / (float) sliderW, 0f, 1f);
                                setOpt(opt.key, opt.min + tval * (opt.max - opt.min));
                                return true;
                            }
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
        public boolean mouseScrolled(double mouseX, double mouseY, double verticalAmount) {
            int t = top(), h = panelH(), contentTop = t + 86, contentBottom = t + h - 16;
            int view = contentBottom - contentTop;
            if (contentHeight > view) {
                targetScroll = MathHelper.clamp(targetScroll - (float) (verticalAmount * 40), 0, Math.max(0, contentHeight - view));
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, verticalAmount);
        }
        @Override
        public boolean charTyped(char chr, int modifiers) {
            if (searchFocused && !Character.isISOControl(chr) && search.length() < 40) {
                search += chr; targetScroll = 0; return true;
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
                    search = search.substring(0, search.length() - 1); targetScroll = 0; return true;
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
                closeGui();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        @Override
        public boolean isPauseScreen() { return false; }
    }
    static class Bubble {
        float x, y, r, a, speed;
        Bubble(float x, float y, float r, float a, float speed) {
            this.x = x; this.y = y; this.r = r; this.a = a; this.speed = speed;
        }
    }
}

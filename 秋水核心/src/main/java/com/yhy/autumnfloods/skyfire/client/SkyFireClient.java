package com.yhy.autumnfloods.skyfire.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.skyfire.SkyFireNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** 天火的全部画面与声音。同时存在的陨石数有上限，逐帧顶点量因此有界。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class SkyFireClient {
    private static final int WHITE = 0, GOLD = 1, EMBER = 2, BOULDER = 3, GIANT = 4, BOLT = 5;
    private static final int MAX_METEORS = 110, MAX_COSMETIC = 75;
    private static final Random RANDOM = new Random();
    private static final List<Meteor> METEORS = new ArrayList<>();
    private static final List<Rumble> RUMBLES = new ArrayList<>();
    private static ClientLevel world;
    private static long ticks, ambienceEnd;
    private static Vec3 ambienceCenter;
    private static float ambience, density;
    // 普通陨石的光点大小
    private static final float[] SIZE = {0.9F, 1.3F, 0.65F};
    // 含矿和特大陨石的石球是半径 3 的球壳，按半径缩放。
    private static final List<int[]> SHELL = ball(2.2, 3.3);

    // 每类：内芯色、光晕色
    private static final float[][] CORE = {{1, 1, 0.95F}, {1, 0.85F, 0.35F}, {1, 0.35F, 0.08F}, {1, 0.7F, 0.25F}, {1, 0.9F, 0.6F}};
    private static final float[][] GLOW = {{1, 0.82F, 0.55F}, {1, 0.42F, 0.03F}, {0.65F, 0.06F, 0}, {1, 0.3F, 0.02F}, {1, 0.35F, 0.03F}};
    private static final float[] TRAIL = {26, 16, 8, 16, 34};

    private static final class Meteor {
        int kind, entity, fall;
        float radius;
        long born;
        Vec3 to, offset;
        List<List<Vec3>> bolt;
        boolean landed;
    }

    private record Rumble(long at, Vec3 pos, SoundEvent sound, float volume, float pitch) {}

    private SkyFireClient() {}

    public static void accept(SkyFireNetwork.Effect effect) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        reset(mc.level);
        Vec3 at = new Vec3(effect.x(), effect.y(), effect.z());
        if (effect.kind() == SkyFireNetwork.AMBIENCE) {
            if (effect.ticks() == 0) {
                ambienceEnd = Math.min(ambienceEnd, ticks);
                return;
            }
            ambienceEnd = ticks + effect.ticks();
            density = effect.entity() / 1000F;
            ambienceCenter = at;
            return;
        }
        add(effect.kind(), at, effect.entity(), effect.ticks(), effect.radius());
    }

    private static void reset(ClientLevel level) {
        if (level == world) return;
        world = level;
        METEORS.clear();
        RUMBLES.clear();
        ambienceEnd = 0;
        ambience = 0;
    }

    private static void add(int kind, Vec3 to, int entity, int fall, float radius) {
        if (METEORS.size() >= MAX_METEORS) return;
        Meteor meteor = new Meteor();
        meteor.kind = kind;
        meteor.to = to;
        meteor.entity = entity;
        meteor.fall = fall;
        meteor.radius = radius;
        meteor.born = ticks;
        // 来向四周随机，与水平面 45°～85°；特大陨石近乎垂直。
        double azimuth = RANDOM.nextDouble() * Math.PI * 2;
        double elevation = Math.toRadians(kind == GIANT ? 85 + RANDOM.nextDouble() * 4 : 45 + RANDOM.nextDouble() * 40);
        double length = kind == GIANT ? 90 : 52 + RANDOM.nextDouble() * 22;
        meteor.offset = new Vec3(Math.cos(elevation) * Math.cos(azimuth), Math.sin(elevation),
                Math.cos(elevation) * Math.sin(azimuth)).scale(length);
        METEORS.add(meteor);
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        var mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused() || mc.player == null) return;
        reset(mc.level);
        ticks++;
        boolean active = ticks < ambienceEnd;
        ambience = Math.max(0, Math.min(1, ambience + (active ? 0.05F : -0.02F)));
        if (active) {
            cosmetic(mc.level);
            if (RANDOM.nextFloat() < 0.09F) farBolt(mc.level);
        }
        for (var iterator = METEORS.iterator(); iterator.hasNext(); ) {
            Meteor meteor = iterator.next();
            long age = ticks - meteor.born;
            if (age < meteor.fall) {
                if (meteor.entity >= 0) {
                    Entity target = mc.level.getEntity(meteor.entity);
                    if (target != null) meteor.to = target.position();
                } else if (meteor.kind != BOLT) {
                    Vec3 ground = ground(mc.level, meteor.to);
                    if (ground != null) meteor.to = ground;
                }
            }
            if (!meteor.landed && age >= meteor.fall) {
                meteor.landed = true;
                land(mc, meteor);
            }
            if (age > meteor.fall + (meteor.kind >= BOULDER ? 36 : 22)) iterator.remove();
        }
        RUMBLES.removeIf(rumble -> {
            if (ticks < rumble.at) return false;
            mc.level.playLocalSound(rumble.pos.x, rumble.pos.y, rumble.pos.z, rumble.sound, SoundSource.WEATHER,
                    rumble.volume, rumble.pitch, false);
            return true;
        });
    }

    // 与服务端同样的落点规则：悬空向下找地面，埋住向上找地表。
    private static Vec3 ground(ClientLevel level, Vec3 at) {
        var pos = BlockPos.containing(at).mutable();
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return null;
        if (!level.isEmptyBlock(pos)) {
            while (pos.getY() < level.getMaxBuildHeight() && !level.isEmptyBlock(pos)) pos.move(Direction.UP);
            return new Vec3(at.x, pos.getY(), at.z);
        }
        while (pos.getY() > level.getMinBuildHeight()) {
            pos.move(Direction.DOWN);
            if (!level.isEmptyBlock(pos)) return new Vec3(at.x, pos.getY() + 1, at.z);
        }
        return null;
    }

    // 远处的闪电，只有画面和迟到的雷声。
    private static void farBolt(ClientLevel level) {
        double angle = RANDOM.nextDouble() * Math.PI * 2, radius = 56 + RANDOM.nextDouble() * 80;
        int x = (int) Math.floor(ambienceCenter.x + Math.cos(angle) * radius);
        int z = (int) Math.floor(ambienceCenter.z + Math.sin(angle) * radius);
        double y = level.hasChunk(x >> 4, z >> 4) && !level.dimensionType().hasCeiling()
                ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : ambienceCenter.y;
        add(BOLT, new Vec3(x + 0.5, y, z + 0.5), -1, 0, 2);
    }

    // 只有画面的陨石，落在周围的地面上。
    private static void cosmetic(ClientLevel level) {
        for (float rate = density; rate > 0 && METEORS.size() < MAX_COSMETIC; rate--) {
            if (RANDOM.nextFloat() > rate) continue;
            double angle = RANDOM.nextDouble() * Math.PI * 2, radius = 22 + RANDOM.nextDouble() * 74;
            int x = (int) Math.floor(ambienceCenter.x + Math.cos(angle) * radius);
            int z = (int) Math.floor(ambienceCenter.z + Math.sin(angle) * radius);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            double y = level.dimensionType().hasCeiling() ? ambienceCenter.y
                    : level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            Vec3 to = ground(level, new Vec3(x + 0.5, y, z + 0.5));
            if (to == null) continue;
            float roll = RANDOM.nextFloat();
            add(roll < 0.62F ? EMBER : roll < 0.9F ? GOLD : WHITE, to, -1, 14 + RANDOM.nextInt(8),
                    0.8F + RANDOM.nextFloat() * 0.8F);
        }
    }

    private static void land(Minecraft mc, Meteor meteor) {
        double distance = mc.player.position().distanceTo(meteor.to);
        float size = Math.max(1, meteor.radius);
        int delay = (int) (distance / 9);
        float pitch = 0.5F + RANDOM.nextFloat() * 0.25F;
        if (meteor.kind == BOLT || meteor.kind >= BOULDER)
            RUMBLES.add(new Rumble(ticks + delay, meteor.to, SoundEvents.LIGHTNING_BOLT_THUNDER, 10, 0.7F));
        if (meteor.kind != BOLT && (meteor.kind >= BOULDER || RUMBLES.stream().noneMatch(r -> r.at == ticks + delay)))
            RUMBLES.add(new Rumble(ticks + delay, meteor.to, SoundEvents.GENERIC_EXPLODE, 7, pitch));
        if (distance < 48) {
            int count = meteor.kind >= BOULDER ? 24 : 6;
            for (int i = 0; i < count; i++) {
                double dx = (RANDOM.nextDouble() - 0.5) * size * 3, dz = (RANDOM.nextDouble() - 0.5) * size * 3;
                mc.level.addParticle(i % 4 == 0 ? ParticleTypes.EXPLOSION : ParticleTypes.LAVA,
                        meteor.to.x + dx, meteor.to.y + 0.5, meteor.to.z + dz, 0, 0, 0);
            }
        }
    }

    @SubscribeEvent public static void fog(ViewportEvent.ComputeFogColor event) {
        if (ambience <= 0 || Minecraft.getInstance().level != world) return;
        float k = ambience * 0.94F;
        event.setRed(event.getRed() * (1 - k) + 0.13F * k);
        event.setGreen(event.getGreen() * (1 - k) + 0.012F * k);
        event.setBlue(event.getBlue() * (1 - k) + 0.008F * k);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != world) return;
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (ambience > 0) sky(event.getPoseStack(), ambience * 0.93F);
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || METEORS.isEmpty()) return;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        float partial = event.getPartialTick();
        float now = ticks + partial;
        for (Meteor meteor : METEORS) {
            if (meteor.kind == BOULDER || meteor.kind == GIANT) rock(mc, meteor, now, pose, camera, buffers);
        }
        buffers.endBatch();
        Matrix4f matrix = pose.last().pose();
        VertexConsumer smoke = buffers.getBuffer(RenderType.debugQuads());
        Painter dark = new Painter(smoke, matrix, camera);
        for (Meteor meteor : METEORS) smoke(dark, meteor, now - meteor.born);
        buffers.endBatch(RenderType.debugQuads());
        Painter light = new Painter(buffers.getBuffer(RenderType.lightning()), matrix, camera);
        for (Meteor meteor : METEORS) glow(light, meteor, now - meteor.born);
        buffers.endBatch(RenderType.lightning());
    }

    // 光点按种类定大小，石球陨石跟着石球半径走。
    private static float size(Meteor meteor) {
        return meteor.kind < BOULDER ? SIZE[meteor.kind] : Math.max(2.4F, meteor.radius);
    }

    private static Vec3 head(Meteor meteor, double age) {
        double t = Math.max(0, Math.min(1, age / Math.max(1, meteor.fall)));
        double rest = 1 - t * t * (0.6 + 0.4 * t);
        return meteor.to.add(meteor.offset.scale(rest)).add(0, 0.6, 0);
    }

    private static List<int[]> ball(double inner, double outer) {
        List<int[]> blocks = new ArrayList<>();
        int r = (int) outer;
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
            double distance = Math.sqrt(x * x + y * y + z * z);
            if (distance >= inner && distance <= outer) blocks.add(new int[]{x, y, z});
        }
        return blocks;
    }

    private static void rock(Minecraft mc, Meteor meteor, float now, PoseStack pose, Vec3 camera,
                             MultiBufferSource buffers) {
        float age = now - meteor.born;
        if (age >= meteor.fall) return;
        Vec3 at = head(meteor, age).subtract(camera);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        float scale = meteor.radius / 3;
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(now * 9 + meteor.born * 37));
        pose.mulPose(Axis.ZP.rotationDegrees(now * 6));
        for (int[] offset : SHELL) {
            int pick = Math.floorMod(offset[0] * 5 + offset[1] * 11 + offset[2] * 7, 6);
            BlockState state = (pick == 0 ? Blocks.MAGMA_BLOCK : pick == 1 ? Blocks.COBBLED_DEEPSLATE
                    : Blocks.BLACKSTONE).defaultBlockState();
            pose.pushPose();
            pose.translate(offset[0] - 0.5, offset[1] - 0.5, offset[2] - 0.5);
            mc.getBlockRenderer().renderSingleBlock(state, pose, buffers, pick == 0 ? 15728880 : 10485920,
                    OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void smoke(Painter paint, Meteor meteor, float age) {
        if (meteor.kind != EMBER && meteor.kind != BOULDER && meteor.kind != GIANT) return;
        float size = size(meteor);
        if (age < meteor.fall) {
            for (int i = 1; i <= 5; i++) {
                float back = age - i * 1.6F;
                if (back < 0) break;
                paint.disc(head(meteor, back).add(0, i * 0.15, 0), size * (0.7F + i * 0.18F), 0.08F, 0.05F, 0.04F,
                        0.55F - i * 0.08F);
            }
            return;
        }
        float t = (age - meteor.fall) / 36F;
        for (int i = 0; i < 4; i++) {
            double angle = i * 1.7 + meteor.born;
            paint.disc(meteor.to.add(Math.cos(angle) * size * (0.5 + t * 2), 0.5 + t * size * 3 + i * 0.3,
                    Math.sin(angle) * size * (0.5 + t * 2)), size * (0.8F + t * 1.6F), 0.1F, 0.07F, 0.06F,
                    Math.max(0, 0.45F * (1 - t)));
        }
    }

    private static void glow(Painter paint, Meteor meteor, float age) {
        if (meteor.kind == BOLT) {
            if (age >= meteor.fall) bolt(paint, meteor, 1 - (age - meteor.fall) / 22F, 0.55F);
            return;
        }
        float[] core = CORE[meteor.kind], halo = GLOW[meteor.kind];
        float size = size(meteor);
        boolean rock = meteor.kind >= BOULDER;
        if (age < meteor.fall) {
            Vec3 head = head(meteor, age);
            Vec3 back = meteor.offset.normalize();
            float length = TRAIL[meteor.kind] * Math.min(1, age / 6);
            paint.streak(head, head.add(back.scale(length)), size * 1.5F, halo[0], halo[1], halo[2], 0.55F);
            paint.streak(head, head.add(back.scale(length * 0.55)), size * 0.75F, core[0], core[1], core[2], 0.85F);
            paint.disc(head, size * (rock ? 2.6F : 2.2F), halo[0], halo[1], halo[2], rock ? 0.45F : 0.65F);
            if (!rock) paint.disc(head, size * 0.85F, core[0], core[1], core[2], 1);
            for (int i = 1; i <= 3; i++) {
                double wobble = age * 1.9 + i * 2.1 + meteor.born;
                paint.disc(head.add(back.scale(i * size * 1.4)).add(Math.sin(wobble) * size * 0.6,
                        Math.cos(wobble * 1.3) * size * 0.4, Math.cos(wobble) * size * 0.6),
                        size * 0.45F, core[0], core[1], core[2], 0.7F);
            }
            // 巨岩落地前，地面光斑由弱到强地预警。
            if (rock) {
                float t = age / meteor.fall;
                float pulse = 0.75F + 0.25F * (float) Math.sin(age * (0.5F + t));
                float radius = size * 2.2F;
                paint.ground(meteor.to, 0, radius, halo[0], halo[1], halo[2], 0.55F * t * pulse, 0);
                paint.ground(meteor.to, radius * 0.9F, radius, 1, 0.6F, 0.15F, 0.3F + 0.6F * t, 0.3F + 0.6F * t);
                paint.ground(meteor.to, radius * (1.9F - t) * 0.94F, radius * (1.9F - t), 1, 0.3F, 0.05F, t, t);
            }
            return;
        }
        float t = (age - meteor.fall) / (rock ? 36F : 22F);
        float fade = Math.max(0, 1 - t);
        Vec3 center = meteor.to.add(0, 0.8, 0);
        paint.disc(center, size * (3 + 6 * t), halo[0], halo[1], halo[2], 0.7F * fade * fade);
        paint.disc(center, size * (1.6F + 2 * t), core[0], core[1], core[2], fade);
        float radius = size * (1 + (rock ? 9 : 6) * (float) Math.sqrt(t));
        paint.ground(meteor.to, radius * 0.72F, radius, halo[0], halo[1], halo[2], 0, fade);
        if (meteor.kind == WHITE || rock)
            paint.streak(meteor.to, meteor.to.add(0, size * (rock ? 14 : 9) * fade, 0), size * 0.8F,
                    core[0], core[1], core[2], 0.8F * fade);
        if (rock) bolt(paint, meteor, 1 - (age - meteor.fall) / 22F, meteor.kind == GIANT ? 1.4F : 0.8F);
    }

    private static void bolt(Painter paint, Meteor meteor, float fade, float width) {
        if (fade <= 0) return;
        if (meteor.bolt == null) {
            meteor.bolt = new ArrayList<>();
            Vec3 top = meteor.to.add((RANDOM.nextDouble() - 0.5) * 18, 52, (RANDOM.nextDouble() - 0.5) * 18);
            List<Vec3> trunk = jagged(top, meteor.to, 5);
            meteor.bolt.add(trunk);
            for (int k = 0; k < 6; k++) {
                Vec3 from = trunk.get(5 + k * 4);
                double angle = RANDOM.nextDouble() * Math.PI * 2, size = 6 + RANDOM.nextDouble() * 10;
                meteor.bolt.add(jagged(from, from.add(Math.cos(angle) * size * 0.7,
                        -size * (0.4 + RANDOM.nextDouble() * 0.5), Math.sin(angle) * size * 0.7), 3));
            }
        }
        for (int s = 0; s < meteor.bolt.size(); s++) {
            List<Vec3> path = meteor.bolt.get(s);
            float w = s == 0 ? width : width * 0.4F;
            for (int i = 1; i < path.size(); i++) {
                paint.beam(path.get(i - 1), path.get(i), w * 1.8F, 1, 0.32F, 0.02F, 0.3F * fade);
                paint.beam(path.get(i - 1), path.get(i), w * 0.7F, 1, 0.68F, 0.15F, 0.85F * fade);
                paint.beam(path.get(i - 1), path.get(i), w * 0.28F, 1, 0.97F, 0.82F, fade);
            }
        }
    }

    private static List<Vec3> jagged(Vec3 from, Vec3 to, int levels) {
        List<Vec3> path = new ArrayList<>(List.of(from, to));
        for (int level = 0; level < levels; level++) {
            List<Vec3> next = new ArrayList<>();
            next.add(path.get(0));
            for (int i = 1; i < path.size(); i++) {
                Vec3 a = path.get(i - 1), b = path.get(i);
                double reach = a.distanceTo(b) * 0.19;
                next.add(a.add(b).scale(0.5).add((RANDOM.nextDouble() * 2 - 1) * reach,
                        (RANDOM.nextDouble() * 2 - 1) * reach * 0.4, (RANDOM.nextDouble() * 2 - 1) * reach));
                next.add(b);
            }
            path = next;
        }
        return path;
    }

    // 罩住镜头的暗红天幕，画在天空之后、地形之前。
    private static void sky(PoseStack pose, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f matrix = pose.last().pose();
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float r = 60;
        float[][][] faces = {
                {{-r, r, -r}, {r, r, -r}, {r, r, r}, {-r, r, r}},
                {{-r, -r, -r}, {r, -r, -r}, {r, -r, r}, {-r, -r, r}},
                {{-r, -r, -r}, {r, -r, -r}, {r, r, -r}, {-r, r, -r}},
                {{-r, -r, r}, {r, -r, r}, {r, r, r}, {-r, r, r}},
                {{-r, -r, -r}, {-r, -r, r}, {-r, r, r}, {-r, r, -r}},
                {{r, -r, -r}, {r, -r, r}, {r, r, r}, {r, r, -r}}};
        for (float[][] face : faces) for (float[] v : face) {
            float high = v[1] > 0 ? 1 : 0;
            builder.vertex(matrix, v[0], v[1], v[2]).color(0.14F - 0.11F * high, 0.015F - 0.01F * high, 0.008F, alpha)
                    .endVertex();
        }
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private record Painter(VertexConsumer vertices, Matrix4f matrix, Vec3 camera) {
        private void vertex(Vec3 p, float r, float g, float b, float a) {
            vertices.vertex(matrix, (float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z))
                    .color(r, g, b, a).endVertex();
        }

        // 正反两种绕向都画，从哪一面看都可见
        private void quad(Vec3 a, float aa, Vec3 b, float ab, Vec3 c, float ac, Vec3 d, float ad,
                          float r, float g, float bl) {
            vertex(a, r, g, bl, aa); vertex(b, r, g, bl, ab); vertex(c, r, g, bl, ac); vertex(d, r, g, bl, ad);
            vertex(d, r, g, bl, ad); vertex(c, r, g, bl, ac); vertex(b, r, g, bl, ab); vertex(a, r, g, bl, aa);
        }

        /** 朝向镜头、中心实边缘透明的圆斑。 */
        void disc(Vec3 center, float size, float r, float g, float b, float alpha) {
            Vec3 view = center.subtract(camera).normalize();
            Vec3 right = view.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(view);
            Vec3 last = center.add(right.scale(size));
            for (int k = 1; k <= 8; k++) {
                double angle = k * Math.PI / 4;
                Vec3 next = center.add(right.scale(Math.cos(angle) * size)).add(up.scale(Math.sin(angle) * size));
                quad(center, alpha, last, 0, next, 0, center, alpha, r, g, b);
                last = next;
            }
        }

        private Vec3 side(Vec3 from, Vec3 to, float width) {
            return to.subtract(from).cross(from.subtract(camera)).normalize().scale(width);
        }

        /** 头粗尾尖、向尾端淡出的拖尾。 */
        void streak(Vec3 head, Vec3 tail, float width, float r, float g, float b, float alpha) {
            Vec3 side = side(head, tail, width);
            quad(head.add(side), 0, head, alpha, tail, 0, tail, 0, r, g, b);
            quad(head, alpha, head.subtract(side), 0, tail, 0, tail, 0, r, g, b);
        }

        void beam(Vec3 from, Vec3 to, float width, float r, float g, float b, float alpha) {
            Vec3 side = side(from, to, width * 0.5F);
            quad(from.add(side), alpha, from.subtract(side), alpha, to.subtract(side), alpha, to.add(side), alpha,
                    r, g, b);
        }

        /** 贴地圆环；inner 为 0 时是圆斑。 */
        void ground(Vec3 center, float inner, float outer, float r, float g, float b, float innerAlpha, float outerAlpha) {
            Vec3 base = center.add(0, 0.15, 0);
            for (int k = 0; k < 20; k++) {
                double a = k * Math.PI / 10, c = (k + 1) * Math.PI / 10;
                quad(base.add(Math.cos(a) * inner, 0, Math.sin(a) * inner), innerAlpha == 0 && inner == 0 ? outerAlpha : innerAlpha,
                        base.add(Math.cos(a) * outer, 0, Math.sin(a) * outer), outerAlpha,
                        base.add(Math.cos(c) * outer, 0, Math.sin(c) * outer), outerAlpha,
                        base.add(Math.cos(c) * inner, 0, Math.sin(c) * inner), innerAlpha == 0 && inner == 0 ? outerAlpha : innerAlpha,
                        r, g, b);
            }
        }
    }
}

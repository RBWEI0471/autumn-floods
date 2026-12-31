package com.yhy.autumnfloods.light;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.yhy.autumnfloods.AutumnFloods;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 光束与光学部件的画面。两刻之间按光速插值。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class LightRenderer {
    record Beam(Vec3 from, Vec3 to, int color, int edge, float width, boolean tail, boolean front, boolean fast, boolean cap,
                boolean startOpen, boolean endOpen, float startWidth, float endWidth, float full) {}
    /** normal 指向光球 core；aims 是各路去向的单位向量；depth 是第一次收到光时到光源经过的部件数，没收到过为 -1。 */
    record Part(int type, Vec3 pos, Vec3 normal, Vec3 core, float radius, int color, Vec3[] aims, int depth) {}

    private record Draw(double distance, Runnable run) {}

    record Orb(Vec3 pos, int color, int edge, float width) {}

    /** 部件画得比收光范围小一些，给中间的线路留出地方。 */
    private static final float SHRINK = 0.75f;
    static final List<Orb> orbs = new ArrayList<>();
    private static final List<Beam> beams = new ArrayList<>();
    static final List<Part> parts = new ArrayList<>();
    private static Links links = new Links();
    private static String dimension = "";
    private static long received;
    private static float speed, blueFactor;
    static float radiusBase = 0.25f, radiusStep = 0.25f;
    private static final BufferBuilder GLOW = new BufferBuilder(1 << 16), BEAM = new BufferBuilder(1 << 18);
    private static final Brush brush = new Brush();

    private LightRenderer() {}

    static void accept(byte[] data) {
        beams.clear();
        parts.clear();
        orbs.clear();
        links = new Links();
        if (data.length == 0) return;
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
        dimension = buffer.readResourceLocation().toString();
        speed = buffer.readFloat();
        blueFactor = buffer.readFloat();
        radiusBase = buffer.readFloat();
        radiusStep = buffer.readFloat();
        for (int i = buffer.readVarInt(); i > 0; i--)
            beams.add(new Beam(vec(buffer), vec(buffer), buffer.readByte(), buffer.readByte(), buffer.readFloat(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), true,
                    true, true, 0, 0, buffer.readFloat()));
        for (int i = buffer.readVarInt(); i > 0; i--)
            parts.add(new Part(buffer.readByte(), vec(buffer), vec(buffer), vec(buffer), buffer.readFloat() * SHRINK, buffer.readByte(),
                    aims(buffer), buffer.readVarInt()));
        for (int i = buffer.readVarInt(); i > 0; i--)
            orbs.add(new Orb(vec(buffer), buffer.readByte(), buffer.readByte(), buffer.readFloat()));
        links = new Links(beams, parts, orbs);
        beams.removeIf(Links::thin);
        List<Beam> drawn = Strands.join(Strands.split(beams, parts, orbs));
        beams.clear();
        beams.addAll(drawn);
        received = System.nanoTime();
    }

    private static Vec3[] aims(FriendlyByteBuf buffer) {
        Vec3[] aims = new Vec3[buffer.readVarInt()];
        for (int i = 0; i < aims.length; i++) aims[i] = vec(buffer);
        return aims;
    }

    static void push(double x, double y, double z) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        Vec3 now = player.getDeltaMovement(), next = now.add(x, y, z);
        // 推到 8192 为止；本来更快的不压慢。
        double max = Math.max(8192, now.length());
        if (next.length() > max) next = next.normalize().scale(max);
        player.setDeltaMovement(next);
    }

    private static Vec3 vec(FriendlyByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    /** 尾端往回推，最多推到身后的部件或光球：刚离开部件的一段不足一刻的路程，推满会穿到背面。 */
    private static Vec3 pulled(Vec3 from, Vec3 dir, Vec3 back) {
        return from.subtract(dir.scale(Math.min(back.length(), BeamPainter.travelled(from, dir, Vec3.ZERO))));
    }

    /** 光束用自己的着色器一次画完。 */
    private static void shoot() {
        BufferBuilder.RenderedBuffer built = BEAM.endOrDiscardIfEmpty();
        if (built == null) return;
        if (BeamShader.shader == null) {
            built.release();
            return;
        }
        BeamShader.shader.safeGetUniform("BeamTime").set((float) brush.time);
        BeamShader.shader.safeGetUniform("Daylight").set((float) brush.day);
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(() -> BeamShader.shader);
        BufferUploader.drawWithShader(built);
        RenderSystem.defaultBlendFunc();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        orbs.clear();
        beams.clear();
        parts.clear();
        links = new Links();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || beams.isEmpty() && links.links.isEmpty() && parts.isEmpty() && orbs.isEmpty()) return;
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        if (!minecraft.level.dimension().location().toString().equals(dimension)) {
            // 换了维度：旧的不再有效，免得回来时画出残影。
            beams.clear();
            parts.clear();
            orbs.clear();
            links = new Links();
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        brush.matrix = event.getPoseStack().last().pose();
        brush.time = (minecraft.level.getGameTime() % 24000 + event.getPartialTick()) / 20.0;
        double sky = minecraft.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, event.getCamera().getBlockPosition()) / 15.0;
        brush.day = sky * Math.max(0, Math.min(1, (minecraft.level.getSkyDarken(event.getPartialTick()) - 0.2) / 0.8));
        var glow = MultiBufferSource.immediate(GLOW);
        brush.glow = glow.getBuffer(RenderType.lightning());
        BEAM.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        brush.beam = BEAM;
        float lag = 1 - Math.min(1, (System.nanoTime() - received) / 50_000_000f);
        // 整根按远近排，先远后近；逐面排会在相邻光晕上排出台阶。
        List<Draw> queue = new ArrayList<>();
        for (Beam beam : beams) {
            Vec3 along = beam.to.subtract(beam.from);
            if (along.lengthSqr() < 1e-6) continue;
            Vec3 dir = along.normalize(), back = dir.scale(speed * (beam.fast ? blueFactor : 1) * lag);
            Vec3 from = beam.tail ? pulled(beam.from, dir, back) : beam.from;
            Vec3 to = beam.front ? beam.to.subtract(back) : beam.to;
            if (to.subtract(from).dot(dir) <= 0) continue;
            // 整段都在视野外的不画。
            if (!event.getFrustum().isVisible(new AABB(from, to).inflate(beam.width() * 3 + 0.5))) continue;
            // start 是起点在世界里沿方向的坐标，流动纹样按它取相位，相邻线段接得上。
            queue.add(new Draw(Brush.distance(from.subtract(camera), dir, to.distanceTo(from)),
                    () -> BeamPainter.draw(brush, from.subtract(camera), to.subtract(camera), dir, beam, from.dot(dir))));
        }
        double pulse = links.pulse(brush.time);
        for (Part part : parts) {
            if (!event.getFrustum().isVisible(new AABB(part.pos, part.pos).inflate(part.radius * 3))) continue;
            Links.Node node = links.of(part);
            Vec3 center = part.pos.subtract(camera);
            double distance = center.length() - 0.01;
            // 出口的光球压在光柱上面。
            if (node != null && node.exit != null) distance = Math.min(distance, Brush.distance(center, node.exit, 256) - 0.01);
            queue.add(new Draw(distance, () -> PartPainter.draw(brush, part, node, center, node == null ? -1 : Links.since(node, pulse))));
        }
        for (Links.Link link : links.links) {
            Vec3 dir = link.to().subtract(link.from()).normalize(), back = dir.scale(speed * (link.fast() ? blueFactor : 1) * lag);
            Vec3 from = link.tail() ? pulled(link.from(), dir, back) : link.from(), to = link.front() ? link.to().subtract(back) : link.to();
            if (to.subtract(from).dot(dir) <= 0 || !event.getFrustum().isVisible(new AABB(from, to).inflate(0.4))) continue;
            Vec3 core = Links.core(link);
            queue.add(new Draw(from.add(to).scale(0.5).distanceTo(camera),
                    () -> LinkPainter.link(brush, link, from.subtract(camera), to.subtract(camera), dir, Links.along(link, pulse), core == null ? null : core.subtract(camera))));
        }
        for (Orb orb : orbs) {
            if (!event.getFrustum().isVisible(new AABB(orb.pos, orb.pos).inflate(1))) continue;
            Vec3 center = orb.pos.subtract(camera);
            queue.add(new Draw(center.length() - 0.3, () -> LinkPainter.orb(brush, orb, center)));
        }
        queue.sort(Comparator.comparingDouble(draw -> -draw.distance));
        for (Draw draw : queue) draw.run.run();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        try {
            RenderSystem.disableCull();
            shoot();
            glow.endBatch();
        } finally {
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        }
    }
}

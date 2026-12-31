package com.yhy.autumnfloods.apparition;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yhy.autumnfloods.AutumnFloods;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** 世界阶段记下本帧的相机变换，HUD 阶段把锚点投影到屏幕后绘制。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class ApparitionRenderer {
    private static final Map<String, CompoundTag> figures = new LinkedHashMap<>();
    private static final Matrix4f transform = new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;
    private static String dimension = "";
    private static float partial, focal;
    // 锚定图形按此视场、此距离时显示所写大小。
    private static final float BASE_FOCAL = (float) (1 / Math.tan(Math.toRadians(35)));
    private static final float BASE_DISTANCE = 8;
    // 锚点离相机超过此距离时不画。
    private static final double MAX_DISTANCE = 128;

    private ApparitionRenderer() {}

    static void accept(CompoundTag tag) {
        String key = tag.getString("key");
        switch (tag.getString("op")) {
            case "clear" -> figures.clear();
            case "remove" -> figures.remove(key);
            case "put" -> figures.put(key, tag);
            case "track" -> {
                CompoundTag figure = figures.get(key);
                if (figure != null) {
                    tag.remove("op");
                    figure.merge(tag);
                }
            }
            default -> {}
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        figures.clear();
    }

    @SubscribeEvent
    public static void capture(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || figures.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        transform.set(event.getProjectionMatrix()).mul(event.getPoseStack().last().pose());
        camera = event.getCamera().getPosition();
        dimension = level.dimension().location().toString();
        partial = event.getPartialTick();
        focal = event.getProjectionMatrix().m11();
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        if (figures.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.level == null
                || !minecraft.level.dimension().location().toString().equals(dimension)) return;
        var window = minecraft.getWindow();
        float width = (float) (window.getWidth() / window.getGuiScale());
        float height = (float) (window.getHeight() / window.getGuiScale());
        GuiGraphics graphics = event.getGuiGraphics();
        for (CompoundTag figure : figures.values()) {
            float centerX = width / 2, centerY = height / 2, scale = 1;
            int anchor = figure.getInt("anchor");
            if (anchor != ApparitionService.SCREEN) {
                Vec3 position = new Vec3(figure.getDouble("x"), figure.getDouble("y"), figure.getDouble("z"));
                if (anchor == ApparitionService.POSITION) {
                    if (!dimension.equals(figure.getString("dimension"))) continue;
                } else {
                    if (!figure.getBoolean("visible")) continue;
                    Entity entity = minecraft.level.getEntity(figure.getInt("entity"));
                    if (entity != null) position = entity.getEyePosition(partial);
                }
                if (position.distanceToSqr(camera) > MAX_DISTANCE * MAX_DISTANCE) continue;
                Vector4f clip = new Vector4f((float) (position.x - camera.x), (float) (position.y - camera.y),
                        (float) (position.z - camera.z), 1).mul(transform);
                if (clip.w <= 0.05f) continue;
                centerX += clip.x / clip.w * width / 2;
                centerY -= clip.y / clip.w * height / 2;
                scale = focal / BASE_FOCAL * BASE_DISTANCE / clip.w;
            }
            draw(graphics, figure, width, height, centerX, centerY, scale);
        }
    }

    /** center 是图形所认的屏幕正中；scale 整体缩放图形（区块位置、偏移、半径、线宽、点）。 */
    private static void draw(GuiGraphics graphics, CompoundTag figure, float width, float height,
                             float centerX, float centerY, float scale) {
        float unit = height / 81 * scale;
        float size = (float) figure.getDouble("size");
        int color = 0xFF000000 | figure.getInt("color");
        ListTag values = figure.getList("points", Tag.TAG_DOUBLE);
        float[][] points = new float[values.size() / 4][2];
        for (int i = 0; i < points.length; i++) {
            points[i][0] = centerX + (float) (width * (values.getDouble(i * 4) - 0.5) * scale
                    + values.getDouble(i * 4 + 2) * unit);
            points[i][1] = centerY + (float) (height * (values.getDouble(i * 4 + 1) - 0.5) * scale
                    + values.getDouble(i * 4 + 3) * unit);
        }
        int kind = figure.getInt("kind");
        if (kind == ApparitionService.TEXT) {
            float textScale = size * 2 * unit / 9;
            if (figure.contains("json")) {
                var component = Component.Serializer.fromJson(figure.getString("json"));
                if (component != null) wrapped(graphics, component, points[0], textScale, width * 0.9f, color);
            } else {
                text(graphics, figure.getString("text"), points[0], textScale, color);
            }
            return;
        }
        float half = size * unit / 8;
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();
        if (kind == ApparitionService.CIRCLE) {
            float radius = (float) figure.getDouble("radius") * unit;
            int segments = Math.max(32, Math.min(256, (int) (radius * 2)));
            float[] previous = {points[0][0] + radius, points[0][1]};
            for (int i = 1; i <= segments; i++) {
                double angle = Math.PI * 2 * i / segments;
                float[] next = {points[0][0] + radius * (float) Math.cos(angle),
                        points[0][1] + radius * (float) Math.sin(angle)};
                line(vertices, matrix, previous, next, half, color);
                previous = next;
            }
        } else if (points.length == 1) {
            disc(vertices, matrix, points[0], size * unit / 2, color);
        } else {
            for (int i = 1; i < points.length; i++) {
                line(vertices, matrix, points[i - 1], points[i], half, color);
                if (i > 1) disc(vertices, matrix, points[i - 1], half, color);
            }
        }
        graphics.flush();
    }

    private static void text(GuiGraphics graphics, String text, float[] center, float scale, int color) {
        var font = Minecraft.getInstance().font;
        String[] lines = text.split("\n", -1);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(center[0], center[1], 0);
        pose.scale(scale, scale, 1);
        float top = -(lines.length * 10 - 1) / 2f;
        for (int i = 0; i < lines.length; i++) {
            graphics.drawString(font, lines[i], -font.width(lines[i]) / 2f, top + i * 10, color, true);
        }
        pose.popPose();
    }

    /**
     * 组件文字：字模一格占整数个屏幕像素，任何界面尺寸下笔画一样粗。
     * 原版中文字模一格是半个字体单位，所以每单位的像素数取偶数。
     */
    private static void wrapped(GuiGraphics graphics, Component text, float[] center, float scale,
                                float maxWidth, int color) {
        var font = Minecraft.getInstance().font;
        float gui = (float) Minecraft.getInstance().getWindow().getGuiScale();
        int pixels = 2 * Math.max(1, Math.round(scale * gui / 2));
        float exact = pixels / gui;
        var lines = font.split(text, Math.max(1, (int) (maxWidth / exact)));
        PoseStack pose = graphics.pose();
        pose.pushPose();
        // 起点也落在整像素上。
        pose.translate(Math.round(center[0] * gui) / gui, Math.round(center[1] * gui) / gui, 0);
        pose.scale(exact, exact, 1);
        int top = -(lines.size() * 10 - 1) / 2;
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), -(font.width(lines.get(i)) / 2), top + i * 10, color, true);
        }
        pose.popPose();
    }

    // 顶点顺序与 GuiGraphics.fill 一致，反过来会被背面剔除。
    private static void line(VertexConsumer vertices, Matrix4f matrix, float[] a, float[] b, float half, int color) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length == 0) return;
        float nx = -dy / length * half, ny = dx / length * half;
        vertex(vertices, matrix, a[0] - nx, a[1] - ny, color);
        vertex(vertices, matrix, a[0] + nx, a[1] + ny, color);
        vertex(vertices, matrix, b[0] + nx, b[1] + ny, color);
        vertex(vertices, matrix, b[0] - nx, b[1] - ny, color);
    }

    private static void disc(VertexConsumer vertices, Matrix4f matrix, float[] center, float radius, int color) {
        int quads = 12;
        double step = Math.PI / quads;
        for (int i = 0; i < quads; i++) {
            vertex(vertices, matrix, center[0], center[1], color);
            for (int corner = 0; corner < 3; corner++) {
                double angle = -(i * 2 + corner) * step;
                vertex(vertices, matrix, center[0] + radius * (float) Math.cos(angle),
                        center[1] + radius * (float) Math.sin(angle), color);
            }
        }
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, float x, float y, int color) {
        vertices.vertex(matrix, x, y, 0).color(color).endVertex();
    }
}

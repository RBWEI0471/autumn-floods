package com.yhy.autumnfloods.visual;

import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.math.HexCoord;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.pigment.ColorProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** 图案画法同界面的显示屏（client_scripts/pattern/patterns.js 的 afCanvasDraw*）；文字不限宽。显示面边长记作 100 单位。 */
public final class ImpressionRenderer extends EntityRenderer<ImpressionEntity> {
    private static final float FACE_BLOCKS = 1.0F;
    private static final float UNIT = FACE_BLOCKS / 100;
    private static final float TEXT_HEIGHT = 72;
    private static final float PATTERN_SIZE = 80;
    private static final float HALF_LINE = 1.5F;

    public ImpressionRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private record Drawing(List<float[]> points) {}

    private record Lines(String[] lines, float scale) {}

    private Object content(ImpressionEntity impression) {
        if (impression.clientContent == null) {
            CompoundTag tag = impression.getIotaTag();
            String type = tag.getString("hexcasting:type");
            if (type.equals("hexcasting:pattern")) {
                impression.clientContent = drawing(HexPattern.fromNBT(tag.getCompound("hexcasting:data")));
                impression.clientHalfWidth = 0;
            } else {
                String text = type.equals("moreiotas:string")
                        ? tag.getString("hexcasting:data") : IotaType.getDisplay(tag).getString();
                impression.clientContent = lines(impression, text.split("\\r?\\n"));
            }
        }
        return impression.clientContent;
    }

    /** 字号只由显示面高度和行数决定。 */
    private Lines lines(ImpressionEntity impression, String[] lines) {
        float scale = Math.min(TEXT_HEIGHT / (lines.length * 10 - 1), TEXT_HEIGHT / 10);
        int width = 0;
        for (String line : lines) width = Math.max(width, getFont().width(line));
        impression.clientHalfWidth = width * scale * UNIT / 2;
        return new Lines(lines, scale);
    }

    @Override
    public boolean shouldRender(ImpressionEntity impression, Frustum frustum, double x, double y, double z) {
        // 剔除范围取决于内容宽度，先备好内容。
        content(impression);
        return super.shouldRender(impression, frustum, x, y, z);
    }

    /** 居中并缩放到图案区域后的折线顶点。 */
    private static Drawing drawing(HexPattern pattern) {
        List<float[]> points = new ArrayList<>();
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        for (HexCoord point : pattern.positions()) {
            float x = point.getQ() + point.getR() / 2.0F;
            float y = (float) (point.getR() * Math.sqrt(3) / 2);
            points.add(new float[] {x, y});
            x0 = Math.min(x0, x);
            y0 = Math.min(y0, y);
            x1 = Math.max(x1, x);
            y1 = Math.max(y1, y);
        }
        float scale = Math.min(PATTERN_SIZE / Math.max(1, x1 - x0), PATTERN_SIZE / Math.max(1, y1 - y0));
        for (float[] point : points) {
            point[0] = (point[0] - (x0 + x1) / 2) * scale;
            point[1] = (point[1] - (y0 + y1) / 2) * scale;
        }
        return new Drawing(points);
    }

    @Override
    public void render(ImpressionEntity impression, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light) {
        ColorProvider colors = impression.getPigment().getColorProvider();
        float time = impression.tickCount + partialTick;
        Vec3 center = impression.getPosition(partialTick);
        Object content = content(impression);
        pose.pushPose();
        // 与名牌相同的坐标系：看向显示面时 x 向右、y 向下，背向的一面被剔除。
        pose.mulPose(Axis.YP.rotationDegrees(-(impression.getViewYRot(partialTick) + 180)));
        pose.mulPose(Axis.XP.rotationDegrees(-impression.getViewXRot(partialTick)));
        pose.scale(-UNIT, -UNIT, UNIT);
        // 正反两面各画一次，转半圈后背面看也是正读。
        for (int side = 0; side < 2; side++) {
            if (content instanceof Drawing drawing) {
                VertexConsumer buffer = buffers.getBuffer(RenderType.textBackground());
                List<float[]> points = drawing.points();
                for (int i = 1; i < points.size(); i++) {
                    int color = 0xFF000000 | colors.getColor(time, center.add(points.get(i)[0] * UNIT,
                            -points.get(i)[1] * UNIT, 0));
                    segment(buffer, pose.last().pose(), points.get(i - 1), points.get(i), color);
                }
            } else {
                text((Lines) content, 0xFF000000 | colors.getColor(time, center), pose, buffers);
            }
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }
        pose.popPose();
        super.render(impression, yaw, partialTick, pose, buffers, light);
    }

    private static void segment(VertexConsumer buffer, Matrix4f matrix, float[] from, float[] to, int color) {
        float dx = to[0] - from[0], dy = to[1] - from[1];
        float length = (float) Math.hypot(dx, dy);
        if (length == 0) return;
        float ax = dx / length * HALF_LINE, ay = dy / length * HALF_LINE;
        // 两端各延长半个线宽，补上折角缺口。顶点顺序同 GuiGraphics.fill。
        vertex(buffer, matrix, from[0] - ax + ay, from[1] - ay - ax, color);
        vertex(buffer, matrix, from[0] - ax - ay, from[1] - ay + ax, color);
        vertex(buffer, matrix, to[0] + ax - ay, to[1] + ay + ax, color);
        vertex(buffer, matrix, to[0] + ax + ay, to[1] + ay - ax, color);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, float x, float y, int color) {
        buffer.vertex(matrix, x, y, 0).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    private void text(Lines content, int color, PoseStack pose, MultiBufferSource buffers) {
        Font font = getFont();
        String[] lines = content.lines();
        float scale = content.scale();
        float naturalHeight = lines.length * 10 - 1;
        for (int index = 0; index < lines.length; index++) {
            pose.pushPose();
            pose.translate(-font.width(lines[index]) * scale / 2, (index * 10 - naturalHeight / 2) * scale, 0);
            pose.scale(scale, scale, 1);
            font.drawInBatch(lines[index], 0, 0, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0,
                    LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public ResourceLocation getTextureLocation(ImpressionEntity impression) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

package com.yhy.autumnfloods.editor.client;

import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.math.HexCoord;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.utils.HexUtils;
import at.petrak.hexcasting.client.render.RenderLib;
import at.petrak.hexcasting.common.lib.hex.HexActions;
import com.mojang.blaze3d.systems.RenderSystem;
import com.yhy.autumnfloods.editor.IotaTree;
import com.yhy.autumnfloods.patternsearch.PatternCatalog;
import com.yhy.autumnfloods.patternsearch.Tooltips;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** 行的文字、墨色、缩略图与悬停内容。 */
final class RowTooltips {
    private static final int SMALLEST = 58;
    private static final int LARGEST = 142;
    /** 悬停画法从起笔到收笔由深到浅，看得出笔路。 */
    private static final int FIRST = 0xFF3D1560;
    private static final int LAST = 0xFFC04FD8;

    private RowTooltips() {}

    static Component label(CompoundTag iota, CompoundTag codes) {
        if (IotaTree.isList(iota)) return Component.translatable("autumnfloods.editor.list");
        var pattern = IotaTree.pattern(iota);
        if (pattern == null) return IotaType.getDisplay(iota);
        var info = PatternCatalog.identify(pattern);
        return info != null ? info.name() : Component.literal(code(pattern, codes));
    }

    /** HexParse 代码；无名笔画在名称视图里不带开头的下划线。 */
    private static String code(HexPattern pattern, CompoundTag codes) {
        var strokes = pattern.anglesSignature();
        if (!codes.contains(strokes)) return strokes;
        var code = codes.getString(strokes);
        return code.startsWith("_") ? code.substring(1) : code;
    }

    /** 文字自身没带颜色时用的墨色。 */
    static int color(CompoundTag iota) {
        if (IotaTree.isList(iota)) return Skin.BRACKET;
        var pattern = IotaTree.pattern(iota);
        if (pattern == null) return Skin.INK;
        var strokes = pattern.anglesSignature();
        if (strokes.equals(HexActions.OPEN_PAREN.prototype().anglesSignature())
                || strokes.equals(HexActions.CLOSE_PAREN.prototype().anglesSignature())
                || strokes.equals(HexActions.ESCAPE.prototype().anglesSignature())) return Skin.BRACKET;
        var info = PatternCatalog.identify(pattern);
        return info != null && info.id().equals("hexcasting:number") ? Skin.NUMBER : Skin.INK;
    }

    /** 这一行能翻到的手册页所属的图案信息；没有页时为 null。 */
    static PatternCatalog.@Nullable Info documented(CompoundTag iota) {
        var pattern = IotaTree.pattern(iota);
        var info = pattern == null ? null : PatternCatalog.identify(pattern);
        return info == null || info.pages().isEmpty() ? null : info;
    }

    /**
     * 图案行的悬停：画法框随图案大小变大，说明放在下面，竖着放不下时放到右边；整体不出屏。
     * 须在书页样式下调用。
     */
    static void render(GuiGraphics graphics, int left, int rowY, int mouseX, int mouseY, CompoundTag iota,
            CompoundTag codes, int width, int height) {
        var pattern = IotaTree.pattern(iota);
        if (pattern == null) {
            var font = Minecraft.getInstance().font;
            Tooltips.box(graphics, font.split(IotaType.getDisplay(iota), width / 2), mouseX + 12, mouseY - 4);
            return;
        }
        var info = PatternCatalog.identify(pattern);
        var code = info == null ? Component.literal(code(pattern, codes)) : null;

        var coords = pattern.positions(new HexCoord(0, 0));
        var wanted = (int) Math.max(SMALLEST, Math.min(LARGEST, extent(coords) * 8 + 18));
        var room = height - 8;
        var stack = Tooltips.stack("", info, code, null, room);
        var below = Math.min(wanted, room - 3 - stack.height()) >= Math.min(wanted, SMALLEST);
        var size = below ? Math.min(wanted, room - 3 - stack.height()) : Math.min(wanted, room);
        var totalWidth = below ? Math.max(size, stack.width() + 8) : size + stack.width() + 11;
        var totalHeight = below ? size + 3 + stack.height() : Math.max(size, stack.height());
        var x = Math.max(4, Math.min(left, width - 4 - totalWidth));
        var y = Math.max(4, Math.min(rowY - 20, height - 4 - totalHeight));
        shape(graphics, coords, x, y, size);
        Tooltips.draw(graphics, stack, below ? x + 4 : x + size + 7, below ? y + size + 7 : y + 4);
    }

    /** 图案在边长 1 的网格上横纵跨度较大的一边。 */
    private static float extent(List<HexCoord> coords) {
        float minX = 0, maxX = 0, minY = 0, maxY = 0;
        for (var coord : coords) {
            var point = HexUtils.coordToPx(coord, 1, Vec2.ZERO);
            minX = Math.min(minX, point.x);
            maxX = Math.max(maxX, point.x);
            minY = Math.min(minY, point.y);
            maxY = Math.max(maxY, point.y);
        }
        return Math.max(maxX - minX, maxY - minY);
    }

    /** 把图案缩放进以 (centerX, centerY) 为中心、边长 room 的方框。 */
    private static List<Vec2> fit(List<HexCoord> coords, float centerX, float centerY, float room, float most) {
        var unit = coords.stream().map(coord -> HexUtils.coordToPx(coord, 1, Vec2.ZERO)).toList();
        float minX = 0, maxX = 0, minY = 0, maxY = 0;
        for (var point : unit) {
            minX = Math.min(minX, point.x);
            maxX = Math.max(maxX, point.x);
            minY = Math.min(minY, point.y);
            maxY = Math.max(maxY, point.y);
        }
        var scale = Math.min(most, room / Math.max(1, Math.max(maxX - minX, maxY - minY)));
        var originX = centerX - (minX + maxX) / 2 * scale;
        var originY = centerY - (minY + maxY) / 2 * scale;
        return unit.stream().map(point -> new Vec2(originX + point.x * scale, originY + point.y * scale)).toList();
    }

    /** 线宽按每一段在屏上的长度取，复杂图案的线细，不糊成一团。 */
    private static float stroke(List<Vec2> points, float share, float thinnest, float thickest) {
        var segment = points.size() < 2 ? 0 : (float) Math.sqrt(points.get(0).distanceToSqr(points.get(1)));
        return Math.max(thinnest, Math.min(thickest, segment * share));
    }

    private static void dot(Matrix4f matrix, Vec2 point, float radius, int color) {
        RenderLib.drawSpot(matrix, point, radius, (color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F,
                (color & 255) / 255F, 1);
    }

    /** 行首的缩略图，画在 size 见方的格子里。调用前须设好着色器。 */
    static void thumbnail(Matrix4f matrix, HexPattern pattern, float left, float top, float size) {
        var points = fit(pattern.positions(new HexCoord(0, 0)), left + size / 2, top + size / 2, size - 3, 5);
        var width = stroke(points, 0.22F, 0.35F, 0.9F);
        RenderLib.drawLineSeq(matrix, points, width, 0, Skin.PATTERN, Skin.PATTERN);
        dot(matrix, points.get(0), Math.max(0.6F, width * 1.25F), Skin.PATTERN);
    }

    private static void shape(GuiGraphics graphics, List<HexCoord> coords, int left, int top, int size) {
        var points = fit(coords, left + size / 2F, top + size / 2F, size - 16, 12);
        var width = stroke(points, 0.16F, 0.6F, 2.2F);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        Skin.floating(graphics, left, top, size, size);
        graphics.flush();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        var matrix = graphics.pose().last().pose();
        RenderLib.drawLineSeq(matrix, points, width, 0, FIRST, LAST);
        if (width >= 1)
            for (var index = 1; index < points.size(); index++) dot(matrix, points.get(index), width * 0.8F, FIRST);
        dot(matrix, points.get(0), Math.max(1.4F, width * 1.8F), FIRST);
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        graphics.pose().popPose();
    }
}

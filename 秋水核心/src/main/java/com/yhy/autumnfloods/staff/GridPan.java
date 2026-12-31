package com.yhy.autumnfloods.staff;

import at.petrak.hexcasting.api.casting.eval.ResolvedPattern;
import at.petrak.hexcasting.api.utils.HexUtils;
import java.util.List;
import net.minecraft.world.phys.Vec2;

/** 网格上下平移：记平移行数，一行高三个格距；只留在本次游戏里。 */
public final class GridPan {
    private static int rows;

    private GridPan() {}

    public static int rows() {
        return rows;
    }

    public static float offsetY(float hexSize) {
        return -rows * hexSize * 3;
    }

    static void move(int delta) {
        rows = Math.max(0, rows + delta);
    }

    static void reset() {
        rows = 0;
    }

    /** 重新打开界面时，原位置已没有图案就归零。 */
    static void resetIfEmpty(List<ResolvedPattern> patterns, float hexSize, int width, int height) {
        var margin = hexSize * 1.5F;
        if (points(patterns, hexSize, width, height).stream()
                .noneMatch(point -> point.y >= -margin && point.y <= height + margin))
            rows = 0;
    }

    /** 未平移时横向落在屏内的格点位置。 */
    private static List<Vec2> points(List<ResolvedPattern> patterns, float hexSize, int width, int height) {
        var center = new Vec2(width / 2F, height / 2F);
        var margin = hexSize * 1.5F;
        return patterns.stream()
                .flatMap(drawn -> drawn.getPattern().positions(drawn.getOrigin()).stream())
                .map(coord -> HexUtils.coordToPx(coord, hexSize, center))
                .filter(point -> point.x >= -margin && point.x <= width + margin)
                .toList();
    }
}

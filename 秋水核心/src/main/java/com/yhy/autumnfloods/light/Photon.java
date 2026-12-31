package com.yhy.autumnfloods.light;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/** 一刻放出、只有一种颜色状态的光。 */
final class Photon {
    final Vec3 dir;
    Vec3 pos;
    /** 截面的两根基向量。 */
    final Vec3 u, v;
    final int color, edge;
    final double n;
    /** 同路同状态的总份数：决定光柱粗细。 */
    double bulk;
    /** 剩余射程（基础速度的格数；速度特性实际走两倍）。 */
    double range;
    /** 在哪些棱镜、分光处分开后还没收回：低 4 位是走了的路，高位是当时分出的全部路。 */
    Map<Integer, Integer> history = Map.of();
    /** 走过哪些分光处：键是处所编号的集合，值是红绿蓝各有多大比例走过这一组；没列出的比例哪处都没走过。 */
    Map<Set<Integer>, double[]> seen = Map.of();
    final UUID owner;
    /** 这段直线从哪里出发（光源或部件）。 */
    Vec3 origin;
    /** 炮身内的光：前方不远就会射进部件。画细，不起作用，不被挡。每刻按现有部件重判。 */
    boolean inner;
    /** 本刻还要走的格数。 */
    double step;
    int hops;
    int lastPart = -1;
    boolean fresh = true;
    /** 本段起点钉在部件上。 */
    boolean anchored;
    /** 仍未被挡住的子射线。 */
    long alive = -1L;
    Set<Long> blocks;
    Set<Integer> entities;
    /** 出生时身体罩住发射点的实体：光离开之前既不挡光也不受影响。 */
    Set<Integer> inside;

    Photon(Vec3 pos, Vec3 dir, int color, int edge, double n, double range, UUID owner) {
        this.pos = pos;
        this.origin = pos;
        this.dir = dir;
        Vec3 side = Math.abs(dir.y) < 0.99 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        this.u = dir.cross(side).normalize();
        this.v = dir.cross(u).normalize();
        this.color = color;
        this.edge = edge;
        this.n = n;
        this.bulk = n;
        this.range = range;
        this.owner = owner;
    }

    boolean white() {
        return color == LightColor.WHITE;
    }

    /** 辅色红：穿透。 */
    boolean pierces() {
        return edge == LightColor.RED;
    }

    /** 辅色绿：无视方块，只照生物。 */
    boolean filters() {
        return edge == LightColor.GREEN;
    }

    /** 辅色蓝：速度和射程按 blueFactor 放大。 */
    double factor() {
        return edge == LightColor.BLUE ? LightService.INSTANCE.tuning.blueFactor : 1;
    }

    // 出发点前方 aim 格内会射进部件的一段是炮身内的光，半径固定 THIN。
    static final double THIN = 0.15;

    /** 实际半径：细段固定，否则按主色份数对数增长。 */
    double radius() {
        return inner ? THIN : fullRadius();
    }

    double fullRadius() {
        LightTuning tuning = LightService.INSTANCE.tuning;
        if (white()) return tuning.radiusBase;
        return Math.max(tuning.radiusBase, Math.min(tuning.radiusMax, tuning.radiusBase + tuning.radiusStep * (Math.log(bulk) / Math.log(2))));
    }

    boolean hitBlock(long key) {
        if (blocks == null) blocks = new HashSet<>();
        return blocks.add(key);
    }

    boolean hitEntity(int id) {
        if (entities == null) entities = new HashSet<>();
        return entities.add(id);
    }
}

package com.yhy.autumnfloods.light;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** 光路上的部件：半径固定的小球，只用光束中心线判定。 */
final class LightPart {
    static final int MIRROR = 0, DISPERSER = 1, SHIFTER = 2, PRISM = 3;

    final int id, type;
    final Vec3 pos;
    /** 各路的去向：辰极一路；天枢一路或按比例两路；星等左、右；月虹红、绿、蓝。放下时定好。 */
    final Vec3[] aims;
    /** 放下时的光球位置；部件正对它。 */
    final Vec3 core;
    final Vec3 normal;
    /** 辰极：1、-1 或 0。 */
    final int color;
    /** 天枢：相合 1、相辅 2、只转向 0。 */
    int mode;
    /** 天枢分两路时第一路占的份数比例。 */
    double ratio;
    /** 到光源的经过部件数，决定同一刻里谁先收光。 */
    int depth, seen;
    /** 第一次收到光时的 depth，画面按它排先后；还没收到过为 -1。 */
    int first = -1;
    /** 分光的处所编号：原处换上的新分光沿用。 */
    int site;
    final List<Photon> inbox = new ArrayList<>();
    /** 本刻射出的光，供读数。 */
    final List<LightTrails.Ray> output = new ArrayList<>();

    LightPart(int id, int type, Vec3 pos, Vec3[] aims, Vec3 core, int color) {
        this.id = id;
        this.type = type;
        this.pos = pos;
        this.aims = aims;
        this.core = core;
        this.normal = core.subtract(pos).normalize();
        this.color = color;
    }

    static double radius() {
        return LightService.INSTANCE.tuning.partRadius;
    }

    /** 中心线在 length 之内碰到本部件的距离，碰不到返回 -1。容差让恰好落在两刻交界上的部件不漏掉。 */
    double reach(Vec3 from, Vec3 dir, double length) {
        double t = pos.subtract(from).dot(dir);
        if (t < -1e-6 || t > length + 1e-6) return -1;
        if (from.add(dir.scale(t)).distanceToSqr(pos) > radius() * radius() + 1e-9) return -1;
        return Math.max(0, Math.min(t, length));
    }
}

package com.yhy.autumnfloods.light;

import net.minecraft.world.phys.Vec3;

/** 光学部件：正对光球。镜影是圆面，棱镜、分光、移色罩在透明的球里。线条由着色器画，一圈只用一个面。 */
final class PartPainter {
    private PartPainter() {}

    private static final float[] PALE = Brush.hex(0xE9F1FF), UP = Brush.hex(0x6AA8FF), DOWN = Brush.hex(0xFF7D86);
    /** 收光半径缩小后，部件按它定大小。 */
    private static final double UNIT = 0.3;

    /** 部件自己的方位：out 背着光球，u、w 在圆面上。 */
    private record Frame(Vec3 center, Vec3 out, Vec3 u, Vec3 w, double k) {
        Vec3 at(double angle, double radius, double height) {
            return center.add(u.scale(Math.cos(angle) * radius * k)).add(w.scale(Math.sin(angle) * radius * k)).add(out.scale(height * k));
        }

        Vec3[] plane() {
            return new Vec3[]{u, w};
        }
    }

    /** since 是流光到达后过了几秒，还没到为负。 */
    static void draw(Brush b, LightRenderer.Part part, Links.Node node, Vec3 center, double since) {
        double flash = since >= 0 ? Math.exp(-since * 2.6) : 0;
        Vec3 out = part.normal().scale(-1), u = flat(part.aims().length > 0 && turned(part) ? part.aims()[0] : new Vec3(0, 1, 0), out);
        if (u == null) u = Brush.basis(out)[0];
        Frame f = new Frame(center, out, u, out.cross(u), part.radius() / UNIT);
        double size = switch (part.type()) {
            case LightPart.MIRROR -> mirror(b, f);
            case LightPart.PRISM -> prism(b, f, part, flash);
            case LightPart.DISPERSER -> split(b, f, part, flash);
            default -> shift(b, f, part.color(), flash);
        };
        // 流光经过，荡开一圈。
        if (flash > 0.02 && node != null && node.color >= 0)
            b.ring(center, f.plane(), size * f.k * (1.03 + 0.55 * (1 - Math.exp(-since * 3.2))), 0.012,
                    Brush.mix(Brush.rgb(node.color / 8), Brush.WHITE, 0.55), 0.9 * flash, Brush.RING);
        if (node != null) LinkPainter.ball(b, node, center, flash);
    }

    private static boolean turned(LightRenderer.Part part) {
        return part.type() == LightPart.PRISM || part.type() == LightPart.DISPERSER;
    }

    /** 去掉沿 out 的分量；与它平行时为 null。 */
    private static Vec3 flat(Vec3 v, Vec3 out) {
        Vec3 flat = v.subtract(out.scale(v.dot(out)));
        return flat.lengthSqr() < 1e-6 ? null : flat.normalize();
    }

    private static double mirror(Brush b, Frame f) {
        b.ring(f.center, f.plane(), 0.32 * f.k, 0.02, PALE, 1, Brush.PLATE);
        return 0.32;
    }

    /** 罩在外面的球：正对光球一圈，再斜绕两圈。 */
    private static void globe(Brush b, Frame f, double r, float[] color, double spin, double flash) {
        b.globe(f.center, r * f.k, color);
        b.ring(f.center, f.plane(), r * 0.985 * f.k, 0.010, color, 0.6, Brush.RING);
        for (int i = 0; i < 2; i++) {
            double a = b.time * 0.4 * spin + i * Math.PI / 2 + 1.2 * flash * spin;
            Vec3 x = f.u.scale(Math.cos(a)).add(f.w.scale(Math.sin(a)));
            Vec3 y = f.out.cross(x).scale(0.55).add(f.out.scale(0.835)).normalize();
            b.ring(f.center, new Vec3[]{x, y}, r * 0.985 * f.k, 0.008, Brush.mix(color, Brush.WHITE, 0.2), 0.4, Brush.RING);
        }
    }

    /** 球里嵌一枚正四面体，尖对着光球，另三个角朝着三路去向。 */
    private static double prism(Brush b, Frame f, LightRenderer.Part part, double flash) {
        double r = 0.42;
        globe(b, f, r, PALE, 1, flash);
        Vec3[] corner = new Vec3[3];
        for (int i = 0; i < 3; i++) {
            Vec3 way = i < part.aims().length ? flat(part.aims()[i], f.out) : null;
            corner[i] = way == null ? f.at(i * Brush.TAU / 3, r * 0.943, r * 0.333)
                    : f.center.add(way.scale(r * 0.943 * f.k)).add(f.out.scale(r * 0.333 * f.k));
        }
        Vec3 tip = f.at(0, 0, -r);
        for (int i = 0; i < 3; i++) b.face(corner[i], corner[(i + 1) % 3], tip, PALE, 0.10 + 0.07 * i + 0.15 * flash);
        b.face(corner[0], corner[1], corner[2], PALE, 0.08);
        for (int i = 0; i < 3; i++) {
            b.edge(corner[i], corner[(i + 1) % 3], 0.015, PALE, 1);
            b.edge(corner[i], tip, 0.015, PALE, 1);
        }
        for (int i = 0; i < 3; i++) b.bead(corner[i], 0.1 * f.k, Brush.rgb(1 << i));
        b.bead(tip, 0.055 * f.k, PALE);
        return r;
    }

    /** 刻度球，两个尖角指着两路去向。 */
    private static double split(Brush b, Frame f, LightRenderer.Part part, double flash) {
        double r = 0.36;
        globe(b, f, r, PALE, 1, flash);
        b.ring(f.center, f.plane(), r * f.k, 0.008, PALE, 0.8, Brush.TICKS);
        for (int i = 0; i < 2; i++) {
            Vec3 way = i < part.aims().length ? flat(part.aims()[i], f.out) : null;
            if (way == null) way = f.u.scale(i == 0 ? 1 : -1);
            Vec3 across = f.out.cross(way), point = f.center.add(way.scale(r * 1.3 * f.k));
            for (int s = -1; s <= 1; s += 2)
                b.edge(f.center.add(way.scale(r * 0.36 * f.k)).add(across.scale(s * r * 0.5 * f.k)), point, 0.018, Brush.WHITE, 1);
        }
        return r;
    }

    /** 三色珠子绕着环走，方向就是移色的方向；不移色时停着。 */
    private static double shift(Brush b, Frame f, int step, double flash) {
        double r = 0.35;
        globe(b, f, r, step > 0 ? UP : step < 0 ? DOWN : PALE, step < 0 ? -1 : 1, flash);
        for (int i = 0; i < 3; i++) b.bead(f.at(Brush.TAU * (b.time * 0.09 * step + i / 3.0), r, 0), 0.075 * f.k, Brush.rgb(1 << i));
        return r;
    }
}

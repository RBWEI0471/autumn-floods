package com.yhy.autumnfloods.light;

import net.minecraft.world.phys.Vec3;

/** 炮身内的光、部件里的光球和光源的大光球。都朝向镜头，花纹在着色器里。 */
final class LinkPainter {
    private LinkPainter() {}

    static final int JET = 1, BALL = 2, MUZZLE = 7;
    /** 光晕能伸到的最宽处。 */
    private static final double WIDE = 0.34;

    /** 一段细光：在部件处收拢，流光经过时鼓起来。pulse 是流光离这一段起点的距离，core 是光球的位置，没有则为 null。 */
    static void link(Brush b, Links.Link link, Vec3 from, Vec3 to, Vec3 dir, double pulse, Vec3 core) {
        Vec3 foot = from.subtract(dir.scale(from.dot(dir)));
        if (foot.lengthSqr() < 1e-6) return;
        Vec3 side = dir.cross(foot.scale(-1)).normalize();
        double length = to.subtract(from).length();
        // 两头各自是收拢、直接伸进光球，还是悬在半路要淡出。
        int ends = end(link.start(), link.tail()) + 3 * end(link.end(), link.front());
        double wide = WIDE + Brush.distance(from, dir, length) * 0.003, last = -1;
        for (double s : Brush.stations(from, dir, length, 0.3)) {
            if (last >= 0) {
                Vec3 p = from.add(dir.scale(last)), q = from.add(dir.scale(s));
                double x = gloss(p, dir, core), z = gloss(q, dir, core);
                put(b, p.subtract(side.scale(wide)), link, length, pulse, ends, x, last, -wide);
                put(b, p.add(side.scale(wide)), link, length, pulse, ends, x, last, wide);
                put(b, q.add(side.scale(wide)), link, length, pulse, ends, z, s, wide);
                put(b, q.subtract(side.scale(wide)), link, length, pulse, ends, z, s, -wide);
            }
            last = s;
        }
    }

    /** 丝弦一样的高光：映着光球，落在视线与光球夹角正好的那一处，视角一动就顺着光滑走。 */
    private static double gloss(Vec3 p, Vec3 dir, Vec3 core) {
        if (core == null) return 0;
        Vec3 half = core.subtract(p).normalize().subtract(p.normalize()).normalize();
        double c = half.dot(dir);
        return Math.pow(Math.max(0, 1 - c * c), 34);
    }

    private static int end(Links.Node node, boolean moving) {
        return node == null || moving ? 2 : node.orb() ? 0 : 1;
    }

    private static void put(Brush b, Vec3 p, Links.Link link, double length, double pulse, int ends, double gloss, double s, double y) {
        b.beam.vertex(b.matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(link.color(), 0, (int) (255 * link.power()), (int) (255 * near(p)))
                .uv((float) s, (float) y).uv2((int) (1000 * Math.min(32, length)), (int) (1000 * pulse))
                .normal((float) gloss, ends / 8f, JET / 8f).endVertex();
    }

    /** 部件里的光球：几路光的接头藏在里面。flash 是流光经过时的亮度。 */
    static void ball(Brush b, Links.Node node, Vec3 center, double flash) {
        boolean out = node.exit != null;
        double r = out ? 0.15 + 0.17 * node.exitPower : 0.12 * (1 + 0.3 * flash), size = r * 2.6;
        int color = out ? node.exitColor : node.color;
        if (color < 0 || center.lengthSqr() < 1e-4) return;
        // 出口的光球挪到朝镜头的一侧，盖住光柱的起点。
        Vec3 middle = center.subtract(center.normalize().scale(out ? Math.min(r, center.length() * 0.3) : 0));
        sphere(b, middle, middle.length() / center.length(), r, size, color, node.exitPower, out ? MUZZLE : BALL);
    }

    /** 光源的大光球。 */
    static void orb(Brush b, LightRenderer.Orb orb, Vec3 center) {
        double r = 0.34 * (1 + 0.03 * Math.sin(b.time * 5));
        if (center.lengthSqr() > 1e-4) sphere(b, center, 1, r, r * 2.6, orb.color() * 8 + orb.edge(), 0, BALL);
    }

    private static void sphere(Brush b, Vec3 center, double shrink, double r, double size, int color, double power, int kind) {
        Vec3[] board = Brush.board(center);
        int alpha = (int) (255 * near(center));
        for (double[] c : Brush.CORNERS) {
            Vec3 p = Brush.on(center, board, c[0] * size * shrink, c[1] * size * shrink);
            b.beam.vertex(b.matrix, (float) p.x, (float) p.y, (float) p.z).color(color, 0, (int) (255 * power), alpha)
                    .uv((float) (c[0] * size), (float) (c[1] * size)).uv2((int) (r * 1000), 0).normal(0, 0, kind / 8f).endVertex();
        }
    }

    /** 贴近眼睛的光变淡，不挡视线。 */
    static double near(Vec3 p) {
        double t = Math.max(0, Math.min(1, (p.length() - 0.7) / 2.9));
        return 0.1 + 0.9 * t * t * (3 - 2 * t);
    }
}

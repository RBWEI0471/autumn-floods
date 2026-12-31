package com.yhy.autumnfloods.light;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** 画面原语。坐标一律相对摄像机；beam 交给光束的着色器，glow 是加色发光层。 */
final class Brush {
    static final double TAU = Math.PI * 2;

    VertexConsumer glow, beam;
    Matrix4f matrix;
    double time;
    /** 天光亮度 0 到 1：亮处换成盖色的画法，免得颜色被天空冲成白色。 */
    double day;

    // 按颜色编号：红、绿、黄、蓝、品红、青、白。与着色器一致。
    private static final float[][] PALETTE = {
            {1f, 1f, 1f}, hex(0xFF4F6D), hex(0x2FDF9A), hex(0xFFC861),
            hex(0x4A84FF), hex(0xD070FF), hex(0x4FDCFF), {0.90f, 0.94f, 1f}};

    static float[] hex(int c) {
        return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    }

    static float[] rgb(int color) {
        return PALETTE[color & 7];
    }

    static float[] mix(float[] a, float[] b, double t) {
        float k = (float) t;
        return new float[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
    }

    static final float[] WHITE = {1f, 1f, 1f};

    static Vec3[] basis(Vec3 dir) {
        Vec3 u = dir.cross(Math.abs(dir.y) < 0.99 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
        return new Vec3[]{u, dir.cross(u).normalize()};
    }

    static Vec3 at(Vec3[] basis, double angle, double radius) {
        return basis[0].scale(Math.cos(angle) * radius).add(basis[1].scale(Math.sin(angle) * radius));
    }

    void vertex(VertexConsumer out, Vec3 p, float[] c, double alpha) {
        alpha *= 1 - 0.08 * day;
        out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(c[0], c[1], c[2], (float) Math.max(0, Math.min(1, alpha))).endVertex();
    }

    /** 四边形。两个图层画的时候都关掉背面剔除，每面只交一次顶点。 */
    void quad(VertexConsumer out, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] ca, double aa, float[] cb, double ab,
              float[] cc, double ac, float[] cd, double ad) {
        vertex(out, a, ca, aa);
        vertex(out, b, cb, ab);
        vertex(out, c, cc, ac);
        vertex(out, d, cd, ad);
    }

    void quad(VertexConsumer out, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] color, double alpha) {
        quad(out, a, b, c, d, color, alpha, color, alpha, color, alpha, color, alpha);
    }

    /** 贴脸的部分淡出，施法者顺着自己的光看出去不至于糊住视野。 */
    static double near(Vec3 p) {
        double t = Math.max(0, Math.min(1, (p.length() - 0.4) / 3.5));
        return 0.12 + 0.88 * t * t * (3 - 2 * t);
    }

    /** 摄像机到这段光的最近距离。 */
    static double distance(Vec3 from, Vec3 dir, double length) {
        return from.add(dir.scale(Math.max(0, Math.min(length, -from.dot(dir))))).length();
    }

    /** 沿线取样点：近处密、远处疏。返回值是离起点的距离。 */
    static double[] stations(Vec3 from, Vec3 dir, double length, double finest) {
        double[] s = new double[400];
        int n = 0;
        double t = 0;
        while (t < length && n < 398) {
            s[n++] = t;
            t += Math.max(finest, from.add(dir.scale(t)).length() * 0.12);
        }
        s[n++] = length;
        return java.util.Arrays.copyOf(s, n);
    }

    /** 朝向摄像机的光晕圆。 */
    void flare(Vec3 center, double radius, float[] color, double alpha) {
        if (center.lengthSqr() < 1e-6) return;
        Vec3[] basis = basis(center.normalize());
        alpha *= near(center);
        for (int i = 0; i < 16; i++) {
            Vec3 a = center.add(at(basis, TAU * i / 16, radius)), b = center.add(at(basis, TAU * (i + 1) / 16, radius));
            quad(glow, center, a, b, center, color, alpha, color, 0, color, 0, color, alpha);
        }
    }

    /** 面向摄像机的画板坐标系：右、上。 */
    static Vec3[] board(Vec3 center) {
        Vec3 look = center.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : center.normalize();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        return new Vec3[]{right, right.cross(look).normalize()};
    }

    static Vec3 on(Vec3 center, Vec3[] board, double x, double y) {
        return center.add(board[0].scale(x)).add(board[1].scale(y));
    }

    static final double[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
    private static final int LINE_RING = 4, LINE = 5, BEAD = 6, GLOBE = 8;
    /** 圆的花样：只有一圈；镜面带内圈；一圈向内的刻度。 */
    static final int RING = 0, PLATE = 1, TICKS = 2;

    private void put(Vec3 p, int kind, float[] color, double alpha, double s, double y, double u, double v) {
        double t = Math.max(0, Math.min(1, (p.length() - 0.3) / 0.9));
        beam.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color((int) (255 * color[0]), (int) (255 * color[1]), (int) (255 * color[2]),
                        (int) (255 * Math.max(0, Math.min(1, alpha * t * t * (3 - 2 * t)))))
                .uv((float) s, (float) y).uv2((int) u, (int) v).normal(0, 0, kind / 8f).endVertex();
    }

    /** 着色器画的圆：整个圆只用一个面。 */
    void ring(Vec3 center, Vec3[] plane, double radius, double width, float[] color, double alpha, int style) {
        double size = radius + width * 2 + Math.max(0.02, center.length() * 0.006);
        for (double[] c : CORNERS)
            put(center.add(plane[0].scale(c[0] * size)).add(plane[1].scale(c[1] * size)), LINE_RING, color, alpha,
                    c[0] * size, c[1] * size, radius * 1000, width * 10000 + style * 1000);
    }

    /** 透明的球：朝向摄像机的一个面，边缘亮、中间透。 */
    void globe(Vec3 center, double radius, float[] color) {
        double d = center.length();
        if (d < 1e-3) return;
        // 近看时球的轮廓比过球心的截面大一点。
        double seen = d > radius * 1.05 ? radius / Math.sqrt(1 - radius * radius / (d * d)) : radius;
        double size = seen + 0.02 + Math.max(0.02, d * 0.006);
        Vec3[] board = board(center);
        for (double[] c : CORNERS)
            put(on(center, board, c[0] * size, c[1] * size), GLOBE, color, 1, c[0] * size, c[1] * size, seen * 1000, 120);
    }

    /** 着色器画的一笔，朝向摄像机。 */
    void edge(Vec3 a, Vec3 z, double width, float[] color, double alpha) {
        Vec3 along = z.subtract(a), side = along.cross(a.add(z));
        if (side.lengthSqr() < 1e-10) return;
        double wide = width * 2 + Math.max(0.02, a.length() * 0.006);
        side = side.normalize().scale(wide);
        put(a.add(side), LINE, color, alpha, 0, wide, 0, width * 10000);
        put(z.add(side), LINE, color, alpha, 0, wide, 0, width * 10000);
        put(z.subtract(side), LINE, color, alpha, 0, -wide, 0, width * 10000);
        put(a.subtract(side), LINE, color, alpha, 0, -wide, 0, width * 10000);
    }

    /** 晶体的一个面。 */
    void face(Vec3 a, Vec3 c, Vec3 d, float[] color, double alpha) {
        for (Vec3 p : new Vec3[]{a, c, d, d}) put(p, LINE, color, alpha, 0, 0, 1, 0);
    }

    /** 小光珠。 */
    void bead(Vec3 center, double radius, float[] color) {
        Vec3[] board = board(center);
        for (double[] c : CORNERS)
            put(on(center, board, c[0] * radius, c[1] * radius), BEAD, color, 1, c[0] * radius, c[1] * radius, radius * 1000, 0);
    }
}

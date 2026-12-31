package com.yhy.autumnfloods.light;

import java.util.TreeSet;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** 光束的几何：射出的光柱；花纹交给着色器。 */
final class BeamPainter {
    private BeamPainter() {}

    /** 横向位置：0 是正中，1 是看到的轮廓，再往外是光晕。 */
    private static final double[] Q = {-2.4, -1.6, -1, -0.85, -0.6, -0.3, 0, 0.3, 0.6, 0.85, 1, 1.6, 2.4};

    /** 离开部件或光源后的格数；后面没有则很大。 */
    static double travelled(Vec3 from, Vec3 dir, Vec3 camera) {
        double best = 1000;
        for (LightRenderer.Part part : LightRenderer.parts) best = Math.min(best, behind(from, dir, part.pos().subtract(camera)));
        for (LightRenderer.Orb orb : LightRenderer.orbs) best = Math.min(best, behind(from, dir, orb.pos().subtract(camera)));
        return best;
    }

    private static double behind(Vec3 from, Vec3 dir, Vec3 node) {
        Vec3 off = from.subtract(node);
        double s = off.dot(dir);
        return s > -0.3 && off.subtract(dir.scale(s)).lengthSqr() < 0.2 ? Math.max(0, s) : 1000;
    }

    /** 口部的半径：从部件处张开，鼓出一团再收成光柱。与着色器一致。 */
    private static double mouth(double r, double m) {
        double u = Math.min(1, m / (2.4 * r)), g = (m - 2.4 * r) / (1.2 * r);
        return (0.15 + (r - 0.15) * (1 - Math.pow(1 - u, 2))) * (1 + 0.12 * Math.exp(-g * g));
    }

    private static final int COLUMN = 0, INNER = 3;

    static void draw(Brush b, Vec3 from, Vec3 to, Vec3 dir, LightRenderer.Beam beam, double start) {
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double span = to.subtract(from).length(), r = beam.width();
        // 分开的细股从部件处斜着散开，本来就由细变粗，不用另画口部。
        boolean strand = r < beam.full() * 0.5;
        double behind = travelled(from, dir, camera);
        boolean leaving = strand && behind < 0.3 && !beam.endOpen();
        // 细股在折角处互相伸进一点，盖住接头的细缝；重叠处光晕一淡一浓地交接，免得亮一块。
        double before = strand && !beam.startOpen() && !leaving ? r * 0.5 : 0;
        double after = strand && !beam.endOpen() ? r * 0.5 : 0, length = span + before + after;
        from = from.subtract(dir.scale(before));
        start -= before;
        double gone = strand || !beam.endOpen() && length < 1.6 * r ? 1000 : behind;
        boolean opening = gone < 14 * r;
        float[] core = Brush.rgb(beam.color());

        // 摄像机进到光柱里时半面画法不成立，换成只有外层的内壁，交界处交叉淡化。
        double away = from.subtract(dir.scale(from.dot(dir))).length();
        // 人还在炮口后面或光柱尽头外时，按隔着的距离算作在外面；几乎正对轴线时仍用内壁。
        double apart = Math.hypot(away, beyond(from, dir, length));
        double k = Math.max(0, Math.min(1, (apart / r - 1.02) / 0.13)) * Math.max(0, Math.min(1, (away / r - 0.3) / 0.2));
        if (k < 1) inside(b, from, dir, length, gone, opening, beam, start, 1 - k);
        if (k > 0) {
            double e = Math.min(0.25 * length, 0.3);
            DoubleUnaryOperator radius = s -> opening ? mouth(r, gone + s) : leaving ? r * (0.3 + 0.7 * Math.min(1, s / (length * 0.8))) : r
                    + (beam.startWidth() - r) * Math.max(0, 1 - s / 0.25) + (beam.endWidth() - r) * Math.max(0, 1 - (length - s) / 0.25);
            DoubleUnaryOperator fade = s -> (beam.startOpen() && behind > 0.3 ? Math.min(1, s / e) : 1)
                    * (beam.endOpen() ? Math.min(1, (length - s) / e) : 1);
            DoubleUnaryOperator joint = s -> (before > 0 ? Math.min(1, s / (2 * before)) : 1) * (after > 0 ? Math.min(1, (length - s) / (2 * after)) : 1);
            TreeSet<Double> stations = new TreeSet<>();
            for (double s : Brush.stations(from, dir, length, Math.max(1.5, Brush.distance(from, dir, length) * 0.1))) stations.add(s);
            for (double s : new double[]{e, length - e, 0.25, length - 0.25, 2 * before, length - 2 * after}) if (s > 0 && s < length) stations.add(s);
            if (opening) for (double m = 0; m < 6; m += m < 0.3 ? 0.05 : 0.15) if (m * r > gone && m * r - gone < length) stations.add(m * r - gone);
            surface(b, from, dir, stations, radius, fade, joint, k, beam, r, start, opening ? gone : 1000);
        }
        if (beam.front()) {
            b.flare(to, r * 1.15, core, 0.28 * k);
            b.flare(to, r * 0.56, core, 0.45 * k);
            b.flare(to, r * 0.2, Brush.WHITE, 0.6 * k);
        } else if (beam.cap() && length >= 2 * r) b.flare(to, r, core, 0.25 * k);
    }

    /** 光柱的内壁：整圈的管子，只有流动的外层，没有白芯。 */
    private static void inside(Brush b, Vec3 from, Vec3 dir, double length, double gone, boolean opening,
                               LightRenderer.Beam beam, double start, double alpha) {
        int sides = 32;
        double r = beam.width(), phase = phase(start), scale = scale(r), soft = Math.min(2.5, length * 0.35);
        // 从两头外面顺着看时浓一些，人在里面时淡，不挡视线。
        double out = beyond(from, dir, length);
        int power = (int) (255 * (0.34 + 0.36 * Math.min(1, out / 4)));
        Vec3[] basis = Brush.basis(dir);
        TreeSet<Double> stations = new TreeSet<>();
        for (double s : Brush.stations(from, dir, length, 0.6)) stations.add(s);
        if (opening) for (double m = 0; m < 6; m += 0.15) if (m * r > gone && m * r - gone < length) stations.add(m * r - gone);
        Vec3[] last = null;
        double lastS = 0;
        for (double s : stations) {
            double wide = opening ? mouth(r, gone + s) : r;
            Vec3[] row = new Vec3[sides + 1];
            for (int i = 0; i <= sides; i++) row[i] = from.add(dir.scale(s)).add(Brush.at(basis, Brush.TAU * i / sides, wide));
            if (last != null)
                for (int i = 0; i < sides; i++) {
                    double y = Math.PI * (2.0 * i / sides - 1), z = Math.PI * (2.0 * (i + 1) / sides - 1);
                    // 尽头渐隐，免得露出一圈硬边。
                    double x = alpha * Math.min(1, (length - lastS) / soft), w = alpha * Math.min(1, (length - s) / soft);
                    put(b, last[i], INNER, beam, power, x, phase + lastS, y, r, 0, scale, 1);
                    put(b, last[i + 1], INNER, beam, power, x, phase + lastS, z, r, 0, scale, 1);
                    put(b, row[i + 1], INNER, beam, power, w, phase + s, z, r, 0, scale, 1);
                    put(b, row[i], INNER, beam, power, w, phase + s, y, r, 0, scale, 1);
                }
            last = row;
            lastS = s;
        }
    }

    /** 摄像机沿光束方向超出两端多远；在两端之间为 0。 */
    private static double beyond(Vec3 from, Vec3 dir, double length) {
        double along = -from.dot(dir);
        return Math.max(0, Math.max(-along, along - length));
    }

    private static double phase(double start) {
        return start - Math.floor(start / 4096) * 4096;
    }

    private static double scale(double r) {
        return Math.max(0.35, Math.min(3, r / 1.3));
    }

    private static void surface(Brush b, Vec3 from, Vec3 dir, TreeSet<Double> stations, DoubleUnaryOperator radius,
                                DoubleUnaryOperator fade, DoubleUnaryOperator joint, double alpha, LightRenderer.Beam beam, double r,
                                double start, double gone) {
        Vec3 foot = from.subtract(dir.scale(from.dot(dir)));
        double d = foot.length();
        if (d < 1e-4) return;
        Vec3 toward = foot.scale(-1 / d), side = dir.cross(toward);
        // 隔着的距离：人在两端之外时比到轴线的距离大。
        double apart = Math.hypot(d, beyond(from, dir, stations.last()));
        double phase = phase(start), scale = scale(r);
        Vec3[] last = null;
        double lastS = 0, lastR = 0;
        for (double s : stations) {
            double wide = radius.applyAsDouble(s), width = Math.min(wide, apart * 0.98);
            Vec3 center = from.add(dir.scale(s));
            Vec3[] row = new Vec3[Q.length];
            // 口部张得陡，画成曲面会自己叠住自己，先平铺，往前再鼓起来。
            double x = Math.max(0, Math.min(1, ((gone + s) / r - 1) / 4)), tilt = Math.min(0.9, width / apart);
            // 离轴线近时，鼓起来的一面会挡到眼前折出棱来，也保持平铺。
            double bend = x * x * (3 - 2 * x) * Math.max(0, Math.min(1, (d / width - 1.4) / 0.5));
            for (int c = 0; c < Q.length; c++) {
                double q = Math.max(-1, Math.min(1, Q[c]));
                double angle = Math.asin(q) - Math.asin(q * width / Math.max(d, width));
                Vec3 round = toward.scale(Math.cos(angle) * width).add(side.scale(Math.sin(angle) * width));
                Vec3 flat = side.scale(q * width / Math.sqrt(1 - tilt * tilt));
                row[c] = center.add(flat.lerp(round, bend)).add(side.scale((Q[c] - q) * width));
            }
            if (last != null)
                for (int c = 0; c < Q.length - 1; c++) {
                    vertex(b, last[c], lastS, Q[c] * lastR, lastR, fade, joint, alpha, beam, r, phase, gone, scale);
                    vertex(b, last[c + 1], lastS, Q[c + 1] * lastR, lastR, fade, joint, alpha, beam, r, phase, gone, scale);
                    vertex(b, row[c + 1], s, Q[c + 1] * wide, wide, fade, joint, alpha, beam, r, phase, gone, scale);
                    vertex(b, row[c], s, Q[c] * wide, wide, fade, joint, alpha, beam, r, phase, gone, scale);
                }
            last = row;
            lastS = s;
            lastR = wide;
        }
    }

    private static void vertex(Brush b, Vec3 p, double s, double y, double wide, DoubleUnaryOperator fade, DoubleUnaryOperator joint, double alpha,
                               LightRenderer.Beam beam, double r, double phase, double gone, double scale) {
        // 口部的半径由着色器按离开的距离重算，这里给光柱的半径。
        put(b, p, COLUMN, beam, 0, alpha * fade.applyAsDouble(s), phase + s, y, gone < 999 ? r : wide, gone + s, scale,
                joint.applyAsDouble(s));
    }

    private static void put(Brush b, Vec3 p, int kind, LightRenderer.Beam beam, int power, double alpha, double s, double y,
                            double wide, double gone, double scale, double joint) {
        b.beam.vertex(b.matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(beam.color() * 8 + beam.edge(), 0, power, (int) (255 * Math.max(0, Math.min(1, alpha * Brush.near(p)))))
                .uv((float) s, (float) y)
                .uv2((int) (1000 * Math.min(32, wide)), (int) (60 * Math.min(520, gone)))
                .normal((float) (scale / 4), (float) joint, kind / 8f).endVertex();
    }
}

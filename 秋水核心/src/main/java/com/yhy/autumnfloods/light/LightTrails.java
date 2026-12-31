package com.yhy.autumnfloods.light;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 把同一直线上相连、颜色相同的光并成互不重叠的段，有变化时发给附近玩家。 */
final class LightTrails {
    private static final double VIEW = 192;

    /** 炮身内的细段画成线路，和同色的光柱分开归并。 */
    private record Line(int color, int edge, boolean thin, boolean fast, long dx, long dy, long dz, long fx, long fy, long fz) {}
    private record Piece(double from, double to, float width, float full, boolean tail, boolean front, Vec3 foot, Vec3 dir) {}
    /** full 是不压细时的半径，细段靠它按份数分明暗。 */
    record Segment(Vec3 from, Vec3 to, int color, int edge, float width, boolean tail, boolean front, boolean fast, float full) {}

    /** 本刻一段光的读数。 */
    record Ray(Vec3 from, Vec3 to, int color, int edge, double n, double range, double width) {}

    /** 仍在发光的光源，画面上是一个光球。width 是光束的实际半径。 */
    record Orb(Vec3 pos, int color, int edge, float width) {}

    private final Map<Line, List<Piece>> lines = new LinkedHashMap<>();
    private List<Segment> merged = new ArrayList<>();
    private final List<Ray> rays = new ArrayList<>();
    private final Map<UUID, byte[]> sent = new HashMap<>();
    int segments, packets;
    long bytes;

    void begin() {
        lines.clear();
        rays.clear();
    }

    void add(Vec3 from, Vec3 to, Photon photon, boolean tail, boolean front, double range) {
        rays.add(new Ray(from, to, photon.color, photon.edge, photon.n, range, photon.radius()));
        Vec3 dir = photon.dir;
        double start = from.dot(dir), end = to.dot(dir);
        Vec3 foot = from.subtract(dir.scale(start));
        Line line = new Line(photon.color, photon.edge, photon.inner, photon.edge == LightColor.BLUE,
                Math.round(dir.x * 1000), Math.round(dir.y * 1000), Math.round(dir.z * 1000),
                Math.round(foot.x * 20), Math.round(foot.y * 20), Math.round(foot.z * 20));
        lines.computeIfAbsent(line, ignored -> new ArrayList<>()).add(new Piece(start, end, (float) photon.radius(), (float) photon.fullRadius(),
                tail, front, foot, dir));
    }

    /** 端点相差不到此值算同一处。 */
    private static final double TOUCH = 0.01;
    /** 宽度相差在此比例以内的相邻段并成一段。 */
    private static final float SAME_WIDTH = 0.1f;

    private void merge() {
        List<Segment> result = new ArrayList<>();
        lines.forEach((line, pieces) -> {
            pieces.sort((a, b) -> Double.compare(a.from, b.from));
            int first = 0;
            double to = pieces.get(0).to;
            for (int i = 1; i <= pieces.size(); i++) {
                if (i < pieces.size() && pieces.get(i).from <= to + TOUCH) {
                    to = Math.max(to, pieces.get(i).to);
                    continue;
                }
                chain(line, pieces.subList(first, i), to, result);
                if (i < pieces.size()) {
                    first = i;
                    to = pieces.get(i).to;
                }
            }
        });
        merged = result;
        segments = merged.size();
    }

    /**
     * 首尾相接的一串（按起点排好）：按各段端点切开，重叠处取最粗的，宽度相近的相邻格并起来，用其中最长一格的粗细（短脉冲不带粗整段）。
     * 只有整串的起点带 tail、末端带 front，中间因粗细分开处两端都不动。
     */
    private static void chain(Line line, List<Piece> pieces, double end, List<Segment> result) {
        Piece head = pieces.get(0);
        double start = head.from;
        boolean tail = true, front = true;
        double[] cuts = new double[pieces.size() * 2];
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            cuts[i * 2] = piece.from;
            cuts[i * 2 + 1] = piece.to;
            if (piece.from <= start + TOUCH) tail &= piece.tail;
            if (piece.to >= end - TOUCH) front &= piece.front;
        }
        Arrays.sort(cuts);
        double from = start, last = start;
        float low = 0, high = 0, width = 0, full = 0;
        double longest = 0;
        boolean began = false;
        int next = 0;
        List<Piece> active = new ArrayList<>();
        for (double cut : cuts) {
            if (cut - last <= TOUCH) continue;
            while (next < pieces.size() && pieces.get(next).from <= last + TOUCH) active.add(pieces.get(next++));
            double reached = last;
            active.removeIf(piece -> piece.to <= reached + TOUCH);
            float thickest = 0, brightest = 0;
            for (Piece piece : active) {
                thickest = Math.max(thickest, piece.width);
                brightest = Math.max(brightest, piece.full);
            }
            if (thickest > 0) {
                float max = Math.max(high, thickest), min = Math.min(low, thickest);
                if (began && max - min > max * SAME_WIDTH) {
                    result.add(segment(line, head, from, last, width, full, tail && from == start, false));
                    from = last;
                    began = false;
                }
                low = began ? min : thickest;
                high = began ? max : thickest;
                if (!began || cut - last > longest) {
                    longest = cut - last;
                    width = thickest;
                    full = brightest;
                }
                began = true;
            }
            last = cut;
        }
        if (began) result.add(segment(line, head, from, last, width, full, tail && from == start, front));
    }

    private static Segment segment(Line line, Piece head, double from, double to, float width, float full,
                                   boolean tail, boolean front) {
        return new Segment(head.foot.add(head.dir.scale(from)), head.foot.add(head.dir.scale(to)),
                line.color, line.edge, width, tail, front, line.fast, full);
    }

    String reading(Vec3 pos) {
        List<Ray> here = new ArrayList<>();
        for (Ray ray : rays) {
            Vec3 along = ray.to.subtract(ray.from);
            double length = along.length();
            if (length < 1e-6) continue;
            double t = pos.subtract(ray.from).dot(along) / length;
            // 起点不算、终点算，相邻两刻的光不重复计。
            if (t <= 1e-6 || t > length + 1e-6) continue;
            if (ray.from.add(along.scale(t / length)).distanceTo(pos) <= ray.width + 0.3) here.add(ray);
        }
        return text(here);
    }

    static String text(List<Ray> rays) {
        if (rays.isEmpty()) return "";
        double[] rgb = new double[3];
        Map<Integer, double[]> states = new LinkedHashMap<>();
        for (Ray ray : rays) {
            double[] own = LightColor.rgb(ray.color, ray.edge, ray.n);
            for (int i = 0; i < 3; i++) rgb[i] += own[i];
            double[] sum = states.computeIfAbsent(ray.color * 8 + ray.edge, ignored -> new double[2]);
            sum[0] += ray.n;
            sum[1] = Math.max(sum[1], ray.range);
        }
        StringBuilder text = new StringBuilder("红 ").append(number(rgb[0])).append(" 绿 ").append(number(rgb[1]))
                .append(" 蓝 ").append(number(rgb[2]));
        String[] names = {"", "红", "绿", "黄", "蓝", "品红", "青", "白"};
        states.forEach((key, sum) -> {
            int color = key / 8, edge = key % 8;
            text.append("｜").append(color == 7 ? "白光" : edge != 0
                    ? "修饰：" + names[color] + "主" + names[edge] + "辅（" + (edge == 1 ? "穿透" : edge == 2 ? "筛选" : "速度") + "）"
                    : Integer.bitCount(color) == 1 ? "纯" + names[color] : "合色：" + names[color]);
            text.append(' ').append(number(sum[0])).append(" 份，剩余射程 ").append(number(sum[1]));
        });
        return text.toString();
    }

    private static String number(double value) {
        return Math.abs(value - Math.rint(value)) < 0.05 ? String.valueOf((long) Math.rint(value)) : String.format("%.1f", value);
    }

    void send(ServerLevel level, List<LightPart> parts, List<Orb> orbs) {
        // 时停期间沿用停住前的线段。
        if (!lines.isEmpty() || !com.yhy.autumnfloods.time.TimeHooks.stopped(level)) merge();
        lines.clear();
        sent.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
        for (ServerPlayer player : level.players()) {
            byte[] data = encode(level, player.position(), parts, orbs);
            byte[] last = sent.get(player.getUUID());
            if (Arrays.equals(data, last)) continue;
            if (data == null) {
                sent.remove(player.getUUID());
                LightNetwork.clear(player);
                continue;
            }
            sent.put(player.getUUID(), data);
            packets++;
            bytes += data.length;
            LightNetwork.sync(player, data);
        }
    }

    String describe() {
        StringBuilder text = new StringBuilder();
        for (Segment segment : merged)
            text.append(String.format("c%d/%d w%s (%.1f,%.1f,%.1f)>(%.1f,%.1f,%.1f); ", segment.color, segment.edge, segment.width,
                    segment.from.x, segment.from.y, segment.from.z, segment.to.x, segment.to.y, segment.to.z));
        return text.toString();
    }

    /** 不按距离筛选时一次整包的字节数。 */
    int size(ServerLevel level, List<LightPart> parts, List<Orb> orbs) {
        byte[] data = encode(level, null, parts, orbs);
        return data == null ? 0 : data.length;
    }

    /** 附近什么都没有时返回 null。 */
    private byte[] encode(ServerLevel level, Vec3 eye, List<LightPart> parts, List<Orb> orbs) {
        List<Segment> near = new ArrayList<>();
        for (Segment segment : merged)
            if (eye == null || distance(eye, segment.from, segment.to) < VIEW * VIEW) near.add(segment);
        List<LightPart> shown = new ArrayList<>();
        for (LightPart part : parts)
            if (eye == null || part.pos.distanceToSqr(eye) < VIEW * VIEW) shown.add(part);
        List<Orb> lit = new ArrayList<>();
        for (Orb orb : orbs)
            if (eye == null || orb.pos.distanceToSqr(eye) < VIEW * VIEW) lit.add(orb);
        if (near.isEmpty() && shown.isEmpty() && lit.isEmpty()) return null;
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeResourceLocation(level.dimension().location());
        // 客户端插值用的基础每刻格数和蓝辅色倍数；后两项是按半径换算亮度用的起点与增量。
        LightTuning tuning = LightService.INSTANCE.tuning;
        buffer.writeFloat((float) tuning.speed);
        buffer.writeFloat((float) tuning.blueFactor);
        buffer.writeFloat((float) tuning.radiusBase);
        buffer.writeFloat((float) tuning.radiusStep);
        buffer.writeVarInt(near.size());
        for (Segment segment : near) {
            vec(buffer, segment.from);
            vec(buffer, segment.to);
            buffer.writeByte(segment.color);
            buffer.writeByte(segment.edge);
            buffer.writeFloat(segment.width);
            buffer.writeBoolean(segment.tail);
            buffer.writeBoolean(segment.front);
            buffer.writeBoolean(segment.fast);
            buffer.writeFloat(segment.full);
        }
        buffer.writeVarInt(shown.size());
        for (LightPart part : shown) {
            buffer.writeByte(part.type);
            vec(buffer, part.pos);
            vec(buffer, part.normal);
            vec(buffer, part.core);
            buffer.writeFloat((float) LightPart.radius());
            buffer.writeByte(part.color);
            buffer.writeVarInt(part.aims.length);
            for (Vec3 aim : part.aims) vec(buffer, aim);
            buffer.writeVarInt(part.first);
        }
        buffer.writeVarInt(lit.size());
        for (Orb orb : lit) {
            vec(buffer, orb.pos);
            buffer.writeByte(orb.color);
            buffer.writeByte(orb.edge);
            buffer.writeFloat(orb.width);
        }
        byte[] data = new byte[buffer.readableBytes()];
        buffer.readBytes(data);
        buffer.release();
        return data;
    }

    private static double distance(Vec3 eye, Vec3 a, Vec3 b) {
        Vec3 along = b.subtract(a);
        double t = along.lengthSqr() < 1e-9 ? 0 : Math.max(0, Math.min(1, eye.subtract(a).dot(along) / along.lengthSqr()));
        return eye.distanceToSqr(a.add(along.scale(t)));
    }

    private static void vec(FriendlyByteBuf buffer, Vec3 vec) {
        buffer.writeDouble(vec.x);
        buffer.writeDouble(vec.y);
        buffer.writeDouble(vec.z);
    }
}

package com.yhy.autumnfloods.light;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.world.phys.Vec3;

/** 没有结合却同路的几种颜色分开画成并行的细股；每一股在部件和光源处收拢回中心。 */
final class Strands {
    private Strands() {}

    /** 一段里同路的颜色状态与其中最粗的半径。 */
    private record Span(double from, double to, TreeSet<Integer> states, float widest) {}

    static List<LightRenderer.Beam> split(List<LightRenderer.Beam> all, List<LightRenderer.Part> parts,
                                          List<LightRenderer.Orb> orbs) {
        List<Vec3> nodes = new ArrayList<>();
        for (LightRenderer.Part part : parts) nodes.add(part.pos());
        for (LightRenderer.Orb orb : orbs) nodes.add(orb.pos());
        List<LightRenderer.Beam> result = new ArrayList<>(all.size());
        for (LightRenderer.Beam beam : all) {
            Vec3 along = beam.to().subtract(beam.from());
            double length = along.length();
            if (length < 1e-3) {
                result.add(beam);
                continue;
            }
            Vec3 dir = along.scale(1 / length);
            // 同路的别种颜色，以及它们与本段重叠的起止处。
            List<double[]> others = new ArrayList<>();
            int state = beam.color() * 8 + beam.edge();
            for (LightRenderer.Beam other : all) {
                Vec3 run = other.to().subtract(other.from());
                if (other.color() * 8 + other.edge() == state || run.normalize().dot(dir) < 0.999
                        || !onLine(beam.from(), dir, other.from())) continue;
                double from = Math.max(0, other.from().subtract(beam.from()).dot(dir));
                double to = Math.min(length, other.to().subtract(beam.from()).dot(dir));
                if (to - from >= 0.3) others.add(new double[]{from, to, other.color() * 8 + other.edge(), other.width()});
            }
            if (others.isEmpty()) {
                result.add(beam);
                continue;
            }
            // 在部件处和重叠的起止处切开，逐段看有几种颜色同路。
            TreeSet<Double> cuts = new TreeSet<>(List.of(0.0, length));
            TreeSet<Double> fixed = new TreeSet<>();
            for (Vec3 node : nodes) {
                double s = node.subtract(beam.from()).dot(dir);
                if (s > 0.1 && s < length - 0.1 && onLine(beam.from(), dir, node)) fixed.add(s);
            }
            cuts.addAll(fixed);
            for (double[] other : others)
                for (int i = 0; i < 2; i++)
                    if (other[i] > 0.1 && other[i] < length - 0.1) cuts.add(other[i]);
            List<Span> spans = new ArrayList<>();
            double last = 0;
            for (double next : cuts) {
                if (next - last < 1e-3) continue;
                TreeSet<Integer> states = new TreeSet<>();
                states.add(state);
                float widest = beam.width();
                for (double[] other : others) {
                    if (other[0] > last + 0.1 || other[1] < next - 0.1) continue;
                    states.add((int) other[2]);
                    widest = Math.max(widest, (float) other[3]);
                }
                // 同样画法的相邻格并起来，免得接缝；部件处照旧分开。
                Span before = spans.isEmpty() ? null : spans.get(spans.size() - 1);
                if (before != null && before.states.equals(states)
                        && (states.size() < 2 || before.widest == widest && !fixed.contains(last)))
                    spans.set(spans.size() - 1, new Span(before.from, next, states, Math.max(widest, before.widest)));
                else spans.add(new Span(last, next, states, widest));
                last = next;
            }
            for (Span span : spans) {
                Vec3 start = beam.from().add(dir.scale(span.from)), end = beam.from().add(dir.scale(span.to));
                boolean tail = span.from == 0 && beam.tail(), front = span.to == length && beam.front();
                if (span.states.size() < 2) {
                    // 整段都没分股时保持原样。
                    result.add(spans.size() == 1 ? beam
                            : piece(beam, start, end, beam.width(), tail, front, span.to == length));
                    continue;
                }
                Vec3 side = dir.cross(Math.abs(dir.y) < 0.99 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
                int lane = span.states.headSet(state).size();
                double angle = Math.PI * 2 * lane / span.states.size();
                double offset = span.widest * 0.7;
                Vec3 shift = side.scale(Math.cos(angle) * offset).add(dir.cross(side).scale(Math.sin(angle) * offset));
                float width = beam.width() * 0.36f;
                // 斜出、平行、斜入三小段；端点处没有部件、光源或同一束的接续（波前、撞墙）就保持平行。
                double taper = Math.min((span.to - span.from) * 0.35, Math.max(0.3, offset * 2));
                boolean open = span.from > 0 || at(nodes, start), close = span.to < length || at(nodes, end);
                Vec3 a = open ? start.add(dir.scale(taper)).add(shift) : start.add(shift);
                Vec3 b = close ? end.subtract(dir.scale(taper)).add(shift) : end.add(shift);
                if (open) result.add(piece(beam, start, a, width, tail, false, false));
                result.add(piece(beam, a, b, width, tail && !open, front && !close, false));
                if (close) result.add(piece(beam, b, end, width, false, front, span.to == length));
            }
        }
        return result;
    }

    private static LightRenderer.Beam piece(LightRenderer.Beam beam, Vec3 from, Vec3 to, float width, boolean tail,
                                            boolean front, boolean cap) {
        return new LightRenderer.Beam(from, to, beam.color(), beam.edge(), width, tail, front, beam.fast(), cap, true, true, width, width, beam.full());
    }

    /** 记下每端是否和同色的光接着；接着而粗细不同的，端点取两者的中间值。 */
    static List<LightRenderer.Beam> join(List<LightRenderer.Beam> all) {
        List<LightRenderer.Beam> result = new ArrayList<>(all.size());
        for (LightRenderer.Beam beam : all) {
            float start = neighbor(all, beam, beam.from()), end = neighbor(all, beam, beam.to());
            result.add(new LightRenderer.Beam(beam.from(), beam.to(), beam.color(), beam.edge(), beam.width(), beam.tail(),
                    beam.front(), beam.fast(), beam.cap(), start < 0, end < 0,
                    start < 0 ? beam.width() : (start + beam.width()) / 2, end < 0 ? beam.width() : (end + beam.width()) / 2, beam.full()));
        }
        return result;
    }

    /** 份数对应的亮度 0 到 1：半径本来就按份数翻倍增长。 */
    static double power(double full) {
        return Math.max(0, Math.min(1, (full - LightRenderer.radiusBase) / LightRenderer.radiusStep / 9));
    }

    /** 端点处另一段同色光的半径；没有则为负。 */
    private static float neighbor(List<LightRenderer.Beam> all, LightRenderer.Beam beam, Vec3 point) {
        for (LightRenderer.Beam other : all)
            if (other != beam && other.color() == beam.color() && other.edge() == beam.edge()
                    && (other.from().distanceToSqr(point) < 0.0025 || other.to().distanceToSqr(point) < 0.0025))
                return other.width();
        return -1;
    }

    private static boolean onLine(Vec3 from, Vec3 dir, Vec3 point) {
        Vec3 off = point.subtract(from);
        return off.subtract(dir.scale(off.dot(dir))).lengthSqr() < 0.04;
    }

    private static boolean at(List<Vec3> nodes, Vec3 point) {
        for (Vec3 node : nodes) if (node.distanceToSqr(point) < 0.04) return true;
        return false;
    }
}

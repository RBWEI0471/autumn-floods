package com.yhy.autumnfloods.light;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.world.phys.Vec3;

/** 炮身内的光：在部件处切开，同一段上的几种颜色并成一段，记下两头接着谁，并排出流光走到各处的先后。 */
final class Links {
    /** 一处部件或光球。 */
    static final class Node {
        final Vec3 pos;
        /** 光球为 null。 */
        final LightRenderer.Part part;
        /** 到光球经过的部件数，没收到过光的为 -1。 */
        final int depth;
        /** 照来的光：主色乘 8 加辅色；没有光照来为 -1。 */
        int color = -1;
        private double strongest = -1;
        /** 从光球沿光路走到这里的最长距离。 */
        double dist;
        /** 从这里射出的光柱：方向、颜色、份数的亮度；没有则方向为 null。 */
        Vec3 exit;
        int exitColor;
        double exitPower;

        Node(Vec3 pos, LightRenderer.Part part) {
            this.pos = pos;
            this.part = part;
            this.depth = part == null ? 0 : part.depth();
        }

        boolean orb() {
            return part == null;
        }
    }

    /** color 是主色乘 8 加辅色；start、end 没接着部件时为 null。 */
    record Link(Vec3 from, Vec3 to, int color, double power, boolean tail, boolean front, boolean fast, Node start, Node end) {}

    private record Key(long ax, long ay, long az, long bx, long by, long bz) {}

    private static final class Draft {
        Vec3 from, to;
        double power;
        boolean tail = true, front = true, fast = true;
        final Map<Integer, Float> states = new LinkedHashMap<>();
    }

    /** 光与部件中心错开这么多以内，都算接着它；部件之间至少隔 1 格。 */
    private static final double REACH = 0.45 * 0.45;
    /** 流光每秒走的格数，和两趟之间空出的格数。 */
    private static final double SPEED = 13, GAP = 7;

    final List<Link> links = new ArrayList<>();
    final List<Node> nodes = new ArrayList<>();
    /** 流光一趟的长度；还没有光射出去时为 0，不放流光。 */
    private double lap;

    static boolean thin(LightRenderer.Beam beam) {
        return beam.width() == 0.15f;
    }

    Links() {}

    Links(List<LightRenderer.Beam> beams, List<LightRenderer.Part> parts, List<LightRenderer.Orb> orbs) {
        for (LightRenderer.Part part : parts) nodes.add(new Node(part.pos(), part));
        for (LightRenderer.Orb orb : orbs) nodes.add(new Node(orb.pos(), null));
        Map<Key, Draft> drafts = new LinkedHashMap<>();
        for (LightRenderer.Beam beam : beams) {
            Vec3 along = beam.to().subtract(beam.from());
            double length = along.length();
            if (length < 1e-3) continue;
            Vec3 dir = along.scale(1 / length);
            if (!thin(beam)) {
                Node node = at(beam.from());
                if (node != null && (node.exit == null || Strands.power(beam.full()) > node.exitPower)) {
                    node.exit = dir;
                    node.exitColor = beam.color() * 8 + beam.edge();
                    node.exitPower = Strands.power(beam.full());
                }
                continue;
            }
            TreeSet<Double> cuts = new TreeSet<>(List.of(0.0, length));
            for (Node node : nodes) {
                double s = node.pos.subtract(beam.from()).dot(dir);
                if (s > 0.5 && s < length - 0.5 && beam.from().add(dir.scale(s)).distanceToSqr(node.pos) < 0.04) cuts.add(s);
            }
            double last = 0;
            for (double next : cuts) {
                if (next <= last) continue;
                Vec3 a = beam.from().add(dir.scale(last)), b = beam.from().add(dir.scale(next));
                // 来回两个方向的光算同一段。
                boolean swap = a.x != b.x ? a.x > b.x : a.y != b.y ? a.y > b.y : a.z > b.z;
                Draft draft = drafts.computeIfAbsent(swap ? key(b, a) : key(a, b), ignored -> new Draft());
                if (draft.from == null) {
                    draft.from = a;
                    draft.to = b;
                }
                draft.power = Math.max(draft.power, Strands.power(beam.full()));
                draft.tail &= last == 0 && beam.tail();
                draft.front &= next == length && beam.front();
                draft.fast &= beam.fast();
                draft.states.merge(beam.color() * 8 + beam.edge(), beam.full(), Math::max);
                last = next;
            }
        }
        for (Draft draft : drafts.values()) {
            Node start = at(draft.from), end = at(draft.to);
            if (start == end) start = null;
            // 停稳的一头对准部件中心，接头藏进光球里。
            Vec3 from = start != null && !draft.tail ? start.pos : draft.from, to = end != null && !draft.front ? end.pos : draft.to;
            if (from.distanceToSqr(to) < 1e-4) continue;
            int color = blend(draft.states);
            // 前端还在路上的，没有照到前面的部件。
            if (end != null && draft.power > end.strongest) {
                end.strongest = draft.power;
                end.color = color;
            }
            links.add(new Link(from, to, color, draft.power, draft.tail, draft.front, draft.fast, start, end));
        }
        time();
    }

    /** 按经过部件的先后，从光球往外累加路长。 */
    private void time() {
        List<Link> order = new ArrayList<>(links);
        order.removeIf(link -> !forward(link));
        order.sort(Comparator.comparingInt(link -> link.start.depth));
        for (Link link : order) link.end.dist = Math.max(link.end.dist, link.start.dist + link.from.distanceTo(link.to));
        double far = 0;
        boolean out = false;
        for (Node node : nodes) if (node.exit != null && !node.orb()) {
            far = Math.max(far, node.dist);
            out = true;
        }
        lap = out ? far + GAP : 0;
    }

    /** 绕回来的光不算先后。 */
    private static boolean forward(Link link) {
        return link.start != null && link.end != null && link.start.depth >= 0 && link.end.depth > link.start.depth;
    }

    /** 流光现在走到离光球多远；没有流光时很小。 */
    double pulse(double time) {
        return lap == 0 ? -1000 : time * SPEED % lap - 1;
    }

    /** 流光在这一段上离起点多远。 */
    static double along(Link link, double pulse) {
        if (!forward(link)) return -32;
        // 几路光同时到达同一个部件，短的一路走得慢些。
        double s = (pulse - link.start.dist) * link.from.distanceTo(link.to) / Math.max(0.1, link.end.dist - link.start.dist);
        return Math.max(-32, Math.min(32, s));
    }

    /** 流光到达部件后过了几秒；还没到或没有流光时为负。 */
    static double since(Node node, double pulse) {
        return pulse < -100 || node.depth < 0 ? -1 : (pulse - node.dist) / SPEED;
    }

    /** 主色和辅色：结合了的照原样；没结合却同路的，份数多的作主色。 */
    private static int blend(Map<Integer, Float> states) {
        int best = -1, next = -1;
        for (int state : states.keySet()) {
            if (best < 0 || states.get(state) > states.get(best) + 1e-4 || Math.abs(states.get(state) - states.get(best)) <= 1e-4 && state < best) {
                next = best;
                best = state;
            } else if (next < 0 || states.get(state) > states.get(next)) next = state;
        }
        if (best % 8 != 0 || next < 0 || next / 8 == best / 8) return best;
        return best / 8 * 8 + next / 8;
    }

    /** 这一段所属的光球；两头都没接着部件时为 null。 */
    static Vec3 core(Link link) {
        Node node = link.start != null ? link.start : link.end;
        return node == null ? null : node.orb() ? node.pos : node.part.core();
    }

    private static Key key(Vec3 a, Vec3 b) {
        return new Key(Math.round(a.x * 20), Math.round(a.y * 20), Math.round(a.z * 20),
                Math.round(b.x * 20), Math.round(b.y * 20), Math.round(b.z * 20));
    }

    Node of(LightRenderer.Part part) {
        for (Node node : nodes) if (node.part == part) return node;
        return null;
    }

    private Node at(Vec3 point) {
        Node best = null;
        double least = REACH;
        for (Node node : nodes) {
            double d = node.pos.distanceToSqr(point);
            if (d < least) {
                least = d;
                best = node;
            }
        }
        return best;
    }
}

package com.yhy.autumnfloods.light;

import com.yhy.autumnfloods.stealth.StealthService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 一刻之内一门炮的光的前进、遮挡和部件处理。 */
final class LightOptics {
    // 两部件至少隔 1 格，一刻内经过的部件数有限；这里只兜住绕圈。
    private static final int MAX_FLUSHES = 512;

    private final ServerLevel level;
    private final LightService.Field field;
    private final LightTuning tuning;
    private LightService.Cannon cannon;
    private List<Photon> next;

    LightOptics(ServerLevel level, LightService.Field field, LightTuning tuning) {
        this.level = level;
        this.field = field;
        this.tuning = tuning;
    }

    List<Photon> run(LightService.Cannon cannon, Photon fresh) {
        this.cannon = cannon;
        this.next = new ArrayList<>();
        for (LightPart part : cannon.parts) {
            part.inbox.clear();
            part.output.clear();
        }
        List<Photon> moving = cannon.photons;
        if (fresh != null) moving.add(fresh);
        for (Photon photon : moving) {
            photon.step = tuning.speed * photon.factor();
            move(photon);
        }
        for (int flush = 0; flush < MAX_FLUSHES; flush++) {
            LightPart first = null;
            for (LightPart part : cannon.parts)
                if (!part.inbox.isEmpty() && (first == null || part.depth < first.depth)) first = part;
            if (first == null) break;
            flush(first);
        }
        for (LightPart part : cannon.parts) {
            if (part.seen > 0) part.depth = part.seen;
            part.seen = 0;
        }
        return next;
    }

    /** 从出发点算起 AIM 格内、还在前方的第一个部件；有则这一段是炮身内的光。 */
    private LightPart goal(Photon photon) {
        double gone = photon.pos.subtract(photon.origin).dot(photon.dir), nearest = 0;
        LightPart goal = null;
        for (LightPart part : cannon.parts) {
            if (part.pos.distanceToSqr(photon.origin) <= 0.25) continue;
            double reach = part.reach(photon.origin, photon.dir, tuning.aim);
            if (reach >= 0 && reach >= gone - 1e-6 && (goal == null || reach < nearest)) {
                goal = part;
                nearest = reach;
            }
        }
        return goal;
    }

    private void move(Photon photon) {
        LightPart goal = goal(photon);
        photon.inner = goal != null;
        if (goal != null) {
            cross(photon, goal);
            return;
        }
        LightPart hit = null;
        double length = Math.min(photon.step, photon.range * photon.factor());
        for (LightPart part : cannon.parts) {
            if (part.id == photon.lastPart) continue;
            double reach = part.reach(photon.pos, photon.dir, length);
            if (reach >= 0 && (hit == null || reach < length)) {
                hit = part;
                length = reach;
            }
        }
        if (length > 0) travel(photon, length, hit != null);
        photon.step -= length;
        if (photon.alive == 0 || photon.range <= 1e-6) return;
        if (hit != null) {
            photon.lastPart = hit.id;
            hit.inbox.add(photon);
        } else next.add(photon);
    }

    /** 炮身内的一段：途中不耗射程，射进部件时一次扣 1 加两端离光球远近之差；付不起的半路消失。 */
    private void cross(Photon photon, LightPart goal) {
        Vec3 core = cannon.source.pos;
        double cost = (1 + Math.abs(goal.pos.distanceTo(core) - photon.origin.distanceTo(core))) / photon.factor();
        double at = goal.reach(photon.origin, photon.dir, tuning.aim);
        boolean pays = photon.range >= cost - 1e-6;
        double end = pays ? at : at * photon.range / cost;
        double gone = photon.pos.subtract(photon.origin).dot(photon.dir);
        double length = Math.max(0, Math.min(photon.step, end - gone));
        boolean done = gone + length >= end - 1e-6;
        Vec3 from = photon.pos, to = from.add(photon.dir.scale(length));
        // 光到未加载的区块即止。
        if (level.getChunkSource().getChunkNow((int) Math.floor(to.x) >> 4, (int) Math.floor(to.z) >> 4) == null) return;
        if (length > 0) {
            field.trails.add(from, to, photon, !photon.fresh && !photon.anchored, !done, photon.range * photon.factor());
            photon.fresh = false;
            photon.anchored = false;
            photon.pos = to;
        }
        photon.step -= length;
        if (!done) next.add(photon);
        else if (pays) {
            photon.range = Math.max(0, photon.range - cost);
            photon.lastPart = goal.id;
            goal.inbox.add(photon);
        }
    }

    // ---- 部件 ----

    /** 同一来向、同样来历和射程的光是一束，分开时整束一起算。 */
    private static final class Bundle {
        final Vec3 dir;
        final Map<Integer, Integer> history;
        final double range;
        final List<Photon> photons = new ArrayList<>();

        Bundle(Photon photon) {
            dir = photon.dir;
            history = photon.history;
            range = photon.range;
        }

        boolean same(Photon photon) {
            return photon.dir.dot(dir) > 1 - 1e-6 && photon.history.equals(history) && Math.abs(photon.range - range) < 1e-3;
        }
    }

    /** 射往同一方向、寿命合一的光。 */
    private static final class Beam {
        Map<Integer, Integer> history;
        /** 走过各组分光处的红绿蓝份数。 */
        final Map<Set<Integer>, double[]> seen = new HashMap<>();
        double range, step, weight;
        int hops;
        final double[] rgb = new double[3];
        final List<LightColor.Atom> atoms = new ArrayList<>();
    }

    private static final class Way {
        final Vec3 dir;
        final List<Beam> beams = new ArrayList<>();

        Way(Vec3 dir) {
            this.dir = dir;
        }
    }

    private void flush(LightPart part) {
        List<Photon> incoming = new ArrayList<>(part.inbox);
        part.inbox.clear();
        List<Bundle> bundles = new ArrayList<>();
        for (Photon photon : incoming) {
            part.seen = Math.max(part.seen, Math.min(64, photon.hops + 1));
            Bundle bundle = null;
            for (Bundle each : bundles)
                if (each.same(photon)) bundle = each;
            if (bundle == null) bundles.add(bundle = new Bundle(photon));
            bundle.photons.add(photon);
        }
        if (part.first < 0) part.first = part.seen;
        List<Way> ways = new ArrayList<>();
        for (Bundle bundle : bundles) send(part, bundle, ways);
        for (Way way : ways) emit(part, way);
    }

    /** 一路分到的光：结合原子，以及其中走过各组分光处的份数。 */
    private static final class Path {
        final List<LightColor.Atom> atoms = new ArrayList<>();
        final Map<Set<Integer>, double[]> seen = new HashMap<>();
    }

    /** 按部件把一束光分到各路。只有月虹拆开已有的结合。 */
    private void send(LightPart part, Bundle bundle, List<Way> ways) {
        List<Path> paths = new ArrayList<>();
        for (int i = 0; i < part.aims.length; i++) paths.add(new Path());
        for (Photon photon : bundle.photons) {
            double[] rgb = LightColor.rgb(photon.color, photon.edge, photon.n);
            Map<Set<Integer>, double[]> classes = classes(photon, rgb);
            switch (part.type) {
                case LightPart.PRISM -> {
                    for (int i = 0; i < 3; i++) {
                        if (!(rgb[i] > LightColor.EPS)) continue;
                        paths.get(i).atoms.add(new LightColor.Atom(1 << i, 0, rgb[i]));
                        for (var entry : classes.entrySet()) {
                            double[] one = new double[3];
                            one[i] = entry.getValue()[i];
                            count(paths.get(i).seen, entry.getKey(), one);
                        }
                    }
                }
                case LightPart.DISPERSER -> disperse(part, photon, rgb, classes, paths);
                case LightPart.SHIFTER -> shift(part, photon, rgb, classes, paths.get(0));
                default -> {
                    for (int i = 0; i < paths.size(); i++) {
                        double portion = paths.size() == 1 ? 1 : i == 0 ? part.ratio : 1 - part.ratio;
                        Path path = paths.get(i);
                        path.atoms.add(new LightColor.Atom(photon.color, photon.edge, photon.n * portion));
                        classes.forEach((key, value) -> count(path.seen, key,
                                new double[]{value[0] * portion, value[1] * portion, value[2] * portion}));
                    }
                }
            }
        }
        int used = 0, mask = 0;
        for (int i = 0; i < paths.size(); i++)
            if (!paths.get(i).atoms.isEmpty()) {
                used++;
                mask |= 1 << i;
            }
        for (int i = 0; i < paths.size(); i++)
            if (!paths.get(i).atoms.isEmpty())
                add(ways, part.aims[i], part, bundle, paths.get(i), used, 1 << i | mask << 4);
    }

    /**
     * 星等：绿、蓝主色降一档，两路各得原来的份数；红、合色、白光，以及走过这一处的份数，两路各一半。
     * 辅色不变，结合不拆。
     */
    private static void disperse(LightPart part, Photon photon, double[] rgb,
                                 Map<Set<Integer>, double[]> classes, List<Path> paths) {
        boolean lowers = photon.color == LightColor.GREEN || photon.color == LightColor.BLUE;
        int main = photon.color == LightColor.GREEN ? 1 : 2;
        for (var entry : classes.entrySet()) {
            double[] x = entry.getValue();
            Set<Integer> passed = new HashSet<>(entry.getKey());
            passed.add(part.site);
            LightColor.Atom atom;
            if (lowers && !entry.getKey().contains(part.site)) {
                double n = photon.n * x[main] / rgb[main];
                atom = new LightColor.Atom(photon.color >> 1, photon.edge, n);
            } else {
                double weight = (x[0] + x[1] + x[2]) / (rgb[0] + rgb[1] + rgb[2]);
                atom = new LightColor.Atom(photon.color, photon.edge, photon.n * weight / 2);
            }
            double[] out = LightColor.rgb(atom.color(), atom.edge(), atom.n());
            for (Path path : paths) {
                path.atoms.add(atom);
                count(path.seen, passed, out);
            }
        }
    }

    /** 辰极：单色与合色整体换档；修饰光只换主色。走过分光处的记录跟着主色换。 */
    private static void shift(LightPart part, Photon photon, double[] rgb,
                              Map<Set<Integer>, double[]> classes, Path path) {
        path.atoms.add(new LightColor.Atom(LightColor.rotate(photon.color, part.color), photon.edge, photon.n));
        double[] main = LightColor.rgb(photon.color, 0, photon.n);
        classes.forEach((key, value) -> {
            double[] turned = new double[3];
            for (int i = 0; i < 3; i++) {
                if (!(rgb[i] > LightColor.EPS)) continue;
                double moved = value[i] * main[i] / rgb[i];
                turned[Math.floorMod(i + part.color, 3)] += moved;
                turned[i] += value[i] - moved;
            }
            count(path.seen, key, turned);
        });
    }

    /** 把一束光按走过的分光处拆成份数，空集是哪处都没走过的。 */
    private static Map<Set<Integer>, double[]> classes(Photon photon, double[] rgb) {
        Map<Set<Integer>, double[]> classes = new HashMap<>();
        double[] rest = rgb.clone();
        photon.seen.forEach((key, share) -> {
            double[] amount = {share[0] * rgb[0], share[1] * rgb[1], share[2] * rgb[2]};
            classes.put(key, amount);
            for (int i = 0; i < 3; i++) rest[i] -= amount[i];
        });
        for (int i = 0; i < 3; i++) rest[i] = Math.max(0, rest[i]);
        count(classes, Set.of(), rest);
        return classes;
    }

    private static void count(Map<Set<Integer>, double[]> into, Set<Integer> key, double[] amount) {
        if (!(amount[0] + amount[1] + amount[2] > LightColor.EPS)) return;
        double[] sum = into.computeIfAbsent(key, ignored -> new double[3]);
        for (int i = 0; i < 3; i++) sum[i] += amount[i];
    }

    /** 份数折成占 total 的比例，供射出的光携带。 */
    private static Map<Set<Integer>, double[]> shares(Map<Set<Integer>, double[]> amounts, double[] total) {
        Map<Set<Integer>, double[]> shares = new HashMap<>();
        amounts.forEach((key, amount) -> {
            if (key.isEmpty()) return;
            double[] share = new double[3];
            for (int i = 0; i < 3; i++) share[i] = total[i] > LightColor.EPS ? Math.min(1, amount[i] / total[i]) : 0;
            shares.put(key, share);
        });
        return shares;
    }

    private void add(List<Way> ways, Vec3 dir, LightPart part, Bundle bundle, Path path, int used, int branch) {
        Way way = null;
        for (Way each : ways)
            if (each.dir.dot(dir) > 1 - 1e-6) way = each;
        if (way == null) ways.add(way = new Way(dir));
        Beam beam = new Beam();
        beam.history = bundle.history;
        beam.range = bundle.range;
        if (used > 1) {
            Map<Integer, Integer> history = new HashMap<>(bundle.history);
            history.put(part.id, branch);
            beam.history = history;
            beam.range /= used;
        }
        for (LightColor.Atom atom : path.atoms) {
            double[] rgb = LightColor.rgb(atom.color(), atom.edge(), atom.n());
            for (int i = 0; i < 3; i++) beam.rgb[i] += rgb[i];
            beam.atoms.add(atom);
        }
        path.seen.forEach((key, value) -> count(beam.seen, key, value));
        for (Photon photon : bundle.photons) {
            if (photon.n > beam.weight) {
                beam.weight = photon.n;
                // 折成基础速度的格数，出部件后再按新速度换算。
                beam.step = photon.step / photon.factor();
            }
            beam.hops = Math.max(beam.hops, photon.hops + 1);
        }
        way.beams.add(beam);
    }

    /** 从同一处分开、走了不同路的光汇合时射程相加；其余各自保留寿命。 */
    private static void rejoin(List<Beam> beams) {
        for (boolean merged = true; merged; ) {
            merged = false;
            for (int i = 0; i < beams.size() && !merged; i++)
                for (int j = i + 1; j < beams.size() && !merged; j++) {
                    Beam a = beams.get(i), b = beams.get(j);
                    boolean same = a.history.equals(b.history) && Math.abs(a.range - b.range) < 1e-3;
                    boolean apart = a.history.entrySet().stream().anyMatch(entry -> {
                        Integer other = b.history.get(entry.getKey());
                        return other != null && (other & entry.getValue() & 15) == 0;
                    });
                    if (!same && !apart) continue;
                    if (apart) {
                        Map<Integer, Integer> union = new HashMap<>(a.history);
                        b.history.forEach((key, value) -> union.merge(key, value, (x, y) -> x | y));
                        // 分出的光全部收回，消去这处记录。
                        union.values().removeIf(value -> (value & 15) == value >> 4);
                        a.history = union;
                        a.range += b.range;
                    }
                    b.seen.forEach((key, value) -> count(a.seen, key, value));
                    for (int c = 0; c < 3; c++) a.rgb[c] += b.rgb[c];
                    a.atoms.addAll(b.atoms);
                    if (b.weight > a.weight) {
                        a.weight = b.weight;
                        a.step = b.step;
                    }
                    a.hops = Math.max(a.hops, b.hops);
                    beams.remove(j);
                    merged = true;
                }
        }
    }

    private void emit(LightPart part, Way way) {
        rejoin(way.beams);
        List<List<LightColor.Atom>> out = new ArrayList<>();
        // 每路光带走的分光记录；结合把几路并到一起，记录也并在一起。
        List<Map<Set<Integer>, double[]>> seen = new ArrayList<>();
        double[] sum = new double[3];
        for (Beam beam : way.beams)
            for (int i = 0; i < 3; i++) sum[i] += beam.rgb[i];
        List<LightColor.Atom> bound = null;
        if (part.mode == 1) bound = LightColor.combine(sum);
        else if (part.mode == 2) {
            LightColor.Atom modified = LightColor.modify(sum);
            if (modified != null) bound = List.of(modified);
        }
        if (bound != null) {
            double all = sum[0] + sum[1] + sum[2];
            Map<Set<Integer>, double[]> together = new HashMap<>();
            for (Beam beam : way.beams) beam.seen.forEach((key, value) -> count(together, key, value));
            Map<Set<Integer>, double[]> shares = shares(together, sum);
            // 份数合起来结合；寿命不能相加的几路按各自的份额带走。
            for (Beam beam : way.beams) {
                double share = (beam.rgb[0] + beam.rgb[1] + beam.rgb[2]) / all;
                out.add(bound.stream().map(atom -> new LightColor.Atom(atom.color(), atom.edge(), atom.n() * share)).toList());
                seen.add(shares);
            }
        } else {
            for (Beam beam : way.beams) {
                Map<Integer, Double> total = new LinkedHashMap<>();
                for (LightColor.Atom atom : beam.atoms) total.merge(atom.color() * 8 + atom.edge(), atom.n(), Double::sum);
                List<LightColor.Atom> atoms = new ArrayList<>();
                total.forEach((key, n) -> atoms.add(new LightColor.Atom(key / 8, key % 8, n)));
                out.add(atoms);
                seen.add(shares(beam.seen, beam.rgb));
            }
        }
        Map<Integer, Double> bulk = new HashMap<>();
        for (List<LightColor.Atom> atoms : out)
            for (LightColor.Atom atom : atoms) bulk.merge(atom.color() * 8 + atom.edge(), atom.n(), Double::sum);
        for (int i = 0; i < out.size(); i++) {
            Beam beam = way.beams.get(i);
            for (LightColor.Atom atom : out.get(i)) {
                if (atom.n() < 1e-3) continue;
                Photon photon = new Photon(part.pos, way.dir, atom.color(), atom.edge(), atom.n(), beam.range,
                        cannon.source == null ? null : cannon.source.owner);
                photon.bulk = bulk.get(atom.color() * 8 + atom.edge());
                photon.history = beam.history;
                photon.seen = seen.get(i);
                photon.hops = beam.hops;
                photon.lastPart = part.id;
                photon.anchored = true;
                photon.fresh = false;
                photon.step = Math.max(0, beam.step) * photon.factor();
                // 剩余射程按出部件那一刻记。
                part.output.add(new LightTrails.Ray(part.pos, part.pos, photon.color, photon.edge, photon.n, photon.range * photon.factor(), 0));
                move(photon);
            }
        }
    }

    // ---- 前进与遮挡 ----

    private void travel(Photon photon, double length, boolean atPart) {
        Vec3 from = photon.pos, to = from.add(photon.dir.scale(length));
        // 子射线数按全径定：途中由细变粗时存活位仍对得上。
        double width = photon.radius();
        double[][] offsets = SubRays.offsets(photon.fullRadius());
        List<Entity> entities = List.of();
        if (!photon.white()) {
            boolean shoves = photon.color == LightColor.GREEN || photon.color == LightColor.MAGENTA;
            entities = level.getEntities((Entity) null, new AABB(from, to).inflate(width + 0.5), entity ->
                    entity.isAlive() && !entity.isSpectator() && !StealthService.INSTANCE.deep(entity)
                            && (entity instanceof LivingEntity || shoves && (entity instanceof ItemEntity || entity instanceof Projectile)));
            if (photon.fresh) {
                for (Entity entity : entities)
                    if (entity.getBoundingBox().contains(from)) {
                        if (photon.inside == null) photon.inside = new HashSet<>();
                        photon.inside.add(entity.getId());
                    }
            }
        }
        double farthest = 0;
        for (int ray = 0; ray < offsets.length; ray++) {
            if ((photon.alive & 1L << ray) == 0) continue;
            Vec3 start = from.add(photon.u.scale(offsets[ray][0] * width)).add(photon.v.scale(offsets[ray][1] * width));
            Vec3 end = start.add(photon.dir.scale(length));
            Entity first = null;
            double firstAt = Double.MAX_VALUE;
            for (Entity entity : entities) {
                if (!(entity instanceof LivingEntity) || photon.inside != null && photon.inside.contains(entity.getId())) continue;
                double at = entry(entity, start, end);
                if (at < firstAt) {
                    firstAt = at;
                    first = entity;
                }
            }
            boolean stopsAtEntity = !photon.pierces() && first != null && firstAt <= length;
            double limit = stopsAtEntity ? firstAt : length;
            double blocked = blocks(photon, start, limit);
            double reached = blocked >= 0 ? Math.min(blocked, limit) : limit;
            for (Entity entity : entities) {
                if (photon.inside != null && photon.inside.contains(entity.getId())) continue;
                double at = entry(entity, start, end);
                // 停在第一个生物上（穿透除外）。
                boolean lit = at <= length && (photon.pierces() ? blocked < 0 || at <= blocked
                        : at <= reached + 1e-6 && (entity == first || !(entity instanceof LivingEntity)));
                if (lit && photon.hitEntity(entity.getId())) field.effects.entity(photon, entity);
            }
            if (blocked >= 0 && blocked <= limit + 1e-6 || stopsAtEntity) photon.alive &= ~(1L << ray);
            farthest = Math.max(farthest, reached);
        }
        for (int ray = offsets.length; ray < 64; ray++) photon.alive &= ~(1L << ray);
        double used = length / photon.factor();
        // 画面按两端是否在移动做插值：起点钉在光源或部件上、终点停在部件或阻挡上时不动。
        field.trails.add(from, from.add(photon.dir.scale(farthest)), photon, !photon.fresh && !photon.anchored,
                !atPart && photon.alive != 0, (photon.range - used) * photon.factor());
        photon.fresh = false;
        photon.anchored = false;
        photon.pos = to;
        photon.range -= used;
        if (photon.inside != null) {
            List<Entity> near = entities;
            photon.inside.removeIf(id -> near.stream().noneMatch(entity -> entity.getId() == id
                    && entity.getBoundingBox().inflate(width + 0.1).contains(to)));
        }
    }

    private static double entry(Entity entity, Vec3 start, Vec3 end) {
        AABB box = entity.getBoundingBox().inflate(0.1);
        if (box.contains(start)) return 0;
        return box.clip(start, end).map(point -> point.distanceTo(start)).orElse(Double.MAX_VALUE);
    }

    /** 照到沿途方块；返回挡住这根子射线的距离，没挡住返回 -1。未加载区块一律挡住。 */
    private double blocks(Photon photon, Vec3 start, double length) {
        if (length <= 0) return -1;
        Vec3 end = start.add(photon.dir.scale(length));
        Double stop = BlockGetter.traverseBlocks(start, end, photon, (light, pos) -> {
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) return Math.max(0, Math.min(length, Vec3.atCenterOf(pos).subtract(start).dot(light.dir) - 0.5));
            if (light.filters()) return null;
            BlockState state = chunk.getBlockState(pos);
            if (state.isAir()) return null;
            var shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                touch(light, pos);
                return null;
            }
            var hit = shape.clip(start, end, pos);
            if (hit == null) return null;
            touch(light, pos);
            return light.pierces() ? null : hit.getLocation().distanceTo(start);
        }, light -> null);
        return stop == null ? -1 : stop;
    }

    private void touch(Photon photon, BlockPos pos) {
        if (!photon.white() && photon.hitBlock(pos.asLong())) field.effects.block(photon, pos.immutable());
    }
}

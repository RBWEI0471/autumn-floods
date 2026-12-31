package com.yhy.autumnfloods.light;

import com.yhy.autumnfloods.time.TimeHooks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 光与光学部件。同一个键的光源、部件和光合为一门炮：光源熄灭时一起消失。状态只在服务端内存。
 * owner 只决定伤害算谁的，可以为 null。颜色是红 1、绿 2、蓝 4 的组合。
 */
public final class LightService {
    public static final LightService INSTANCE = new LightService();
    public final LightTuning tuning = new LightTuning();

    static final class Source {
        Vec3 pos, dir;
        UUID owner;
        int ticks;
    }

    static final class Cannon {
        Source source;
        final List<LightPart> parts = new ArrayList<>();
        List<Photon> photons = new ArrayList<>();
        /** 放过分光的位置，下标即处所编号；随这门炮清空。 */
        final List<Vec3> sites = new ArrayList<>();
    }

    static final class Field {
        final Map<String, Cannon> cannons = new LinkedHashMap<>();
        final LightEffects effects = new LightEffects();
        final LightTrails trails = new LightTrails();
        long nanos, peakNanos, total, busy;
        int peakPhotons;
    }

    private final Map<ServerLevel, Field> fields = new HashMap<>();
    private int nextPart;

    private LightService() {}

    // ---- 脚本接口 ----

    /** key 是否还有没熄灭的光源（任何维度）。 */
    public boolean busy(String key) {
        return fields.values().stream().anyMatch(field -> {
            Cannon cannon = field.cannons.get(key);
            return cannon != null && cannon.source != null;
        });
    }

    /** 在这里放光源（source 为真）或部件是否和自己已有的东西隔得够远；放在旧部件原处算替换。 */
    public boolean fits(Level level, String key, Vec3 pos, boolean source) {
        Field field = field(level);
        Cannon cannon = field == null ? null : field.cannons.get(key);
        if (cannon == null) return true;
        if (!source && cannon.source != null && cannon.source.pos.distanceTo(pos) < tuning.spacing) return false;
        for (LightPart part : cannon.parts) {
            double distance = part.pos.distanceTo(pos);
            if (distance < tuning.spacing && (source || distance >= tuning.replace)) return false;
        }
        return true;
    }

    /** 放出白光 seconds 秒，不设上限。同一个键原有的整门炮（任何维度）先撤掉。 */
    public boolean emit(Level level, String key, Entity owner, Vec3 pos, Vec3 dir, double seconds) {
        if (!(seconds > 0)) throw new IllegalArgumentException("放光秒数须大于零：" + seconds);
        Vec3 unit = unit(dir);
        Field field = field(level);
        if (field == null) return false;
        String own = key(key);
        fields.values().forEach(each -> each.cannons.remove(own));
        Source source = new Source();
        source.pos = pos;
        source.dir = unit;
        source.owner = owner == null ? null : owner.getUUID();
        source.ticks = (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(seconds * 20)));
        field.cannons.computeIfAbsent(key, ignored -> new Cannon()).source = source;
        return true;
    }

    /** key 在本维度有没有亮着的光源；部件只能放在自己的光源周围。 */
    public boolean lit(Level level, String key) {
        return source(level, key) != null;
    }

    /**
     * 棱镜（ways 3，红、绿、蓝）和分光（ways 2，左、右）的落点：以光球为心、过 pos 的球面上，绕中轴均分。
     * amount 为张开，0 < |amount| < 1，与 pos 在球面上相隔 |amount|×180 度；负数倒过来。没有光源返回 null。
     */
    public List<Vec3> fan(Level level, String key, Vec3 pos, double amount, int ways) {
        if (!(Math.abs(amount) > 0 && Math.abs(amount) < 1)) throw new IllegalArgumentException("张开须在 0 与 1 之间且非零：" + amount);
        Source source = source(level, key);
        if (source == null) return null;
        Vec3 out = pos.subtract(source.pos);
        double radius = out.length();
        Vec3 axis = unit(out), up = across(new Vec3(0, 1, 0), axis);
        if (up == null) up = across(source.dir, axis);
        if (up == null) up = across(new Vec3(0, 0, 1), axis);
        // 站在光球处朝部件看：分光第一路在左，棱镜第一路（红）在上。
        Vec3 side = ways == 2 ? up.cross(axis) : up;
        double angle = Math.abs(amount) * Math.PI;
        Vec3 first = source.pos.add(axis.scale(radius * Math.cos(angle)))
                .add(side.scale(radius * Math.sin(angle) * Math.signum(amount)));
        return around(source.pos, axis, first, ways);
    }

    /** 同上，但第一路由从 pos 出发的方向决定：它与球面的另一个交点。没有光源或方向不指向球内返回 null。 */
    public List<Vec3> fanToward(Level level, String key, Vec3 pos, Vec3 dir, int ways) {
        Vec3 unit = unit(dir);
        Source source = source(level, key);
        if (source == null) return null;
        Vec3 out = pos.subtract(source.pos);
        double inward = -out.dot(unit);
        if (!(inward > 1e-6)) return null;
        return around(source.pos, unit(out), pos.add(unit.scale(2 * inward)), ways);
    }

    /** 镜影：把照来的光收成一束送往 target。 */
    public boolean mirror(Level level, String key, Vec3 pos, Vec3 target) {
        return add(level, key, LightPart.MIRROR, pos, 0, target) != null;
    }

    /** 天枢分两路：到达的光按 ratio 分给 first，余下给 rest。 */
    public boolean mirrorSplit(Level level, String key, Vec3 pos, Vec3 first, Vec3 rest, double ratio) {
        if (!(ratio > 0 && ratio < 1)) throw new IllegalArgumentException("比例须在 0 与 1 之间：" + ratio);
        LightPart part = add(level, key, LightPart.MIRROR, pos, 0, first, rest);
        if (part == null) return false;
        part.ratio = ratio;
        return true;
    }

    /** 天枢结合后送往 target：modify 为假相合，为真相辅。 */
    public boolean mirrorBind(Level level, String key, Vec3 pos, Vec3 target, boolean modify) {
        LightPart part = add(level, key, LightPart.MIRROR, pos, 0, target);
        if (part == null) return false;
        part.mode = modify ? 2 : 1;
        return true;
    }

    /** 棱镜：红、绿、蓝各往一点。 */
    public boolean prism(Level level, String key, Vec3 pos, Vec3 red, Vec3 green, Vec3 blue) {
        return add(level, key, LightPart.PRISM, pos, 0, red, green, blue) != null;
    }

    /** 分光：蓝拆两绿、绿拆两红、红平分，左右各一半。 */
    public boolean disperser(Level level, String key, Vec3 pos, Vec3 left, Vec3 right) {
        return add(level, key, LightPart.DISPERSER, pos, 0, left, right) != null;
    }

    /** 换色后送往 target，不结合。step：1 为红→绿→蓝→红，-1 反向，0 不换。 */
    public boolean shifter(Level level, String key, Vec3 pos, Vec3 target, int step) {
        if (step < -1 || step > 1) throw new IllegalArgumentException("移色须为 1、0 或 -1：" + step);
        return add(level, key, LightPart.SHIFTER, pos, step, target) != null;
    }

    /** 立刻撤掉 key 的整门炮，返回撤掉的光源与部件数。 */
    public int release(Level level, String key) {
        Field field = field(level);
        if (field == null) return 0;
        Cannon cannon = field.cannons.remove(key);
        return cannon == null ? 0 : cannon.parts.size() + (cannon.source == null ? 0 : 1);
    }

    /** 本维度里 key 现有的光源与部件数。 */
    public int count(Level level, String key) {
        Field field = field(level);
        Cannon cannon = field == null ? null : field.cannons.get(key);
        return cannon == null ? 0 : cannon.parts.size() + (cannon.source == null ? 0 : 1);
    }

    /** 生物当前的脆弱增伤比例，0 为没有。 */
    public double vulnerability(LivingEntity entity) {
        return LightEffects.vulnerability(entity.getUUID());
    }

    /** 生物当前的坚韧比例，0 为没有。 */
    public double toughness(LivingEntity entity) {
        return LightEffects.toughness(entity.getUUID());
    }

    /** 本刻照过 pos 的光：红绿蓝份数、状态、剩余射程。 */
    public String reading(Level level, Vec3 pos) {
        Field field = field(level);
        return field == null ? "" : field.trails.reading(pos);
    }

    /** key 最后一个部件本刻射出的光。 */
    public String endReading(Level level, String key) {
        Field field = field(level);
        Cannon cannon = field == null ? null : field.cannons.get(key);
        if (cannon == null) return "";
        int depth = cannon.parts.stream().filter(part -> !part.output.isEmpty()).mapToInt(part -> part.depth).max().orElse(-1);
        List<LightTrails.Ray> rays = new ArrayList<>();
        for (LightPart part : cannon.parts)
            if (part.depth == depth)
                rays.addAll(part.output);
        return LightTrails.text(rays);
    }

    /** 本维度当前可见的光束段：颜色/辅色 半径 起点>终点。 */
    public String describe(Level level) {
        Field field = field(level);
        return field == null ? "" : field.trails.describe();
    }

    /** 清零性能读数。 */
    public void resetProfile(Level level) {
        Field field = field(level);
        if (field == null) return;
        field.peakNanos = field.total = field.busy = field.trails.bytes = 0;
        field.peakPhotons = field.trails.packets = 0;
    }

    /** 性能读数。 */
    public String profile(Level level) {
        Field field = field(level);
        if (field == null) return "";
        return String.format("cannons=%d sources=%d parts=%d photons=%d peakPhotons=%d ms=%.2f avgMs=%.2f peakMs=%.2f segments=%d fullPacket=%d packets=%d bytes=%d",
                field.cannons.size(), field.cannons.values().stream().filter(c -> c.source != null).count(), parts(field).size(),
                photons(field), field.peakPhotons, field.nanos / 1e6, field.total / 1e6 / Math.max(1, field.busy), field.peakNanos / 1e6,
                field.trails.segments, field.trails.size((ServerLevel) level, parts(field), orbs(field)), field.trails.packets, field.trails.bytes);
    }

    // ---- 内部 ----

    // 没有自己的光源、或离光源和其他部件太近时返回 false。
    private LightPart add(Level level, String key, int type, Vec3 pos, int color, Vec3... targets) {
        Vec3[] aims = new Vec3[targets.length];
        for (int i = 0; i < aims.length; i++) aims[i] = unit(targets[i].subtract(pos));
        Source source = source(level, key(key));
        if (source == null || !fits(level, key, pos, false)) return null;
        Cannon cannon = field(level).cannons.get(key);
        cannon.parts.removeIf(part -> part.pos.distanceTo(pos) < tuning.replace);
        LightPart part = new LightPart(++nextPart, type, pos, aims, source.pos, color);
        if (type == LightPart.DISPERSER) {
            part.site = 0;
            while (part.site < cannon.sites.size() && cannon.sites.get(part.site).distanceTo(pos) >= tuning.replace) part.site++;
            if (part.site == cannon.sites.size()) cannon.sites.add(pos);
        }
        cannon.parts.add(part);
        return part;
    }

    private Source source(Level level, String key) {
        Field field = field(level);
        Cannon cannon = field == null ? null : field.cannons.get(key);
        return cannon == null ? null : cannon.source;
    }

    /** vec 垂直于 axis 的分量化为单位向量；几乎与 axis 平行时返回 null。 */
    private static Vec3 across(Vec3 vec, Vec3 axis) {
        Vec3 flat = vec.subtract(axis.scale(vec.dot(axis)));
        return flat.lengthSqr() < 1e-6 ? null : flat.normalize();
    }

    /** first 绕过 core、沿 axis 的直线每隔 1/ways 圈转一份；棱镜依次为红、绿（左下）、蓝（右下）。 */
    private static List<Vec3> around(Vec3 core, Vec3 axis, Vec3 first, int ways) {
        Vec3 arm = first.subtract(core);
        List<Vec3> points = new ArrayList<>(ways);
        points.add(first);
        for (int i = 1; i < ways; i++) {
            double turn = -2 * Math.PI * i / ways;
            points.add(core.add(arm.scale(Math.cos(turn))).add(axis.cross(arm).scale(Math.sin(turn)))
                    .add(axis.scale(axis.dot(arm) * (1 - Math.cos(turn)))));
        }
        return points;
    }

    private Field field(Level level) {
        return level instanceof ServerLevel server ? fields.computeIfAbsent(server, ignored -> new Field()) : null;
    }

    private static String key(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("光源和部件需要非空的键");
        return key;
    }

    private static Vec3 unit(Vec3 vec) {
        if (!(vec.lengthSqr() > 1e-12) || !Double.isFinite(vec.lengthSqr()))
            throw new IllegalArgumentException("方向须为有限的非零向量");
        return vec.normalize();
    }

    void clear() {
        fields.clear();
        LightEffects.clearAll();
    }

    void tick(MinecraftServer server) {
        LightEffects.fade(server.getTickCount(), tuning);
        // 结算里触发的咒术可能在别的维度放光，遍历副本。
        for (var entry : new ArrayList<>(fields.entrySet())) {
            ServerLevel level = entry.getKey();
            Field field = entry.getValue();
            // 时停期间光、光源和部件的时间一并停住。
            if (TimeHooks.stopped(level)) {
                field.trails.send(level, parts(field), orbs(field));
                continue;
            }
            long start = System.nanoTime();
            step(level, field);
            field.trails.send(level, parts(field), orbs(field));
            field.nanos = System.nanoTime() - start;
            field.peakNanos = Math.max(field.peakNanos, field.nanos);
            if (photons(field) > 0) {
                field.total += field.nanos;
                field.busy++;
            }
        }
    }

    private static List<LightPart> parts(Field field) {
        return field.cannons.values().stream().flatMap(cannon -> cannon.parts.stream()).toList();
    }

    private static int photons(Field field) {
        return field.cannons.values().stream().mapToInt(cannon -> cannon.photons.size()).sum();
    }

    private static List<LightTrails.Orb> orbs(Field field) {
        return field.cannons.values().stream().filter(cannon -> cannon.source != null)
                .map(cannon -> new LightTrails.Orb(cannon.source.pos, LightColor.WHITE, 0, 0.5f)).toList();
    }

    private void step(ServerLevel level, Field field) {
        field.trails.begin();
        LightOptics optics = new LightOptics(level, field, tuning);
        int total = 0;
        for (var iterator = field.cannons.values().iterator(); iterator.hasNext(); ) {
            Cannon cannon = iterator.next();
            Source source = cannon.source;
            // 光源熄灭：部件和所有光一起消失。
            if (source.ticks-- <= 0) {
                iterator.remove();
                continue;
            }
            Photon fresh = null;
            // 没加载的地方不发光。
            if (level.getChunkSource().getChunkNow((int) Math.floor(source.pos.x) >> 4, (int) Math.floor(source.pos.z) >> 4) != null)
                fresh = new Photon(source.pos, source.dir, LightColor.WHITE, 0, 1, tuning.range, source.owner);
            cannon.photons = optics.run(cannon, fresh);
            total += cannon.photons.size();
        }
        field.peakPhotons = Math.max(field.peakPhotons, total);
        field.effects.settle(level, tuning);
    }
}

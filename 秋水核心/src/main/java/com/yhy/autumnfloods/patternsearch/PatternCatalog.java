package com.yhy.autumnfloods.patternsearch;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.mod.HexTags;
import at.petrak.hexcasting.common.lib.HexRegistries;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.Nullable;

/** 图案目录：搜索候选与按笔画认图案。标签和解锁随服务器同步，每次现查。 */
public final class PatternCatalog {
    /** 打了这个动作标签的图案不进搜索，认图不受影响；名单在 KubeJS 的 pattern/tags.js。 */
    private static final TagKey<ActionRegistryEntry> HIDDEN =
            TagKey.create(HexRegistries.ACTION, new ResourceLocation("autumnfloods", "search_blacklist"));

    public record Info(String id, Component name, HexDir startDir, String strokes) {
        /** 没有任何说明页时只显示名称和笔顺。 */
        public List<Manuals.Page> pages() {
            return Manuals.pages(id);
        }

        public HexPattern pattern(HexDir dir) {
            return HexPattern.fromAngles(strokes, dir);
        }

        public String title() {
            return "<" + startDir + "," + strokes + "> " + name.getString();
        }
    }

    private static Map<String, Holder.Reference<ActionRegistryEntry>> bySignature;

    private PatternCatalog() {}

    public static void invalidate() {
        bySignature = null;
        Manuals.invalidate();
    }

    private static Map<String, Holder.Reference<ActionRegistryEntry>> index() {
        if (bySignature == null) {
            bySignature = new HashMap<>();
            var registry = IXplatAbstractions.INSTANCE.getActionRegistry();
            for (var key : registry.keySet()) {
                var holder = registry.getHolderOrThrow(ResourceKey.create(registry.key(), key));
                bySignature.put(holder.value().prototype().anglesSignature(), holder);
            }
        }
        return bySignature;
    }

    private static Info of(Holder.Reference<ActionRegistryEntry> holder) {
        var prototype = holder.value().prototype();
        return new Info(holder.key().location().toString(),
                Component.translatable(HexAPI.instance().getActionI18nKey(holder.key())),
                prototype.getStartDir(), prototype.anglesSignature());
    }

    public static @Nullable Info identify(HexPattern pattern) {
        var holder = index().get(pattern.anglesSignature());
        if (holder != null) return holder.is(HexTags.Actions.PER_WORLD_PATTERN) ? null : of(holder);
        var match = SpecialPatterns.match(pattern);
        if (match == null) return null;
        var name = Component.translatable("hexcasting.special." + match.id(), match.argument());
        return new Info(match.id(), name, pattern.getStartDir(), pattern.anglesSignature());
    }

    /** 能画出这个数的图案；不是数或画不出时为 null。 */
    public static @Nullable Info number(String query) {
        double value;
        try {
            value = Double.parseDouble(query.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
        var strokes = NumberStrokes.find(value);
        if (strokes == null) return null;
        return new Info("hexcasting:number", Component.translatable("hexcasting.special.hexcasting:number", SpecialPatterns.format(value)),
                value < 0 ? HexDir.NORTH_EAST : HexDir.SOUTH_EAST, strokes);
    }

    /** 按匹配程度排序的候选，含尚未解锁的。 */
    static List<Info> search(String query) {
        var all = new ArrayList<Info>();
        for (var holder : index().values())
            if (!holder.is(HIDDEN) && !holder.is(HexTags.Actions.PER_WORLD_PATTERN)) all.add(of(holder));
        all.sort(Comparator.comparing(Info::id));

        var needle = query.toLowerCase(Locale.ROOT);
        record Scored(Info info, int score) {}
        return all.stream()
                .map(info -> new Scored(info, Math.max(TextMatch.score(needle, info.name().getString()) * 2,
                        TextMatch.score(needle, info.id()))))
                .filter(scored -> scored.score() > 0)
                .sorted(Comparator.comparingInt(Scored::score).reversed())
                .map(Scored::info)
                .toList();
    }

    /** 按动作 id 查；卓越法术的笔画因世界而异，这里不给。 */
    public static @Nullable Info byId(String id) {
        var location = ResourceLocation.tryParse(id);
        if (location == null) return null;
        var registry = IXplatAbstractions.INSTANCE.getActionRegistry();
        var holder = registry.getHolder(ResourceKey.create(registry.key(), location)).orElse(null);
        return holder == null || holder.is(HexTags.Actions.PER_WORLD_PATTERN) ? null : of(holder);
    }

    /**
     * 代码补全的候选：codes 是动作 id 到代码写法。按代码、中文名（含拼音）和 id 匹配，写法吻合的在前，
     * 收录范围与网格搜索相同，未解锁的也不给。
     */
    public static List<Ranked> complete(String query, Map<String, String> codes) {
        var scored = new ArrayList<Ranked>();
        for (var holder : index().values()) {
            if (holder.is(HIDDEN) || holder.is(HexTags.Actions.PER_WORLD_PATTERN)) continue;
            var info = of(holder);
            var code = codes.get(info.id());
            if (code == null || locked(info)) continue;
            var score = rank(query, code, info.name().getString(), info.id());
            if (score > 0) scored.add(new Ranked(info, score));
        }
        scored.sort(Comparator.comparingInt(Ranked::score).reversed().thenComparing(item -> item.info().id()));
        return scored;
    }

    public record Ranked(Info info, int score) {}

    /** 一条可补全项对输入的吻合程度，0 为不匹配：写法吻合的在前，其次中文名（含拼音）和 id。 */
    public static int rank(String query, String code, String name, String id) {
        var needle = query.toLowerCase(Locale.ROOT);
        var written = code.toLowerCase(Locale.ROOT);
        var score = Math.max(Math.max(TextMatch.score(needle, written) * 2, TextMatch.score(needle, name) * 2),
                TextMatch.score(needle, id));
        if (score <= 0) return 0;
        if (written.equals(needle)) return score + 20000;
        return written.startsWith(needle) ? score + 10000 - Math.min(written.length(), 100) : score;
    }

    public static boolean locked(Info info) {
        return Manuals.locked(info.id());
    }
}

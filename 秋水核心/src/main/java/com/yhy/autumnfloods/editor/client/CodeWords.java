package com.yhy.autumnfloods.editor.client;

import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import com.yhy.autumnfloods.editor.CodeForms;
import com.yhy.autumnfloods.editor.CodeMessages;
import com.yhy.autumnfloods.patternsearch.PatternCatalog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** 代码里的词：补全给什么写法、前缀怎么提示，一个词画出来是哪个图案。 */
final class CodeWords {
    private static final int CANDIDATES = 40;
    private static final String KEY = "autumnfloods.editor.form.";
    /** 打数字或这类开头时是在写字面量，不弹候选。 */
    private static final Pattern LITERAL = Pattern.compile("-?[0-9.].*|_.*|保留#.*");
    /** 打出这些前缀后给格式提示，值是写法的键。 */
    private static final Map<String, String> HINTS = Map.of("vec_", "vec", "num_", "num_pattern", "mask_", "mask",
            "str_", "str", "mat_", "matrix", "prop_", "property", "myprop_", "my_property", "comment_", "comment");

    /** 选中一条候选做什么：写入代码、插入带参数的模板、插入引号后搜注册项、向服务端取当前值。 */
    enum Pick {
        TEXT, TEMPLATE, LOOKUP, VALUE
    }

    /** 一个词指的图案；info 为 null 表示认不出名称。 */
    record Meaning(HexPattern pattern, PatternCatalog.@Nullable Info info) {}

    /** 一条候选。shown 是列出的写法；图案候选带 info，注册项带图标；source 只在取值时非 null。 */
    record Candidate(String shown, Component name, PatternCatalog.@Nullable Info info, ItemStack icon, Pick pick,
            String insert, CodeMessages.@Nullable Source source) {
        static Candidate text(String code, Component name, ItemStack icon) {
            return new Candidate(code, name, null, icon, Pick.TEXT, code, null);
        }
    }

    /** 当前该给出的东西：格式提示和候选，都可能没有。 */
    record Offer(@Nullable Component hint, List<Candidate> candidates) {
        static final Offer NONE = new Offer(null, List.of());

        boolean empty() {
            return hint == null && candidates.isEmpty();
        }
    }

    /** 一个注册项在某种类型写法下的代码、名称和图标。 */
    private record Entry(String code, String id, Component name, ItemStack icon) {}

    private record Scored(Candidate candidate, int score) {}

    /** 动作 id 到写法，以及反向。 */
    private final Map<String, String> codes = new HashMap<>();
    private final Map<String, String> ids = new HashMap<>();

    private final List<CodeForms.Form> forms;
    private final Map<String, List<Entry>> entries = new HashMap<>();

    CodeWords(CompoundTag sent, CompoundTag usable) {
        forms = CodeForms.ALL.stream().filter(form -> usable.contains(form.key())).toList();
        for (var id : sent.getAllKeys()) {
            codes.put(id, sent.getString(id));
            ids.put(sent.getString(id), id);
        }
    }

    /** 速查表里列出的写法。 */
    List<CodeForms.Form> sheet() {
        return forms.stream().filter(CodeForms.Form::listed).toList();
    }

    static Component name(CodeForms.Form form) {
        return Component.translatable(KEY + form.key());
    }

    private @Nullable CodeForms.Form form(String key) {
        return forms.stream().filter(form -> form.key().equals(key)).findFirst().orElse(null);
    }

    /**
     * 打字时的补全：平时只给图案。数据写法只在速查表里选；用户自己打出某种数据的前缀（vec_ 等）
     * 之后才给格式提示和取坐标。
     */
    Offer offer(String word) {
        for (var hint : HINTS.entrySet()) {
            if (!word.startsWith(hint.getKey()) || form(hint.getValue()) == null) continue;
            var offered = new ArrayList<Candidate>();
            if (word.equals("vec_"))
                for (var source : List.of(CodeMessages.Source.FEET, CodeMessages.Source.EYES,
                        CodeMessages.Source.TARGET)) offered.add(value(source));
            // 附属有以这些前缀开头的图案名
            PatternCatalog.complete(word, codes).stream()
                    .filter(ranked -> codes.get(ranked.info().id()).startsWith(word))
                    .limit(CANDIDATES)
                    .forEach(ranked -> offered.add(pattern(ranked.info())));
            return new Offer(Component.translatable(KEY + hint.getValue() + ".hint"), offered);
        }
        if (LITERAL.matcher(word).matches()) return Offer.NONE;
        var scored = new ArrayList<Scored>();
        for (var ranked : PatternCatalog.complete(word, codes)) {
            scored.add(new Scored(pattern(ranked.info()), ranked.score()));
        }
        scored.sort(Comparator.comparingInt(Scored::score).reversed());
        return new Offer(null, scored.stream().limit(CANDIDATES).map(Scored::candidate).toList());
    }

    private Candidate pattern(PatternCatalog.Info info) {
        var code = codes.get(info.id());
        return new Candidate(code, info.name(), info, ItemStack.EMPTY, Pick.TEXT, code, null);
    }

    static Candidate candidate(CodeForms.Form form) {
        var pick = form.registry() != null ? Pick.LOOKUP
                : form.template().contains("{") ? Pick.TEMPLATE : Pick.TEXT;
        return new Candidate(form.shape(), name(form), null, ItemStack.EMPTY, pick, form.template(), null);
    }

    private static Candidate value(CodeMessages.Source source) {
        return new Candidate(source == CodeMessages.Source.HELD ? "\"…\"" : "vec_…",
                Component.translatable("autumnfloods.editor.value." + source.name().toLowerCase(Locale.ROOT)), null,
                ItemStack.EMPTY, Pick.VALUE, "", source);
    }

    /** 字符串里按中文名、拼音或 id 搜注册项（item、block、entity）。 */
    Offer search(String registry, String query) {
        var all = entries.computeIfAbsent(registry, key -> list(key));
        var result = new ArrayList<Candidate>();
        if (registry.equals("item")) {
            var held = value(CodeMessages.Source.HELD);
            if (query.isEmpty() || PatternCatalog.rank(query, "", held.name().getString(), "held") > 0)
                result.add(held);
        }
        if (query.isEmpty()) {
            all.stream().limit(CANDIDATES).forEach(entry -> result.add(Candidate.text(entry.code(), entry.name(),
                    entry.icon())));
        } else {
            record Found(Entry entry, int score) {}
            all.stream()
                    .map(entry -> new Found(entry, PatternCatalog.rank(query, entry.code(), entry.name().getString(),
                            entry.id())))
                    .filter(found -> found.score() > 0)
                    .sorted(Comparator.comparingInt(Found::score).reversed())
                    .limit(CANDIDATES)
                    .forEach(found -> result.add(Candidate.text(found.entry().code(), found.entry().name(),
                            found.entry().icon())));
        }
        return new Offer(Component.translatable(KEY + "str_" + registry + ".hint"), result);
    }

    private static List<Entry> list(String registry) {
        var result = new ArrayList<Entry>();
        switch (registry) {
            case "item" -> {
                for (var item : BuiltInRegistries.ITEM)
                    result.add(entry(BuiltInRegistries.ITEM.getKey(item), item.getDescription(), new ItemStack(item)));
            }
            case "block" -> {
                for (var block : BuiltInRegistries.BLOCK)
                    result.add(entry(BuiltInRegistries.BLOCK.getKey(block), block.getName(), new ItemStack(block)));
            }
            default -> {
                for (var type : BuiltInRegistries.ENTITY_TYPE)
                    result.add(entry(BuiltInRegistries.ENTITY_TYPE.getKey(type), type.getDescription(),
                            ItemStack.EMPTY));
            }
        }
        result.sort(Comparator.comparing((Entry entry) -> !entry.id().startsWith("minecraft:")).thenComparing(Entry::id));
        return result;
    }

    /** 写进字符串的是带命名空间的完整 ID。 */
    private static Entry entry(ResourceLocation id, Component name, ItemStack icon) {
        return new Entry(id.toString(), id.toString(), name, icon);
    }

    @Nullable Meaning meaning(String word) {
        var id = ids.get(word);
        if (id == null && codes.containsKey(word)) id = word;
        if (id == null && codes.containsKey("hexcasting:" + word)) id = "hexcasting:" + word;
        if (id != null) {
            var info = PatternCatalog.byId(id);
            return info == null ? null : new Meaning(info.pattern(info.startDir()), info);
        }
        if (word.equals("{")) return meaning("(");
        if (word.equals("}")) return meaning(")");
        if (word.startsWith("num_")) {
            var info = PatternCatalog.number(word.substring(4));
            return info == null ? null : new Meaning(info.pattern(info.startDir()), info);
        }
        if (word.matches("mask_[-v]+")) return identified(mask(word.substring(5)));
        if (word.matches("_[wedsaq]+")) return identified(strokes(word.substring(1), HexDir.EAST));
        return null;
    }

    private static @Nullable Meaning identified(@Nullable HexPattern pattern) {
        return pattern == null ? null : new Meaning(pattern, PatternCatalog.identify(pattern));
    }

    private static @Nullable HexPattern strokes(String angles, HexDir start) {
        try {
            return HexPattern.fromAngles(angles, start);
        } catch (IllegalStateException overlapping) {
            return null;
        }
    }

    /** 簿记员的笔画，与 HexParse 读 mask_ 的写法一致。 */
    private static @Nullable HexPattern mask(String shape) {
        var angles = new StringBuilder();
        var line = true;
        var start = HexDir.EAST;
        if (shape.charAt(0) == 'v') {
            line = false;
            angles.append('a');
            start = HexDir.SOUTH_EAST;
        }
        for (var i = 1; i < shape.length(); i++) {
            if (shape.charAt(i) == '-') {
                angles.append(line ? "w" : "e");
                line = true;
            } else {
                angles.append(line ? "ea" : "da");
                line = false;
            }
        }
        return strokes(angles.toString(), start);
    }
}

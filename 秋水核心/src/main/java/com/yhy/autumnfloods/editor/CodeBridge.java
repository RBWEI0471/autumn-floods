package com.yhy.autumnfloods.editor;

import at.petrak.hexcasting.api.mod.HexTags;
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import io.yukkuric.hexparse.hooks.PatternMapper;
import io.yukkuric.hexparse.macro.MacroProcessor;
import io.yukkuric.hexparse.misc.CodeHelpers;
import io.yukkuric.hexparse.misc.StringProcessors;
import io.yukkuric.hexparse.parsers.CodeCutter;
import io.yukkuric.hexparse.parsers.CostTracker;
import io.yukkuric.hexparse.parsers.ParserMain;
import io.yukkuric.hexparse.parsers.nbt2str.PatternParser;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 代码视图与 HexParse 的对接，只在服务端用，且只在装了 HexParse 时加载。
 *
 * <p>导出和解析走 HexParse 的现有规则。它的文字写不回原样的 iota（超过四位小数的数、别的实体等）
 * 改写成完整精度的写法或「保留#n」记号，记号在解析时换回原来的标签。
 * 解析比 HexParse 的指令严：任何认不出或出错的地方都报出位置并整体放弃。
 */
final class CodeBridge {
    private static final String KEPT = "保留#";
    private static final String MARK = "afkeep";

    /** kept 是记号到原标签。 */
    record Export(String text, Map<String, CompoundTag> kept) {}

    /** 解析失败：message 说原因，start 到 end 是出错处在文字中的范围。 */
    static final class Failure extends Exception {
        final Component message;
        final int start;
        final int end;

        Failure(Component message, int start, int end) {
            super(message.getString());
            this.message = message;
            this.start = start;
            this.end = end;
        }
    }

    private CodeBridge() {}

    /** 内容写成按默认格式排好的文字；写不成能原样读回的文字时返回 null。缩进项不写进去。 */
    static @Nullable Export export(ServerPlayer player, @Nullable CompoundTag content) {
        var cleaned = strip(content);
        if (cleaned == null) return new Export("", Map.of());
        prepare(player);
        var root = IotaTree.isList(cleaned) ? cleaned.copy() : IotaTree.listIota(single(cleaned));
        var kept = new LinkedHashMap<String, CompoundTag>();
        var marks = new LinkedHashMap<String, String>();
        mark(player, IotaTree.listItems(root), root, kept, marks, new HashMap<>());
        var text = written(player, root);
        // 从后往前换，免得 afkeep1 吃掉 afkeep10 的前缀
        var names = new ArrayList<>(marks.keySet());
        for (var i = names.size() - 1; i >= 0; i--)
            text = text.replace("comment_" + names.get(i), marks.get(names.get(i)));
        var result = new Export(CodeText.format(text), kept);
        try {
            var back = read(player, result.text(), kept, false);
            if (!same(IotaTree.isList(cleaned) ? cleaned : IotaTree.listIota(single(cleaned)), back)) return null;
        } catch (Failure failure) {
            return null;
        }
        return result;
    }

    /** HexParse 导出的文字，去掉它按设置添在开头的作者、依赖说明行。 */
    private static String written(ServerPlayer player, CompoundTag list) {
        var text = ParserMain.ParseIotaNbt(list, player, StringProcessors.READ_DEFAULT);
        while (text.startsWith("// Author: ") || text.startsWith("// Requires: "))
            text = text.substring(text.indexOf('\n') + 1);
        return text;
    }

    /** 去掉内容里的缩进项；内容本身就是缩进项时返回 null。 */
    static @Nullable CompoundTag strip(@Nullable CompoundTag content) {
        if (content == null || indent(content)) return null;
        if (!IotaTree.isList(content)) return content;
        var items = new ListTag();
        for (var item : IotaTree.listItems(content)) {
            var kept = strip((CompoundTag) item);
            if (kept != null) items.add(kept.copy());
        }
        return IotaTree.listIota(items);
    }

    private static boolean indent(CompoundTag iota) {
        return iota.getString(HexIotaTypes.KEY_TYPE).equals("hexparse:comment")
                && CodeText.isIndent(iota.getString(HexIotaTypes.KEY_DATA));
    }

    /** 两份内容在代码里是否算同一份：图案只比笔画。 */
    static boolean matches(@Nullable CompoundTag first, @Nullable CompoundTag second) {
        return first == null || second == null ? first == second : same(first, second);
    }

    /** 能写进代码文字的各动作写法，按动作 id 索引；只收能解析回同一图案的。 */
    static CompoundTag codes(ServerPlayer player) {
        prepare(player);
        var parser = new PatternParser();
        parser.BindPlayer(player);
        var registry = IXplatAbstractions.INSTANCE.getActionRegistry();
        var result = new CompoundTag();
        for (var key : registry.keySet()) {
            var holder = registry.getHolderOrThrow(ResourceKey.create(registry.key(), key));
            if (holder.is(HexTags.Actions.PER_WORLD_PATTERN)) continue;
            var prototype = holder.value().prototype();
            var code = parser.parse(IotaTree.patternIota(prototype));
            if (!names(code, prototype.anglesSignature())) code = key.toString();
            if (names(code, prototype.anglesSignature())) result.putString(key.toString(), code);
        }
        CostTracker.INSTANCE.setTotalCost(0L);
        return result;
    }

    /** 当前能写的数据写法：每种用样例试解析一次，读不出应有类型的（模组没装、设置不允许）不列。 */
    static CompoundTag forms(ServerPlayer player) {
        prepare(player);
        var result = new CompoundTag();
        for (var form : CodeForms.ALL) {
            if (form.type() == null) {
                result.putBoolean(form.key(), true);
                continue;
            }
            try {
                var items = IotaTree.listItems(read(player, form.sample(), Map.of(), false));
                if (items.size() == 1 && items.getCompound(0).getString(HexIotaTypes.KEY_TYPE).equals(form.type()))
                    result.putBoolean(form.key(), true);
            } catch (Failure unsupported) {
                // 这种写法现在用不了
            }
        }
        return result;
    }

    private static boolean names(String code, String strokes) {
        var parsed = ParserMain.ParseSingleNode(code);
        var pattern = parsed == null ? null : IotaTree.pattern(parsed);
        return pattern != null && pattern.anglesSignature().equals(strokes);
    }

    private static ListTag single(CompoundTag item) {
        var list = new ListTag();
        list.add(item.copy());
        return list;
    }

    /** 把写不回原样的叶子换成占位注释，记下它最终该写成什么。 */
    private static void mark(ServerPlayer player, ListTag items, CompoundTag owner, Map<String, CompoundTag> kept,
            Map<String, String> marks, Map<CompoundTag, String> known) {
        // 空列表读出的是游离的新标签，要挂回去
        owner.put(HexIotaTypes.KEY_DATA, items);
        for (var index = 0; index < items.size(); index++) {
            var item = items.getCompound(index);
            if (IotaTree.isList(item)) {
                mark(player, IotaTree.listItems(item), item, kept, marks, known);
                continue;
            }
            // 缩进和注释单独拿出来读不出同样的结果，跟着整段文字一起核对
            if (item.getString(HexIotaTypes.KEY_TYPE).equals("hexparse:comment")) continue;
            var form = known.get(item);
            if (form == null) {
                form = form(player, item);
                if (form == null) {
                    form = KEPT + (kept.size() + 1);
                    kept.put(form, item.copy());
                }
                known.put(item.copy(), form);
            }
            if (form.isEmpty()) continue;
            var mark = MARK + marks.size();
            marks.put(mark, form);
            var comment = new CompoundTag();
            comment.putString(HexIotaTypes.KEY_TYPE, "hexparse:comment");
            comment.putString(HexIotaTypes.KEY_DATA, mark);
            items.set(index, comment);
        }
    }

    /** 这个叶子的写法：空串表示照 HexParse 导出即可，null 表示任何写法都读不回原样。 */
    private static @Nullable String form(ServerPlayer player, CompoundTag item) {
        var list = IotaTree.listIota(single(item));
        if (reads(player, written(player, list), list)) return "";
        var exact = exact(item);
        return exact != null && reads(player, exact, list) ? exact : null;
    }

    private static boolean reads(ServerPlayer player, String text, CompoundTag expected) {
        try {
            return same(expected, read(player, text, Map.of(), false));
        } catch (Failure failure) {
            return false;
        }
    }

    /** 数和向量按完整精度写。 */
    private static @Nullable String exact(CompoundTag item) {
        var type = item.getString(HexIotaTypes.KEY_TYPE);
        if (type.equals("hexcasting:double")) return plain(item.getDouble(HexIotaTypes.KEY_DATA));
        if (!type.equals("hexcasting:vec3")) return null;
        var data = item.getCompound(HexIotaTypes.KEY_DATA);
        var x = plain(data.getDouble("x"));
        var y = plain(data.getDouble("y"));
        var z = plain(data.getDouble("z"));
        return x == null || y == null || z == null ? null : "vec_" + x + "_" + y + "_" + z;
    }

    private static @Nullable String plain(double value) {
        return Double.isFinite(value) ? new BigDecimal(Double.toString(value)).toPlainString() : null;
    }

    /** 图案按笔画比较，起笔方向不影响施法，文字里也不记。 */
    private static boolean same(CompoundTag first, CompoundTag second) {
        if (IotaTree.isList(first) && IotaTree.isList(second)) {
            var a = IotaTree.listItems(first);
            var b = IotaTree.listItems(second);
            if (a.size() != b.size()) return false;
            for (var i = 0; i < a.size(); i++)
                if (!same(a.getCompound(i), b.getCompound(i))) return false;
            return true;
        }
        var pattern = IotaTree.pattern(first);
        if (pattern != null) {
            var other = IotaTree.pattern(second);
            return other != null && pattern.anglesSignature().equals(other.anglesSignature());
        }
        return first.equals(second);
    }

    /** 笔画没变的图案沿用原来的起笔方向：先对齐头尾没动的部分，中间的按出现次序对。 */
    static void keepDirections(CompoundTag parsed, @Nullable CompoundTag before) {
        if (before == null) return;
        var originals = new ArrayList<CompoundTag>();
        collect(before, originals);
        var written = new ArrayList<CompoundTag>();
        collect(parsed, written);
        var shortest = Math.min(originals.size(), written.size());
        var head = 0;
        while (head < shortest && same(originals.get(head), written.get(head))) adopt(written.get(head), originals.get(head++));
        var tail = 0;
        while (tail < shortest - head && same(originals.get(originals.size() - 1 - tail), written.get(written.size() - 1 - tail))) {
            adopt(written.get(written.size() - 1 - tail), originals.get(originals.size() - 1 - tail));
            tail++;
        }
        var spare = new HashMap<String, ArrayDeque<CompoundTag>>();
        for (var tag : originals.subList(head, originals.size() - tail))
            spare.computeIfAbsent(strokes(tag), key -> new ArrayDeque<>()).add(tag);
        for (var tag : written.subList(head, written.size() - tail)) {
            var queue = spare.get(strokes(tag));
            if (queue != null && !queue.isEmpty()) adopt(tag, queue.poll());
        }
    }

    private static String strokes(CompoundTag pattern) {
        return IotaTree.pattern(pattern).anglesSignature();
    }

    private static void adopt(CompoundTag target, CompoundTag original) {
        target.put(HexIotaTypes.KEY_DATA, original.getCompound(HexIotaTypes.KEY_DATA).copy());
    }

    /** 依次收下各层的图案标签本身。 */
    private static void collect(CompoundTag iota, List<CompoundTag> into) {
        if (IotaTree.isList(iota)) {
            for (var item : IotaTree.listItems(iota)) collect((CompoundTag) item, into);
        } else if (IotaTree.pattern(iota) != null) {
            into.add(iota);
        }
    }

    private static void prepare(ServerPlayer player) {
        CodeHelpers.autoRefresh(player.getServer());
        // 空解析一次，让各解析器认下当前玩家
        ParserMain.ParseCode(List.of(), player);
    }

    /**
     * 把文字解析成一个列表 iota 的标签。换行和缩进只是排版，不进内容。
     *
     * @param charge 是否按 HexParse 的价目向玩家收取解析费用；只在真要写进物品时收
     */
    static CompoundTag parse(ServerPlayer player, String text, Map<String, CompoundTag> kept, boolean charge)
            throws Failure {
        prepare(player);
        return read(player, text, kept, charge);
    }

    /** 逐行分词：行内没有换行，HexParse 无论怎样设置都生不出缩进记号。 */
    private static List<String> split(String text) throws Failure {
        var tokens = new ArrayList<String>();
        var from = 0;
        for (var token : CodeText.tokens(text)) {
            if (!token.closed())
                throw failure(token.kind() == CodeText.Kind.STRING ? "autumnfloods.editor.code.open_string"
                        : "autumnfloods.editor.code.open_comment", new int[] {token.start(), token.end()});
            if (token.kind() != CodeText.Kind.NEWLINE) continue;
            cut(text, from, token.start(), tokens);
            from = token.end();
        }
        cut(text, from, text.length(), tokens);
        return tokens;
    }

    private static void cut(String text, int from, int to, List<String> into) throws Failure {
        try {
            into.addAll(CodeCutter.splitCode(text.substring(from, to)));
        } catch (RuntimeException exception) {
            throw new Failure(Component.literal(String.valueOf(exception.getLocalizedMessage())), from, to);
        }
    }

    /** 须已为这个玩家备好解析器。 */
    private static CompoundTag read(ServerPlayer player, String text, Map<String, CompoundTag> kept, boolean charge)
            throws Failure {
        var tokens = split(text);
        var spans = locate(text, tokens);
        // 宏处理器会预读，出错处按它吐出的记号在原记号里对号
        var at = 0;
        var span = new int[] {0, 0};
        var stack = new ArrayList<ListTag>();
        var opened = new ArrayList<int[]>();
        stack.add(new ListTag());
        CostTracker.INSTANCE.beginTrack(player);
        try {
            var expanded = new MacroProcessor(tokens.iterator(), player);
            while (expanded.hasNext()) {
                var token = expanded.next();
                var found = tokens.subList(at, tokens.size()).indexOf(token);
                if (found >= 0) {
                    span = spans.get(at + found);
                    at += found + 1;
                } else if (at < spans.size()) {
                    // 宏展开出来的记号指向宏本身
                    span = spans.get(at);
                }
                if (token.equals("[")) {
                    stack.add(new ListTag());
                    opened.add(span);
                } else if (token.equals("]")) {
                    if (stack.size() <= 1) throw failure("autumnfloods.editor.code.unmatched_close", span);
                    var inner = IotaTree.listIota(stack.remove(stack.size() - 1));
                    opened.remove(opened.size() - 1);
                    stack.get(stack.size() - 1).add(inner);
                } else if (kept.containsKey(token)) {
                    stack.get(stack.size() - 1).add(kept.get(token).copy());
                } else {
                    CompoundTag parsed;
                    try {
                        parsed = token.startsWith(KEPT) ? null : ParserMain.ParseSingleNode(token);
                    } catch (RuntimeException exception) {
                        throw new Failure(Component.translatable("autumnfloods.editor.code.bad", token,
                                Objects.toString(exception.getLocalizedMessage())), span[0], span[1]);
                    }
                    if (parsed == null)
                        throw new Failure(Component.translatable("autumnfloods.editor.code.unknown", token),
                                span[0], span[1]);
                    if (!numeric(token, parsed))
                        throw new Failure(Component.translatable("autumnfloods.editor.code.not_number", token),
                                span[0], span[1]);
                    // 解析器忽略的内容返回空标签
                    if (!parsed.isEmpty() && !indent(parsed)) stack.get(stack.size() - 1).add(parsed);
                }
            }
        } catch (Failure failure) {
            throw failure;
        } catch (Exception exception) {
            throw new Failure(Component.literal(String.valueOf(exception.getLocalizedMessage())), span[0], span[1]);
        } finally {
            if (!charge) CostTracker.INSTANCE.setTotalCost(0L);
            CostTracker.INSTANCE.close();
        }
        if (stack.size() > 1) throw failure("autumnfloods.editor.code.unclosed", opened.get(opened.size() - 1));
        return IotaTree.listIota(stack.get(0));
    }

    /** HexParse 把 vec_、num_ 里认不出的数悄悄当作 0；这里算出错。 */
    private static boolean numeric(String token, CompoundTag parsed) {
        var type = parsed.getString(HexIotaTypes.KEY_TYPE);
        var vector = token.startsWith("vec_") && type.equals("hexcasting:vec3");
        // 附属有以 num_ 开头的图案名
        var number = token.startsWith("num_") && type.equals("hexcasting:pattern")
                && !PatternMapper.mapPattern.containsKey(token) && !PatternMapper.mapPatternWorld.containsKey(token);
        if (!vector && !number) return true;
        var parts = token.substring(4).split("_", -1);
        if (parts.length > (vector ? 3 : 1)) return false;
        for (var part : parts) {
            if (part.isEmpty() && vector) continue;
            try {
                Double.parseDouble(part);
            } catch (NumberFormatException exception) {
                return false;
            }
        }
        return true;
    }

    private static Failure failure(String key, int[] span) {
        return new Failure(Component.translatable(key), span[0], span[1]);
    }

    /** 各记号在原文中的范围；缩进之类生成出来的记号指向当前位置。 */
    private static List<int[]> locate(String text, List<String> tokens) {
        var spans = new ArrayList<int[]>();
        var from = 0;
        for (var token : tokens) {
            var at = find(text, token, from);
            if (at < 0) {
                spans.add(new int[] {from, from});
                continue;
            }
            spans.add(new int[] {at, at + token.length()});
            from = at + token.length();
        }
        return spans;
    }

    private static int find(String text, String token, int from) {
        var at = from;
        while (at < text.length()) {
            if (text.startsWith(token, at)) return at;
            // 注释里的同样字样不算
            if (text.startsWith("//", at)) {
                var end = text.indexOf('\n', at);
                at = end < 0 ? text.length() : end;
            } else if (text.startsWith("/*", at)) {
                var end = text.indexOf("*/", at + 2);
                at = end < 0 ? text.length() : end + 2;
            } else {
                at++;
            }
        }
        return -1;
    }
}

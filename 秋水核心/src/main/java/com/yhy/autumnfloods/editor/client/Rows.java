package com.yhy.autumnfloods.editor.client;

import at.petrak.hexcasting.common.lib.hex.HexActions;
import com.yhy.autumnfloods.editor.Edits;
import com.yhy.autumnfloods.editor.IotaTree;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/** 把内容摊成一行一项；子列表占开头、各项、结尾三类行，收起的内省段和列表只占一行。 */
final class Rows {
    /** 按内容认可收起的块，增删别处、搬动之后仍认得；nth 区分内容相同的几块。 */
    record Key(Tag content, int nth) {}

    /**
     * 一行指同一层列表里从 index 起的 span 项（收起的内省段大于 1）。
     * close 为子列表的结尾行，它指向该列表本身。key 非空的行可以收起，inner 是收起时里面的项数。
     */
    record Row(int[] parent, int index, int span, CompoundTag iota, boolean close, int indent, @Nullable Key key,
            boolean folded, int inner) {
        int[] path() {
            var path = Arrays.copyOf(parent, parent.length + 1);
            path[parent.length] = index;
            return path;
        }
    }

    private Rows() {}

    static List<Row> of(@Nullable CompoundTag content, Set<Key> folded) {
        var rows = new ArrayList<Row>();
        add(rows, IotaTree.items(content), new int[0], 0, folded, new HashMap<>());
        return rows;
    }

    private static String strokes(CompoundTag iota) {
        var pattern = IotaTree.pattern(iota);
        return pattern == null ? "" : pattern.anglesSignature();
    }

    private static void add(List<Row> rows, ListTag items, int[] parent, int depth, Set<Key> folded,
            Map<Tag, Integer> seen) {
        var open = HexActions.OPEN_PAREN.prototype().anglesSignature();
        var close = HexActions.CLOSE_PAREN.prototype().anglesSignature();
        var escape = HexActions.ESCAPE.prototype().anglesSignature();
        // 先认出各项里起作用的内省与反思，被考察的不算
        var marks = new String[items.size()];
        var match = new int[items.size()];
        var waiting = new ArrayList<Integer>();
        var escaped = false;
        for (var index = 0; index < items.size(); index++) {
            var strokes = escaped ? "" : strokes(items.getCompound(index));
            escaped = !escaped && strokes.equals(escape);
            marks[index] = strokes;
            match[index] = -1;
            if (strokes.equals(open)) waiting.add(index);
            else if (strokes.equals(close) && !waiting.isEmpty()) match[waiting.remove(waiting.size() - 1)] = index;
        }

        var parens = 0;
        for (var index = 0; index < items.size(); index++) {
            var iota = items.getCompound(index);
            if (parens > 0 && marks[index].equals(close)) parens--;
            var list = IotaTree.isList(iota);
            Key key = null;
            if (list) {
                key = key(iota, seen);
            } else if (match[index] > 0) {
                var block = new ListTag();
                for (var i = index; i <= match[index]; i++) block.add(items.getCompound(i));
                key = key(block, seen);
            }
            var closed = key != null && folded.contains(key);
            var span = closed && !list ? match[index] - index + 1 : 1;
            var inner = !closed ? 0 : list ? IotaTree.listItems(iota).size() : span - 2;
            rows.add(new Row(parent, index, span, iota, false, depth + parens, key, closed, inner));
            if (closed) {
                index += span - 1;
                continue;
            }
            if (marks[index].equals(open)) parens++;
            if (list) {
                var row = rows.get(rows.size() - 1);
                add(rows, IotaTree.listItems(iota), row.path(), depth + parens + 1, folded, seen);
                rows.add(new Row(parent, index, 1, iota, true, depth + parens, null, false, 0));
            }
        }
    }

    private static Key key(Tag content, Map<Tag, Integer> seen) {
        var nth = seen.merge(content, 1, Integer::sum);
        return new Key(content, nth);
    }

    /** 在第 gap 行之前插入时的位置。 */
    static Edits.Spot spot(int side, @Nullable CompoundTag content, List<Row> rows, int gap) {
        if (gap >= rows.size()) return new Edits.Spot(side, new int[0], IotaTree.items(content).size());
        var row = rows.get(gap);
        if (row.close()) return new Edits.Spot(side, row.path(), IotaTree.listItems(row.iota()).size());
        return new Edits.Spot(side, row.parent(), row.index());
    }

    /** parent 列表第 index 项之前对应哪两行之间。 */
    static int gapFor(List<Row> rows, int[] parent, int index) {
        for (var i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            if (!row.close() && Arrays.equals(row.parent(), parent)) {
                if (row.index() == index) return i;
                if (row.index() < index && index < row.index() + row.span()) return i + 1;
            }
        }
        for (var i = 0; i < rows.size(); i++)
            if (rows.get(i).close() && Arrays.equals(rows.get(i).path(), parent)) return i;
        return rows.size();
    }

    /** 盖住两行及其间各行的最小一段同层各项。 */
    static Edits.Span span(int side, List<Row> rows, int first, int second) {
        var low = Math.min(first, second);
        var high = Math.max(first, second);
        var parent = rows.get(low).parent();
        var depth = parent.length;
        for (var i = low + 1; i <= high; i++) {
            var other = rows.get(i).parent();
            var common = 0;
            while (common < Math.min(depth, other.length) && other[common] == parent[common]) common++;
            depth = common;
        }
        var from = Integer.MAX_VALUE;
        var to = 0;
        for (var i = low; i <= high; i++) {
            var row = rows.get(i);
            var own = row.parent().length == depth;
            var start = own ? row.index() : row.parent()[depth];
            from = Math.min(from, start);
            to = Math.max(to, start + (own ? row.span() : 1));
        }
        return new Edits.Span(side, Arrays.copyOf(parent, depth), from, to - from);
    }

    /** 这一行是否落在这段里（含段内子列表的行）。 */
    static boolean covered(Row row, Edits.Span span) {
        var path = row.path();
        var depth = span.parent().length;
        if (path.length <= depth || !Arrays.equals(span.parent(), Arrays.copyOf(path, depth))) return false;
        return path[depth] >= span.from() && path[depth] < span.from() + span.count();
    }
}

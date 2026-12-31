package com.yhy.autumnfloods.editor;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.jetbrains.annotations.Nullable;

/**
 * 编辑操作及其对内容的改动，两端共用：服务端据此写物品，客户端先行显示。
 * 操作只指位置，搬运的内容各自从手上的数据里取；客户端能带来的新内容只有图案。
 */
public final class Edits {
    public static final int MAIN = 0;
    public static final int SECONDARY = 1;

    public enum Kind { INSERT, REPLACE, REMOVE, MOVE, DUPLICATE, COPY, CUT, PASTE }

    /** 某一侧内容里同一层的连续几项；parent 逐层给出所在列表的下标。 */
    public record Span(int side, int[] parent, int from, int count) {}

    /** 插入处：parent 列表里第 index 项之前。 */
    public record Spot(int side, int[] parent, int index) {}

    public record Op(Kind kind, @Nullable Span source, @Nullable Spot target, @Nullable CompoundTag pattern) {}

    /** 两侧内容与剪贴板。不就地修改。 */
    public record State(@Nullable CompoundTag main, @Nullable CompoundTag secondary, ListTag clipboard) {
        public @Nullable CompoundTag content(int side) {
            return side == MAIN ? main : secondary;
        }
    }

    /** 一侧内容拆开后的可改副本。 */
    private static final class Tree {
        private final @Nullable CompoundTag root;
        private final ListTag top;
        private boolean grew;
        private boolean changed;

        Tree(@Nullable CompoundTag content) {
            root = content == null ? null : content.copy();
            top = IotaTree.items(root);
        }

        ListTag list(int[] path) {
            var list = top;
            for (var index : path) {
                if (index < 0 || index >= list.size() || !IotaTree.isList(list.getCompound(index)))
                    throw new IllegalArgumentException("no list at " + Arrays.toString(path));
                var child = list.getCompound(index);
                // 空列表读出的是游离的新标签，要挂回去
                var items = IotaTree.listItems(child);
                child.put("hexcasting:data", items);
                list = items;
            }
            return list;
        }

        ListTag take(Span span) {
            var list = list(span.parent());
            if (span.from() < 0 || span.count() < 1 || span.count() > list.size() - span.from())
                throw new IllegalArgumentException("no items at " + span.from() + "+" + span.count());
            var taken = new ListTag();
            for (var i = 0; i < span.count(); i++) taken.add(list.getCompound(span.from() + i).copy());
            return taken;
        }

        void remove(Span span) {
            var list = list(span.parent());
            for (var i = 0; i < span.count(); i++) list.remove(span.from());
            changed = true;
        }

        void insert(int[] parent, int index, ListTag items) {
            var list = list(parent);
            if (index < 0 || index > list.size()) throw new IllegalArgumentException("no spot " + index);
            for (var i = 0; i < items.size(); i++) list.add(index + i, items.getCompound(i).copy());
            grew = true;
            changed = true;
        }

        void replace(Span span, CompoundTag item) {
            take(span);
            var list = list(span.parent());
            for (var i = 1; i < span.count(); i++) list.remove(span.from());
            list.set(span.from(), item.copy());
            changed = true;
        }

        @Nullable CompoundTag result(@Nullable CompoundTag before) {
            if (!changed) return before;
            if (IotaTree.isList(root)) {
                root.put("hexcasting:data", top);
                return root;
            }
            if (top.isEmpty()) return null;
            // 原本只存一项时，没有添东西就仍不套列表
            if (!grew && top.size() == 1) return top.getCompound(0);
            return IotaTree.listIota(top);
        }
    }

    /** 同一侧搬动时，落点在搬走之后的下标；落在被搬的内容里面时抛 IllegalArgumentException。 */
    public static Spot settled(Span source, Spot target) {
        if (source.side() != target.side()) return target;
        var depth = source.parent().length;
        if (target.parent().length < depth
                || !Arrays.equals(source.parent(), Arrays.copyOf(target.parent(), depth))) return target;
        var end = source.from() + source.count();
        if (target.parent().length == depth) {
            var index = target.index() >= end ? target.index() - source.count() : Math.min(target.index(), source.from());
            return new Spot(target.side(), target.parent(), index);
        }
        var step = target.parent()[depth];
        if (step >= source.from() && step < end) throw new IllegalArgumentException("into itself");
        if (step < source.from()) return target;
        var parent = target.parent().clone();
        parent[depth] = step - source.count();
        return new Spot(target.side(), parent, target.index());
    }

    /** 位置不存在时抛 IllegalArgumentException。 */
    public static State apply(State state, Op op) {
        var trees = new Tree[] {new Tree(state.main()), new Tree(state.secondary())};
        var clipboard = state.clipboard();
        var source = op.source();
        var target = op.target();
        switch (op.kind()) {
            case INSERT -> {
                var items = new ListTag();
                items.add(require(op.pattern()));
                trees[side(require(target).side())].insert(target.parent(), target.index(), items);
            }
            case REPLACE -> trees[side(require(source).side())].replace(source, require(op.pattern()));
            case REMOVE -> {
                var tree = trees[side(require(source).side())];
                tree.take(source);
                tree.remove(source);
            }
            case MOVE -> {
                var from = trees[side(require(source).side())];
                var items = from.take(source);
                var spot = settled(source, require(target));
                from.remove(source);
                trees[side(spot.side())].insert(spot.parent(), spot.index(), items);
            }
            case DUPLICATE -> {
                var items = trees[side(require(source).side())].take(source);
                trees[side(require(target).side())].insert(target.parent(), target.index(), items);
            }
            case COPY -> clipboard = trees[side(require(source).side())].take(source);
            case CUT -> {
                var tree = trees[side(require(source).side())];
                clipboard = tree.take(source);
                tree.remove(source);
            }
            case PASTE -> {
                if (clipboard.isEmpty()) throw new IllegalArgumentException("nothing copied");
                if (source != null) {
                    // 给了选区就是换掉它
                    var tree = trees[side(source.side())];
                    tree.take(source);
                    tree.remove(source);
                    tree.insert(source.parent(), source.from(), clipboard);
                } else {
                    trees[side(require(target).side())].insert(target.parent(), target.index(), clipboard);
                }
            }
        }
        return new State(trees[MAIN].result(state.main()), trees[SECONDARY].result(state.secondary()), clipboard);
    }

    private static int side(int side) {
        if (side != MAIN && side != SECONDARY) throw new IllegalArgumentException("side " + side);
        return side;
    }

    private static <T> T require(@Nullable T value) {
        if (value == null) throw new IllegalArgumentException("incomplete edit");
        return value;
    }

    private Edits() {}
}

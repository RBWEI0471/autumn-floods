package com.yhy.autumnfloods.editor;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.jetbrains.annotations.Nullable;

/**
 * 服务端发给编辑器的现状。sequence 是它回应的客户端操作序号；
 * codes 是两侧内容里各图案的 HexParse 代码，按角度串索引。
 */
public record EditorView(boolean open, int sequence, int revision, Target main, Target secondary, ListTag clipboard,
        CompoundTag codes, boolean canUndo, boolean canRedo, String message) {
    /** slot 为 -1 表示这一侧没有目标物品。法术书给出当前页和最大页，其他物品 pages 为 -1。 */
    public record Target(int slot, boolean writable, int page, int pages, @Nullable CompoundTag content) {}

    public Target target(int side) {
        return side == Edits.MAIN ? main : secondary;
    }

}

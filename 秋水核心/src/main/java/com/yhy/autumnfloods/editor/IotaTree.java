package com.yhy.autumnfloods.editor;

import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * 直接看和改 iota 的存储标签，两端共用。
 * 不经反序列化，是因为卸载中的实体等 iota 反序列化后会丢内容。
 */
public final class IotaTree {
    private static final String LIST = "hexcasting:list";
    private static final String PATTERN = "hexcasting:pattern";

    private IotaTree() {}

    public static boolean isList(@Nullable Tag tag) {
        return tag instanceof CompoundTag compound && LIST.equals(compound.getString(HexIotaTypes.KEY_TYPE));
    }

    public static @Nullable HexPattern pattern(CompoundTag tag) {
        if (!PATTERN.equals(tag.getString(HexIotaTypes.KEY_TYPE))) return null;
        return HexPattern.fromNBT(tag.getCompound(HexIotaTypes.KEY_DATA));
    }

    public static CompoundTag patternIota(HexPattern pattern) {
        var tag = new CompoundTag();
        tag.putString(HexIotaTypes.KEY_TYPE, PATTERN);
        tag.put(HexIotaTypes.KEY_DATA, pattern.serializeToNBT());
        return tag;
    }

    public static CompoundTag listIota(ListTag items) {
        var tag = new CompoundTag();
        tag.putString(HexIotaTypes.KEY_TYPE, LIST);
        tag.put(HexIotaTypes.KEY_DATA, items);
        return tag;
    }

    public static ListTag listItems(CompoundTag list) {
        return list.getList(HexIotaTypes.KEY_DATA, Tag.TAG_COMPOUND);
    }

    /** 顶层各项；内容本身不是列表时按只有它一项看待。 */
    public static ListTag items(@Nullable CompoundTag root) {
        if (isList(root)) return listItems(root);
        var single = new ListTag();
        if (root != null) single.add(root);
        return single;
    }
}

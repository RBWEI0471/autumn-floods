package com.yhy.autumnfloods.editor;

import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName;
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** 沿用咒法学写入时对他人真名的限制：不能借编辑器把别人的实体 iota 抄进或搬进物品。 */
final class TrueNames {
    private TrueNames() {}

    /** 整体改写时：新内容里带他人真名的项是否比原来多出了什么。 */
    static boolean adds(ServerPlayer player, @Nullable CompoundTag before, @Nullable CompoundTag after) {
        var allowed = new ArrayList<CompoundTag>();
        if (before != null) named(player, before, allowed);
        var found = new ArrayList<CompoundTag>();
        if (after != null) named(player, after, found);
        for (var item : found)
            if (!allowed.remove(item)) return true;
        return false;
    }

    private static void named(ServerPlayer player, CompoundTag iota, List<CompoundTag> into) {
        if (IotaTree.isList(iota)) {
            for (var item : IotaTree.listItems(iota)) named(player, (CompoundTag) item, into);
        } else if (others(player, iota)) {
            into.add(iota);
        }
    }

    static boolean othersIn(ServerPlayer player, ListTag items) {
        for (var item : items)
            if (others(player, (CompoundTag) item)) return true;
        return false;
    }

    /**
     * 标签里任何位置有没有指向别的玩家的实体 iota。不在线的玩家反序列化不出实体，
     * 装在字典之类容器里的也一样，按服务器认得的玩家档案认。
     */
    private static boolean names(ServerPlayer player, Tag tag) {
        if (tag instanceof CompoundTag compound) {
            if (compound.getString(HexIotaTypes.KEY_TYPE).equals("hexcasting:entity")) {
                var data = compound.getCompound(HexIotaTypes.KEY_DATA);
                if (data.hasUUID("uuid") && otherPlayer(player, data.getUUID("uuid"))) return true;
            }
            return compound.getAllKeys().stream().anyMatch(key -> names(player, compound.get(key)));
        }
        if (tag instanceof ListTag list) return list.stream().anyMatch(item -> names(player, item));
        // 字典的键是写成文字的 iota 标签
        if (tag instanceof StringTag text && text.getAsString().contains("hexcasting:entity")) {
            try {
                return names(player, TagParser.parseTag(text.getAsString()));
            } catch (CommandSyntaxException notATag) {
                return false;
            }
        }
        return false;
    }

    private static boolean otherPlayer(ServerPlayer player, UUID id) {
        var server = player.getServer();
        return !id.equals(player.getUUID()) && (server.getPlayerList().getPlayer(id) != null
                || server.getProfileCache() != null && server.getProfileCache().get(id).isPresent());
    }

    private static boolean others(ServerPlayer player, CompoundTag iota) {
        if (IotaTree.isList(iota)) return othersIn(player, IotaTree.listItems(iota));
        if (names(player, iota)) return true;
        // 其余含实体引用的类型交给咒法学自己的判定
        try {
            return MishapOthersName.getTrueNameFromDatum(StoredIota.of(iota, player.serverLevel()), player) != null;
        } catch (IllegalArgumentException unknown) {
            return false;
        }
    }
}

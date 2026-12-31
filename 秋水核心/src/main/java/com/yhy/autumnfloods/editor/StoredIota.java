package com.yhy.autumnfloods.editor;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes;
import java.util.ArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/** 按存储标签原样写回的 iota：反序列化再存会走样的（卸载中的实体等）用它顶替。 */
final class StoredIota extends Iota {
    private final int size;
    private final int depth;

    private StoredIota(IotaType<?> type, Tag data, Iota read) {
        super(type, data);
        this.size = read.size();
        this.depth = read.depth();
    }

    /** 类型认不出时抛 IllegalArgumentException。 */
    static Iota of(CompoundTag tag, ServerLevel level) {
        var type = IotaType.getTypeFromTag(tag);
        var data = tag.get(HexIotaTypes.KEY_DATA);
        if (type == null || data == null) throw new IllegalArgumentException("unknown iota " + tag);
        if (IotaTree.isList(tag)) {
            var items = new ArrayList<Iota>();
            for (var item : IotaTree.listItems(tag)) items.add(of((CompoundTag) item, level));
            return new ListIota(items);
        }
        var read = IotaType.deserialize(tag, level);
        return IotaType.serialize(read).equals(tag) ? read : new StoredIota(type, data.copy(), read);
    }

    @Override
    public Tag serialize() {
        return ((Tag) payload).copy();
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public int depth() {
        return depth;
    }

    @Override
    public boolean isTruthy() {
        return true;
    }

    @Override
    protected boolean toleratesOther(Iota that) {
        return false;
    }
}

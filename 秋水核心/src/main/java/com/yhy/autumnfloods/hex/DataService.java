package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import ram.talia.moreiotas.api.casting.iota.StringIota;

/** NBT 与「键值」iota 的通用转换，以及键值的「包含」匹配。 */
public final class DataService {
    public static final DataService INSTANCE = new DataService();

    private DataService() {}

    /** 复合标签 → 键值，列表和数组 → 列表，各类数字 → 数，其余按字符串。 */
    public Iota fromNbt(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            var dictionary = new DictionaryIota();
            for (var key : compound.getAllKeys()) dictionary.put(StringIota.makeUnchecked(key), fromNbt(compound.get(key)));
            return dictionary;
        }
        if (tag instanceof CollectionTag<?> collection) {
            List<Iota> items = new ArrayList<>(collection.size());
            for (Tag item : collection) items.add(fromNbt(item));
            return new ListIota(items);
        }
        if (tag instanceof NumericTag number) return new DoubleIota(number.getAsDouble());
        return StringIota.makeUnchecked(tag.getAsString());
    }

    /** 整个物品：{id, Count, tag}，无附加数据时没有 tag 键。 */
    public Iota item(ItemStack stack) {
        return item(stack.getItem(), stack.getCount(), stack.getTag());
    }

    /** 数量另给，用于物元这类不以单个堆叠保存的物品。 */
    public Iota item(net.minecraft.world.item.Item item, long count, @Nullable CompoundTag tag) {
        var data = new CompoundTag();
        data.putString("id", BuiltInRegistries.ITEM.getKey(item).toString());
        data.putLong("Count", count);
        if (tag != null) data.put("tag", tag);
        return fromNbt(data);
    }

    /** 原版格式 {Name, Properties}。 */
    public Iota blockState(BlockState state) {
        return fromNbt(NbtUtils.writeBlockState(state));
    }

    /**
     * value 是否「包含」condition：键值须含有条件里的全部键且各值递归包含；列表须让条件里每个元素都被某个元素包含；
     * 其余 iota 须相同。
     */
    public boolean contains(Iota value, Iota condition) {
        if (condition instanceof DictionaryIota wanted) {
            if (!(value instanceof DictionaryIota dictionary)) return false;
            for (var pair : wanted.pairs().getList()) {
                var entry = ((ListIota) pair).getList().iterator();
                var key = entry.next();
                var expected = entry.next();
                if (!contains(dictionary.lookup(key), expected)) return false;
            }
            return true;
        }
        if (condition instanceof ListIota wanted) {
            if (!(value instanceof ListIota list)) return false;
            for (Iota expected : wanted.getList()) {
                var found = false;
                for (Iota item : list.getList()) {
                    if (contains(item, expected)) {
                        found = true;
                        break;
                    }
                }
                if (!found) return false;
            }
            return true;
        }
        return Iota.tolerates(condition, value);
    }
}

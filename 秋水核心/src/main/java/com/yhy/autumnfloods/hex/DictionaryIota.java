package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.utils.HexUtils;
import at.petrak.hexcasting.common.lib.HexRegistries;
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraftforge.registries.RegisterEvent;

public final class DictionaryIota extends Iota {
    private static final TagKey<IotaType<?>> KEY_BLACKLIST = TagKey.create(
        HexRegistries.IOTA_TYPE, new ResourceLocation("hexthings", "dict_key_blacklist"));
    private static final IotaType<DictionaryIota> TYPE = new IotaType<>() {
        @Override
        public DictionaryIota deserialize(Tag tag, ServerLevel level) {
            var dictionary = new DictionaryIota();
            var data = (CompoundTag) tag;
            for (int index = 0; index < data.size(); index++) {
                var entry = data.getCompound(Integer.toString(index));
                String keyText = entry.getString("key");
                var keyTag = parseKey(keyText);
                var keyType = IotaType.getTypeFromTag(keyTag);
                if (keyType == null || isForbidden(keyType)) {
                    continue;
                }
                var key = IotaType.deserialize(keyTag, level);
                var value = IotaType.deserialize(entry.getCompound("value"), level);
                if (key != null && !(key instanceof NullIota && keyType != HexIotaTypes.NULL)
                    && value != null && !(value instanceof NullIota)) {
                    dictionary.entries.put(keyText, new Entry(key, value));
                }
            }
            return dictionary;
        }

        @Override
        public Component display(Tag tag) {
            var data = (CompoundTag) tag;
            MutableComponent text = Component.literal("{");
            for (int index = 0; index < data.size(); index++) {
                if (index > 0) {
                    text.append(", ");
                }
                var entry = data.getCompound(Integer.toString(index));
                text.append(IotaType.getDisplay(parseKey(entry.getString("key"))));
                text.append(" : ");
                text.append(IotaType.getDisplay(entry.getCompound("value")));
            }
            return text.append("}");
        }

        @Override
        public int color() {
            return 1824463;
        }
    };

    private record Entry(Iota key, Iota value) {}

    private final Map<String, Entry> entries;

    public DictionaryIota() {
        this(new HashMap<>());
    }

    private DictionaryIota(Map<String, Entry> entries) {
        super(TYPE, entries);
        this.entries = entries;
    }

    public static void register(RegisterEvent event) {
        // 旧存档和物品仍以该 ID 序列化字典。
        event.register(HexRegistries.IOTA_TYPE, new ResourceLocation("hexthings", "dict"), () -> TYPE);
    }

    public static boolean isForbiddenKey(Iota key) {
        return isForbidden(key.getType());
    }

    private static boolean isForbidden(IotaType<?> type) {
        // 这两类始终禁用；数据标签只添加额外的禁止键。
        if (type == HexIotaTypes.GARBAGE || type == HexIotaTypes.CONTINUATION) {
            return true;
        }
        var id = HexIotaTypes.REGISTRY.getKey(type);
        return id != null && HexUtils.isOfTag(HexIotaTypes.REGISTRY, id, KEY_BLACKLIST);
    }

    private static CompoundTag parseKey(String text) {
        try {
            return TagParser.parseTag(text);
        } catch (CommandSyntaxException error) {
            throw new IllegalArgumentException("Invalid dictionary key NBT", error);
        }
    }

    private static String serializeKey(Iota key) {
        return IotaType.serialize(key).toString();
    }

    // 字典可以原地写入，存入时复制它及其列表外层（保留实体等 iota 的原引用），避免自己装进自己。
    private static Iota copyKey(Iota key) {
        if (key instanceof DictionaryIota dictionary) {
            Map<String, Entry> copy = new LinkedHashMap<>();
            dictionary.entries.forEach((text, entry) ->
                    copy.put(text, new Entry(copyKey(entry.key()), copyKey(entry.value()))));
            return new DictionaryIota(copy);
        }
        if (key instanceof ListIota list) {
            List<Iota> items = new ArrayList<>();
            for (Iota item : list.getList()) items.add(copyKey(item));
            return new ListIota(items);
        }
        return key;
    }

    public Iota lookup(Iota key) {
        var entry = entries.get(serializeKey(key));
        return entry == null ? new NullIota() : entry.value();
    }

    public void put(Iota key, Iota value) {
        if (value instanceof NullIota) {
            entries.remove(serializeKey(key));
        } else {
            entries.put(serializeKey(key), new Entry(copyKey(key), copyKey(value)));
        }
    }

    public Iota remove(Iota key) {
        var entry = entries.remove(serializeKey(key));
        return entry == null ? new NullIota() : entry.value();
    }

    public int entryCount() {
        return entries.size();
    }

    public ListIota keys() {
        List<Iota> keys = new ArrayList<>(entries.size());
        entries.values().forEach(entry -> keys.add(copyKey(entry.key())));
        return new ListIota(keys);
    }

    public ListIota values() {
        List<Iota> values = new ArrayList<>(entries.size());
        entries.values().forEach(entry -> values.add(entry.value()));
        return new ListIota(values);
    }

    public ListIota pairs() {
        List<Iota> pairs = new ArrayList<>(entries.size());
        entries.values().forEach(entry -> pairs.add(new ListIota(List.of(copyKey(entry.key()), entry.value()))));
        return new ListIota(pairs);
    }

    @Override
    public boolean isTruthy() {
        return !entries.isEmpty();
    }

    @Override
    protected boolean toleratesOther(Iota other) {
        return this == other;
    }

    @Override
    public Tag serialize() {
        var data = new CompoundTag();
        int index = 0;
        for (var item : entries.entrySet()) {
            var entry = new CompoundTag();
            entry.putString("key", item.getKey());
            entry.put("value", IotaType.serialize(item.getValue().value()));
            data.put(Integer.toString(index++), entry);
        }
        return data;
    }

    @Override
    public Iterable<Iota> subIotas() {
        List<Iota> iotas = new ArrayList<>(size());
        entries.values().forEach(entry -> {
            iotas.add(entry.key());
            iotas.add(entry.value());
        });
        return iotas;
    }

    @Override
    public int size() {
        return 2 * entries.size();
    }
}

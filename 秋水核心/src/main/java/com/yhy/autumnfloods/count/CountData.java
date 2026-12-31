package com.yhy.autumnfloods.count;

import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** 每人每个图案成功运行的次数，存主世界。 */
final class CountData extends SavedData {
    private final Map<UUID, Object2LongOpenHashMap<ResourceLocation>> counts = new HashMap<>();

    static CountData get(MinecraftServer server) {
        CountData data = server.overworld().getDataStorage().computeIfAbsent(CountData::load, CountData::new,
                "autumnfloods_pattern_counts");
        data.server = server;
        return data;
    }

    // 存档时要先并账，并账时首次事件要用服务器。
    private MinecraftServer server;

    private static CountData load(CompoundTag tag) {
        CountData data = new CountData();
        for (String owner : tag.getAllKeys()) {
            CompoundTag entry = tag.getCompound(owner);
            var map = data.of(UUID.fromString(owner));
            for (String id : entry.getAllKeys()) map.put(new ResourceLocation(id), entry.getLong(id));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CountService.INSTANCE.flush(server, this);
        counts.forEach((owner, map) -> {
            CompoundTag entry = new CompoundTag();
            map.object2LongEntrySet().forEach(e -> entry.putLong(e.getKey().toString(), e.getLongValue()));
            tag.put(owner.toString(), entry);
        });
        return tag;
    }

    Object2LongOpenHashMap<ResourceLocation> of(UUID owner) {
        return counts.computeIfAbsent(owner, key -> new Object2LongOpenHashMap<>());
    }
}

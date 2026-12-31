package com.yhy.autumnfloods.observe;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** 永久强加载的归属记录：存在主世界，计数、列出和撤销以它为准。 */
final class ObserveData extends SavedData {
    private static final String NAME = "autumnfloods_observe";
    private final Map<UUID, Map<ResourceLocation, Set<Long>>> owners = new HashMap<>();

    static ObserveData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ObserveData::load, ObserveData::new, NAME);
    }

    boolean add(UUID owner, ResourceLocation dimension, long chunk) {
        if (!owners.computeIfAbsent(owner, key -> new HashMap<>())
                .computeIfAbsent(dimension, key -> new LinkedHashSet<>()).add(chunk)) return false;
        setDirty();
        return true;
    }

    boolean remove(UUID owner, ResourceLocation dimension, long chunk) {
        if (!contains(owner, dimension, chunk)) return false;
        owners.get(owner).get(dimension).remove(chunk);
        setDirty();
        return true;
    }

    boolean contains(UUID owner, ResourceLocation dimension, long chunk) {
        return chunks(owner, dimension).contains(chunk);
    }

    Set<Long> chunks(UUID owner, ResourceLocation dimension) {
        return owners.getOrDefault(owner, Map.of()).getOrDefault(dimension, Set.of());
    }

    void forEach(ResourceLocation dimension, BiConsumer<UUID, Long> action) {
        owners.forEach((owner, dimensions) ->
                dimensions.getOrDefault(dimension, Set.of()).forEach(chunk -> action.accept(owner, chunk)));
    }

    int count(UUID owner) {
        return owners.getOrDefault(owner, Map.of()).values().stream().mapToInt(Set::size).sum();
    }

    private static ObserveData load(CompoundTag tag) {
        var data = new ObserveData();
        for (Tag item : tag.getList("chunks", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) item;
            var chunks = new LinkedHashSet<Long>();
            for (long chunk : entry.getLongArray("positions")) chunks.add(chunk);
            data.owners.computeIfAbsent(entry.getUUID("owner"), key -> new HashMap<>())
                    .put(new ResourceLocation(entry.getString("dimension")), chunks);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        var list = new ListTag();
        owners.forEach((owner, dimensions) -> dimensions.forEach((dimension, chunks) -> {
            if (chunks.isEmpty()) return;
            var entry = new CompoundTag();
            entry.putUUID("owner", owner);
            entry.putString("dimension", dimension.toString());
            entry.put("positions", new LongArrayTag(chunks.stream().mapToLong(Long::longValue).toArray()));
            list.add(entry);
        }));
        tag.put("chunks", list);
        return tag;
    }
}

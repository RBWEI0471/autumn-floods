package com.yhy.autumnfloods.spawnban;

import dev.latvian.mods.kubejs.core.MinecraftServerKJS;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.registries.ForgeRegistries;

/** 按键禁止某类实体新生成。 */
public final class SpawnBanService {
    public static final SpawnBanService INSTANCE = new SpawnBanService();
    private static final String KEYED = "autumnfloods:spawn_bans";

    private SpawnBanService() {}

    public boolean ban(MinecraftServer server, String key, String type) {
        String id = require(key, type);
        var list = list(server, key);
        if (list.contains(id)) return false;
        list.add(id);
        save(server, key, list);
        return true;
    }

    public boolean unban(MinecraftServer server, String key, String type) {
        String id = require(key, type);
        var list = list(server, key);
        if (!list.remove(id)) return false;
        save(server, key, list);
        return true;
    }

    /** 撤销 key 的全部禁令，返回撤销数量。 */
    public int clear(MinecraftServer server, String key) {
        int count = list(server, key).size();
        if (count > 0) save(server, key, List.of());
        return count;
    }

    /** key 当前禁止的实体类型。 */
    public List<String> list(MinecraftServer server, String key) {
        requireKey(key);
        var saved = data(server).getCompound(KEYED).getList(key, Tag.TAG_STRING);
        var result = new ArrayList<String>();
        for (int i = 0; i < saved.size(); i++) result.add(saved.getString(i));
        return result;
    }

    /** 任一键禁止该类实体时为真。 */
    public boolean isBanned(MinecraftServer server, String type) {
        var keyed = data(server).getCompound(KEYED);
        for (String key : keyed.getAllKeys())
            if (contains(keyed.getList(key, Tag.TAG_STRING), type)) return true;
        return false;
    }

    private static boolean contains(ListTag list, String id) {
        for (int i = 0; i < list.size(); i++)
            if (id.equals(list.getString(i))) return true;
        return false;
    }

    private static CompoundTag data(MinecraftServer server) {
        return ((MinecraftServerKJS) server).kjs$getPersistentData();
    }

    private static void save(MinecraftServer server, String key, List<String> ids) {
        var keyed = data(server).getCompound(KEYED);
        if (ids.isEmpty()) keyed.remove(key);
        else {
            var list = new ListTag();
            ids.forEach(id -> list.add(StringTag.valueOf(id)));
            keyed.put(key, list);
        }
        data(server).put(KEYED, keyed);
    }

    private static void requireKey(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("禁生需要非空的键");
    }

    private static String require(String key, String type) {
        requireKey(key);
        var id = type == null ? null : ResourceLocation.tryParse(type);
        if (id == null || id.toString().equals("minecraft:player") || !ForgeRegistries.ENTITY_TYPES.containsKey(id))
            throw new IllegalArgumentException("不是可禁止生成的实体类型：" + type);
        return id.toString();
    }
}

package com.yhy.autumnfloods.editor.client;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.fml.loading.FMLPaths;

/** 收录的图案 ID。单人记在存档里，联机记在客户端并按服务器分开。 */
final class Collected {
    private static final Gson GSON = new Gson();
    private static final String NAME = "autumnfloods-collected.json";
    private static Map<String, List<String>> all;
    private static Object session;
    private static Path file;

    private Collected() {}

    static List<String> list() {
        var minecraft = Minecraft.getInstance();
        var local = minecraft.getSingleplayerServer();
        // 删档后新建的同名世界路径相同，按服务端实例判断要不要重读
        var current = local != null ? local : minecraft.getConnection();
        if (all == null || current != session) {
            session = current;
            file = local != null
                    ? local.getWorldPath(LevelResource.ROOT).resolve(NAME)
                    : FMLPaths.CONFIGDIR.get().resolve(NAME);
            load();
        }
        var key = local != null ? "world"
                : "server:" + (minecraft.getCurrentServer() == null ? "" : minecraft.getCurrentServer().ip);
        return all.computeIfAbsent(key, unused -> new ArrayList<>());
    }

    static void add(String id) {
        var list = list();
        if (list.contains(id)) return;
        list.add(id);
        save();
    }

    static void remove(String id) {
        if (list().remove(id)) save();
    }

    private static void load() {
        all = new HashMap<>();
        if (!Files.exists(file)) return;
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Map<String, List<String>> read =
                    GSON.fromJson(reader, new TypeToken<Map<String, List<String>>>() {}.getType());
            if (read != null) all.putAll(read);
        } catch (IOException | JsonParseException exception) {
            LogUtils.getLogger().warn("读不了收录的图案", exception);
        }
    }

    private static void save() {
        try (var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(all, writer);
        } catch (IOException exception) {
            LogUtils.getLogger().warn("存不了收录的图案", exception);
        }
    }
}

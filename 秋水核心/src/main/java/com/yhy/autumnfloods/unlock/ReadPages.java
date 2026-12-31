package com.yhy.autumnfloods.unlock;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import com.yhy.autumnfloods.patternsearch.Manuals;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.fml.loading.FMLPaths;
import vazkii.patchouli.client.book.BookEntry;

/** 秋水手册各章上次读到几页，多出页就算没读。单人记在存档里，联机记在客户端并按服务器分开。 */
public final class ReadPages {
    private static final Gson GSON = new Gson();
    private static final String NAME = "autumnfloods-read.json";
    private static Map<String, Map<String, Integer>> all;
    private static Object session;
    private static Path file;

    private ReadPages() {}

    public static boolean tracks(BookEntry entry) {
        return entry.getBook().id.equals(Manuals.AUTUMN);
    }

    public static boolean unread(BookEntry entry) {
        return !entry.isLocked() && entry.getPages().size() > seen().getOrDefault(entry.getId().toString(), 0);
    }

    public static void see(BookEntry entry) {
        if (!tracks(entry) || !unread(entry)) return;
        seen().put(entry.getId().toString(), entry.getPages().size());
        save();
        entry.markReadStateDirty();
    }

    private static Map<String, Integer> seen() {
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
        return all.computeIfAbsent(key, unused -> new HashMap<>());
    }

    private static void load() {
        all = new HashMap<>();
        if (!Files.exists(file)) return;
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Map<String, Map<String, Integer>> read =
                    GSON.fromJson(reader, new TypeToken<Map<String, Map<String, Integer>>>() {}.getType());
            if (read != null) all.putAll(read);
        } catch (IOException | JsonParseException exception) {
            LogUtils.getLogger().warn("读不了手册阅读记录", exception);
        }
    }

    private static void save() {
        try (var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(all, writer);
        } catch (IOException exception) {
            LogUtils.getLogger().warn("存不了手册阅读记录", exception);
        }
    }
}

package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.xplat.IXplatAbstractions;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * 帕秋莉的手册内容只在客户端装载，服务端直接读秋水手册的条目文件。
 * 附属章节由客户端另行收录，不在这些文件里。
 */
final class ManualUnlocks {
    private ManualUnlocks() {}

    private static final String ENTRIES = "patchouli_books/autumn_floods/en_us/entries";

    /** 图案页里的图案；player 为 null 时不看解锁状态，给出手册收录的全部。 */
    static List<String> patterns(ServerPlayer player) {
        return patterns(player, name -> true);
    }

    /** 只看 wanted 认可的章节（条目路径，如 patterns/stack/math）。 */
    static List<String> patterns(ServerPlayer player, Predicate<String> wanted) {
        var found = new LinkedHashSet<String>();
        entries(wanted, (name, entry) -> {
            if (player != null && !unlocked(player, entry)) return;
            for (JsonElement element : GsonHelper.getAsJsonArray(entry, "pages")) {
                if (!element.isJsonObject()) continue;
                var page = element.getAsJsonObject();
                var type = ResourceLocation.tryParse(GsonHelper.getAsString(page, "type", ""));
                if (type == null || !type.getPath().equals("pattern") && !type.getPath().equals("manual_pattern"))
                    continue;
                // 同 patternsearch/Manuals：内省、反思等手写页没有 op_id，用 anchor 对应
                var id = ResourceLocation.tryParse(
                        GsonHelper.getAsString(page, "op_id", GsonHelper.getAsString(page, "anchor", "")));
                if (id != null && registered(id) && (player == null || unlocked(player, page)))
                    found.add(id.toString());
            }
        });
        return new ArrayList<>(found);
    }

    /**
     * 该玩家还锁着的章节（条目 ID，与客户端帕秋莉的条目 ID 一致）。
     * 进度不存在的条目永远解不开（用来藏分类的占位页），不算。
     */
    static List<String> lockedChapters(ServerPlayer player) {
        var found = new ArrayList<String>();
        entries(name -> true, (name, entry) -> {
            var id = GsonHelper.getAsString(entry, "advancement", "");
            if (!id.isEmpty() && player.server.getAdvancements().getAdvancement(new ResourceLocation(id)) != null
                    && !unlocked(player, entry)) found.add("patchouli:" + name);
        });
        return found;
    }

    private static void entries(Predicate<String> wanted, BiConsumer<String, JsonObject> action) {
        var root = FMLPaths.GAMEDIR.get().resolve(ENTRIES);
        try (var files = Files.walk(root)) {
            files.filter(file -> file.toString().endsWith(".json")).sorted().forEach(file -> {
                var name = root.relativize(file).toString().replace('\\', '/');
                var chapter = name.substring(0, name.length() - 5);
                if (wanted.test(chapter)) action.accept(chapter, read(file));
            });
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static JsonObject read(Path file) {
        try (var reader = Files.newBufferedReader(file)) {
            return GsonHelper.parse(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static boolean registered(ResourceLocation id) {
        return IXplatAbstractions.INSTANCE.getActionRegistry().containsKey(id)
                || IXplatAbstractions.INSTANCE.getSpecialHandlerRegistry().containsKey(id);
    }

    /** 条目和页都按 advancement 字段解锁，没写就是开放的。 */
    private static boolean unlocked(ServerPlayer player, JsonObject json) {
        var id = GsonHelper.getAsString(json, "advancement", "");
        if (id.isEmpty()) return true;
        var advancement = player.server.getAdvancements().getAdvancement(new ResourceLocation(id));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
}

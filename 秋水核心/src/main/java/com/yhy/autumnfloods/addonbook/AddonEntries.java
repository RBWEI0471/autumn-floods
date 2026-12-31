package com.yhy.autumnfloods.addonbook;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.yhy.autumnfloods.patternsearch.Manuals;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;
import vazkii.patchouli.client.book.BookCategory;
import vazkii.patchouli.client.book.BookContentResourceListenerLoader;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.ClientBookRegistry;
import vazkii.patchouli.client.book.template.BookTemplate;
import vazkii.patchouli.common.book.Book;
import vazkii.patchouli.common.book.BookRegistry;

/** 秋水手册加载时，把另装附属写给咒法学手册的条目读一份挂到附属章节下，仅客户端。 */
public final class AddonEntries {
    /** 章节本身是手册数据：patchouli_books/autumn_floods/en_us/categories/addons.json。 */
    private static final ResourceLocation CHAPTER = new ResourceLocation(AddonRules.OWN, "addons");
    private static final boolean HIDE_EMPTY_CHAPTER = true;

    private AddonEntries() {}

    public static void collect(Book book, Map<ResourceLocation, BookCategory> categories,
            Map<ResourceLocation, BookEntry> entries, Map<ResourceLocation, Supplier<BookTemplate>> templates) {
        if (!categories.containsKey(CHAPTER)) return;
        var hex = BookRegistry.INSTANCE.books.get(Manuals.BASE);
        var mods = new TreeMap<String, IModInfo>();
        var found = new TreeMap<String, Map<ResourceLocation, JsonObject>>();
        if (hex != null) {
            var ids = new ArrayList<ResourceLocation>();
            BookContentResourceListenerLoader.INSTANCE.findFiles(hex, "entries", ids);
            ids.sort(null);
            for (var id : ids) {
                var owner = owner(id);
                if (owner == null) continue;
                mods.put(owner.getModId(), owner);
                found.computeIfAbsent(owner.getModId(), key -> new LinkedHashMap<>())
                        .put(id, load(hex, "entries", id).deepCopy());
            }
        }
        if (found.isEmpty()) {
            if (HIDE_EMPTY_CHAPTER) categories.remove(CHAPTER);
            return;
        }
        addTemplates(hex, templates);
        var collected = found.values().stream().flatMap(group -> group.keySet().stream()).toList();
        var order = 0;
        for (var group : found.entrySet()) {
            var categoryId = new ResourceLocation(AddonRules.OWN, "addons/" + group.getKey());
            var category = new JsonObject();
            category.addProperty("name", mods.get(group.getKey()).getDisplayName());
            category.addProperty("icon", GsonHelper.getAsString(group.getValue().values().iterator().next(), "icon"));
            category.addProperty("description", "");
            category.addProperty("parent", CHAPTER.toString());
            category.addProperty("sortnum", order++);
            category.addProperty("secret", true);
            categories.put(categoryId, new BookCategory(category, categoryId, book));
            for (var source : group.getValue().entrySet()) {
                var json = source.getValue();
                json.addProperty("category", categoryId.toString());
                // 太一篇过关前手册只显示进度的序章
                json.addProperty("advancement", "hexcasting:root");
                json.addProperty("secret", true);
                keepCollectedRelations(json, collected);
                var entry = new BookEntry(json, source.getKey(), book, null);
                if (!entry.canAdd()) continue;
                entry.initCategory(source.getKey(), categories::get);
                entries.put(source.getKey(), entry);
            }
        }
    }

    private static IModInfo owner(ResourceLocation id) {
        var files = new ArrayList<List<String>>();
        var infos = new LinkedHashMap<String, IModInfo>();
        for (var file : ModList.get().getModFiles()) {
            var path = file.getFile().findResource("assets", id.getNamespace(), "patchouli_books",
                    Manuals.BASE.getPath(), "en_us", "entries", id.getPath() + ".json");
            if (!Files.exists(path)) continue;
            files.add(file.getMods().stream().map(IModInfo::getModId).toList());
            file.getMods().forEach(mod -> infos.put(mod.getModId(), mod));
        }
        var owner = AddonRules.owner(files);
        return owner == null ? null : infos.get(owner);
    }

    // 语言回退照帕秋莉：当前语言没有就用 en_us。
    private static JsonObject load(Book hex, String folder, ResourceLocation id) {
        var loader = BookContentResourceListenerLoader.INSTANCE;
        var prefix = "patchouli_books/" + hex.id.getPath() + "/";
        var suffix = "/" + folder + "/" + id.getPath() + ".json";
        var result = loader.loadJson(hex, new ResourceLocation(id.getNamespace(),
                prefix + ClientBookRegistry.INSTANCE.currentLang + suffix));
        if (result == null)
            result = loader.loadJson(hex, new ResourceLocation(id.getNamespace(), prefix + "en_us" + suffix));
        return result.json().getAsJsonObject();
    }

    /** 咒法学手册的页型在秋水手册里补上同名模板；秋水有自己那一版的用秋水的。 */
    private static void addTemplates(Book hex, Map<ResourceLocation, Supplier<BookTemplate>> templates) {
        var ids = new ArrayList<ResourceLocation>();
        BookContentResourceListenerLoader.INSTANCE.findFiles(hex, "templates", ids);
        for (var id : ids) {
            var own = templates.get(new ResourceLocation(AddonRules.OWN, id.getPath()));
            if (own != null) {
                templates.put(id, own);
                continue;
            }
            var json = load(hex, "templates", id);
            templates.put(id, () -> ClientBookRegistry.INSTANCE.gson.fromJson(json, BookTemplate.class));
        }
    }

    // 关联页指向没收录的条目时，帕秋莉会让整本手册构建失败。
    private static void keepCollectedRelations(JsonObject entry, List<ResourceLocation> collected) {
        for (var element : GsonHelper.getAsJsonArray(entry, "pages")) {
            if (!element.isJsonObject()) continue;
            var page = element.getAsJsonObject();
            var type = GsonHelper.getAsString(page, "type", "");
            if (!type.equals("relations") && !type.equals("patchouli:relations")) continue;
            var kept = new JsonArray();
            for (var target : GsonHelper.getAsJsonArray(page, "entries"))
                if (collected.contains(new ResourceLocation(target.getAsString()))) kept.add(target);
            page.add("entries", kept);
        }
    }

    /** 收录条目：秋水手册里不属于秋水自己命名空间的条目。 */
    public static boolean isCollected(BookEntry entry) {
        return entry.getBook().id.equals(Manuals.AUTUMN) && !entry.getId().getNamespace().equals(AddonRules.OWN);
    }
}

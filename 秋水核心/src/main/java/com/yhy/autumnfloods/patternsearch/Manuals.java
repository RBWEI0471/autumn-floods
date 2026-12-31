package com.yhy.autumnfloods.patternsearch;

import com.yhy.autumnfloods.addonbook.AddonEntries;
import com.yhy.autumnfloods.mixin.unlock.BookEntryAccess;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.BookPage;
import vazkii.patchouli.common.book.Book;
import vazkii.patchouli.common.book.BookRegistry;

/** 两本手册里的图案页：秋水自己写的页优先，其次收录的附属页，原版咒法手册兜底。 */
public final class Manuals {
    public static final ResourceLocation AUTUMN = new ResourceLocation("patchouli", "autumn_floods");
    public static final ResourceLocation BASE = new ResourceLocation("hexcasting", "thehexbook");

    /** 一页图案说明；text 可能是翻译键。 */
    public record Page(Book book, BookEntry entry, int index, String input, String output, String text) {}

    /** 缓存不看解锁状态：进度变化不重建缓存，页码和是否解锁都在查询时现算。 */
    private record Cached(Book book, BookEntry entry, BookPage page) {}

    private static Map<String, List<Cached>> autumn;
    private static Map<String, List<Cached>> addon;
    private static Map<String, List<Cached>> base;

    private Manuals() {}

    static void invalidate() {
        autumn = null;
        addon = null;
        base = null;
    }

    /** 秋水手册写了的图案只给已解锁的页，一页都没解锁时给空表，不转去别的手册。 */
    static List<Page> pages(String id) {
        load();
        var own = autumn.get(id);
        if (own != null) return visible(own);
        var collected = addon.get(id);
        return visible(collected != null ? collected : base.getOrDefault(id, List.of()));
    }

    /** 只有秋水手册自己写的图案受解锁限制，写它的页全锁着才算锁定。 */
    static boolean locked(String id) {
        load();
        var own = autumn.get(id);
        return own != null && visible(own).isEmpty();
    }

    private static List<Page> visible(List<Cached> cached) {
        var result = new ArrayList<Page>();
        for (var found : cached) {
            if (found.entry().isLocked()) continue;
            var index = found.entry().getPages().indexOf(found.page());
            if (index < 0) continue;
            var json = found.page().sourceObject;
            result.add(new Page(found.book(), found.entry(), index, GsonHelper.getAsString(json, "input", ""),
                    GsonHelper.getAsString(json, "output", ""), GsonHelper.getAsString(json, "text", "")));
        }
        return result;
    }

    private static void load() {
        if (autumn != null) return;
        autumn = read(AUTUMN, entry -> !AddonEntries.isCollected(entry));
        addon = read(AUTUMN, AddonEntries::isCollected);
        base = read(BASE, entry -> true);
    }

    /** 这一页讲的图案 ID；不是图案页时为 null。 */
    public static @Nullable String patternId(BookPage page) {
        var json = page.sourceObject;
        if (json == null) return null;
        var type = ResourceLocation.tryParse(GsonHelper.getAsString(json, "type", ""));
        if (type == null || !type.getPath().equals("pattern") && !type.getPath().equals("manual_pattern"))
            return null;
        // 内省、反思等手写页没有 op_id，用 anchor 对应
        var pattern = GsonHelper.getAsString(json, "op_id", GsonHelper.getAsString(json, "anchor", ""));
        return pattern.isEmpty() ? null : pattern;
    }

    private static Map<String, List<Cached>> read(ResourceLocation id, Predicate<BookEntry> wanted) {
        var result = new HashMap<String, List<Cached>>();
        var book = BookRegistry.INSTANCE.books.get(id);
        if (book == null) return result;
        for (var entry : book.getContents().entries.values()) {
            if (!wanted.test(entry)) continue;
            for (var page : ((BookEntryAccess) (Object) entry).autumnfloods$allPages()) {
                var pattern = patternId(page);
                if (pattern == null) continue;
                result.computeIfAbsent(pattern, key -> new ArrayList<>()).add(new Cached(book, entry, page));
            }
        }
        return result;
    }
}

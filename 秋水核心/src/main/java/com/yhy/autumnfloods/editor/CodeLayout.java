package com.yhy.autumnfloods.editor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 记在核心物品上的代码文字（法术书按页分别记）。它只是排版：重新打开时须解析出与现有内容一致的结果才采用，
 * 施法和物品原有行为都不读它。「保留#n」记号只记指向内容里哪一项的指纹，不另存 iota。
 */
final class CodeLayout {
    private static final String KEY = "autumnfloods:code";
    private static final String TEXT = "text";
    private static final String KEPT = "kept";
    /** 单页和整件物品记下的文字上限（UTF-8 字节），免得物品数据过大。 */
    private static final int PAGE = 32000;
    private static final int TOTAL = 96000;

    record Stored(String text, CompoundTag kept) {}

    private CodeLayout() {}

    /** 可堆叠的物品（石板）不记，免得同样内容堆不到一起。 */
    private static boolean keeps(ItemStack stack) {
        return stack.getMaxStackSize() == 1;
    }

    static @Nullable Stored load(ItemStack stack, int page) {
        var all = stack.getTagElement(KEY);
        if (all == null || !all.contains(Integer.toString(page))) return null;
        var entry = all.getCompound(Integer.toString(page));
        return new Stored(entry.getString(TEXT), entry.getCompound(KEPT));
    }

    /** 记下这一页的文字；太长记不下时清掉这一页的旧记录并返回 false。 */
    static boolean save(ItemStack stack, int page, String text, Map<String, CompoundTag> kept) {
        if (!keeps(stack)) return true;
        var name = Integer.toString(page);
        var all = stack.getTagElement(KEY);
        var next = all == null ? new CompoundTag() : all.copy();
        next.remove(name);
        var fits = true;
        if (!text.isBlank()) {
            var size = bytes(text);
            var total = size;
            for (var other : next.getAllKeys()) total += bytes(next.getCompound(other).getString(TEXT));
            if (size > PAGE || total > TOTAL) {
                fits = false;
            } else {
                var entry = new CompoundTag();
                entry.putString(TEXT, text);
                var marks = new CompoundTag();
                kept.forEach((token, tag) -> {
                    if (text.contains(token)) marks.putString(token, print(tag));
                });
                if (!marks.isEmpty()) entry.put(KEPT, marks);
                next.put(name, entry);
            }
        }
        if (next.isEmpty()) stack.removeTagKey(KEY);
        else stack.addTagElement(KEY, next);
        return fits;
    }

    /** 按指纹在现有内容里找回各记号指的标签；找不到的记号不给。 */
    static Map<String, CompoundTag> resolve(CompoundTag marks, @Nullable CompoundTag content) {
        var leaves = new HashMap<String, CompoundTag>();
        if (content != null && !marks.isEmpty()) collect(content, leaves);
        var result = new LinkedHashMap<String, CompoundTag>();
        for (var token : marks.getAllKeys()) {
            var tag = leaves.get(marks.getString(token));
            if (tag != null) result.put(token, tag.copy());
        }
        return result;
    }

    private static void collect(CompoundTag iota, Map<String, CompoundTag> into) {
        if (IotaTree.isList(iota)) {
            for (var item : IotaTree.listItems(iota)) collect((CompoundTag) item, into);
        } else {
            into.put(print(iota), iota);
        }
    }

    private static int bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }

    private static String print(CompoundTag tag) {
        try {
            var digest = MessageDigest.getInstance("SHA-256")
                    .digest(tag.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}

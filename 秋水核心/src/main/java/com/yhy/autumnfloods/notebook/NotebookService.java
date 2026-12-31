package com.yhy.autumnfloods.notebook;

import at.petrak.hexcasting.api.utils.NBTHelper;
import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * 秋水手册（咒术笔记）的书页：和法术书一样的 page_idx、pages 标签。不用法术书的翻页方法，
 * 它按页名改写或清掉物品自定义名称，而笔记的名称另有用途。
 */
public final class NotebookService {
    public static final NotebookService INSTANCE = new NotebookService();
    private static final String ITEM = "patchouli:guide_book";
    private static final String BOOK_KEY = "patchouli:book";
    private static final String BOOK = "patchouli:autumn_floods";

    private NotebookService() {}

    public boolean isNotebook(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(ITEM)
                && stack.getTag() != null && BOOK.equals(stack.getTag().getString(BOOK_KEY));
    }

    /** 前后翻一页；整本为空时和法术书一样翻不动。返回翻到的页。 */
    public int turn(ItemStack stack, boolean forward) {
        var page = ItemSpellbook.getPage(stack, 0);
        if (page != 0) page = Math.max(1, page + (forward ? 1 : -1));
        return setPage(stack, page);
    }

    public int setPage(ItemStack stack, int page) {
        page = Mth.clamp(page, 0, ItemSpellbook.MAX_PAGES);
        NBTHelper.putInt(stack, ItemSpellbook.TAG_SELECTED_PAGE, page);
        return page;
    }
}

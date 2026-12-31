package com.yhy.autumnfloods.notebook;

import at.petrak.hexcasting.common.lib.HexItems;
import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import io.yukkuric.hexparse.api.HexParseAPI;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import vazkii.patchouli.common.item.ItemModBook;

/** 让 HexParse 把秋水手册当读写目标，照法术书读写当前页。只在装了 HexParse 时加载。 */
final class NotebookParse {
    private NotebookParse() {}

    static void register() {
        Function2<ItemStack, CompoundTag, Unit> writer = (stack, tag) -> {
            var notebooks = NotebookService.INSTANCE;
            // 空手册上可能留着翻过的页码，写入后要能读回，固定落在第 1 页
            if (ItemSpellbook.arePagesEmpty(stack)) notebooks.setPage(stack, 1);
            var page = Integer.toString(ItemSpellbook.getPage(stack, 1));
            var pages = stack.getOrCreateTag().getCompound(ItemSpellbook.TAG_PAGES);
            pages.put(page, tag);
            stack.getOrCreateTag().put(ItemSpellbook.TAG_PAGES, pages);
            return Unit.INSTANCE;
        };
        Function1<ItemStack, CompoundTag> reader = stack -> HexItems.SPELLBOOK.readIotaTag(stack);
        // 帕秋莉手册同属一个物品类，只认书目是秋水手册的
        Function2<ItemStack, Boolean, Boolean> validator = (stack, write) -> NotebookService.INSTANCE.isNotebook(stack);
        HexParseAPI.CreateItemIOMethod(ItemModBook.class, writer, reader, 0, validator);
    }
}

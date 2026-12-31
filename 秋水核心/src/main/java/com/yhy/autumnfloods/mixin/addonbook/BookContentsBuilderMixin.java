package com.yhy.autumnfloods.mixin.addonbook;

import com.yhy.autumnfloods.addonbook.AddonEntries;
import com.yhy.autumnfloods.patternsearch.Manuals;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import com.mojang.datafixers.util.Pair;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.BookCategory;
import vazkii.patchouli.client.book.BookContentsBuilder;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.template.BookTemplate;
import vazkii.patchouli.common.book.Book;
import vazkii.patchouli.common.util.ItemStackUtil;

@Mixin(value = BookContentsBuilder.class, remap = false)
abstract class BookContentsBuilderMixin {
    @Shadow @Final private Book book;
    @Shadow @Final private Map<ResourceLocation, BookCategory> categories;
    @Shadow @Final private Map<ResourceLocation, BookEntry> entries;
    @Shadow @Final private Map<ResourceLocation, Supplier<BookTemplate>> templates;
    @Shadow @Final private Map<ItemStackUtil.StackWrapper, Pair<BookEntry, Integer>> recipeMappings;

    @Inject(method = "loadFiles", at = @At("TAIL"), require = 1)
    private void autumnfloods$collectAddons(CallbackInfo info) {
        if (book.id.equals(Manuals.AUTUMN)) AddonEntries.collect(book, categories, entries, templates);
    }

    // 后写覆盖先写：收录条目不能顶掉秋水自己的物品对应页。
    @Inject(method = "addRecipeMapping", at = @At("HEAD"), cancellable = true, require = 1)
    private void autumnfloods$keepOwnMapping(ItemStackUtil.StackWrapper stack, BookEntry entry, int spread,
            CallbackInfo info) {
        if (!AddonEntries.isCollected(entry)) return;
        var existing = recipeMappings.get(stack);
        if (existing != null && !AddonEntries.isCollected(existing.getFirst())) info.cancel();
    }
}

package com.yhy.autumnfloods.mixin.addonbook;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vazkii.patchouli.client.book.BookContentsBuilder;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.BookPage;
import vazkii.patchouli.client.book.page.PageTemplate;

@Mixin(value = PageTemplate.class, remap = false)
abstract class EverbookIndexMixin {
    // Hexal 按页码取第几条记录，条目里插了别的页就会错位。这里只数记录页。
    @ModifyArg(method = "build", index = 3, at = @At(value = "INVOKE",
            target = "Lvazkii/patchouli/client/book/template/BookTemplate;build(Lvazkii/patchouli/client/book/BookContentsBuilder;Lvazkii/patchouli/client/book/BookPage;Lvazkii/patchouli/client/book/BookEntry;I)V"))
    private int autumnfloods$everbookIndex(BookContentsBuilder builder, BookPage page, BookEntry entry, int pageNum) {
        if (!autumnfloods$isRecord(page)) return pageNum;
        // Hexal 取「页码 - 1」。
        int index = 1;
        // 建到本页时 getPages 里只有前面已建好的页（全被锁住时是一页没有 sourceObject 的占位）。
        for (BookPage other : entry.getPages()) {
            if (autumnfloods$isRecord(other)) index++;
        }
        return index;
    }

    private static boolean autumnfloods$isRecord(BookPage page) {
        return page.sourceObject != null && page.sourceObject.get("type").getAsString().equals("patchouli:everbook_entry");
    }
}

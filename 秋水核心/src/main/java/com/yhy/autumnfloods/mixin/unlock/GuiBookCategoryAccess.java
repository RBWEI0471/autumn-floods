package com.yhy.autumnfloods.mixin.unlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import vazkii.patchouli.client.book.BookCategory;
import vazkii.patchouli.client.book.gui.GuiBookCategory;

@Mixin(value = GuiBookCategory.class, remap = false)
public interface GuiBookCategoryAccess {
    @Accessor("category")
    BookCategory autumnfloods$category();
}

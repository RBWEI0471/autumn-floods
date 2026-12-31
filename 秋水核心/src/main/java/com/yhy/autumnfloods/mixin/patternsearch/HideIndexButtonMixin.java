package com.yhy.autumnfloods.mixin.patternsearch;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.patternsearch.Manuals;
import org.spongepowered.asm.mixin.Mixin;
import vazkii.patchouli.client.book.BookCategory;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookLanding;

/** 秋水手册首页不放总目录按钮；帕秋莉用空章节表示它。 */
@Mixin(value = GuiBookLanding.class, remap = false)
abstract class HideIndexButtonMixin {
    @WrapMethod(method = "addCategoryButton")
    private void autumnfloods$skipIndex(int slot, BookCategory category, Operation<Void> original) {
        if (category == null && Manuals.AUTUMN.equals(((GuiBook) (Object) this).book.id)) return;
        original.call(slot, category);
    }
}

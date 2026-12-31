package com.yhy.autumnfloods.mixin.editor;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.yhy.autumnfloods.editor.client.EditorClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vazkii.patchouli.client.book.gui.button.GuiButtonCategory;
import vazkii.patchouli.common.book.Book;

/** 分类图标上盖的那层半透明书页，内嵌时去掉。 */
@Mixin(GuiButtonCategory.class)
abstract class BookCategoryMixin {
    @WrapWithCondition(method = "renderWidget", at = @At(value = "INVOKE", remap = false, target =
            "Lvazkii/patchouli/client/book/gui/GuiBook;drawFromTexture(Lnet/minecraft/client/gui/GuiGraphics;Lvazkii/patchouli/common/book/Book;IIIIII)V"))
    private boolean autumnfloods$veil(GuiGraphics graphics, Book book, int x, int y, int u, int v, int width,
            int height) {
        return !EditorClient.plainCategory(graphics, (AbstractWidget) (Object) this);
    }
}

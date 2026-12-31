package com.yhy.autumnfloods.mixin.editor;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.editor.client.EditorClient;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import vazkii.patchouli.client.book.gui.GuiBook;

/** 内嵌手册整体缩放并裁剪，悬浮框要跳出这两样。 */
@Mixin(value = GuiBook.class, remap = false)
abstract class BookTooltipMixin {
    @WrapMethod(method = "drawTooltip")
    private void autumnfloods$unclipped(GuiGraphics graphics, int x, int y, Operation<Void> original) {
        EditorClient.bookTooltip((GuiBook) (Object) this, graphics, x, y, original);
    }
}

package com.yhy.autumnfloods.mixin.editor;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.editor.client.EditorClient;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookLanding;

/** 首页书名缎带向左探出书页，内嵌时右移，免得被裁断。 */
@Mixin(value = GuiBookLanding.class, remap = false)
abstract class BookRibbonMixin {
    @WrapMethod(method = "drawHeader")
    private void autumnfloods$shift(GuiGraphics graphics, Operation<Void> original) {
        graphics.pose().pushPose();
        graphics.pose().translate(EditorClient.ribbonShift((GuiBook) (Object) this), 0, 0);
        original.call(graphics);
        graphics.pose().popPose();
    }
}

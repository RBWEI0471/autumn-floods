package com.yhy.autumnfloods.mixin.editor;

import com.yhy.autumnfloods.editor.client.EditorClient;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.gui.GuiBook;

/** 内嵌时不画书封，只画两页纸面。 */
@Mixin(value = GuiBook.class, remap = false)
abstract class BookPaperMixin {
    @Inject(method = "drawBackgroundElements", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$paper(GuiGraphics graphics, int x, int y, float delta, CallbackInfo info) {
        if (EditorClient.bookPaper((GuiBook) (Object) this, graphics)) info.cancel();
    }
}

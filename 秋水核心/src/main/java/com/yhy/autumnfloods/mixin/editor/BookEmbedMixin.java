package com.yhy.autumnfloods.mixin.editor;

import com.yhy.autumnfloods.editor.client.EditorClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.BookContents;
import vazkii.patchouli.client.book.gui.GuiBook;

/** 手册内的翻章、链接、书签、返回都经过这里；编辑器开着时留在右栏，不换屏。 */
@Mixin(value = BookContents.class, remap = false)
abstract class BookEmbedMixin {
    @Inject(method = "openLexiconGui", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$embed(GuiBook gui, boolean push, CallbackInfo info) {
        if (EditorClient.embedBook(gui, push)) info.cancel();
    }
}

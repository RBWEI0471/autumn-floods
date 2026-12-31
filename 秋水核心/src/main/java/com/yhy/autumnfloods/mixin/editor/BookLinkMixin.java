package com.yhy.autumnfloods.mixin.editor;

import com.yhy.autumnfloods.editor.client.EditorClient;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.gui.GuiBook;

/** 网页链接的确认框原本回到传入的手册界面，内嵌时要回到编辑器。 */
@Mixin(value = GuiBook.class, remap = false)
abstract class BookLinkMixin {
    @Inject(method = "openWebLink", at = @At("HEAD"), cancellable = true)
    private static void autumnfloods$keepEditor(Screen previous, String address, CallbackInfo info) {
        if (EditorClient.openLink(address)) info.cancel();
    }
}

package com.yhy.autumnfloods.mixin.unlock;

import com.yhy.autumnfloods.unlock.ReadPages;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.gui.button.GuiButtonBookMarkRead;

/** “全部标记为已读”也记进秋水自己的阅读记录。 */
@Mixin(value = GuiButtonBookMarkRead.class, remap = false)
abstract class MarkReadMixin {
    @Inject(method = "markEntry", at = @At("HEAD"))
    private void autumnfloods$seen(BookEntry entry, CallbackInfo info) {
        ReadPages.see(entry);
    }
}

package com.yhy.autumnfloods.mixin.unlock;

import com.yhy.autumnfloods.unlock.ReadPages;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.gui.GuiBookEntry;

/** 打开章节即记下页数；重开手册停在原章节时只走 init。 */
@Mixin(GuiBookEntry.class)
abstract class GuiBookEntryReadMixin {
    @Shadow(remap = false)
    @Final
    protected BookEntry entry;

    @Inject(method = "init", at = @At("RETURN"))
    private void autumnfloods$seen(CallbackInfo info) {
        ReadPages.see(entry);
    }
}

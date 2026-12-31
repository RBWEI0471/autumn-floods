package com.yhy.autumnfloods.mixin.editor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import vazkii.patchouli.client.book.gui.GuiBook;

@Mixin(value = GuiBook.class, remap = false)
public interface BookSpreadAccess {
    @Accessor("maxSpreads")
    int autumnfloods$maxSpreads();
}

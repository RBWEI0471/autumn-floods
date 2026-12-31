package com.yhy.autumnfloods.mixin.editor;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import vazkii.patchouli.client.book.gui.GuiBookEntryList;

@Mixin(value = GuiBookEntryList.class, remap = false)
public interface BookSearchAccess {
    @Accessor("searchField")
    EditBox autumnfloods$searchField();
}

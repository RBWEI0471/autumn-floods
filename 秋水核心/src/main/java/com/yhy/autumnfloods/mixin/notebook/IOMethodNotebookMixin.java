package com.yhy.autumnfloods.mixin.notebook;

import com.yhy.autumnfloods.notebook.NotebookService;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HexParse 指令的重命名参数不用于秋水手册。 */
@Pseudo
@Mixin(targets = "io.yukkuric.hexparse.misc.IOMethod", remap = false)
public abstract class IOMethodNotebookMixin {
    @Shadow private ItemStack current;

    @Inject(method = "rename", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$keepName(String newName, CallbackInfo callback) {
        if (NotebookService.INSTANCE.isNotebook(current)) callback.cancel();
    }
}

package com.yhy.autumnfloods.mixin.notebook;

import at.petrak.hexcasting.client.ShiftScrollListener;
import at.petrak.hexcasting.common.lib.HexItems;
import com.yhy.autumnfloods.notebook.NotebookService;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 客户端滚轮判定认咒术笔记，条件和顺序照法术书。 */
@Mixin(value = ShiftScrollListener.class, remap = false)
public abstract class ShiftScrollNotebookMixin {
    @Shadow private static double mainHandDelta;
    @Shadow private static double offHandDelta;

    @Inject(method = "onScroll(DZZ)Z", at = @At("HEAD"), cancellable = true)
    private static void autumnfloods$notebook(double delta, boolean needsSneaking, boolean allowInverting,
            CallbackInfoReturnable<Boolean> callback) {
        var player = Minecraft.getInstance().player;
        if (player == null || needsSneaking && !player.isShiftKeyDown() || player.isSpectator()) return;
        var main = player.getMainHandItem();
        var scrolled = allowInverting && at.petrak.hexcasting.api.mod.HexConfig.client().invertSpellbookScrollDirection()
                ? -delta : delta;
        if (NotebookService.INSTANCE.isNotebook(main)) {
            mainHandDelta += scrolled;
        } else if (main.getItem() != HexItems.SPELLBOOK && main.getItem() != HexItems.ABACUS
                && NotebookService.INSTANCE.isNotebook(player.getOffhandItem())) {
            offHandDelta += scrolled;
        } else {
            return;
        }
        callback.setReturnValue(true);
    }
}

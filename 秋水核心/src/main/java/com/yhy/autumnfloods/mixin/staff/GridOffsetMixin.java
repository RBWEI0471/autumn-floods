package com.yhy.autumnfloods.mixin.staff;

import at.petrak.hexcasting.client.gui.GuiSpellcasting;
import com.yhy.autumnfloods.staff.GridPan;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GuiSpellcasting.class, remap = false)
abstract class GridOffsetMixin {
    @Inject(method = "coordsOffset", at = @At("RETURN"), cancellable = true)
    private void autumnfloods$pan(CallbackInfoReturnable<Vec2> info) {
        var gui = (GuiSpellcasting) (Object) this;
        if (GridPan.rows() == 0 || Minecraft.getInstance().screen != gui) return;
        var offset = info.getReturnValue();
        info.setReturnValue(new Vec2(offset.x, offset.y + GridPan.offsetY(gui.hexSize())));
    }
}

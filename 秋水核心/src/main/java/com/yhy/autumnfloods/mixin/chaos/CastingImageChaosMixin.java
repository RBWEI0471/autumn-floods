package com.yhy.autumnfloods.mixin.chaos;

import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.utils.HexUtils;
import com.yhy.autumnfloods.chaos.StackSync;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = CastingImage.class, remap = false)
abstract class CastingImageChaosMixin {
    @Redirect(method = "serializeToNbt", at = @At(value = "INVOKE", target =
            "Lat/petrak/hexcasting/api/utils/HexUtils;serializeToNBT(Ljava/lang/Iterable;)Lnet/minecraft/nbt/Tag;"))
    private Tag autumnfloods$saveWholeStack(Iterable<? extends Iota> stack) {
        return StackSync.asWholeStack(() -> HexUtils.serializeToNBT(stack));
    }
}

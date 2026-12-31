package com.yhy.autumnfloods.mixin.chaos;

import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import com.yhy.autumnfloods.chaos.StackSync;
import java.util.List;
import kotlin.Pair;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CastingVM.class, remap = false)
abstract class CastingVMChaosMixin {
    @Redirect(method = "generateDescs", at = @At(value = "INVOKE", target =
            "Lat/petrak/hexcasting/api/casting/iota/IotaType;serialize(Lat/petrak/hexcasting/api/casting/iota/Iota;)Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag autumnfloods$describeStackIota(Iota iota) {
        return StackSync.asWholeStack(() -> IotaType.serialize(iota));
    }

    @Inject(method = "generateDescs", at = @At("RETURN"), cancellable = true)
    private void autumnfloods$limitPreview(CallbackInfoReturnable<Pair<List<CompoundTag>, CompoundTag>> cir) {
        var descs = cir.getReturnValue();
        cir.setReturnValue(new Pair<>(StackSync.preview(descs.getFirst()), descs.getSecond()));
    }
}

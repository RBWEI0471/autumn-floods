package com.yhy.autumnfloods.mixin.ambit;

import at.petrak.hexcasting.api.casting.eval.ExecutionClientView;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.ambit.MoveGathering;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = CastingVM.class, remap = false)
abstract class CastingVMGatherMixin {
    @WrapMethod(method = "queueExecuteAndWrapIotas")
    private ExecutionClientView autumnfloods$casting(List<?> iotas, ServerLevel world, Operation<ExecutionClientView> original) {
        MoveGathering.push(((CastingVM) (Object) this).getEnv());
        try {
            return original.call(iotas, world);
        } finally {
            MoveGathering.pop();
        }
    }
}

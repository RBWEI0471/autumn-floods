package com.yhy.autumnfloods.mixin.trial;

import at.petrak.hexcasting.api.casting.eval.ExecutionClientView;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.trial.TrialService;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = CastingVM.class, remap = false)
abstract class CastingVMTrialMixin {
    @WrapMethod(method = "queueExecuteAndWrapIotas")
    private ExecutionClientView autumnfloods$trial(List<?> iotas, ServerLevel world,
            Operation<ExecutionClientView> original) {
        var vm = (CastingVM) (Object) this;
        var record = TrialService.INSTANCE.begin(vm);
        if (record == null) return original.call(iotas, world);
        ExecutionClientView view = null;
        try {
            view = original.call(iotas, world);
            return view;
        } finally {
            TrialService.INSTANCE.end(vm, record, view);
        }
    }
}

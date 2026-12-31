package com.yhy.autumnfloods.mixin.trial;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.yhy.autumnfloods.trial.TrialService;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.OpBeep$Spell", remap = false)
abstract class BeepSpellTrialMixin {
    @Shadow @Final private Vec3 target;
    @Shadow @Final private int note;
    @Shadow @Final private NoteBlockInstrument instrument;

    @Inject(method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V", at = @At("TAIL"))
    private void autumnfloods$record(CastingEnvironment env, CallbackInfo callback) {
        var record = TrialService.record(env);
        if (record != null) record.onNote(target, instrument.ordinal(), note);
    }
}

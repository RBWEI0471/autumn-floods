package com.yhy.autumnfloods.mixin.trial;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.yhy.autumnfloods.trial.TrialEnv;
import com.yhy.autumnfloods.trial.TrialRecord;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = CastingEnvironment.class, remap = false)
abstract class CastingEnvironmentTrialMixin implements TrialEnv {
    @Unique private TrialRecord autumnfloods$record;

    @Override public TrialRecord autumnfloods$trial() { return autumnfloods$record; }
    @Override public void autumnfloods$trial(TrialRecord record) { autumnfloods$record = record; }
}

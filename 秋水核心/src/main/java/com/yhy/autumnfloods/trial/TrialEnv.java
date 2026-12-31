package com.yhy.autumnfloods.trial;

/** 施法环境上挂的本次判定记录；不在判定中时为 null。 */
public interface TrialEnv {
    TrialRecord autumnfloods$trial();
    void autumnfloods$trial(TrialRecord record);
}

package com.yhy.autumnfloods.silence;

public interface SilentEnv {
    boolean autumnfloods$silent();
    void autumnfloods$silence();
    void autumnfloods$defer(Runnable sound);
    void autumnfloods$flush(boolean play);
}

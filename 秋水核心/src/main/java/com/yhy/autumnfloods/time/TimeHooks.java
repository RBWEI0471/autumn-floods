package com.yhy.autumnfloods.time;

import com.yhy.autumnfloods.mixin.time.ServerLevelTimeAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public final class TimeHooks {
    private TimeHooks() {}
    public static TimeState state(Level level) { return ((LevelTimeAccess) level).autumnfloods$timeState(); }
    public static ActorState actor(LivingEntity actor) { return ((ActorTimeAccess) actor).autumnfloods$actorState(); }
    public static boolean stopped(Level level) { return state(level).timeStopped(); }
    public static void flush(Level level) {
        state(level).flushTime();
        if (level instanceof ServerLevel) ((ServerLevelTimeAccess) level).autumnfloods$runBlockEvents();
    }
}

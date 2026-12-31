package com.yhy.autumnfloods.time;

import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** 全服时停。时长上限、耗尽后果和谁能解除由调用方决定。 */
public final class TimeService {
    public static final TimeService INSTANCE=new TimeService();
    private TimeService(){}

    /** 开始时停；已经停着、施法者已死亡或在客户端调用时返回 false。 */
    public boolean start(Level level,String key,Player caster,double seconds,boolean drains){
        if(key==null||key.isBlank())throw new IllegalArgumentException("时停需要非空的键");
        if(!(seconds>0))throw new IllegalArgumentException("时停秒数须大于 0（不限时用 Infinity）："+seconds);
        if(level.isClientSide)return false;
        return TimeHooks.state(level).startTime(key,caster,seconds,drains);
    }
    public boolean release(Level level){
        if(level.isClientSide||!isStopped(level))return false;
        TimeHooks.state(level).releaseTime();
        return true;
    }
    public boolean isStopped(Level level){return TimeHooks.state(level).timeStopped();}
    public UUID caster(Level level){return isStopped(level)?TimeHooks.state(level).getCaster():null;}
    public boolean isCaster(Level level,Player player){return player!=null&&player.getUUID().equals(caster(level));}
    public String key(Level level){return isStopped(level)?TimeHooks.state(level).getKey():null;}
    /** 剩余秒数：未停为 0，不限时为 Infinity。 */
    public double remainingSeconds(Level level){
        long millis=TimeHooks.state(level).remainingMillis();
        return millis<0?Double.POSITIVE_INFINITY:millis/1000.0;
    }
    /** 时停中行动速度，0 到 1。 */
    public double speed(Player player){return TimeHooks.actor(player).reserve();}
    public void setSpeed(Player player,double speed){
        if(!(speed>=0&&speed<=1))throw new IllegalArgumentException("时停中行动速度须在 0 到 1 之间："+speed);
        if(player.level().isClientSide)return;
        TimeHooks.state(player.level()).setSpeed(player,speed);
    }
}

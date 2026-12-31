package com.yhy.autumnfloods.time;

import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.Event;

/** 服务端时停结束后发到 Forge 事件总线。expired 为真表示时长自然耗尽。 */
public class TimeStopEndEvent extends Event {
    private final Level level;
    private final String key;
    private final UUID casterId;
    private final Player caster;
    private final boolean expired;

    public TimeStopEndEvent(Level level, String key, UUID casterId, Player caster, boolean expired) {
        this.level = level;
        this.key = key;
        this.casterId = casterId;
        this.caster = caster;
        this.expired = expired;
    }

    public Level getLevel() { return level; }
    public String getKey() { return key; }
    public UUID getCasterId() { return casterId; }
    /** 无施法者或施法者不在线时为 null。 */
    public Player getCaster() { return caster; }
    public boolean isExpired() { return expired; }
}

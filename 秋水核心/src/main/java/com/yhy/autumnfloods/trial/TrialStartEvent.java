package com.yhy.autumnfloods.trial;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

/** 玩家用法杖或手持物品开始一次施法，且还有未完成的段落。要记录时调用 record()。 */
public final class TrialStartEvent extends Event {
    private final ServerPlayer player;
    private final int stage;
    private TrialRecord record;

    TrialStartEvent(ServerPlayer player, int stage) {
        this.player = player;
        this.stage = stage;
    }

    public ServerPlayer getPlayer() { return player; }
    /** 第一个未完成的段落在 stages 名单里的下标。 */
    public int getStage() { return stage; }

    public TrialRecord record() {
        if (record == null) record = new TrialRecord(player, stage);
        return record;
    }

    TrialRecord recorded() { return record; }
}

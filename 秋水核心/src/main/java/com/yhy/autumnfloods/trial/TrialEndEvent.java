package com.yhy.autumnfloods.trial;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

/** 开过记录的那次施法结束。 */
public final class TrialEndEvent extends Event {
    private final TrialRecord record;

    TrialEndEvent(TrialRecord record) { this.record = record; }

    public ServerPlayer getPlayer() { return record.player(); }
    public int getStage() { return record.stage(); }
    public TrialRecord getRecord() { return record; }
}

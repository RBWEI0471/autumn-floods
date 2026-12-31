package com.yhy.autumnfloods.count;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

/** 某人第一次成功运行某图案。法术环、咒灵在主人离线时 getPlayer 为 null。 */
public final class PatternFirstCountEvent extends Event {
    private final MinecraftServer server;
    private final UUID owner;
    private final String id;

    PatternFirstCountEvent(MinecraftServer server, UUID owner, String id) {
        this.server = server;
        this.owner = owner;
        this.id = id;
    }

    public UUID getOwner() { return owner; }
    public ServerPlayer getPlayer() { return server.getPlayerList().getPlayer(owner); }
    public String getId() { return id; }
}

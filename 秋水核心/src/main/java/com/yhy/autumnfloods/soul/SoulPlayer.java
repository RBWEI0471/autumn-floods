package com.yhy.autumnfloods.soul;

import com.mojang.authlib.GameProfile;
import com.yhy.autumnfloods.mixin.soul.GameModeSoulAccess;
import com.yhy.autumnfloods.mixin.soul.ServerPlayerSoulAccess;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/** 分身：只在一次施法内存在的真玩家，期间在在线名单里，不过 tick。 */
public final class SoulPlayer extends ServerPlayer {
    // 父类构造期间为 null：那时成就仍按分身自己的走。
    private final ServerPlayer owner;

    SoulPlayer(ServerPlayer owner) {
        // UUID 不能与本体相同：成就按 UUID 缓存并改绑到最后构造的玩家。
        super(owner.server, owner.serverLevel(), new GameProfile(
                UUID.nameUUIDFromBytes(("autumnfloods:soul:" + owner.getUUID()).getBytes(StandardCharsets.UTF_8)),
                new StringBuilder(owner.getGameProfile().getName()).reverse().toString()));
        this.owner = owner;
        Connection link = new Connection(PacketFlow.SERVERBOUND);
        // 模组发包会直接取 channel，没有会空指针。
        new EmbeddedChannel(link);
        new Silent(link);
        ((GameModeSoulAccess) gameMode).autumnfloods$setGameMode(owner.server.getWorldData().getGameType(), null);
        ((ServerPlayerSoulAccess) (Object) this).autumnfloods$setSpawnInvulnerableTime(0);
        attackStrengthTicker = 1000;
    }

    public ServerPlayer owner() { return owner; }

    @Override public boolean broadcastToPlayer(ServerPlayer player) { return false; }
    @Override public void tick() {}
    @Override public void doTick() {}
    @Override public void die(DamageSource source) {}
    @Override protected void dropEquipment() {}
    @Override public boolean canHarmPlayer(Player other) { return owner.canHarmPlayer(other); }

    private final class Silent extends ServerGamePacketListenerImpl {
        private Silent(Connection link) {
            super(SoulPlayer.this.server, link, SoulPlayer.this);
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            if (packet instanceof ClientboundSystemChatPacket) owner.connection.send(packet);
        }
    }
}

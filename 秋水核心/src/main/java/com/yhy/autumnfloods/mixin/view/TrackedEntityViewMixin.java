package com.yhy.autumnfloods.mixin.view;

import com.yhy.autumnfloods.view.ViewTracked;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerPlayerConnection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class TrackedEntityViewMixin implements ViewTracked {
    @Shadow @Final private Set<ServerPlayerConnection> seenBy;

    @Override
    public boolean autumnfloods$seenBy(ServerPlayer player) {
        return seenBy.contains(player.connection);
    }
}

package com.yhy.autumnfloods.mixin.stealth;

import com.yhy.autumnfloods.stealth.StealthTracked;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class TrackedEntityStealthMixin implements StealthTracked {
    @Shadow public abstract void updatePlayers(List<ServerPlayer> players);

    @Override
    public void autumnfloods$refresh(List<ServerPlayer> players) {
        updatePlayers(players);
    }
}

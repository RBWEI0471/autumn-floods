package com.yhy.autumnfloods.mixin.spawnban;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.spawnban.SpawnBan;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
abstract class PlayerSpawnBanMixin {
    @WrapMethod(method = "respawnEntityOnShoulder")
    private void autumnfloods$shoulder(CompoundTag tag, Operation<Void> original) {
        SpawnBan.moving(1);
        try {
            original.call(tag);
        } finally {
            SpawnBan.moving(-1);
        }
    }
}

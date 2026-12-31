package com.yhy.autumnfloods.mixin.ambit;

import com.yhy.autumnfloods.ambit.MoveGathering;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// 门径关闭时只在施法世界里找标记过的实体，别的维度的会整个漏掉。
@Mixin(targets = "ram.talia.hexal.api.casting.iota.GateIota", remap = false)
abstract class GateGatherMixin {
    @Redirect(method = "getMarked", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/server/level/ServerLevel;getEntity(Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;"))
    private Entity autumnfloods$findAnywhere(ServerLevel level, UUID id) {
        Entity found = level.getEntity(id);
        if (found != null || !MoveGathering.gathers(level)) return found;
        for (ServerLevel other : level.getServer().getAllLevels()) {
            found = other.getEntity(id);
            if (found != null) return found;
        }
        return null;
    }
}

package com.yhy.autumnfloods.guard;
import com.yhy.autumnfloods.AutumnFloods;
import dev.latvian.mods.kubejs.bindings.event.ServerEvents;
import dev.latvian.mods.kubejs.script.ScriptType;
import dev.latvian.mods.kubejs.server.ServerEventJS;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=AutumnFloods.ID)
public final class GuardEvents {
    private GuardEvents() {}
    public static void register() {
        ServerEvents.TICK.listenJava(ScriptType.SERVER,null,event->{GuardSync.tick(((ServerEventJS)event).getServer());return null;});
    }
    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate event) {
        var level=event.getLevel();if(!GuardService.has(level))return;
        event.getAffectedBlocks().removeIf(pos->GuardService.guarded(level,pos));
    }
    @SubscribeEvent public static void falling(EntityJoinLevelEvent event) {
        if(!(event.getEntity() instanceof FallingBlockEntity falling)||event.loadedFromDisk())return;
        var level=event.getLevel();var pos=falling.blockPosition();
        if(GuardService.guarded(level,pos)&&level.getBlockState(pos).getBlock()==falling.getBlockState().getBlock())event.setCanceled(true);
    }
    @SubscribeEvent public static void piston(PistonEvent.Pre event) {
        var level=(Level)event.getLevel();if(!GuardService.has(level))return;
        if(GuardService.guarded(level,event.getPos())||GuardService.guarded(level,event.getFaceOffsetPos())){event.setCanceled(true);return;}
        if(!event.getPistonMoveType().isExtend&&level.getBlockState(event.getPos()).is(Blocks.PISTON))return;
        var structure=event.getStructureHelper();if(!structure.resolve())return;
        for(var pos:structure.getToPush())if(GuardService.guarded(level,pos)||GuardService.guarded(level,pos.relative(structure.getPushDirection()))){event.setCanceled(true);return;}
        for(var pos:structure.getToDestroy())if(GuardService.guarded(level,pos)){event.setCanceled(true);return;}
    }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent event) {
        if(GuardService.guarded((Level)event.getLevel(),event.getPos()))event.setCanceled(true);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {GuardSync.forget(event.getEntity().getUUID());}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {GuardRegions.clear();GuardSync.clear();}
}

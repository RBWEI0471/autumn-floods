package com.yhy.autumnfloods.signal;

import com.yhy.autumnfloods.AutumnFloods;
import dev.latvian.mods.kubejs.bindings.event.ServerEvents;
import dev.latvian.mods.kubejs.script.ScriptType;
import dev.latvian.mods.kubejs.server.ServerEventJS;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class SignalEvents {
    private SignalEvents() {}

    public static void register() {
        ServerEvents.LOADED.listenJava(ScriptType.SERVER, null, event -> {
            ((ServerEventJS) event).getServer().getAllLevels().forEach(SignalService::restore);
            return null;
        });
        // 原维护在 KubeJS 延迟任务之后执行；Forge END 早于此处，不能替换这个时序。
        ServerEvents.TICK.listenJava(ScriptType.SERVER, null, event -> {
            ((ServerEventJS) event).getServer().getAllLevels().forEach(SignalService::tick);
            return null;
        });
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        SignalService.clear();
    }
}

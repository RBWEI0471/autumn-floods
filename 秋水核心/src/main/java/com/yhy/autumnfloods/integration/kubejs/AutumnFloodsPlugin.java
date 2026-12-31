package com.yhy.autumnfloods.integration.kubejs;

import com.yhy.autumnfloods.illusion.IllusionBlockBuilder;
import com.yhy.autumnfloods.signal.SignalEvents;
import dev.latvian.mods.kubejs.registry.RegistryInfo;
import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;
import dev.latvian.mods.kubejs.script.ScriptType;

public final class AutumnFloodsPlugin extends KubeJSPlugin {
    @Override
    public void init() {
        RegistryInfo.BLOCK.addType("autumn_illusion", IllusionBlockBuilder.class, IllusionBlockBuilder::new);
    }

    @Override
    public void registerBindings(BindingsEvent event) {
        event.add("AutumnFloods", CoreServices.INSTANCE);
        if (event.getType() == ScriptType.SERVER) com.yhy.autumnfloods.guard.GuardEvents.register();
        if (event.getType() == ScriptType.SERVER) SignalEvents.register();
        if (event.getType() == ScriptType.SERVER) com.yhy.autumnfloods.time.TimeEvents.register();
    }
}

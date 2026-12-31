package com.yhy.autumnfloods;

import com.yhy.autumnfloods.network.CoreNetwork;
import com.yhy.autumnfloods.circle.CircleRegistry;
import com.yhy.autumnfloods.hex.DictionaryIota;
import com.yhy.autumnfloods.hex.NoopHandler;
import com.yhy.autumnfloods.hex.ProbeAction;
import com.yhy.autumnfloods.hex.ReflectAction;
import com.yhy.autumnfloods.hex.UnquoteAction;
import com.yhy.autumnfloods.visual.VisualRegistry;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(AutumnFloods.ID)
public final class AutumnFloods {
    public static final String ID = "autumnfloods";
    public static final String VERSION = "2.0.0";

    public AutumnFloods() {
        CoreNetwork.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, com.yhy.autumnfloods.editor.EditorSettings.SPEC);
        var events = FMLJavaModLoadingContext.get().getModEventBus();
        CircleRegistry.register(events);
        VisualRegistry.register(events);
        events.addListener(DictionaryIota::register);
        events.addListener(UnquoteAction::register);
        events.addListener(ReflectAction::register);
        events.addListener(ProbeAction::register);
        events.addListener(NoopHandler::register);
    }
}

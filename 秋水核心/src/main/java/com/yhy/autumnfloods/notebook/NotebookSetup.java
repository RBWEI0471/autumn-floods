package com.yhy.autumnfloods.notebook;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class NotebookSetup {
    private NotebookSetup() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded("hexparse")) event.enqueueWork(NotebookParse::register);
    }
}

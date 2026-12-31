package com.yhy.autumnfloods.network;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class CoreNetwork {
    private static final String PROTOCOL = "20";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AutumnFloods.ID, "main"), () -> PROTOCOL,
            PROTOCOL::equals, PROTOCOL::equals);

    private CoreNetwork() {}

    public static void register() {
        com.yhy.autumnfloods.guard.GuardNetwork.register(CHANNEL);
        com.yhy.autumnfloods.time.TimeNetwork.register(CHANNEL);
        com.yhy.autumnfloods.imprison.ImprisonNetwork.register(CHANNEL);
        com.yhy.autumnfloods.staff.StaffNetwork.register(CHANNEL);
        com.yhy.autumnfloods.editor.EditorNetwork.register(CHANNEL);
        com.yhy.autumnfloods.phase.PhaseNetwork.register(CHANNEL);
        com.yhy.autumnfloods.view.ViewNetwork.register(CHANNEL);
        com.yhy.autumnfloods.paralysis.ParalysisNetwork.register(CHANNEL);
        com.yhy.autumnfloods.skyfire.SkyFireNetwork.register(CHANNEL);
        com.yhy.autumnfloods.count.CountNetwork.register(CHANNEL);
        com.yhy.autumnfloods.apparition.ApparitionNetwork.register(CHANNEL);
        com.yhy.autumnfloods.light.LightNetwork.register(CHANNEL);
        com.yhy.autumnfloods.illusion.IllusionNetwork.register(CHANNEL);
        com.yhy.autumnfloods.spoiler.SpoilerNetwork.register(CHANNEL);
    }
}

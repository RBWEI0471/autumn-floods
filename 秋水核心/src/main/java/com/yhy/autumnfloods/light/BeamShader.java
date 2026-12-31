package com.yhy.autumnfloods.light;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.yhy.autumnfloods.AutumnFloods;
import java.io.IOException;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 光束的着色器：颜色、白芯和裂口都在里面逐像素算。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BeamShader {
    static ShaderInstance shader;

    private BeamShader() {}

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                new ResourceLocation(AutumnFloods.ID, "light_beam"), DefaultVertexFormat.BLOCK), loaded -> shader = loaded);
    }
}

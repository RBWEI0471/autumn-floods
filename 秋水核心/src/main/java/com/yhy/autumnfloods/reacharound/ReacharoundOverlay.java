package com.yhy.autumnfloods.reacharound;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 可背面放置时在准星处叠一层提示，与准星一样反色混合。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class ReacharoundOverlay {
    private static final ResourceLocation VERTICAL = new ResourceLocation(AutumnFloods.ID, "textures/gui/reacharound_vertical.png");
    private static final ResourceLocation HORIZONTAL = new ResourceLocation(AutumnFloods.ID, "textures/gui/reacharound_horizontal.png");

    private ReacharoundOverlay() {}

    @SubscribeEvent
    public static void render(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.player == null || minecraft.player.isSpectator()) return;
        HitResult pointed = minecraft.hitResult;
        if (pointed instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) return;
        Reacharound.Target target = Reacharound.find(minecraft.player);
        if (target == null) return;
        GuiGraphics graphics = event.getGuiGraphics();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        graphics.blit(target.vertical() ? VERTICAL : HORIZONTAL, (graphics.guiWidth() - 15) / 2,
                (graphics.guiHeight() - 15) / 2, 0, 0, 16, 16, 16, 16);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}

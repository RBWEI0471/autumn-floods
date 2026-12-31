package com.yhy.autumnfloods.mixin.illusion;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(ClientboundSectionBlocksUpdatePacket.class)
public interface SectionBlocksPacketAccess {
    @Accessor("sectionPos") SectionPos autumnfloods$section();
    @Accessor("positions") short[] autumnfloods$positions();
    @Accessor("states") BlockState[] autumnfloods$states();
}

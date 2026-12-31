package com.yhy.autumnfloods.mixin.illusion;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.extensions.IForgeBlockState;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(BlockState.class)
public abstract class ForgeStateIllusionMixin implements IForgeBlockState {
    // 原版继承 Forge 默认方法；无源时保留默认方法对 Block 带位置接口的委托。
    @Override public float getFriction(LevelReader level,BlockPos pos,Entity entity) {
        if(IllusionService.isIllusion((BlockState)(Object)this)) {
            var source=IllusionService.autumnIllusionSource(level,pos);
            if(source!=null)return source.getFriction(level,pos,entity);
        }
        var state=(BlockState)(Object)this;
        return state.getBlock().getFriction(state,level,pos,entity);
    }
    @Override public float getExplosionResistance(BlockGetter level,BlockPos pos,Explosion explosion) {
        if(IllusionService.isIllusion((BlockState)(Object)this)) {
            var source=IllusionService.autumnIllusionSource(level,pos);
            if(source!=null)return source.getExplosionResistance(level,pos,explosion);
        }
        var state=(BlockState)(Object)this;
        return state.getBlock().getExplosionResistance(state,level,pos,explosion);
    }
}

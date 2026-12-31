package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.illusion.IllusionPrediction;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
// 客户端先行预测、服务端裁定的交互入口。
@Mixin(MultiPlayerGameMode.class)
public abstract class PredictionIllusionMixin {
    @WrapMethod(method="startDestroyBlock")
    private boolean autumnfloods$start(BlockPos pos,Direction face,Operation<Boolean> original){return IllusionPrediction.during(()->original.call(pos,face));}
    @WrapMethod(method="continueDestroyBlock")
    private boolean autumnfloods$continue(BlockPos pos,Direction face,Operation<Boolean> original){return IllusionPrediction.during(()->original.call(pos,face));}
    @WrapMethod(method="destroyBlock")
    private boolean autumnfloods$destroy(BlockPos pos,Operation<Boolean> original){return IllusionPrediction.during(()->original.call(pos));}
    @WrapMethod(method="useItemOn")
    private InteractionResult autumnfloods$useOn(LocalPlayer player,InteractionHand hand,BlockHitResult hit,Operation<InteractionResult> original){return IllusionPrediction.during(()->original.call(player,hand,hit));}
    @WrapMethod(method="useItem")
    private InteractionResult autumnfloods$use(Player player,InteractionHand hand,Operation<InteractionResult> original){return IllusionPrediction.during(()->original.call(player,hand));}
}

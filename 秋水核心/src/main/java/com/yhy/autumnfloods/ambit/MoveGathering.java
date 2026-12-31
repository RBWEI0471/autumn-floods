package com.yhy.autumnfloods.ambit;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.yhy.autumnfloods.observe.ObserveService;
import java.util.ArrayDeque;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** {@link AmbitService#gatherMoves} 的执行期状态：正在执行的施法环境栈，只在服务端线程使用。 */
public final class MoveGathering {
    // 施法会嵌套（咒灵、宏里再起一次执行），以最内层的环境为准。
    private static final ArrayDeque<CastingEnvironment> CASTING = new ArrayDeque<>();

    private MoveGathering() {}

    public static void push(CastingEnvironment env) {
        CASTING.push(env);
    }

    public static void pop() {
        CASTING.pop();
    }

    /** 当前移动应改落到的维度；不需要改时返回 null。施法世界在执行中可能被换掉，所以每次现取。 */
    public static ServerLevel target(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return null;
        CastingEnvironment env = CASTING.peek();
        if (env == null || !AmbitService.INSTANCE.isGatheringMoves(env)) return null;
        ServerLevel casting = env.getWorld();
        return casting == level ? null : casting;
    }

    /** 当前施法是否在聚拢移动，且施法世界就是 level。 */
    public static boolean gathers(ServerLevel level) {
        CastingEnvironment env = CASTING.peek();
        return env != null && env.getWorld() == level && AmbitService.INSTANCE.isGatheringMoves(env);
    }

    public static void move(Entity entity, ServerLevel level, double x, double y, double z) {
        // 落点区块没读盘时重建出的实体查不到，原有 iota 就指不过去。
        ObserveService.INSTANCE.hold(level, Mth.floor(x) >> 4, Mth.floor(z) >> 4);
        entity.teleportTo(level, x, y, z, Set.of(), entity.getYRot(), entity.getXRot());
    }
}

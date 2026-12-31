package com.yhy.autumnfloods.trial;

import at.petrak.hexcasting.api.casting.PatternShapeMatch;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.ExecutionClientView;
import at.petrak.hexcasting.api.casting.eval.env.PackagedItemCastEnv;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import com.yhy.autumnfloods.soul.SoulService;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;

public final class TrialService {
    public static final TrialService INSTANCE = new TrialService();
    private ResourceLocation[] stages = new ResourceLocation[0];

    private TrialService() {}

    /** 按先后给出要在施法中判定的段落成就。空名单即关闭。 */
    public void stages(List<?> advancements) {
        stages = advancements.stream().map(id -> new ResourceLocation(String.valueOf(id)))
                .toArray(ResourceLocation[]::new);
    }

    /** 图案名单，给 limit、checkSelfRuns 用；脚本建一次反复用。 */
    public Set<String> ids(List<?> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.toUnmodifiableSet());
    }

    /** 第一个未完成段落的下标，全部完成为 -1。 */
    public int stage(ServerPlayer player) {
        var registry = player.server.getAdvancements();
        for (int i = 0; i < stages.length; i++) {
            var advancement = registry.getAdvancement(stages[i]);
            if (advancement == null) return -1;
            if (!player.getAdvancements().getOrStartProgress(advancement).isDone()) return i;
        }
        return -1;
    }

    /** 玩家自己用法杖或手持物品施放：法术环、咒灵、分身不算。 */
    public boolean isHandCast(CastingEnvironment env) {
        return (env instanceof StaffCastEnv || env instanceof PackagedItemCastEnv)
                && !(env.getCastingEntity() instanceof ServerPlayer player && SoulService.INSTANCE.ownerOf(player) != null);
    }

    /** 本次施法要记录时返回记录并挂到环境上。 */
    public TrialRecord begin(CastingVM vm) {
        CastingEnvironment env = vm.getEnv();
        if (!isHandCast(env)) return null;
        if (!(env.getCastingEntity() instanceof ServerPlayer player)) return null;
        int stage = stage(player);
        if (stage < 0) return null;
        var event = new TrialStartEvent(player, stage);
        MinecraftForge.EVENT_BUS.post(event);
        var record = event.recorded();
        ((TrialEnv) env).autumnfloods$trial(record);
        return record;
    }

    /** view 为 null 表示施法中途抛出了异常。 */
    public void end(CastingVM vm, TrialRecord record, ExecutionClientView view) {
        ((TrialEnv) vm.getEnv()).autumnfloods$trial(null);
        if (view == null) return;
        record.finish(view.getResolutionType().getSuccess());
        MinecraftForge.EVENT_BUS.post(new TrialEndEvent(record));
    }

    public static TrialRecord record(CastingEnvironment env) {
        return ((TrialEnv) env).autumnfloods$trial();
    }

    public static void pattern(TrialRecord record, PatternShapeMatch lookup, boolean inParens) {
        if (!record.needsIds()) return;
        ResourceLocation id;
        Component name = null;
        if (lookup instanceof PatternShapeMatch.Normal normal) id = normal.key.location();
        else if (lookup instanceof PatternShapeMatch.PerWorld perWorld) id = perWorld.key.location();
        else if (lookup instanceof PatternShapeMatch.Special special) {
            id = special.key.location();
            name = special.handler.getName();
        }
        else return;
        record.onPattern(id.toString(), name, inParens);
    }
}

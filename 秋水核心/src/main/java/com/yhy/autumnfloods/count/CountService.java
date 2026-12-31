package com.yhy.autumnfloods.count;

import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraft.resources.ResourceKey;
import java.util.HashMap;
import java.util.ArrayList;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import at.petrak.hexcasting.api.casting.PatternShapeMatch;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect;
import com.yhy.autumnfloods.mixin.count.WispCasterAccess;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import ram.talia.hexal.api.casting.eval.env.WispCastEnv;

/**
 * 施法时只往内存里攒，刻末、查询和存档时并入 {@link CountData}。
 * 开一批时就把存档标脏，存档时 {@link CountData#save} 先并账，停服和自动存档都不丢数。
 */
public final class CountService {
    public static final CountService INSTANCE = new CountService();

    private Map<UUID, Reference2LongOpenHashMap<ResourceKey<?>>> pending = new HashMap<>();
    private final List<PatternFirstCountEvent> firsts = new ArrayList<>();
    private final Map<UUID, Map<String, String>> needs = new HashMap<>();
    // 同一次施法的图案共用一个环境，主人只认一次。
    private CastingEnvironment lastEnv;
    private Reference2LongOpenHashMap<ResourceKey<?>> lastBatch;

    private CountService() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) settle(event.getServer());
        });
        // 停服存档前把首次事件也发完。
        MinecraftForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> settle(event.getServer()));
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            pending.clear();
            firsts.clear();
            needs.clear();
            lastEnv = null;
            lastBatch = null;
        });
    }

    public long get(MinecraftServer server, UUID owner, String id) {
        return current(server).of(owner).getLong(new ResourceLocation(id));
    }

    /**
     * 手册分类页底部的解锁进度：分类 ID 到“已用过 / 本批要用过”。由脚本在进服、首次使用和过段时重算，不存档。
     */
    public void setNeeds(ServerPlayer player, Map<?, ?> needs) {
        Map<String, String> result = new LinkedHashMap<>();
        needs.forEach((category, progress) -> result.put(String.valueOf(category), String.valueOf(progress)));
        if (result.equals(this.needs.put(player.getUUID(), result))) return;
        CountNetwork.sync(player);
    }

    public Map<String, String> needs(ServerPlayer player) {
        return needs.getOrDefault(player.getUUID(), Map.of());
    }

    public Map<String, Long> all(MinecraftServer server, UUID owner) {
        Map<String, Long> result = new LinkedHashMap<>();
        current(server).of(owner).object2LongEntrySet()
                .forEach(e -> result.put(e.getKey().toString(), e.getLongValue()));
        return result;
    }

    /** 清掉某人的全部计数。 */
    public void reset(MinecraftServer server, UUID owner) {
        CountData data = current(server);
        data.of(owner).clear();
        data.setDirty();
        // 清之前攒下、还没发的首次事件一并丢掉
        firsts.removeIf(first -> first.getOwner().equals(owner));
    }

    /** 给某人某图案的次数加一；原来没有记录的照常发首次事件。 */
    public void add(MinecraftServer server, UUID owner, String id) {
        CountData data = current(server);
        data.setDirty();
        if (data.of(owner).addTo(new ResourceLocation(id), 1) == 0)
            firsts.add(new PatternFirstCountEvent(server, owner, id));
    }

    /** 图案执行完、没有事故时记一次。每个图案都走这里，只做内存累加。 */
    public void record(CastingEnvironment env, PatternShapeMatch lookup, List<OperatorSideEffect> sideEffects) {
        // 脚本图案的事故是正常返回带 DoMishap 的结果。
        for (int i = 0, size = sideEffects.size(); i < size; i++)
            if (sideEffects.get(i) instanceof OperatorSideEffect.DoMishap) return;
        ResourceKey<?> key;
        if (lookup instanceof PatternShapeMatch.Normal normal) key = normal.key;
        else if (lookup instanceof PatternShapeMatch.PerWorld perWorld) key = perWorld.key;
        else if (lookup instanceof PatternShapeMatch.Special special) key = special.key;
        else return;
        if (env != lastEnv) open(env);
        if (lastBatch != null) lastBatch.addTo(key, 1);
    }

    private void open(CastingEnvironment env) {
        lastEnv = env;
        UUID owner = owner(env);
        if (owner == null) {
            lastBatch = null;
            return;
        }
        CountData.get(env.getWorld().getServer()).setDirty();
        lastBatch = pending.computeIfAbsent(owner, key -> new Reference2LongOpenHashMap<>());
    }

    /** 把攒着的次数并入存档；首次事件只排队，由刻末发。 */
    void flush(MinecraftServer server, CountData data) {
        lastEnv = null;
        lastBatch = null;
        if (pending.isEmpty()) return;
        var batch = pending;
        pending = new HashMap<>();
        batch.forEach((owner, counts) -> {
            var total = data.of(owner);
            counts.reference2LongEntrySet().fastForEach(e -> {
                ResourceLocation id = e.getKey().location();
                if (total.addTo(id, e.getLongValue()) == 0)
                    firsts.add(new PatternFirstCountEvent(server, owner, id.toString()));
            });
        });
    }

    private CountData current(MinecraftServer server) {
        CountData data = CountData.get(server);
        flush(server, data);
        return data;
    }

    private void settle(MinecraftServer server) {
        if (lastEnv != null || !pending.isEmpty()) current(server);
        if (firsts.isEmpty()) return;
        // 事件处理里可能再施法或查询，先取走队列。
        var events = new ArrayList<>(firsts);
        firsts.clear();
        events.forEach(MinecraftForge.EVENT_BUS::post);
    }

    private static UUID owner(CastingEnvironment env) {
        // 法术环的主人离线时 getCastingEntity 取不到，记录的 UUID 仍在。
        if (env instanceof CircleCastEnv circle) return circle.circleState().caster;
        if (env instanceof WispCastEnv wisp) return ((WispCasterAccess) wisp.getWisp()).autumnfloods$casterId();
        // 分身就是施法的那个玩家，记在它自己名下。
        return env.getCastingEntity() instanceof ServerPlayer player ? player.getUUID() : null;
    }
}

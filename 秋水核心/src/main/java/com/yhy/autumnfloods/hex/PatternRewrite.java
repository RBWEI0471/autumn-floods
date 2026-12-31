package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.math.HexAngle;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.mod.HexTags;
import at.petrak.hexcasting.api.utils.HexUtils;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 改写其他模组图案的笔顺。启动脚本经 {@code AutumnFloods.pattern.rewrite} 登记，
 * 咒法学建查表（{@code PatternRegistryManifest.processRegistry}）前校验并生效；
 * 生效后 {@code ActionRegistryEntry.prototype()} 返回新笔画，查表、手册、界面显示一并更新。
 */
public final class PatternRewrite {
    public static final PatternRewrite INSTANCE = new PatternRewrite();
    private static final Logger LOGGER = LogManager.getLogger("AutumnFloods/PatternRewrite");
    private static final Map<String, Pending> PENDING = new LinkedHashMap<>();
    private static final Map<ActionRegistryEntry, HexPattern> APPLIED = new IdentityHashMap<>();
    private static volatile boolean resolved;

    private PatternRewrite() {}

    private record Pending(String seq, HexDir dir) {}

    /** 该玩家在秋水手册自写图案页里当前已解锁的图案。 */
    public List<String> unlocked(ServerPlayer player) {
        return ManualUnlocks.patterns(player);
    }

    /** 同 {@link #unlocked}，只算列出的章节（条目路径，如 patterns/stack/math）。 */
    public List<String> unlockedIn(ServerPlayer player, List<String> chapters) {
        return ManualUnlocks.patterns(player, chapters::contains);
    }

    /** 秋水手册自写图案页收录的全部图案，不看解锁状态。 */
    public List<String> manual() {
        return ManualUnlocks.patterns(null);
    }

    /** 秋水手册里对该玩家还锁着的章节。 */
    public List<String> lockedChapters(ServerPlayer player) {
        return ManualUnlocks.lockedChapters(player);
    }

    /** 登记一条改写，起笔方向取东。 */
    public void rewrite(String id, String seq) { rewrite(id, seq, null); }

    /** 登记一条改写。{@code dir} 可为 {@code HexDir} 或名称字符串（如 {@code "EAST"}），省略取东，只影响手册里的画法。 */
    public void rewrite(String id, String seq, Object dir) {
        if (resolved) {
            LOGGER.error("笔顺改写 {}：登记晚于咒法学建表，已忽略（只能在启动脚本里登记）", id);
            return;
        }
        HexDir startDir;
        if (dir == null) startDir = HexDir.EAST;
        else if (dir instanceof HexDir d) startDir = d;
        else {
            try {
                startDir = HexDir.valueOf(String.valueOf(dir).trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                LOGGER.error("笔顺改写 {}：起笔方向 '{}' 无效，已忽略", id, dir);
                return;
            }
        }
        if (seq == null) {
            LOGGER.error("笔顺改写 {}：笔顺为空，已忽略", id);
            return;
        }
        if (PENDING.put(id, new Pending(seq, startDir)) != null) {
            LOGGER.warn("笔顺改写 {}：重复登记，以后一次为准", id);
        }
    }

    /** {@code ActionRegistryEntry.prototype()} 的钩子：被改写的条目返回新笔画，否则返回 null。 */
    public static HexPattern override(ActionRegistryEntry entry) {
        return APPLIED.isEmpty() ? null : APPLIED.get(entry);
    }

    /** 在 {@code processRegistry} 开头调用，只处理一次。 */
    public static synchronized void resolve() {
        if (resolved) return;
        resolved = true;
        if (PENDING.isEmpty()) return;
        try {
            doResolve();
        } catch (RuntimeException e) {
            LOGGER.error("笔顺改写：处理登记表时出错，本次改写全部作废", e);
            APPLIED.clear();
        }
    }

    private static void doResolve() {
        Registry<ActionRegistryEntry> registry = IXplatAbstractions.INSTANCE.getActionRegistry();
        Map<ResourceKey<ActionRegistryEntry>, Candidate> candidates = new LinkedHashMap<>();
        for (var e : PENDING.entrySet()) {
            ResourceLocation rl = ResourceLocation.tryParse(e.getKey());
            if (rl == null) {
                LOGGER.error("笔顺改写 {}：注册名格式无效，已跳过", e.getKey());
                continue;
            }
            ResourceKey<ActionRegistryEntry> key = ResourceKey.create(registry.key(), rl);
            ActionRegistryEntry entry = registry.get(key);
            if (entry == null) {
                LOGGER.error("笔顺改写 {}：图案注册名不存在，已跳过", e.getKey());
                continue;
            }
            if (HexUtils.isOfTag(registry, key, HexTags.Actions.PER_WORLD_PATTERN)) {
                LOGGER.error("笔顺改写 {}：属于每个世界随机笔画的图案，不适用，已跳过", e.getKey());
                continue;
            }
            HexPattern pattern;
            try {
                pattern = HexPattern.fromAngles(e.getValue().seq(), e.getValue().dir());
            } catch (IllegalArgumentException | IllegalStateException ex) {
                LOGGER.error("笔顺改写 {}：笔顺 '{}' 无效（只能含 aqweds，且笔画不能走重复的边），已跳过：{}",
                        e.getKey(), e.getValue().seq(), ex.getMessage());
                continue;
            }
            candidates.put(key, new Candidate(entry, pattern));
        }

        // 已占用的笔顺：不参与改写的普通图案（每世界随机的不进查表）。
        Map<List<HexAngle>, ResourceKey<ActionRegistryEntry>> occupied = new HashMap<>();
        for (var key : registry.registryKeySet()) {
            ActionRegistryEntry entry = registry.get(key);
            if (entry == null || candidates.containsKey(key)) continue;
            if (HexUtils.isOfTag(registry, key, HexTags.Actions.PER_WORLD_PATTERN)) continue;
            occupied.putIfAbsent(entry.prototype().getAngles(), key);
        }

        List<ResourceKey<ActionRegistryEntry>> rejected = new ArrayList<>();
        for (var c : candidates.entrySet()) {
            ResourceKey<ActionRegistryEntry> key = c.getKey();
            HexPattern pattern = c.getValue().pattern;
            var clash = occupied.get(pattern.getAngles());
            if (clash != null) {
                LOGGER.error("笔顺改写 {}：新笔顺 '{}' 与 {} 的笔顺重合，已拒绝，保持原笔顺",
                        key.location(), PENDING.get(key.location().toString()).seq(), clash.location());
                rejected.add(key);
                continue;
            }
            String before = c.getValue().entry.prototype().anglesSignature();
            occupied.put(pattern.getAngles(), key);
            APPLIED.put(c.getValue().entry, pattern);
            LOGGER.info("笔顺改写 {}：{} → {}", key.location(), before, pattern.anglesSignature());
        }
        // 被拒绝的条目保持原笔顺；若原笔顺已被别的改写占去，则咒法学会按它自己的规则覆盖。
        for (var key : rejected) {
            ActionRegistryEntry entry = candidates.get(key).entry;
            var clash = occupied.get(entry.prototype().getAngles());
            if (clash != null) {
                LOGGER.warn("笔顺改写 {}：保持的原笔顺已被 {} 的新笔顺占用，咒法学将按其规则覆盖其一",
                        key.location(), clash.location());
            }
        }
        LOGGER.info("笔顺改写：登记 {} 条，生效 {} 条", PENDING.size(), APPLIED.size());
    }

    private record Candidate(ActionRegistryEntry entry, HexPattern pattern) {}
}

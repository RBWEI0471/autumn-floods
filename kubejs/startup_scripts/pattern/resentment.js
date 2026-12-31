// priority:10

global.PatternOperateMap = global.PatternOperateMap || {}

let $ResentmentWarden = Java.loadClass('net.minecraft.world.entity.monster.warden.Warden')
let $ResentmentNeutralMob = Java.loadClass('net.minecraft.world.entity.NeutralMob')
let $ResentmentServerLevel = Java.loadClass('net.minecraft.server.level.ServerLevel')
let $ResentmentMemory = Java.loadClass('net.minecraft.world.entity.ai.memory.MemoryModuleType')
let $ResentmentMemoryStatus = Java.loadClass('net.minecraft.world.entity.ai.memory.MemoryStatus')
let $ResentmentUnit = Java.loadClass('net.minecraft.util.Unit')
let $ResentmentTickPhase = Java.loadClass('net.minecraftforge.event.TickEvent$Phase')
let resentmentMobs = new (Java.loadClass('java.util.HashMap'))()
let resentmentTargetKey = 'autumn_resentment_target'
let resentmentEntityClass = global.loadRawClass('net.minecraft.world.entity.Entity')
// Forge 的 isAlliedTo(Entity)，避免 Rhino 把同名调用映射到 Team 重载。
let resentmentIsAllied = resentmentEntityClass.getMethod('m_7307_', [resentmentEntityClass])

function resentmentCanAttack(mob, target) {
    return target instanceof LivingEntity && target.isAlive() && !resentmentMatches(mob, target.getUuid()) &&
        String(resentmentIsAllied.invoke(mob, [target])) !== 'true' &&
        mob.canAttack(target) && mob.canAttackType(target.getType()) &&
        (!(mob instanceof $ResentmentWarden) || mob.canTargetEntity(target))
}

function resentmentMatches(entity, targetId) {
    return entity != null && targetId.equals(entity.getUuid())
}

function resentmentRemember(mob, targetId) {
    let data = mob.persistentData
    data.putUUID(resentmentTargetKey, targetId)
    resentmentMobs.put(mob, targetId)
}

function resentmentApply(mob, target) {
    let brain = mob.getBrain()
    let targetId = target.getUuid()
    if (mob instanceof $ResentmentWarden) {
        // 缺少潜地冷却时，DIG 在原版活动顺序中先于 FIGHT。
        if (!brain.hasMemoryValue($ResentmentMemory.DIG_COOLDOWN)) {
            brain.setMemoryWithExpiry($ResentmentMemory.DIG_COOLDOWN, $ResentmentUnit.INSTANCE, 1200)
        }
        if (mob.getAngerManagement().getActiveAnger(target) < 80) mob.increaseAngerAt(target, 150, false)
        // setAttackTarget 同时重置音波冷却，只在换目标或丢失目标时调用。
        if (!resentmentMatches(mob.getTarget(), targetId)) mob.setAttackTarget(target)
        return
    }

    if (mob instanceof $ResentmentNeutralMob && !targetId.equals(mob.getPersistentAngerTarget())) {
        mob.setPersistentAngerTarget(targetId)
        mob.startPersistentAngerTimer()
    }
    if (brain.checkMemory($ResentmentMemory.ANGRY_AT, $ResentmentMemoryStatus.REGISTERED) &&
        !targetId.equals(brain.getMemory($ResentmentMemory.ANGRY_AT).orElse(null))) {
        brain.setMemoryWithExpiry($ResentmentMemory.ANGRY_AT, targetId, 600)
    }
    if (brain.checkMemory($ResentmentMemory.ATTACK_TARGET, $ResentmentMemoryStatus.REGISTERED) &&
        !resentmentMatches(brain.getMemory($ResentmentMemory.ATTACK_TARGET).orElse(null), targetId)) {
        brain.eraseMemory($ResentmentMemory.CANT_REACH_WALK_TARGET_SINCE)
        brain.setMemory($ResentmentMemory.ATTACK_TARGET, target)
    }
    if (!resentmentMatches(mob.getTarget(), targetId)) mob.setTarget(target)
}

function resentmentClearTarget(mob, targetId) {
    let brain = mob.getBrain()
    if (brain.checkMemory($ResentmentMemory.ATTACK_TARGET, $ResentmentMemoryStatus.REGISTERED)) {
        let remembered = brain.getMemory($ResentmentMemory.ATTACK_TARGET).orElse(null)
        if (resentmentMatches(remembered, targetId)) brain.eraseMemory($ResentmentMemory.ATTACK_TARGET)
    }
    if (resentmentMatches(mob.getTarget(), targetId)) mob.setTarget(null)
}

global.PatternOperateMap.control = (stack, env) => {
    let args = new Args(stack, 2)
    let mob = args.entity(0)
    let target = args.entity(1)
    ActionJS.helpers.assertEntityInRange(env, mob)
    ActionJS.helpers.assertEntityInRange(env, target)
    if (!(target instanceof LivingEntity)) throw MishapTarget(args.get(1), 0, '一个生物')
    if (!(mob instanceof Mob) || !mob.isAlive() || String(mob.level.dimension) !== String(target.level.dimension) ||
        !resentmentCanAttack(mob, target)) {
        let pigment = new FrozenPigment(Item.of('hexcasting:dye_colorizer_red'), new JavaUUID(0, 0))
        ParticleSpray.burst(mob.eyePosition, 1, 24).sprayParticles(mob.level, pigment)
        return []
    }

    let health = Math.floor(Math.min(mob.getHealth(), target.getHealth()))
    let cost = ActionJS.helpers.requireMedia(env, health * 1000)
    resentmentRemember(mob, target.getUuid())
    resentmentApply(mob, target)
    return [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(mob.eyePosition, 1, 20))
    ]
}

ForgeEvents.onEvent('net.minecraftforge.event.entity.EntityJoinLevelEvent', event => {
    let mob = event.getEntity()
    if (!(event.getLevel() instanceof $ResentmentServerLevel) || !(mob instanceof Mob)) return
    let data = mob.persistentData
    // 入区块时只登记 UUID，在服务端 tick 中查找目标。
    if (data.hasUUID(resentmentTargetKey)) resentmentMobs.put(mob, data.getUUID(resentmentTargetKey))
})

ForgeEvents.onEvent('net.minecraftforge.event.entity.EntityLeaveLevelEvent', event => {
    if (event.getLevel() instanceof $ResentmentServerLevel) resentmentMobs.remove(event.getEntity())
})

ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingChangeTargetEvent', event => {
    let mob = event.getEntity()
    let targetId = resentmentMobs.get(mob)
    if (targetId == null) return
    let target = mob.level.getEntity(targetId)
    if (resentmentCanAttack(mob, target)) event.setNewTarget(target)
})

ForgeEvents.onEvent('net.minecraftforge.event.TickEvent$ServerTickEvent', event => {
    if (!$ResentmentTickPhase.START.equals(event.phase)) return
    let entries = resentmentMobs.entrySet().iterator()
    while (entries.hasNext()) {
        let entry = entries.next()
        let mob = entry.getKey()
        if (!mob.isAlive()) {
            entries.remove()
            continue
        }
        let targetId = entry.getValue()
        let target = mob.level.getEntity(targetId)
        if (target instanceof LivingEntity && target.isDeadOrDying()) {
            mob.persistentData.remove(resentmentTargetKey)
            entries.remove()
        }
        if (resentmentCanAttack(mob, target)) resentmentApply(mob, target)
        else resentmentClearTarget(mob, targetId)
    }
})

ForgeEvents.onEvent('net.minecraftforge.event.server.ServerStoppedEvent', () => resentmentMobs.clear())

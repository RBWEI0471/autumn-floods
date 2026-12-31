// priority:10

global.PatternOperateMap = global.PatternOperateMap || {}

// ==== spells ====
// 幻化
let $IllusionRenderShape = Java.loadClass('net.minecraft.world.level.block.RenderShape')

StartupEvents.registry('block', event => {
    event.create('illusion', 'autumn_illusion')
        .displayName('幻化方块')
        .hardness(0.5)
        .stoneSoundType()
        .textureAll('minecraft:block/glass')
        .redstoneConductor(false)
        .suffocating(false)
        .viewBlocking(false)
        .noItem()
        .noDrops()
})

function illusionSource(level, pos) {
    let state = level.getBlockState(pos)
    if (AutumnFloods.illusion.isIllusionState(state)) return AutumnFloods.illusion.source(level, pos)
    if (state.getRenderShape() !== $IllusionRenderShape.MODEL) return null
    return state
}

global.PatternOperateMap.illusion = (stack, env) => {
    let args = new Args(stack, 2)
    let source = args.vec3(0)
    let destination = args.vec3(1)
    ActionJS.helpers.assertVecInRange(env, destination)
    ActionJS.helpers.assertVecInRange(env, source)
    let destinationPos = BlockPos.containing(destination)
    env.assertPosInRangeForEditing(destinationPos)
    let level = env.world
    if (!level.getBlockState(destinationPos).canBeReplaced())
        throw MishapTarget(args.get(1), 0, '一个可替换的位置')
    let state = illusionSource(level, BlockPos.containing(source))
    if (state == null) throw MishapTarget(args.get(0), 1, '一个使用普通模型的方块')
    // 幻化不收媒质
    if (!AutumnFloods.illusion.place(level, destinationPos, state))
        throw MishapTarget(args.get(1), 0, '一个可替换的位置')
}

// 发射
let $SpellDispenserBlock = Java.loadClass('net.minecraft.world.level.block.DispenserBlock')
let $SpellDispenserSource = Java.loadClass('net.minecraft.core.BlockSourceImpl')
let $SpellDispenserEntity = Java.loadClass('net.minecraft.world.level.block.entity.DispenserBlockEntity')
let $SpellDispenserItemEntity = Java.loadClass('net.minecraft.world.entity.item.ItemEntity')
let $SpellDispenserBehavior = Java.loadClass('net.minecraft.core.dispenser.DispenseItemBehavior')
let spellDispenserRegistry = global.getField($SpellDispenserBlock, 'f_52661_', true)
let spellDispenserFacing = global.getField($SpellDispenserBlock, 'f_52659_', true)

global.PatternOperateMap.dispenser = (stack, env) => {
    let args = new Args(stack, 3)
    let mote = args.get(0)
    if (!(mote instanceof MoteIota)) throw MishapInvalidIota.of(mote, 2, 'class.mote')
    let record = mote.getRecord()
    if (record == null || record.getCount() <= 0) throw MishapTarget(mote, 2, '一个有物品且储存器已加载的物元')

    let origin = args.vec3(1)
    let direction = args.vec3(2)
    ActionJS.helpers.assertVecInRange(env, origin)
    let pos = BlockPos.containing(origin)
    let x = direction.x(), y = direction.y(), z = direction.z()
    let scale = Math.max(Math.abs(x), Math.abs(y), Math.abs(z))
    if (!Number.isFinite(scale) || scale === 0) throw MishapValue(args.get(2), 0, '一个有限的非零向量')
    let facing = Direction.getNearest(x / scale, y / scale, z / scale)

    let behavior = spellDispenserRegistry.get(record.getItem())
    if (behavior === $SpellDispenserBehavior.NOOP) throw MishapTarget(mote, 2, '一个可发射的物品')

    let storage = mote.getItemIndex().getStorage()
    let cost = ActionJS.helpers.requireMedia(env, 1000)
    let spell = new JavaAdapter(RenderedSpell, {
        cast(castEnv, image) {
            let level = castEnv.world
            let state = Blocks.DISPENSER.defaultBlockState().setValue(spellDispenserFacing, facing)
            let dispenser = new $SpellDispenserEntity(pos, state)
            // Forge 运行时的 BlockSourceImpl#getBlockState 和 #getEntity。
            let source = new JavaAdapter($SpellDispenserSource, {
                m_6414_() { return state },
                m_8118_() { return dispenser }
            }, level, pos)

            let item = record.toStack(1)
            if (mote.removeItems(1) != 1) return image
            let store = leftover => {
                if (leftover.isEmpty()) return
                if (MediafiedItemManager.isStorageFull(storage) == false && MoteIota.makeIfStorageLoaded(leftover, storage)) return
                level.addFreshEntity(new $SpellDispenserItemEntity(level, source.x(), source.y(), source.z(), leftover))
            }
            store(behavior.dispense(source, item))
            for (let slot = 0; slot < dispenser.getContainerSize(); slot++) store(dispenser.getItem(slot))
            castEnv.extractMedia(cost, false)
            return image
        }
    })
    return [OperatorSideEffect.AttemptSpell(spell, true, true)]
}

// 囚禁
global.PatternOperateMap.imprison = (stack, env) => {
    let args = new Args(stack, 2)
    let entity = args.entity(0)
    let ticks = args.double(1)
    ActionJS.helpers.assertEntityInRange(env, entity)
    if (!Number.isInteger(ticks) || ticks < 1 || ticks > 2147483647) {
        throw MishapValue(args.get(1), 0, '一个不超过 2147483647 的正整数')
    }

    let cost = ActionJS.helpers.requireMedia(env, ticks * 100)
    let spell = new JavaAdapter(RenderedSpell, {
        cast(castEnv, image) {
            AutumnFloods.imprison.begin(entity, ticks)
            return image
        }
    })
    return [OperatorSideEffect.AttemptSpell(spell, true, true), OperatorSideEffect.ConsumeMedia(cost)]
}

// 傀影
global.PatternOperateMap["simulation"] = (stack, env) => {
    let args = new Args(stack, 3)
    let entity = args.entity(0)
    let named = args.string(1)
    let num = args.double(2)
    let level = env.world
    let name = RL(named)
    ActionJS.helpers.assertEntityInRange(env, entity)
    let damageTotal = entity.persistentData.contains('simulation') ? entity.persistentData.getDouble('simulation') : 0
    if (!(entity instanceof Mob)) throw MishapTarget(args.get(0), 2, '一个生物')
    if (damageTotal >= 4) throw MishapTarget(args.get(0), 2, '一个累计伤害未满四点的实体')
    if (num > (4 - damageTotal)) throw MishapValue(args.get(2), 0, `一个不大于${4 - damageTotal}的正整数`)
    if (num < 1 || !Number.isInteger(num)) throw MishapValue(args.get(2), 0, `一个不大于${4 - damageTotal}的正整数`)
    let simulationId = ResourceLocation.tryParse(name)
    let type = simulationId == null ? null : level.registryAccess().registryOrThrow(Registries.ENTITY_TYPE).getOptional(simulationId).orElse(null)
    let simulation = type == null ? null : type.create(level)
    if (simulation == null) throw MishapValue(args.get(1), 1, '一个有效的实体 ID')
    let cost = ActionJS.helpers.requireMedia(env, 100)
    entity.persistentData.putDouble('simulation', damageTotal + num)
    let overcast = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation("hexcasting:overcast"))
    let dmgTypeRegistry = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
    let dmgType = dmgTypeRegistry.getHolderOrThrow(overcast)
    let source = new DamageSource(dmgType, simulation, simulation)
    entity.attack(source, num)
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(entity.position(), 0.5, 20))
    ]
    return effects
}

// 拆解
global.PatternOperateMap["uncrafting"] = (stack, env) => {
    let args = new Args(stack, 1)
    let entity = args.entity(0)
    let level = env.world
    if (entity.getType() !== "minecraft:item") throw MishapTarget(args.get(0), 0, '一个物品实体')
    // 拆掉之后 iota 还指着这个掉落物，数量别清零
    if (!entity.isAlive()) throw MishapTarget(args.get(0), 0, '一个尚未移除的物品实体')
    ActionJS.helpers.assertEntityInRange(env, entity)
    let itemStack = entity.getItem()
    let itemStackCount = itemStack.count
    let itemPosition = entity.position()
    let recipeManager = level.getRecipeManager()
    let craftingRecipes = recipeManager.getAllRecipesFor(RecipeType.CRAFTING)
    let matchingRecipes = []
    let iterator = craftingRecipes.iterator()
    while (iterator.hasNext()) {
        let recipe = iterator.next()
        let resultItem = recipe.getResultItem(level.registryAccess())
        let count = recipe.getResultItem(level.registryAccess()).count
        if (resultItem.getItem().getId() === itemStack.getItem().getId() && count === 1) {
            matchingRecipes.push(recipe)
        }
    }
    if (matchingRecipes.length === 0) throw MishapTarget(args.get(0), 0, '一个可拆解的物品')
    let randomIndex = Math.floor(Math.random() * matchingRecipes.length)
    let selectedRecipe = matchingRecipes[randomIndex]
    let ingredients = selectedRecipe.getIngredients()
    // 拆解只查单件产出的配方，标签取首件，按稀有度独立掷返还概率。
    let RARITY_PROBABILITIES = {
        "COMMON": 0.8,
        "UNCOMMON": 0.6,
        "RARE": 0.4,
        "EPIC": 0.2
    }
    let drops = []
    for (let i = 0; i < ingredients.size(); i++) {
        let ingredient = ingredients.get(i)
        if (ingredient.isEmpty()) {
            continue
        }
        let itemStack = ingredient.getFirst()
        itemStack = new ItemStack(itemStack.getItem(), itemStackCount)
        let rarity = itemStack.getRarity()
        let probability = RARITY_PROBABILITIES[rarity] || 0
        if (Math.random() < probability) {
            drops.push(itemStack)
        }
    }
    if (drops.length === 0) return
    let cost = ActionJS.helpers.requireMedia(env, 10000)
    entity.remove("killed")
    let block = level.getBlock(itemPosition)
    for (let drop of drops) block.popItem(drop)
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(itemPosition, 0.5, 10))
    ]
    return effects
}

// 撕裂
global.PatternOperateMap["tear"] = (stack, env) => {
    // 速度增量小于 1 时按最低费用收费，伤害只取反向分量。
    let args = new Args(stack, 2)
    let entity = args.entity(0)
    let force = args.vec3(1)
    let player = env.caster
    if (!(entity instanceof Mob)) throw MishapTarget(args.get(0), 1, '一个生物')
    ActionJS.helpers.assertEntityInRange(env, entity)
    let alpha_v = entity.deltaMovement
    let alpha_s = alpha_v.length()
    let tearForce = 0
    if (alpha_s > 0.001) {
        let unitAlpha = alpha_v.normalize()
        let projection = force.dot(unitAlpha)
        if (projection < 0) {
            tearForce = Math.min(alpha_s, Math.abs(projection))
        }
    }
    let omega_v = alpha_v.add(force)
    let omega_s = omega_v.length()
    let delta
    if ((omega_s - alpha_s) >= 1) {
        delta = (omega_s - alpha_s) * 30000
    } else {
        delta = 100
    }
    ActionJS.helpers.requireMedia(env, delta)
    typeHurt(env.world, player, entity, 'minecraft:generic', tearForce * tearForce)
    entity.setDeltaMovement(omega_v)
    entity.hurtMarked = true
    let effects = [
        OperatorSideEffect.ConsumeMedia(delta),
        OperatorSideEffect.Particles(ParticleSpray.burst(entity.position(), 0.5, 60))
    ]
    env.world.runCommandSilent(`playsound minecraft:item.shears.shear ambient @a ${entity.x} ${entity.y} ${entity.z} 0.5 0.8`)
    return effects
}

// 爆炸
global.PatternOperateMap["creeper"] = (stack, env) => {
    // 强度不封顶；费用封顶，强度超过 10 时不记施法者。
    let args = new Args(stack, 2)
    let pos = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, pos)
    let strength = args.double(1)
    let player = env.caster
    let server = env.caster?.server??Utils.server
    let level = env.world
    let delayTicks = Math.min(Math.floor(strength), 20)
    if (strength < 0) throw MishapValue(args.get(1), 0, '一个非负数')
    let cost = ActionJS.helpers.requireMedia(env, Math.min(strength * strength * 10000, 360000))
    if (strength <= 3) {
        level.createExplosion(pos.x(), pos.y(), pos.z())
            .exploder(player)
            .strength(strength)
            .explosionMode("tnt")
            .explode()
    }
    if (10 >= strength && strength > 3) {
        server.scheduleInTicks(delayTicks, () => {
            level.createExplosion(pos.x(), pos.y(), pos.z())
                .exploder(player)
                .causesFire(true)
                .strength(strength)
                .explosionMode("tnt")
                .explode()
        })
    } 
    if (strength > 10) {
        server.scheduleInTicks(delayTicks, () => {
            level.createExplosion(pos.x(), pos.y(), pos.z())
                .causesFire(true)
                .strength(strength)
                .explosionMode("tnt")
                .explode()
        })
    }
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost)
    ]
    return effects
}

// 炼化
global.PatternOperateMap["effect"] = (stack, env) => {
    let args = new Args(stack, 2);
    let source = args.entity(0)
    let target = args.entity(1)
    if (!(source instanceof Mob || source.isPlayer())) throw MishapTarget(args.get(0), 1, '一个生物')
    if (!(target instanceof Mob || target.isPlayer())) throw MishapTarget(args.get(1), 0, '一个生物')
    ActionJS.helpers.assertEntityInRange(env, source)
    ActionJS.helpers.assertEntityInRange(env, target)
    
    let effects = source.getActiveEffects()
    if (effects.isEmpty()) return
    let cost = ActionJS.helpers.requireMedia(env, 100000)
    
    effects.forEach(effect => {
        let effectType = effect.getEffect()
        let duration = effect.getDuration()
        let amplifier = effect.getAmplifier()
        target.potionEffects.add(effectType, duration, amplifier)
    })
    source.removeAllEffects()
    let effectsList = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(source.position(), 1, 20)),
        OperatorSideEffect.Particles(ParticleSpray.burst(target.position(), 1, 20))
    ]
    
    return effectsList
}

// 湮灭
global.PatternOperateMap["annihilation"] = (stack, env) => {
    let args = new Args(stack, 1)
    let vec = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let x = Math.floor(vec.x())
    let y = Math.floor(vec.y())
    let z = Math.floor(vec.z())
    
    let blockPos = new BlockPos(x, y, z)
    env.assertPosInRangeForEditing(blockPos)
    let blockState = level.getBlockState(blockPos)

    if (blockState.isAir()) return

    let cost = ActionJS.helpers.requireMedia(env, 10)
    if (!level.setBlock(blockPos, Blocks.AIR.defaultBlockState(), 3)) return
    return [OperatorSideEffect.ConsumeMedia(cost)]
}

// 补货
global.PatternOperateMap["restock"] = (stack, env) => {
    let args = new Args(stack, 1)
    let villager = args.villager(0)
    ActionJS.helpers.assertEntityInRange(env, villager)
    if (IXplatAbstractions.INSTANCE.isBrainswept(villager)) throw MishapAlreadyBrainswept(villager)
    let data = villager.getNbt()
    let cost = ActionJS.helpers.requireMedia(env, 10000)
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(villager.eyePosition, 1, 20))
    ]
    if (data.Offers) {
        for (var i = 0; i < data.Offers.Recipes.length; i++) {
            data.Offers.Recipes[i].maxUses = NBT.i(32)
            data.Offers.Recipes[i].uses = NBT.i(0)
            data.Offers.Recipes[i].remove('demand')
        }
    }
    villager.setNbt(data)
    let pos = `${villager.x} ${villager.y} ${villager.z}`
    env.world.runCommandSilent(`playsound minecraft:entity.player.levelup ambient @a ${pos} 0.5 0.8`)
    return effects
}

// 时序
global.PatternOperateMap["again"] = (stack, env) => {
    let args = new Args(stack, 1)
    let num = args.double(0)
    if (!(num >= 1 && num <= 24)) {
        throw MishapValue(args.get(0), 0, '一个 1 至 24 之间的数')
    }
    let server = env.caster?.server??Utils.server
    let cost = ActionJS.helpers.requireMedia(env, 10000)
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost)
    ]
    server.runCommandSilent(`time add ${Math.round(num * 1000)}`)
    return effects
}

// 让度
global.PatternOperateMap["merge"] = (stack, env) => {
    let args = new Args(stack, 4)
    let victim = args.brainmerge_target(0)
    ActionJS.helpers.assertEntityInRange(env, victim)
    let inject = args.villager(1)
    ActionJS.helpers.assertEntityInRange(env, inject)
    let tradeIndex1 = args.double(2)
    let tradeIndex2 = args.double(3)
    
    for (let target of [victim, inject]) if (IXplatAbstractions.INSTANCE.isBrainswept(target)) throw MishapAlreadyBrainswept(target)
    let extOffers = victim.offers
    for (let iotaIndex of [2, 3]) {
        let tradeIndex = iotaIndex === 2 ? tradeIndex1 : tradeIndex2
        if (!Number.isInteger(tradeIndex) || tradeIndex < 0 || tradeIndex >= extOffers.length) {
            throw MishapValue(args.get(iotaIndex), 3 - iotaIndex, '一个有效的交易下标')
        }
    }
    let oldData = inject.getVillagerData()
    if (oldData.profession.name() === 'none') throw MishapTarget(args.get(1), 2, '一个有职业的村民')
    let cost = ActionJS.helpers.requireMedia(env, 100000)
    let sideEffects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.cloud(victim.eyePosition, 1, 20)),
        OperatorSideEffect.Particles(ParticleSpray.burst(inject.eyePosition, 1, 100))
    ]

    if (oldData.level < 5) {
        let newLevel = oldData.getLevel() + 1
        inject.setVillagerData(oldData.setLevel(newLevel))
        inject.setVillagerXp([10, 70, 150, 250][newLevel - 2])
        inject.potionEffects.add('regeneration', 40, 0)
    }
    let newOffers = inject.offers
    let selectedOffers = tradeIndex1 === tradeIndex2 ? [extOffers[tradeIndex1]] : [extOffers[tradeIndex1], extOffers[tradeIndex2]]
    for (let offer of selectedOffers) {
        extOffers.remove(offer)
        newOffers.add(offer)
    }
    if (victim.setOffers) victim.setOffers(extOffers)
    inject.setOffers(newOffers)
    let pos = `${victim.x} ${victim.y} ${victim.z}`
    env.world.runCommandSilent(`playsound minecraft:entity.player.levelup ambient @a ${pos} 0.5 0.8`)
    return sideEffects
}

// 箭矢
global.PatternOperateMap["arrow"] = (stack, env) => {
    let args = new Args(stack, 2)
    let pos = args.vec3(0)
    let num = args.double(1)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    if (num != 0 && num != 1 && num != 2 && num != 3 && num != 4 && num != 5) throw MishapValue(args.get(1), 0, '一个 0 到 5 之间的整数')

    ActionJS.helpers.assertVecInRange(env, pos)
    
    let uuid = player.uuid
    let cost = ActionJS.helpers.requireMedia(env, Math.ceil(num * num * 1000))
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(pos, 1, 20))
    ]
    let arrow = new SpectralArrow(env.world, player)
    arrow.mergeNbt({
        NoGravity: true,
        PierceLevel: 6,
        Owner: uuid,
        damage: num,
        pickup: 0,
        life: 1
    })
    arrow.setPos(pos)
    arrow.spawn()
    stack.push(EntityIota(arrow))
    return effects
}

// 凋零伤害（原版效果）
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingHurtEvent', event => {
    let { entity, source, amount } = event
    let isWither = source.getType() === 'wither'
    let health = entity.getHealth()
    if (isWither && health > 2) {
        let truth = entity.getMaxHealth() / 100
        if (truth < amount) return
        entity.setHealth(health - truth)
        event.setCanceled(true)
    }
})

// 召雷
// 召雷只增强潮湿目标：伤害类型不换，只改扣血前的数值。
// 原版闪电伤害来源不带实体，靠紧挨着 thunderHit 的雷击事件记下被召雷劈中的潮湿目标。
let spellStruck = null
let spellStruckDamage = 0
let spellStruckAbsorption = 0

ForgeEvents.onEvent('net.minecraftforge.event.entity.EntityStruckByLightningEvent', event => {
    let wet = AutumnFloods.lightning.isSpell(event.lightning) && event.entity.isInWaterOrRain()
    spellStruck = wet ? event.entity : null
})

function isSpellStrike(event) {
    return spellStruck != null && spellStruck.equals(event.entity)
        && String(event.source.typeHolder().unwrapKey().get().location()) === 'minecraft:lightning_bolt'
}

// 记下护甲结算前的原版雷击值与伤害吸收，并让这一下不受无敌帧限制。
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingAttackEvent', event => {
    if (event.entity.level.isClientSide() || !isSpellStrike(event)) return
    spellStruckDamage = event.amount
    spellStruckAbsorption = event.entity.getAbsorptionAmount()
    event.entity.invulnerableTime = 0
})

ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingDamageEvent', event => {
    global.spellLightningDamage(event)
})

global.spellLightningDamage = event => {
    let entity = event.entity
    if (entity.level.isClientSide() || !isSpellStrike(event)) return
    spellStruck = null
    // 护甲与减伤已经算完，这里整个换掉；伤害吸收按新数值重新抵扣。
    let damage = (spellStruckDamage + entity.getArmorValue()) * entity.getBbHeight()
    let absorbed = Math.min(spellStruckAbsorption, damage)
    entity.setAbsorptionAmount(spellStruckAbsorption - absorbed)
    event.setAmount(damage - absorbed)
    AutumnFloods.paralysis.add(entity, 20, true)
}

// 旅者传送
global.PatternOperateMap["pos"] = (stack, env) => {
    let args = new Args(stack, 2)
    let entity = args.entity(0)
    let pos = args.vec3(1)
    ActionJS.helpers.assertEntityInRange(env, entity)
    if (AutumnFloods.imprison.isImprisoned(entity)) return
    let distance = Math.sqrt(Math.pow(entity.x - pos.x(), 2) + Math.pow(entity.y - pos.y(), 2) + Math.pow(entity.z - pos.z(), 2))
    if (distance > 16) throw MishapValue(args.get(1), 0, '一个距目标不超过 16 格的位置')
    let cost = ActionJS.helpers.requireMedia(env, Math.ceil(Math.pow(distance, 2) * 1000))
    entity.teleportTo(pos.x(), pos.y(), pos.z())
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(pos, 1, 20))
    ]
    return effects
}

// 凝视
global.PatternOperateMap["ender_pearl"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 2)
    let pos = args.vec3(0)
    let dir = args.vec3(1)
    ActionJS.helpers.assertVecInRange(env, pos)
    let dirLength = Math.sqrt(dir.x() * dir.x() + dir.y() * dir.y() + dir.z() * dir.z())
    let vx = 0
    let vy = 0
    let vz = 0
    if (dirLength >= 0.0001) {
        vx = dir.x() / dirLength
        vy = dir.y() / dirLength
        vz = dir.z() / dirLength
    }
    let cost = ActionJS.helpers.requireMedia(env, 10000)
    let pearl = env.world.createEntity("minecraft:ender_pearl")
    pearl.owner = player
    pearl.noGravity = true
    pearl.deltaMovement = new Vec3d(vx, vy, vz)
    pearl.setPosition(pos.x(), pos.y(), pos.z())
    pearl.spawn()
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(pos, 0.5, 20))
    ]
    return effects
}


// 瘟疫
global.PatternOperateMap["plague"] = (stack, env) => {
    // 瘟疫免费。
    let args = new Args(stack, 2)
    let List = afListValues(args.list(0))
    let beneficial = args.bool(1)
    let effect = []
    for (let entityIota of List) {
        let entity = entityIota?.entity
        if (!(entity instanceof Mob)) throw MishapValue(args.get(0), 0, '一个由生物组成的列表')
        ActionJS.helpers.assertEntityInRange(env, entity)
        let activeEffects = entity.getActiveEffects()
        for (let effectInstance of activeEffects) {
            let effectType = effectInstance.getEffect()
            let duration = effectInstance.getDuration()
            let amplifier = effectInstance.getAmplifier()
            if (effectType.isBeneficial() == beneficial) {
                let existingIndex = -1
                for (let i = 0; i < effect.length; i++) {
                    if (effect[i].effectType === effectType) {
                        existingIndex = i
                        break
                    }
                }
                if (existingIndex >= 0) {
                    if (duration > effect[existingIndex].duration) {
                        effect[existingIndex].duration = duration
                    }
                    if (amplifier > effect[existingIndex].amplifier) {
                        effect[existingIndex].amplifier = amplifier
                    }
                } else {
                    effect.push({
                        effectType: effectType,
                        duration: duration,
                        amplifier: amplifier
                    })
                }
            }
        }
    }
    
    for (let entityIota of List) {
        let entity = entityIota?.entity
        if (!(entity instanceof Mob)) continue
        let activeEffects = entity.getActiveEffects()
        let currentHarmfulEffects = []
        for (let effectInstance of activeEffects) {
            let effectType = effectInstance.getEffect()
            if (effectType.isBeneficial() == beneficial) {
                currentHarmfulEffects.push({
                    type: effectType,
                    instance: effectInstance
                })
            }
        }
        if (Math.random() < 0.5) {
            let availableEffects = effect.filter(globalEff => 
                !currentHarmfulEffects.some(currEff => 
                    currEff.type === globalEff.effectType
                )
            )
            if (availableEffects.length > 0) {
                let selected = availableEffects[
                    Math.floor(Math.random() * availableEffects.length)
                ]
                entity.potionEffects.add(
                    selected.effectType,
                    Math.floor(selected.duration / 2),
                    Math.min(selected.amplifier + 1, 255)
                )
            }
        }
        else {
            if (currentHarmfulEffects.length > 0) {
                let selected = currentHarmfulEffects[
                    Math.floor(Math.random() * currentHarmfulEffects.length)
                ]
                let currentInstance = selected.instance
                // -1 是无限时长，翻倍会变成立即过期。
                let newDuration = currentInstance.getDuration() === -1 ? -1 : Math.min(currentInstance.getDuration() * 2, 1000000)
                let newAmplifier = currentInstance.getAmplifier() - 1
                if (newAmplifier >= 0) {
                    entity.removeEffect(selected.type)
                    entity.potionEffects.add(selected.type, newDuration, newAmplifier)
                } else {
                    effect = effect.filter(available => available.effectType !== selected.type)
                    for (let entityIota of List) {
                        let entity = entityIota?.entity
                        if (!(entity instanceof Mob)) continue
                        entity.removeEffect(selected.type)
                    }
                }
            }
        }
    }
}

// 飞升
global.PatternOperateMap["high"] = (stack, env) => {
    // 飞升沿用手册的免费规则。
    let args = new Args(stack, 2)
    let entity = args.entity(0)
    let high = args.double(1)
    ActionJS.helpers.assertEntityInRange(env, entity)
    if (AutumnFloods.imprison.isImprisoned(entity)) return
    let vec = entity.getDeltaMovement()
    let effects = [
        OperatorSideEffect.Particles(ParticleSpray.burst(entity.eyePosition, 1, 20))
    ]
    entity.teleportTo(entity.x, entity.y + high, entity.z)
    entity.setDeltaMovement(vec)
    entity.hurtMarked = true
    return effects
}

// 骑乘
global.PatternOperateMap["ride"] = (stack, env) => {
    let args = new Args(stack, 2)
    let entity_0 = args.entity(0)
    let entity_1 = args.entity(1)
    ActionJS.helpers.assertEntityInRange(env, entity_0)
    ActionJS.helpers.assertEntityInRange(env, entity_1)
    if (entity_0 === entity_1) throw MishapTarget(args.get(1), 0, '另一个实体')
    if (entity_0.isPassenger() && entity_0.getVehicle() === entity_1) {
        entity_0.stopRiding()
        return
    }
    if (entity_1.isPassenger() && entity_1.getVehicle() === entity_0) {
        entity_1.stopRiding()
        return
    }
    entity_0.startRiding(entity_1, true)
    let effects = [
        OperatorSideEffect.Particles(ParticleSpray.burst(entity_0.footPosition, 1, 20))
    ]
    return effects
}

// 标识
global.PatternOperateMap["tags"] = (stack, env) => {
    let args = new Args(stack, 3)
    let entity = args.entity(0)
    let tagName = args.string(1)
    let condition = args.get(2)
    ActionJS.helpers.assertEntityInRange(env, entity)
    if (condition instanceof BooleanIota) {
        condition = args.bool(2)
    } else if (condition instanceof NullIota) {
        condition = null
    } else throw MishapInvalidIota.of(args.get(2), 0, 'class.boolean_null')
    if (tagName === "") {
        if (!(entity instanceof Mob || entity.isPlayer())) throw MishapTarget(args.get(0), 2, '一个生物')
        if (condition == true) {
            entity.potionEffects.add("minecraft:glowing", -1, 0, false, false)
        } else if (condition == false) {
            entity.removeEffect("minecraft:glowing")
        } else if (condition == null) {
            stack.push(BooleanIota(entity.glowing))
        }
    } else {
        let fullTagName = "T_" + tagName
        if (condition == true && !entity.persistentData.contains(fullTagName)) {
            entity.persistentData.putBoolean(fullTagName, true)
        } else if (condition == false && entity.persistentData.contains(fullTagName)) {
            entity.persistentData.remove(fullTagName)
        } else if (condition == null) {
            stack.push(BooleanIota(entity.persistentData.contains(fullTagName)))
        }
    }
}

// 滴定之策略
global.PatternOperateMap["titrate"] = (stack, env) => {
    let single = !(stack.length && stack[stack.length - 1] instanceof StringIota)
    let args = new Args(stack, single ? 1 : 2)
    let entity = args.entity(0)
    let effectId = single ? null : RL(args.string(1))
    ActionJS.helpers.assertEntityInRange(env, entity)
    let effects = entity.isLiving() ? entity.getActiveEffects().toArray() : []
    let ids = []
    for (let i = 0; i < effects.length; i++) {
        let id = String(global.autumnEffectId(effects[i]))
        if (single) {
            ids.push(StringIota.makeUnchecked(id))
        } else if (id === String(effectId)) {
            let result = new $AutumnDictionaryIota()
            result.put(StringIota.makeUnchecked('Duration'), DoubleIota(effects[i].getDuration()))
            result.put(StringIota.makeUnchecked('Amplifier'), DoubleIota(effects[i].getAmplifier()))
            stack.push(result)
            return
        }
    }
    stack.push(single ? ListIota(ids) : NullIota())
}

// 阐述
global.PatternOperateMap["tell"] = (stack, env) => {
    let args = new Args(stack, 2)
    let entity = args.entity(0)
    let any = args.get(1)
    ActionJS.helpers.assertEntityInRange(env, entity)
    if (entity.isPlayer()) {
        entity.sendSystemMessage(any.display())
    } else {
        entity.setCustomNameVisible(true)
        entity.customName = any.display()
    }
}

// 观测：vec 临时运行；vec, bool 加减永久保持；null 列出自己永久保持的区块。
const OBSERVE_LIMIT = 16

global.PatternOperateMap["chunk"] = (stack, env) => {
    let top = stack.length ? stack[stack.length - 1] : null
    let level = env.world
    if (top instanceof NullIota) {
        new Args(stack, 1)
        let player = env.caster
        ActionJS.helpers.requirePlayer(player)
        let chunks = []
        AutumnFloods.observe.list(level, player.uuid).forEach(chunk => {
            chunks.push(Vec3Iota(new Vec3d(chunk.x * 16 + 8, 0, chunk.z * 16 + 8)))
        })
        stack.push(ListIota(chunks))
        return
    }
    let permanent = top instanceof BooleanIota
    let args = new Args(stack, permanent ? 2 : 1)
    let pos = args.vec3(0)
    if (!env.isVecInWorld(pos)) throw new MishapBadLocation(pos, 'out_of_world')
    let x = Math.floor(pos.x()) >> 4
    let z = Math.floor(pos.z()) >> 4
    if (!permanent) {
        let cost = ActionJS.helpers.requireMedia(env, 10)
        AutumnFloods.observe.hold(level, x, z)
        return [OperatorSideEffect.ConsumeMedia(cost)]
    }
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    if (!args.bool(1)) {
        AutumnFloods.observe.release(level, player.uuid, x, z)
        return
    }
    if (AutumnFloods.observe.isForced(level, player.uuid, x, z)) return
    if (AutumnFloods.observe.count(level, player.uuid) >= OBSERVE_LIMIT) {
        throw MishapValue(args.get(0), 1, `另一个已保持的区块（至多 ${OBSERVE_LIMIT} 个）`)
    }
    let cost = ActionJS.helpers.requireMedia(env, 100000)
    AutumnFloods.observe.force(level, player.uuid, x, z)
    return [OperatorSideEffect.ConsumeMedia(cost)]
}

// 观测之纯化
global.PatternOperateMap["chunk_state"] = (stack, env) => {
    let args = new Args(stack, 1)
    let pos = args.vec3(0)
    if (!env.isVecInWorld(pos)) throw new MishapBadLocation(pos, 'out_of_world')
    stack.push(DoubleIota(AutumnFloods.observe.status(env.world, Math.floor(pos.x()) >> 4, Math.floor(pos.z()) >> 4)))
}

// 右键、左键

function clickPattern(stack, env, attack) {
    // 不收媒质，也不看施法范围
    let args = new Args(stack, 2)
    let source = args.get(0)
    let target = args.get(1)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    let slot = null
    if (source instanceof MoteIota) {
        let record = source.getRecord()
        if (record == null || record.getCount() <= 0) throw MishapTarget(source, 1, '一个有物品且储存器已加载的物元')
    } else if (source instanceof DoubleIota) {
        slot = ActionJS.helpers.assertSlot(source, 1)
    } else throw MishapInvalidIota.of(source, 1, 'class.double_mote')

    let entity = null, pos = null, side = null
    if (target instanceof EntityIota) {
        entity = target.entity
    } else if (target instanceof Vec3Iota || target instanceof ListIota) {
        let sided = ActionJS.helpers.sidedPos(env, target, 0, false)
        pos = sided.pos
        side = sided.side
    } else throw MishapInvalidIota.of(target, 0, 'class.entity_vector_sided')

    let spell = new JavaAdapter(RenderedSpell, {
        cast(castEnv) {
            if (slot != null) {
                AutumnFloods.click.useSlot(player, castEnv.world, slot, attack, entity, pos, side)
                return
            }
            let record = source.getRecord()
            if (record == null || record.getCount() <= 0) return
            let storage = source.getItemIndex().getStorage()
            let item = record.toStack(1)
            let rest = AutumnFloods.click.useItem(player, castEnv.world, item.copy(), attack, entity, pos, side)
            // 物品原样时不动物元，避免空点把它拆开。
            if (ItemStack.matches(item, rest) || source.removeItems(1) != 1 || rest.isEmpty()) return
            if (MediafiedItemManager.isStorageFull(storage) == false && MoteIota.makeIfStorageLoaded(rest, storage)) return
            player.drop(rest, false)
        }
    })
    return [OperatorSideEffect.AttemptSpell(spell, true, true)]
}

global.PatternOperateMap.right_click = (stack, env) => clickPattern(stack, env, false)
global.PatternOperateMap.left_click = (stack, env) => clickPattern(stack, env, true)

// 禅定：全服共用的禁生名单，生成拦截在秋水核心。
// DefaultAttributes 在启动期加载会让专服起不来，施法时才取。
let $SpawnBanTypes = Java.loadClass('net.minecraftforge.registries.ForgeRegistries').ENTITY_TYPES
global.PatternOperateMap["peace"] = (stack, env) => {
    let server = env.caster?.server??Utils.server
    let saved = AutumnFloods.spawnban.list(server, 'peace')
    let bans = []
    for (let i = 0; i < saved.size(); i++) bans.push(String(saved.get(i)))

    if (stack.length > 0 && stack[stack.length - 1] instanceof NullIota) stack.pop()
    else {
        let args = new Args(stack, 2)
        let location = ResourceLocation.tryParse(RL(args.string(0)))
        let id = location === null ? null : String(location)
        let index = bans.indexOf(id)
        if (args.bool(1)) {
            if (id === null || id === 'minecraft:player' || !$SpawnBanTypes.containsKey(location)
                    || !Java.loadClass('net.minecraft.world.entity.ai.attributes.DefaultAttributes')
                        .hasSupplier($SpawnBanTypes.getValue(location)))
                throw MishapValue(args.get(0), 1, '一个玩家以外的生物 ID')
            if (index < 0) {
                if (bans.length >= 6) throw MishapJS(['禁生名单已满，至多容纳六种生物'])
                AutumnFloods.spawnban.ban(server, 'peace', id)
                bans.push(id)
            }
        } else if (index >= 0) {
            AutumnFloods.spawnban.unban(server, 'peace', id)
            bans.splice(index, 1)
        }
    }
    stack.push(ListIota(bans.map(ban => StringIota.makeUnchecked(ban))))
}

// 视向
global.PatternOperateMap["yaw"] = (stack, env) => {
    let args = new Args(stack, 2)
    let target = args.entity(0)
    ActionJS.helpers.assertEntityInRange(env, target)
    let vec = args.vec3(1)
    target.lookAt("eyes", vec)
}

// 命名
global.PatternOperateMap["name"] = (stack, env) => {
    let args = new Args(stack, 2)
    let target = args.get(0)
    let nameComponent = args.string(1)
    if (target instanceof EntityIota) {
        let entity = target.entity
        ActionJS.helpers.assertEntityInRange(env, entity)
        if (entity.type === "minecraft:item") {
            let itemStack = entity.getItem()
            itemStack.setHoverName(nameComponent)
        } else if (entity instanceof Mob) {
            entity.customName = nameComponent
            entity.setPersistenceRequired()
        } else throw MishapTarget(args.get(0), 1, '一个物品实体或生物')
    } else if (target instanceof DoubleIota) {
        let player = env.caster
        ActionJS.helpers.requirePlayer(player)
        let slot = target.double
        ActionJS.helpers.assertSlot(args.get(0), 1)
        let item = player.getInventory().getItem(slot)
        if (!item.isEmpty()) {
            item.setHoverName(nameComponent)
        }
    } else throw MishapInvalidIota.of(args.get(0), 1, 'class.double_entity')
}

// 示现
global.PatternOperateMap["vex"] = (stack, env) => {
    let args = new Args(stack, 2)
    let pos = args.vec3(0)
    let ticks = args.double(1)
    if (!Number.isInteger(ticks) || ticks < 1)
        throw MishapValue(args.get(1), 0, '一个正整数')
    ActionJS.helpers.assertVecInRange(env, pos)
    global.addManifestationMarker(env.world, pos, ticks)
}

// 充能
global.PatternOperateMap["redstone_charge"] = (stack, env) => {
    let args = new Args(stack, 3)
    let vec = args.vec3(0)
    let ticks = args.double(1)
    let strong = args.bool(2)
    if (!Number.isSafeInteger(ticks) || ticks < 1)
        throw MishapValue(args.get(1), 1, '一个正整数')
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let pos = BlockPos.containing(vec)
    if (level.getBlockState(pos).isAir()) throw MishapTarget(args.get(0), 2, '一个方块')
    AutumnFloods.signal.charge(level, pos, ticks, strong)
}

// 思绪
// 屏幕点向量：z 为区块，x、y 是相对区块中心的偏移，单位为屏高的 1/81。
function afApparitionPoint(iota, depth) {
    if (!(iota instanceof Vec3Iota)) throw MishapInvalidIota.of(iota, depth, 'class.vector')
    let vector = iota.vec3
    let position = vector.z()
    if (!Number.isInteger(position) || position < 0 || position > 6642) {
        throw MishapValue(iota, depth, '一个 z 为 0 至 6642 整数的屏幕点向量')
    }
    let center = afScreenCell(position)
    return [center[0] / 162, center[1] / 162, vector.x(), vector.y()]
}

global.PatternOperateMap["eye"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 3)
    let point = afApparitionPoint(args.get(0), 2)
    let text = args.string(1)
    AutumnFloods.apparition.text(player, String(args.double(2)), text, point)
}

global.PatternOperateMap["eye_shape"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 3)

    let anchorIota = args.get(0), anchor = null
    if (anchorIota instanceof Vec3Iota) anchor = anchorIota.vec3
    else if (anchorIota instanceof EntityIota) {
        anchor = args.entity(0)
        ActionJS.helpers.assertEntityInRange(env, anchor)
    } else if (!(anchorIota instanceof NullIota)) throw MishapInvalidIota.of(anchorIota, 2, 'class.vector')

    let values = afListValues(args.list(1))
    let key = String(args.double(2))
    let bad = () => MishapValue(args.get(1), 1, '一个由屏幕点向量（或一个向量与一个半径）组成的列表')
    if (values.length === 0) throw bad()
    if (values.length === 2 && values[1] instanceof DoubleIota) {
        let radius = values[1].double
        if (!(radius > 0 && radius < Infinity)) throw bad()
        AutumnFloods.apparition.circle(player, key, afApparitionPoint(values[0], 1), radius, env.world, anchor)
        return
    }
    let points = []
    values.forEach(value => afApparitionPoint(value, 1).forEach(number => points.push(number)))
    AutumnFloods.apparition.path(player, key, points, env.world, anchor)
}

global.PatternOperateMap["eye_style"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    // “null, 编号”是删除。
    if (stack.length >= 2 && stack[stack.length - 2] instanceof NullIota) {
        let args = new Args(stack, 2)
        AutumnFloods.apparition.remove(player, String(args.double(1)))
        return
    }
    let args = new Args(stack, 4)
    let color = 0xFFFFFF
    if (!(args.get(0) instanceof NullIota)) {
        let rgb = afCanvasAppearanceVector(args.get(0), 3, [64, 64, 64], '一个分量为 0 至 64 的整数 RGB 向量')
            .map(value => Math.round(value * 255 / 64))
        color = (rgb[0] << 16) | (rgb[1] << 8) | rgb[2]
    }
    let seconds = Infinity
    if (!(args.get(1) instanceof NullIota)) {
        seconds = args.double(1)
        if (!(seconds > 0)) throw MishapValue(args.get(1), 2, '一个正数')
    }
    let size = args.double(2)
    if (!(size > 0 && size < Infinity)) throw MishapValue(args.get(2), 1, '一个正数')
    AutumnFloods.apparition.style(player, String(args.double(3)), color, seconds, size)
}

// ==== contain ====
// 寻思
global.PatternOperateMap["backpack"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    let args = new Args(stack, 1)
    let num = args.double(0)
    if (num < 1 || num > 8 || !Number.isInteger(num)) throw MishapValue(args.get(0), 0, '一个 1 到 8 之间的整数')

    let dataKey = 'bigChestItems_' + num
    let isNew = !player.persistentData.contains(dataKey)
    let cost = isNew ? ActionJS.helpers.requireMedia(env, 100000) : 0
    global.autumnOpenBackpack(player, dataKey)

    if (isNew) {
        let effects = [
            OperatorSideEffect.ConsumeMedia(cost),
            OperatorSideEffect.Particles(ParticleSpray.burst(player.position(), 0.5, 20))
        ]
        return effects
    } else {
        let effects = [
            OperatorSideEffect.Particles(ParticleSpray.burst(player.position(), 0.5, 20))
        ]
        return effects
    }
}

// 上传、集成、容止、枢送都不收媒质
// 上传
global.PatternOperateMap["cloud"] = (stack, env, img) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 1)
    args.double(0)
    let num = ActionJS.helpers.assertSlot(args.get(0), 0)

    let boundStorage = resolveMoteStorage(img, player)
    if (!MediafiedItemManager.isStorageLoaded(boundStorage)) throw MishapNoBoundStorage('storage_unloaded')
    if (MediafiedItemManager.isStorageFull(boundStorage)) throw MishapStorageFull(boundStorage)
    
    let inventory = player.getInventory()
    let itemStack = inventory.getItem(num)
    if (itemStack.isEmpty()) return
    
    let mote = MoteIota.makeIfStorageLoaded(itemStack, boundStorage)
    if (mote == null) throw MishapNoBoundStorage('storage_unloaded')
    inventory.setItem(num, ItemStack.EMPTY)
    stack.push(mote)
}

// 下载
global.PatternOperateMap["download"] = (stack, env) => {
    let args = new Args(stack, 2)
    let mote = args.get(0)
    args.double(1)
    let slot = ActionJS.helpers.assertSlot(args.get(1), 0)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    if (!(mote instanceof MoteIota)) throw MishapInvalidIota.of(args.get(0), 1, 'class.mote')
    let record = mote.getRecord()
    if (record == null) throw MishapTarget(mote, 1, '一个有物品且储存器已加载的物元')

    // 下载到指定槽位：空槽位直接放入，同种物品补到堆叠上限，别的物品是事故。
    let inventory = player.getInventory()
    let held = inventory.getItem(slot)
    let item = record.toStack(1)
    if (!held.isEmpty() && !ItemStack.isSameItemSameTags(held, item)) throw MishapValue(args.get(1), 0, '一个空的或放着同种物品的槽位')
    let room = item.getMaxStackSize() - (held.isEmpty() ? 0 : held.getCount())
    let amount = Math.min(room, Number(record.getCount()))
    if (amount <= 0) return
    let moved = mote.removeItems(amount)
    if (moved <= 0) return
    if (held.isEmpty()) {
        item.setCount(moved)
        inventory.setItem(slot, item)
    } else held.grow(moved)
}

// 质元之精思
global.PatternOperateMap["motes"] = (stack, env, img) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    let boundStorage = resolveMoteStorage(img, player)
    
    let allRecords = MediafiedItemManager.getAllRecords(boundStorage)
    if (!allRecords || allRecords.isEmpty()) {
        stack.push(ListIota([]))
        return
    }
    
    stack.push(ListIota(motesOf(allRecords)))
}

// 合质之精思
global.PatternOperateMap["get_all_motes"] = (stack, env, img) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    let boundStorage = resolveMoteStorage(img, player)
    let itemTypes = MediafiedItemManager.getAllContainedItemTypes(boundStorage)
    if (!itemTypes) {
        stack.push(ListIota([]))
        return
    }
    let nameList = []
    let iterator = itemTypes.iterator()
    while (iterator.hasNext()) {
        let itemType = iterator.next()
        if (itemType && itemType.id) {
            nameList.push(StringIota.makeUnchecked(itemType.id))
        }
    }
    stack.push(ListIota(nameList))
}

// 合质之纯化
global.PatternOperateMap["get_contained_motes"] = (stack, env, img) => {
    let args = new Args(stack, 1)
    let input = args.get(0)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    let boundStorage = resolveMoteStorage(img, player)
    
    let itemId = null
    if (input instanceof MoteIota) {
        itemId = String(requireMoteRecord(input, 0).item.getId())
    } else if (input instanceof StringIota) {
        itemId = RL(input.getString())
    } else throw MishapInvalidIota.of(args.get(0), 0, 'class.string_mote')
    if (!itemId) {
        stack.push(ListIota([]))
        return
    }
    let matchingRecords = MediafiedItemManager.getItemRecordsMatching(boundStorage, itemId)
    if (!matchingRecords) {
        stack.push(ListIota([]))
        return
    }
    stack.push(ListIota(motesOf(matchingRecords)))
}

// 冲积之提整
global.PatternOperateMap["get_contain"] = (stack, env) => {
    let args = new Args(stack, 3)
    let vec = args.get(0)
    let mode = args.get(1)
    let bool = args.get(2)
    
    let pos
    let side
    let sided_pos = containerPosition(env, args.get(0), 2)
    pos = sided_pos.pos
    side = sided_pos.side
    let condition
    if (bool instanceof NullIota) {
        condition = null
    } else if (bool instanceof BooleanIota) {
        condition = bool.bool
    } else throw MishapInvalidIota.of(args.get(2), 0, 'class.boolean_null')
    let modes = matchMode(args.get(1), 1)
    let container = requireContainer(env, args.get(0), 2, pos)
    let slots = containerFaceSlots(container, side)
    if (condition == null) {
        if (mode instanceof DoubleIota) {
            let num = mode.double
            if (mode instanceof DoubleIota) {
                if (num == 0) {
                    let slotList = slots.map(slot => DoubleIota(slot))
                    stack.push(ListIota(slotList))
                } else if (num > 0) {
                    let nonEmptySlots = []
                    for (let slot of slots) {
                        let itemStack = container.getItem(slot)
                        if (!itemStack.isEmpty()) {
                            nonEmptySlots.push(DoubleIota(slot))
                        }
                    }
                    stack.push(ListIota(nonEmptySlots))
                } else {
                    let emptySlots = []
                    for (let slot of slots) {
                        let itemStack = container.getItem(slot)
                        if (itemStack.isEmpty()) {
                            emptySlots.push(DoubleIota(slot))
                        }
                    }
                    stack.push(ListIota(emptySlots))
                }
            }
        } else if (mode instanceof StringIota) {
            let name = []
            for (let slot of slots) {
                let itemStack = container.getItem(slot)
                if (!itemStack.isEmpty()) {
                    name.push(StringIota.makeUnchecked(itemStack.item.getId()))
                }
            }
            stack.push(ListIota(name))
        } else if (mode instanceof $AutumnDictionaryIota) {
            let items = []
            for (let slot of slots) {
                let itemStack = container.getItem(slot)
                if (!itemStack.isEmpty()) items.push(AutumnFloods.data.item(itemStack))
            }
            stack.push(ListIota(items))
        }
    } else {
        if (mode instanceof DoubleIota) {
            if (!slots.includes(modes)) {
                stack.push(NullIota())
                return
            }
            let itemStack = container.getItem(modes)
            if (itemStack.isEmpty()) {
                stack.push(NullIota())
                return
            }
            if (!condition) {
                stack.push(StringIota.makeUnchecked(itemStack.item.getId()))
            } else {
                stack.push(AutumnFloods.data.item(itemStack))
            }
        } else if (mode instanceof StringIota) {
            let foundItems = []
            for (let slot of slots) {
                let itemStack = container.getItem(slot)
                if (!itemStack.isEmpty() && itemStack.item.getId() == modes) {
                    if (!condition) {
                        foundItems.push(DoubleIota(slot))
                    } else {
                        foundItems.push(AutumnFloods.data.item(itemStack))
                    }
                }
            }
            stack.push(ListIota(foundItems))
        } else {
            let foundSlots = []
            for (let slot of slots) {
                let itemStack = container.getItem(slot)
                if (!itemMatches(itemStack, modes)) continue
                foundSlots.push(condition ? StringIota.makeUnchecked(itemStack.item.getId()) : DoubleIota(slot))
            }
            stack.push(ListIota(foundSlots))
        }
    }
}

// 物品键值「包含」条件键值即匹配。
function itemMatches(itemStack, condition) {
    return !itemStack.isEmpty() && AutumnFloods.data.contains(AutumnFloods.data.item(itemStack), condition)
}

function transferSlotCondition(iota) {
    if (iota instanceof BooleanIota) return iota.bool
    if (!(iota instanceof DoubleIota)) throw MishapInvalidIota.of(iota, 1, 'class.double_boolean')
    let slot = iota.double
    if (!Number.isInteger(slot)) throw MishapValue(iota, 1, '一个整数槽位编号')
    return slot
}

// 容器图案的匹配参数：数（槽位或模式）、串（物品 ID）、键值。
function matchMode(mode, depth) {
    if (mode instanceof DoubleIota) return mode.double
    if (mode instanceof $AutumnDictionaryIota) return mode
    if (mode instanceof StringIota) return RL(mode.getString())
    throw MishapInvalidIota.of(mode, depth, 'class.double_string_dict')
}

function requireContainer(env, iota, depth, pos) {
    let blockPos = new BlockPos(Math.floor(pos.x()), Math.floor(pos.y()), Math.floor(pos.z()))
    let container = env.world.getBlockEntity(blockPos)
    if (!container || !(container instanceof Container)) throw MishapTarget(iota, depth, '一个物品容器', env.world.getBlockState(blockPos).getBlock().getName())
    return container
}

// 按匹配参数挑出非空槽位。
function matchingSlots(container, slots, mode, modes) {
    if (mode instanceof DoubleIota) {
        if (!slots.includes(modes)) return []
        let items = container.getItem(modes)
        return items.isEmpty() ? [] : [{ slot: modes, stack: items }]
    }
    let found = []
    for (let slotIdx of slots) {
        let items = container.getItem(slotIdx)
        let matched = mode instanceof StringIota ? !items.isEmpty() && items.item.getId() == modes : itemMatches(items, modes)
        if (matched) found.push({ slot: slotIdx, stack: items })
    }
    return found
}

function motesOf(records) {
    let results = []
    let iterator = records.keySet().iterator()
    while (iterator.hasNext()) results.push(new MoteIota(iterator.next()))
    return results
}

function resolveMoteStorage(img, player) {
    if (img.userData && img.userData.contains(MoteIota.TAG_TEMP_STORAGE)) {
        return img.userData.getUUID(MoteIota.TAG_TEMP_STORAGE)
    }
    let storage = MediafiedItemManager.getBoundStorage(player)
    if (!storage) throw MishapNoBoundStorage()
    return storage
}

function containerPosition(env, iota, index) {
    let sided = ActionJS.helpers.sidedPos(env, iota, index, false)
    if (!env.isVecInWorld(sided.pos)) throw new MishapBadLocation(sided.pos, 'out_of_world')
    return sided
}

function containerFaceSlots(container, side) {
    let slots = []
    if (side.distanceToSqr(Vec3d.ZERO) >= 0.01 && container instanceof WorldlyContainer) {
        let direction = Direction.getNearest(side.x(), side.y(), side.z())
        let allowed = container.getSlotsForFace(direction)
        for (let index = 0; index < allowed.length; index++) slots.push(allowed[index])
    } else {
        for (let slot = 0; slot < container.containerSize; slot++) slots.push(slot)
    }
    return slots
}

function transferIntoSlots(container, slots, condition, sourceStack, count, sourceSlot) {
    let ordered = slots
    if (typeof condition === 'number' && slots.includes(condition)) {
        ordered = [condition].concat(slots.filter(slot => slot !== condition))
    } else if (condition === true) {
        let matching = []
        let empty = []
        for (let slot of slots) {
            let target = container.getItem(slot)
            if (target.isEmpty()) empty.push(slot)
            else if (ItemStack.isSameItemSameTags(target, sourceStack)) matching.push(slot)
        }
        ordered = matching.concat(empty)
    }

    let transferred = 0
    for (let slot of ordered) {
        if (transferred >= count) break
        if (slot === sourceSlot) continue
        let target = container.getItem(slot)
        let empty = target.isEmpty()
        if (!empty && !ItemStack.isSameItemSameTags(target, sourceStack)) continue
        let capacity = Math.min(container.getMaxStackSize(), (empty ? sourceStack : target).getMaxStackSize())
        let amount = Math.min(count - transferred, capacity - target.getCount())
        if (amount <= 0) continue
        let inserted = empty ? sourceStack.copy() : target.copy()
        inserted.setCount(target.getCount() + amount)
        container.setItem(slot, inserted)
        transferred += amount
    }
    return transferred
}

// 容止
global.PatternOperateMap["contain_contain"] = (stack, env) => {
    let args = new Args(stack, 5)
    let vec1 = args.get(0)
    let vec2 = args.get(1)
    let mode = args.get(2)
    let toslot = args.get(3)
    let count = args.double(4)
    let pos1, side1
    let sided_pos1 = containerPosition(env, args.get(0), 4)
    pos1 = sided_pos1.pos
    side1 = sided_pos1.side
    let pos2, side2
    let sided_pos2 = containerPosition(env, args.get(1), 3)
    pos2 = sided_pos2.pos
    side2 = sided_pos2.side
    let modes = matchMode(args.get(2), 2)
    let condition = transferSlotCondition(toslot)
    let container1 = requireContainer(env, args.get(0), 4, pos1)
    let container2 = requireContainer(env, args.get(1), 3, pos2)
    let slots1 = containerFaceSlots(container1, side1)
    let slots2 = containerFaceSlots(container2, side2)
    let itemStacks = matchingSlots(container1, slots1, mode, modes)
    let totalTransferred = 0
    let sameContainer = container1.equals(container2)
    for (let itemInfo of itemStacks) {
        let remaining = Math.min(Math.floor(count) - totalTransferred, itemInfo.stack.getCount())
        if (!(remaining > 0)) break
        let sourceSlot = itemInfo.slot
        let source = container1.getItem(sourceSlot)
        let transferred = transferIntoSlots(container2, slots2, condition, source, remaining, sameContainer ? sourceSlot : -1)
        if (transferred > 0) {
            source.shrink(transferred)
            container1.setItem(sourceSlot, source.isEmpty() ? ItemStack.EMPTY : source)
            totalTransferred += transferred
        }
    }
    stack.push(DoubleIota(totalTransferred))
}

// 物流
global.PatternOperateMap["contain_mote"] = (stack, env, img) => {
    let args = new Args(stack, 3)
    let vec1 = args.get(0)
    let mode = args.get(1)
    let count = Math.floor(args.double(2))

    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let boundStorage = resolveMoteStorage(img, player)
    if (MediafiedItemManager.isStorageFull(boundStorage) != false) throw MishapStorageFull(boundStorage)

    let pos1, side1
    let sided_pos1 = containerPosition(env, args.get(0), 2)
    pos1 = sided_pos1.pos
    side1 = sided_pos1.side

    let modes = matchMode(args.get(1), 1)
    let container1 = requireContainer(env, args.get(0), 2, pos1)
    let slots1 = containerFaceSlots(container1, side1)
    
    if (mode instanceof DoubleIota && !slots1.includes(modes)) return
    let itemStacks = matchingSlots(container1, slots1, mode, modes)
    let totalItemsToTransfer = 0
    for (let itemInfo of itemStacks) {
        if (itemInfo.stack.isEmpty()) continue
        totalItemsToTransfer += Math.min(count - totalItemsToTransfer, itemInfo.stack.getCount())
    }
    let moteList = []
    for (let itemInfo of itemStacks) {
        let allRecords = MediafiedItemManager.getAllRecords(boundStorage)
        let usedSlots = allRecords ? allRecords.size() : 0
        if (totalItemsToTransfer <= 0 || usedSlots >= HexalConfig.getServer().getMaxRecordsInMediafiedStorage()) break
        let sourceSlot = itemInfo.slot
        let sourceStack = itemInfo.stack
        let toTransfer = Math.min(totalItemsToTransfer, sourceStack.getCount())
        let transferStack = sourceStack.copy()
        transferStack.setCount(toTransfer)
        let mote = MoteIota.makeIfStorageLoaded(transferStack, boundStorage)
        if (mote) {
            sourceStack.shrink(toTransfer)
            if (sourceStack.isEmpty()) {
                container1.setItem(sourceSlot, ItemStack.EMPTY)
            } else {
                container1.setItem(sourceSlot, sourceStack)
            }
            moteList.push(mote)
            totalItemsToTransfer -= toTransfer
        }
    }
    stack.push(ListIota(moteList))
}

// 枢送
global.PatternOperateMap["mote_contain"] = (stack, env, img) => {
    let args = new Args(stack, 4)
    let vec1 = args.get(0)
    let mote = args.get(1)
    let toslot = args.get(2)
    let count = args.double(3)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let boundStorage = resolveMoteStorage(img, player)
    let pos1, side1
    let sided_pos1 = containerPosition(env, args.get(0), 3)
    pos1 = sided_pos1.pos
    side1 = sided_pos1.side
    let condition = transferSlotCondition(toslot)
    let container1 = requireContainer(env, args.get(0), 3, pos1)
    let slots = containerFaceSlots(container1, side1)
    let motes = []
    if (mote instanceof MoteIota) {
        requireMoteRecord(mote, 2)
        motes.push(mote)
    } else {
        if (mote instanceof StringIota) {
            let records = MediafiedItemManager.getItemRecordsMatching(boundStorage, RL(mote.getString()))
            if (records) {
                let iterator = records.keySet().iterator()
                while (iterator.hasNext()) motes.push(new MoteIota(iterator.next()))
            }
        } else if (mote instanceof $AutumnDictionaryIota) {
            let records = MediafiedItemManager.getAllRecords(boundStorage)
            if (records) {
                let iterator = records.keySet().iterator()
                while (iterator.hasNext()) {
                    let candidate = new MoteIota(iterator.next())
                    let data = AutumnFloods.data.item(candidate.getItem(), candidate.getCount(), candidate.getTag())
                    if (AutumnFloods.data.contains(data, mote)) motes.push(candidate)
                }
            }
        } else throw MishapInvalidIota.of(args.get(1), 2, 'class.string_mote_dict')
    }

    let totalTransferred = 0
    for (let mote of motes) {
        let remaining = Math.min(Math.floor(count) - totalTransferred, mote.getCount())
        if (!(remaining > 0)) continue
        // 用物元记录还原物品，保留附魔、名称等标签。
        let item = mote.getRecord().toStack(1)
        let transferred = transferIntoSlots(container1, slots, condition, item, remaining, -1)
        if (transferred > 0) {
            mote.removeItems(transferred)
            totalTransferred += transferred
        }
        if (totalTransferred >= count) break
    }
    stack.push(DoubleIota(totalTransferred))
}

// 检验
global.PatternOperateMap["recipes"] = (stack, env) => {
    let args = new Args(stack, 1)
    let string = args.string(0)
    string = RL(string)
    let level = env.world
    let recipeManager = level.getRecipeManager()
    let craftingRecipes = recipeManager.getAllRecipesFor(RecipeType.CRAFTING)
    let matchingRecipes = []
    let iterator = craftingRecipes.iterator()
    while (iterator.hasNext()) {
        let recipe = iterator.next()
        let resultItem = recipe.getResultItem(level.registryAccess())
        if (resultItem.getItem().getId() === string) {
            matchingRecipes.push(recipe)
        }
    }
    if (matchingRecipes.length === 0) {
        stack.push(NullIota())
        return
    }
    let list = []
    for (let i = 0; i < matchingRecipes.length; i++) {
        let selectedRecipe = matchingRecipes[i]
        let ingredients = selectedRecipe.getIngredients()
        let result = []
        if (selectedRecipe instanceof IShapedRecipe) {
            let width = selectedRecipe.getRecipeWidth()
            let height = selectedRecipe.getRecipeHeight()
            for (let row = 0; row < 3; row++) {
                for (let column = 0; column < 3; column++) {
                    let ingredient = row < height && column < width ? ingredients.get(row * width + column) : null
                    result.push(inspectionIngredientId(ingredient))
                }
            }
        } else {
            for (let ingredient of ingredients) result.push(inspectionIngredientId(ingredient))
        }
        list.push(StringIota.makeUnchecked(result.join(',')))
    }
    stack.push(ListIota(list))
}

function inspectionIngredientId(ingredient) {
    // 可选材料沿用第一种。
    return ingredient == null || ingredient.isEmpty() ? '*' : ingredient.getFirst().getItem().getId()
}

// 集成
global.PatternOperateMap["recipe"] = (stack, env, img) => {
    let args = new Args(stack, 2)
    let recipeString = args.string(0)
    let recipeCount = args.double(1)
    if (!Number.isInteger(recipeCount) || recipeCount <= 0) throw MishapValue(args.get(1), 0, '一个正整数')
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let level = env.world

    let boundStorage = resolveMoteStorage(img, player)
    let reference = MediafiedItemManager.getStorage(boundStorage)
    let storage = reference == null ? null : reference.get()
    if (!storage) throw MishapNoBoundStorage('storage_unloaded')
    let freeSlots = HexalConfig.getServer().getMaxRecordsInMediafiedStorage() - storage.getStoredItems().size()

    // 注册名外层的引号可有可无：整串套一层，或逐项各套一层，单双引号都认
    let recipeText = String(recipeString)
    let unwrapped = RL(recipeText)
    if (unwrapped !== recipeText && unwrapped.indexOf('"') < 0 && unwrapped.indexOf("'") < 0) recipeText = unwrapped
    let inputItems = recipeText.split(',')
    if (inputItems.length > 9) {
        stack.push(NullIota())
        return
    }

    let items = new Array(9).fill("*")
    for (let i = 0; i < inputItems.length && i < 9; i++) {
        items[i] = inputItems[i]
    }

    let recipeList = []
    for (let row = 0; row < 3; row++) {
        let rowItems = []
        for (let col = 0; col < 3; col++) {
            let itemId = RL(items[row * 3 + col])
            if (itemId === "*") {
                rowItems.push(null)
            } else {
                rowItems.push(itemId)
            }
        }
        recipeList.push(rowItems)
    }

    let containerAccess = ContainerLevelAccess.create(level, player.blockPosition())
    let craftingMenu = new CraftingMenu(0, player.getInventory(), containerAccess)
    let container = new TransientCraftingContainer(craftingMenu, 3, 3)
    
    for (let row = 0; row < 3; row++) {
        for (let col = 0; col < 3; col++) {
            let itemId = recipeList[row][col]
            let stack = ItemStack.EMPTY
            
            if (itemId !== null) {
                if (!/^[a-z0-9/:._-]*$/.test(itemId)) throw MishapValue(args.get(0), 1, '一个只含有效物品 ID 的配方')
                stack = Item.of(itemId).withCount(1)
            }
            
            container.setItem(row * 3 + col, stack)
        }
    }
    
    let recipeManager = level.recipeManager
    let recipes = recipeManager.getAllRecipesFor(RecipeType.CRAFTING)
    let recipeIterator = recipes.iterator()
    let matchedRecipe = null

    while (recipeIterator.hasNext()) {
        let recipe = recipeIterator.next()
        if (recipe.matches(container, level)) {
            matchedRecipe = recipe
            break
        }
    }
    
    if (!matchedRecipe) {
        stack.push(NullIota())
        return
    }
    
    let resultStack = matchedRecipe.assemble(container, level.registryAccess())
    if (resultStack.isEmpty()) {
        stack.push(NullIota())
        return
    }
    let outputs = [{ item: resultStack, count: recipeCount * resultStack.getCount() }]
    for (let remainder of matchedRecipe.getRemainingItems(container)) {
        if (remainder.isEmpty()) continue
        let sameRemainder = outputs.slice(1).find(entry => ItemStack.isSameItemSameTags(entry.item, remainder))
        if (sameRemainder) sameRemainder.count += recipeCount * remainder.getCount()
        else outputs.push({ item: remainder, count: recipeCount * remainder.getCount() })
    }

    // 枢纽每次存入都占一个新储位，先为产物和剩余物留足空位。
    let requiredSlots = outputs.reduce((sum, entry) => sum + Math.ceil(entry.count / entry.item.getMaxStackSize()), 0)
    if (requiredSlots > freeSlots) throw MishapStorageFull(boundStorage)

    // 同一物品有多种写法，归一成注册全名再分组，否则各组会重复认领同一批物元。
    let materialCounts = {}
    let materialNames = {}
    for (let row = 0; row < 3; row++) {
        for (let col = 0; col < 3; col++) {
            let itemId = recipeList[row][col]
            if (itemId !== null) {
                let item = Item.of(itemId)
                let key = item.isEmpty() ? itemId : String(item.id)
                materialCounts[key] = (materialCounts[key] || 0) + 1
                if (!materialNames[key]) materialNames[key] = itemId
            }
        }
    }
    
    let missing = []
    let inputs = []
    // 与原配方规则一致，集成按物品 ID 选材料。
    for (let itemId in materialCounts) {
        let remaining = materialCounts[itemId] * recipeCount
        let records = MediafiedItemManager.getItemRecordsMatching(boundStorage, itemId)
        if (records) {
            let iterator = records.entrySet().iterator()
            while (iterator.hasNext() && remaining > 0) {
                let entry = iterator.next()
                let count = Math.min(remaining, entry.getValue().getCount())
                inputs.push({ mote: new MoteIota(entry.getKey()), count: count })
                remaining -= count
            }
        }
        for (let i = 0; i < remaining; i++) missing.push(StringIota.makeUnchecked(materialNames[itemId]))
    }
    if (missing.length > 0) {
        stack.push(ListIota(missing))
        return
    }

    let moteList = []
    for (let entry of outputs) {
        let maxStackSize = entry.item.getMaxStackSize()
        for (let remaining = entry.count; remaining > 0; remaining -= maxStackSize) {
            let item = entry.item.copy()
            item.setCount(Math.min(remaining, maxStackSize))
            let index = storage.assignItem(new ItemRecord(item))
            if (entry === outputs[0]) moteList.push(new MoteIota(index))
        }
    }
    for (let input of inputs) input.mote.removeItems(input.count)
    storage.setChanged()
    stack.push(ListIota(moteList))
}

// 取样
global.PatternOperateMap["coring"] = (stack, env) => {
    // 时运等级可省略，栈顶是数时才取两个参数
    let hasLevel = stack.length > 0 && stack[stack.length - 1] instanceof DoubleIota
    let args = new Args(stack, hasLevel ? 2 : 1)
    let vec = args.vec3(0)
    let fortune = hasLevel ? args.double(1) : 0
    if (hasLevel && (!Number.isInteger(fortune) || fortune <= 0)) throw MishapValue(args.get(1), 0, '一个正整数')
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let blockPos = new BlockPos(Math.floor(vec.x()), Math.floor(vec.y()), Math.floor(vec.z()))
    env.assertPosInRangeForEditing(blockPos)
    let blockState = level.getBlockState(blockPos)
    if (blockState.isAir()) return
    let cost = ActionJS.helpers.requireMedia(env, hasLevel ? fortune * fortune * 1250 : 2500)

    // 附魔写进 NBT 构造：.enchant() 会返回新栈，丢返回值就等于没附魔
    let enchId = hasLevel ? 'minecraft:fortune' : 'minecraft:silk_touch'
    let enchLv = hasLevel ? fortune : 1
    // lvl 不带类型后缀：超出 short 的数带 s 会被读成字符串
    let tool = Item.of('minecraft:diamond_pickaxe', '{Enchantments:[{id:"' + enchId + '",lvl:' + enchLv + '}]}')

    let drops = Java.loadClass('net.minecraft.world.level.block.Block').getDrops(blockState, level, blockPos, level.getBlockEntity(blockPos), null, tool)
    if (!level.destroyBlock(blockPos, false)) return
    for (let i = 0; i < drops.size(); i++) {
        let drop = drops.get(i)
        if (!drop.isEmpty()) level.getBlock(vec).popItem(drop)
    }
    return [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(vec, 0.5, 8))
    ]
}

// 拒斥
let GUARD_PARTICLE_REMOVE = 'minecraft:smoke'

function guardOutlineBurst(server, dimension, minX, minY, minZ, maxX, maxY, maxZ, particle, repeats, interval) {
    let x0 = minX, x1 = maxX + 1
    let y0 = minY, y1 = maxY + 1
    let z0 = minZ, z1 = maxZ + 1
    let w = x1 - x0, h = y1 - y0, d = z1 - z0
    let cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, cz = (z0 + z1) / 2
    let draw = () => {
        let line = (x, y, z, dx, dy, dz, len) =>
            server.runCommandSilent(`execute in ${dimension} run particle ${particle} ${x} ${y} ${z} ${dx} ${dy} ${dz} 0 ${Math.min(Math.ceil(len * 2) + 1, 48)} force`)
        line(cx, y0, z0, w, 0, 0, w)
        line(cx, y0, z1, w, 0, 0, w)
        line(x0, y0, cz, 0, 0, d, d)
        line(x1, y0, cz, 0, 0, d, d)
        line(cx, y1, z0, w, 0, 0, w)
        line(cx, y1, z1, w, 0, 0, w)
        line(x0, y1, cz, 0, 0, d, d)
        line(x1, y1, cz, 0, 0, d, d)
        line(x0, cy, z0, 0, h, 0, h)
        line(x1, cy, z0, 0, h, 0, h)
        line(x0, cy, z1, 0, h, 0, h)
        line(x1, cy, z1, 0, h, 0, h)
    }
    let times = repeats || 1
    let step = interval || 10
    let run = (i) => {
        draw()
        if (i + 1 < times && server.scheduleInTicks) server.scheduleInTicks(step, () => run(i + 1))
    }
    run(0)
}

global.PatternOperateMap["guard"] = (stack, env) => {
    let args = new Args(stack, 2)
    let pos1 = args.vec3(0)
    let pos2 = args.vec3(1)
    let level = env.world
    let player = env.caster
    if (player == null || !player.isPlayer()) throw MishapBadCaster()
    let uuid = player.uuid
    if (uuid == null) throw MishapBadCaster()
    let owner = String(uuid)
    let server = player.server
    ActionJS.helpers.assertVecInRange(env, pos1)
    ActionJS.helpers.assertVecInRange(env, pos2)
    //取两个对角顶点的整数方块坐标，围成闭区间长方体
    let minX = Math.min(Math.floor(pos1.x()), Math.floor(pos2.x()))
    let maxX = Math.max(Math.floor(pos1.x()), Math.floor(pos2.x()))
    let minY = Math.min(Math.floor(pos1.y()), Math.floor(pos2.y()))
    let maxY = Math.max(Math.floor(pos1.y()), Math.floor(pos2.y()))
    let minZ = Math.min(Math.floor(pos1.z()), Math.floor(pos2.z()))
    let maxZ = Math.max(Math.floor(pos1.z()), Math.floor(pos2.z()))
    let volume = (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1)
    let dimension = String(level.dimension)
    let center = new Vec3d((minX + maxX + 1) / 2, (minY + maxY + 1) / 2, (minZ + maxZ + 1) / 2)
    let min = new BlockPos(minX, minY, minZ)
    let max = new BlockPos(maxX, maxY, maxZ)
    // 每人只保留一个区域：重画同一区域解除，画别的区域则替换。
    let removing = AutumnFloods.guard.hasRegion(level, owner, min, max)
    let cost = removing ? 0 : ActionJS.helpers.requireMedia(env, volume * 100)
    AutumnFloods.guard.clear(server, owner)
    if (!removing) AutumnFloods.guard.protect(level, owner, min, max)
    let effects = []
    if (removing) {
        server.runCommandSilent(`execute in ${dimension} run playsound minecraft:block.beacon.deactivate block @a ${center.x()} ${center.y()} ${center.z()} 1 1`)
        guardOutlineBurst(server, dimension, minX, minY, minZ, maxX, maxY, maxZ, GUARD_PARTICLE_REMOVE, 4, 10)
        effects.push(OperatorSideEffect.Particles(ParticleSpray.burst(center, 1.5, 30)))
    } else {
        server.runCommandSilent(`execute in ${dimension} run playsound minecraft:block.beacon.activate block @a ${center.x()} ${center.y()} ${center.z()} 1 1`)
        effects.push(OperatorSideEffect.ConsumeMedia(cost))
        effects.push(OperatorSideEffect.Particles(ParticleSpray.burst(center, 2, 80)))
    }
    return effects
}

// 时停：时长上限、解除资格和耗尽后果在这里，核心只执行。
let TIME_STOP_KEY = 'autumnfloods:stop'
global.PatternOperateMap.stop = (stack, env) => {
    let player = env.caster
    if (player == null || !player.isPlayer()) throw MishapBadCaster()
    let level = env.world
    if (AutumnFloods.time.isStopped(level)) {
        if (!AutumnFloods.time.isCaster(level, player)) throw MishapJS(['这段历史不由你掌控'], { color: 'black' })
        AutumnFloods.time.release(level)
    } else {
        let speed = AutumnFloods.time.speed(player)
        if (speed > 0) AutumnFloods.time.start(level, TIME_STOP_KEY, player, speed * 20, true)
    }
    return []
}

// 储备自然耗尽会杀死施法者。
ForgeEvents.onEvent('com.yhy.autumnfloods.time.TimeStopEndEvent', event => {
    if (event.isExpired() && String(event.getKey()) === TIME_STOP_KEY && event.getCaster() != null) event.getCaster().kill()
})

// 示现标记同步独立于时停。
ForgeEvents.onEvent('net.minecraftforge.event.entity.player.PlayerEvent$PlayerChangedDimensionEvent', event => {
    if (event.entity.server != null) global.syncManifestationMarkers(event.entity)
})

// 法术环支架与板岩罐：对象与库存由秋水核心维护。
let $JarCircleEnv = Java.loadClass('at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv')
let slateJarId = 'autumnfloodspedestal:slate_jar'
global.slateJarCastingOffhand = env => {
    if (env instanceof $JarCircleEnv && AutumnFloods.circle.hasJar(env)) return AutumnFloods.circle.offhand(env)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    return player.offHandItem
}

function slateJarSlot(args, index) {
    let slot = args.double(index)
    if (!Number.isInteger(slot) || slot < 0 || slot > 27) {
        throw MishapValue(args.get(index), args.data.length - index - 1, '一个 0 到 27 之间的整数')
    }
    return slot
}

// 指派。栈顶为位置时指派，为数字时读取标记或调整罐的格子。
global.PatternOperateMap.assign_jar = (stack, env) => {
    let top = new Args(stack, 1, true).get(0)
    let argc = top instanceof Vec3Iota ? 1
        : top instanceof DoubleIota && stack[stack.length - 2] instanceof Vec3Iota ? 2 : 3
    let args = new Args(stack, argc)
    let vec = args.vec3(0)
    let pos = BlockPos.containing(vec)
    if (argc === 1 && !(env instanceof $JarCircleEnv)) throw MishapBadCaster()
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let state = level.getBlockState(pos)
    let jar = level.getBlockEntity(pos)
    if (!state.is(slateJarId) || jar == null) throw MishapTarget(args.get(0), argc - 1, '一个板岩罐', state.getBlock().getName())

    if (argc === 2) {
        if (args.double(1) !== 0) throw MishapValue(args.get(1), 0, '零')
        stack.push(DoubleIota(AutumnFloods.circle.getOffhandSlot(jar)))
        return
    }
    env.assertPosInRangeForEditing(pos)
    if (argc === 1) {
        AutumnFloods.circle.assignJar(env, pos)
        return
    }

    let first = slateJarSlot(args, 1)
    let second = slateJarSlot(args, 2)
    AutumnFloods.circle.markOrSwap(jar, first, second)
}

// 印象：栈顶为向量时生成（iota、位置、朝向），否则驱散栈顶的印象。实体与渲染在秋水核心（visual 包）。
let $ImpressionOthersName = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapOthersName')

global.PatternOperateMap.impression = (stack, env) => {
    let top = new Args(stack, 1, true).get(0)
    if (!(top instanceof Vec3Iota)) {
        let args = new Args(stack, 1)
        let entity = args.entity(0)
        ActionJS.helpers.assertEntityInRange(env, entity)
        if (!AutumnFloods.visual.isImpression(entity)) throw MishapTarget(args.get(0), 0, '一个印象')
        entity.discard()
        return
    }
    let args = new Args(stack, 3)
    let iota = args.get(0)
    let pos = args.vec3(1)
    let facing = args.vec3(2)
    ActionJS.helpers.assertVecInRange(env, pos)
    // 与史家之策略写实体一致：任何玩家的真名都不能写入。
    let named = $ImpressionOthersName.Companion.getTrueNameFromDatum(iota, null)
    if (named != null) throw new $ImpressionOthersName(named)
    stack.push(EntityIota(AutumnFloods.visual.impression(env.world, pos, facing, iota, env.pigment)))
}

// 屏蔽：这次施法不出声。得在执行体里直接调用，放进副作用就晚了
global.PatternOperateMap.silence = (stack, env) => {
    AutumnFloods.silence.silence(env)
}

let $TickingWisp = Java.loadClass('ram.talia.hexal.common.entities.TickingWisp')
let $BaseCastingWisp = Java.loadClass('ram.talia.hexal.common.entities.BaseCastingWisp')
let $LinkableRegistry = Java.loadClass('ram.talia.hexal.api.linkable.LinkableRegistry')
let $MishapOthersWisp = Java.loadClass('ram.talia.hexal.api.casting.mishaps.MishapOthersWisp')

function tickingWisp(args, i) {
    let entity = args.entity(i)
    if (!(entity instanceof $TickingWisp)) throw MishapInvalidIota.of(args.get(i), args.data.length - i - 1, 'class.ticking_wisp')
    return entity
}

// 与 Hexal「经理之纯化」同一套归属判定：自己的咒灵，或已允许转送给施法者的咒灵。
function assertWispAllowed(env, wisp) {
    let owner = wisp.getCaster()
    let caster = env.caster
    let mine = owner == null ? caster == null : caster != null && owner.getUuid().equals(caster.getUuid())
    if (mine) return
    let link = $LinkableRegistry.linkableFromCastingEnvironment(env)
    if (wisp.whiteListContains(link)) return
    if (link instanceof $BaseCastingWisp && link.getCaster() != null
        && wisp.whiteListContains(HexalIXplatAbstractions.INSTANCE.getLinkstore(link.getCaster()))) return
    throw new $MishapOthersWisp(owner)
}

// 虚化
global.PatternOperateMap.phase = (stack, env) => {
    let args = new Args(stack, 2)
    let wisp = tickingWisp(args, 0)
    let on = args.bool(1)
    ActionJS.helpers.assertEntityInRange(env, wisp)
    assertWispAllowed(env, wisp)
    AutumnFloods.phase.set(wisp, on)
}

// 凭依：归属判定同虚化，限身体视距以内；给 Null 回到身体。
global.PatternOperateMap.wisp_view = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 1)
    if (args.get(0) instanceof NullIota) {
        AutumnFloods.view.stop(player)
        return
    }
    let wisp = tickingWisp(args, 0)
    if (AutumnFloods.view.tooFar(player, wisp)) throw new MishapEntityTooFarAway(wisp)
    assertWispAllowed(env, wisp)
    if (!AutumnFloods.view.start(player, wisp)) throw MishapTarget(args.get(0), 0, '一个同维度的循环式咒灵')
}

// 契约：召来一只随机生物，最大生命值要高于施法者当前生命的 10 倍。每点生命 1000 媒质，不能拿血付
let $ContractSpawnType = Java.loadClass('net.minecraft.world.entity.MobSpawnType')
let $ContractEvents = Java.loadClass('net.minecraftforge.event.ForgeEventFactory')

// 属性表不能在启动期加载（见禅定），首次施法时建一次候选表；试造的实体不进世界。
function contractMobs(level) {
    if (global.contractMobs) return global.contractMobs
    let attributes = Java.loadClass('net.minecraft.world.entity.ai.attributes.DefaultAttributes')
    let maxHealth = Java.loadClass('net.minecraft.world.entity.ai.attributes.Attributes').MAX_HEALTH
    let mobs = []
    $SpawnBanTypes.getValues().forEach(type => {
        if (!attributes.hasSupplier(type)) return
        try {
            if (type.create(level) instanceof Mob) {
                mobs.push({ type: type, health: attributes.getSupplier(type).getValue(maxHealth) })
            }
        } catch (error) {
            console.warn('契约跳过无法实例化的生物 ' + $SpawnBanTypes.getKey(type) + '：' + error)
        }
    })
    global.contractMobs = mobs
    return mobs
}

// 生成被拦下（禅定、本包脚本禁生）返回 null。
function contractSpawn(level, type, vec) {
    let entity = type.create(level)
    entity.setPositionAndRotation(vec.x(), vec.y(), vec.z(), level.random.nextFloat() * 360, 0)
    let pos = new BlockPos(Math.floor(vec.x()), Math.floor(vec.y()), Math.floor(vec.z()))
    $ContractEvents.onFinalizeSpawn(entity, level, level.getCurrentDifficultyAt(pos), $ContractSpawnType.MOB_SUMMONED, null, null)
    level.addFreshEntityWithPassengers(entity)
    if (entity.isAddedToWorld()) return entity
    // 本体被拦下时不留骑手。
    entity.getPassengers().forEach(passenger => passenger.discard())
    return null
}

global.PatternOperateMap.contract = (stack, env) => {
    let caster = env.castingEntity
    if (caster == null) throw MishapBadCaster()
    let args = new Args(stack, 1)
    let vec = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let media = AutumnFloods.media.available(env)
    let health = caster.getHealth()
    let pool = contractMobs(level).filter(mob => mob.health > health * 10 && Math.round(mob.health * 1000) <= media)
    if (pool.length == 0) throw MishapJS(['没有可以缔约的生物'])
    let mob = pool[level.random.nextInt(pool.length)]
    let entity = contractSpawn(level, mob.type, vec)
    stack.push(entity === null ? NullIota() : EntityIota(entity))
    // 不走 ConsumeMedia 副作用：那条路在启迪后允许扣生命。生成出错时走不到这里，不扣费。
    AutumnFloods.media.pay(env, Math.round(mob.health * 1000))
    return [
        OperatorSideEffect.Particles(ParticleSpray.burst(vec, 0.5, 20))
    ]
}

// 伊西斯之策略

let $SoulArrayList = Java.loadClass('java.util.ArrayList')

// 物品来源是本体背包槽位编号或物元；物元里的物品由核心在分身建好后取。
function soulItemSource(iota, index) {
    if (iota instanceof DoubleIota) return ActionJS.helpers.assertSlot(iota, index)
    if (!(iota instanceof MoteIota)) throw MishapInvalidIota.of(iota, index, 'class.double_mote')
    let record = iota.getRecord()
    if (record == null || record.getCount() <= 0) throw MishapTarget(iota, index, '一个有物品且储存器已加载的物元')
    return iota
}

// JS 数组进了施法映像会原样留在里面，交给咒法学前换成 Java 列表。
function soulIotas(values) {
    let list = new $SoulArrayList()
    for (let i = 0; i < values.length; i++) list.add(values[i])
    return list
}

global.PatternOperateMap["split_soul"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    if (AutumnFloods.soul.ownerOf(player) != null || AutumnFloods.soul.isActive(player)) throw MishapBadCaster()

    let args = new Args(stack, 3)
    let spell = args.get(0)
    if (!(spell instanceof ListIota)) throw MishapInvalidIota.of(spell, 2, 'class.list')
    let health = args.double(1)
    if (!(health > 0 && health <= 20)) throw MishapValue(args.get(1), 1, '一个大于 0、不超过 20 的数')
    let items = args.get(2)
    if (!(items instanceof ListIota)) throw MishapInvalidIota.of(items, 0, 'class.list')
    // 依次为主手、副手、至多 7 项背包；没写的和 null 视为空。
    let sources = afListValues(items.getList())
    if (sources.length > 9) throw MishapValue(items, 0, '一个至多 9 项的列表')
    let slots = sources.map(source => source instanceof NullIota ? null : soulItemSource(source, 0))
    let main = slots.length > 0 ? slots[0] : null
    let off = slots.length > 1 ? slots[1] : null
    let bag = slots.slice(2)
    let code = soulIotas(afListValues(spell.getList()))

    // 分身的施法要在这里当场跑完，所以不走 ConsumeMedia 副作用：先扣费，再移交物品和施法。
    let cost = ActionJS.helpers.requireMedia(env, Math.round(health * HexConfig.common().mediaToHealthRate()))
    env.extractMedia(cost, false)
    if (!player.isAlive()) return

    AutumnFloods.soul.run(player, main, off, soulIotas(bag), soul => {
        soul.setHealth(health)
        // 分身是新玩家，也不结算穿戴：范围照抄本人此刻的数值。
        for (let id of ['hexcasting:ambit_radius', 'hexcasting:sentinel_radius']) {
            soul.getAttribute(id).setBaseValue(player.getAttribute(id).getValue())
        }
        let vm = CastingVM.empty(global.afScriptStaffEnv(soul, InteractionHand.MAIN_HAND))
        vm.queueExecuteAndWrapIotas(code, env.world)
    })
}

// ——聚光成炮：光源与光学部件——
// 光的推进、部件和结算在秋水核心 AutumnFloods.light；这里只放参数检查、数值和费用。
// 费用暂定（待定）：光源每秒 10,000 点，每个部件 1,000 点。
let lightSourceCost = 10000
// 红光脆弱、青光坚韧：1 tick 升满，离开后 1 tick 消完。
AutumnFloods.light.tuning.rise = 1
AutumnFloods.light.tuning.fall = 1

let lightPosition = (env, args, i) => {
    let pos = args.vec3(i)
    ActionJS.helpers.assertVecInRange(env, pos)
    return pos
}
// 射向哪一点：不能就是自己所在的点。
let lightTarget = (args, i, pos) => {
    let target = args.vec3(i)
    let away = target.subtract(pos).lengthSqr()
    if (!(away > 1e-6 && Number.isFinite(away))) throw MishapValue(args.get(i), args.data.length - i - 1, '一个与前一个位置不同的点')
    return target
}
let lightKey = env => 'autumnfloods:spell/' + (env.caster == null ? 'circle' : env.caster.stringUUID)
// 部件之间、部件与光源之间至少相隔 1 格。
let lightRoom = (env, args, pos) => {
    if (!AutumnFloods.light.fits(env.world, lightKey(env), pos, false))
        throw MishapValue(args.get(0), args.data.length - 1, '一个离自己的光源和其他部件至少 1 格的位置')
}

global.PatternOperateMap["light_source"] = (stack, env) => {
    let args = new Args(stack, 3)
    let pos = lightPosition(env, args, 0)
    let target = lightTarget(args, 1, pos)
    let seconds = args.double(2)
    if (!(seconds >= 0.1)) throw MishapValue(args.get(2), 0, '一个不小于 0.1 的数')
    // 事故都要在这之前判完：emit 会撤掉自己的旧炮。
    // 封在 long 范围内，秒数极大时仍报媒质不足
    let cost = ActionJS.helpers.requireMedia(env, Math.min(Math.round(lightSourceCost * seconds), 9e18))
    AutumnFloods.light.emit(env.world, lightKey(env), env.caster, pos, target.subtract(pos), seconds)
    return [OperatorSideEffect.ConsumeMedia(cost)]
}

// 光源亮着才能放部件，不收媒质
let lightPart = (env, args, pos, place) => {
    if (!AutumnFloods.light.lit(env.world, lightKey(env)))
        throw MishapValue(args.get(0), args.data.length - 1, '自己的光源亮着时的施放')
    lightRoom(env, args, pos)
    place(env.world, lightKey(env))
    return []
}

// 天枢：vec, vec 转向；vec, vec, vec, num 按比例分两路；vec, vec, bool 相合（真）或相辅（假）。
global.PatternOperateMap["light_mirror"] = (stack, env) => {
    let top = stack.length ? stack[stack.length - 1] : null
    if (top instanceof DoubleIota) {
        let args = new Args(stack, 4)
        let pos = lightPosition(env, args, 0)
        let first = lightTarget(args, 1, pos)
        let rest = lightTarget(args, 2, pos)
        let ratio = args.double(3)
        if (!(ratio > 0 && ratio < 1)) throw MishapValue(args.get(3), 0, '一个 0 与 1 之间的数')
        return lightPart(env, args, pos, (level, key) => AutumnFloods.light.mirrorSplit(level, key, pos, first, rest, ratio))
    }
    if (top instanceof BooleanIota) {
        let args = new Args(stack, 3)
        let pos = lightPosition(env, args, 0)
        let target = lightTarget(args, 1, pos)
        let modify = !args.bool(2)
        return lightPart(env, args, pos, (level, key) => AutumnFloods.light.mirrorBind(level, key, pos, target, modify))
    }
    let args = new Args(stack, 2)
    let pos = lightPosition(env, args, 0)
    let target = lightTarget(args, 1, pos)
    return lightPart(env, args, pos, (level, key) => AutumnFloods.light.mirror(level, key, pos, target))
}

global.PatternOperateMap["light_shift"] = (stack, env) => {
    let args = new Args(stack, 3)
    let pos = lightPosition(env, args, 0)
    let target = lightTarget(args, 1, pos)
    let times = args.double(2)
    if (!(Math.abs(times - Math.round(times)) < 1e-4)) throw MishapValue(args.get(2), 0, '一个整数')
    // 换 3 档等于不换；2 档即反向 1 档。
    let step = ((Math.round(times) % 3) + 3) % 3
    if (step == 2) step = -1
    return lightPart(env, args, pos, (level, key) => AutumnFloods.light.shifter(level, key, pos, target, step))
}

// 月虹、星等：第二个参数填坐标时第一路射向它、其余对称，返回落点；
// 填坐标列表时各路分别射向指定处，不返回。
let lightFan = (stack, env, ways, place) => {
    let args = new Args(stack, 2)
    let pos = lightPosition(env, args, 0)
    let open = args.get(1)
    let key = lightKey(env)
    let points
    if (open instanceof Vec3Iota) {
        let dir = lightTarget(args, 1, pos).subtract(pos)
        points = () => AutumnFloods.light.fanToward(env.world, key, pos, dir, ways)
    } else if (open instanceof ListIota) {
        let targets = []
        let iterator = open.getList().iterator()
        while (iterator.hasNext()) {
            let each = iterator.next()
            if (!(each instanceof Vec3Iota) || !(each.getVec3().subtract(pos).lengthSqr() > 1e-6))
                throw MishapValue(open, 0, ways + ' 个与放置处不同的坐标')
            targets.push(each.getVec3())
        }
        if (targets.length != ways) throw MishapValue(open, 0, ways + ' 个与放置处不同的坐标')
        return lightPart(env, args, pos, (level, lightKey) => place(level, lightKey, pos, targets))
    } else throw MishapValue(open, 0, '一个坐标或坐标列表')
    let found
    let effects = lightPart(env, args, pos, (level, lightKey) => {
        found = points()
        if (found == null) throw MishapValue(open, 0, '一个指向球内的坐标')
        place(level, lightKey, pos, [found.get(0), found.get(1)].concat(ways == 3 ? [found.get(2)] : []))
    })
    for (let i = 0; i < ways; i++) stack.push(Vec3Iota(found.get(i)))
    return effects
}

global.PatternOperateMap["light_prism"] = (stack, env) => lightFan(stack, env, 3,
    (level, key, pos, to) => AutumnFloods.light.prism(level, key, pos, to[0], to[1], to[2]))

global.PatternOperateMap["light_disperse"] = (stack, env) => lightFan(stack, env, 2,
    (level, key, pos, to) => AutumnFloods.light.disperser(level, key, pos, to[0], to[1]))

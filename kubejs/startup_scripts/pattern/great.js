// priority:10

// 流转的速度归零表；实体对象不能带进下一个存档。
global.ZERO = new Map()
ForgeEvents.onEvent('net.minecraftforge.event.server.ServerStoppedEvent', event => global.ZERO.clear())

global.PatternOperateMap = global.PatternOperateMap || {}

// 剥离意识
global.PatternOperateMap["enlightenment"] = (stack, env) => {
    let args = new Args(stack, 2)
    let entity = args.entity(0)
    let vec = args.vec3(1)
    let level = env.world
    let player = env.caster
    let x = Math.floor(vec.x())
    let y = Math.floor(vec.y())
    let z = Math.floor(vec.z())
    let blockpos = new BlockPos(x, y, z)
    if (!(entity instanceof Mob)) throw MishapTarget(args.get(0), 1, '一个生物')
    ActionJS.helpers.assertEntityInRange(env, entity)
    ActionJS.helpers.assertVecInRange(env, vec)
    if (IXplatAbstractions.INSTANCE.isBrainswept(entity)) throw MishapAlreadyBrainswept(entity)
    let state = level.getBlockState(blockpos)
    let recman = level.recipeManager
    let recipes = recman.getAllRecipesFor(HexRecipeStuffRegistry.BRAINSWEEP_TYPE)
    let matchedRecipe = null
    let iterator = recipes.iterator()
    while (iterator.hasNext()) {
        let recipe = iterator.next()
        if (recipe.matches(state, entity, level)) {
            matchedRecipe = recipe
            break
        }
    }
    if (!matchedRecipe) {
        typeHurt(level, player, entity, "hexcasting:overcast", 3)
        throw MishapBadBrainsweep(entity, vec)
    }
    let block = matchedRecipe.result()
    // 首次成功前按接近媒质上限收取；没有玩家可记时同首次。
    let enlightenment = level.server.getAdvancements().getAdvancement(new ResourceLocation('hexcasting:enlightenment'))
    let progress = player == null ? null : player.getAdvancements().getOrStartProgress(enlightenment)
    let first = progress == null || !progress.isDone()
    let cost = ActionJS.helpers.requireMedia(env, first ? 9.22e18 : matchedRecipe.mediaCost())
    if (player != null && first) player.getAdvancements().award(enlightenment, 'brainsweep')
    level.setBlock(blockpos, block, 3)
    IXplatAbstractions.INSTANCE.setBrainsweepAddlData(entity)
    if (player) global.countStrip(player)
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(blockpos, 0.5, 10))
    ]
    return effects
}

// 聚变
global.PatternOperateMap["kcit"] = (stack, env) => {
    let args = new Args(stack, 1)
    let vec = args.vec3(0)
    let level = env.world
    ActionJS.helpers.assertVecInRange(env, vec)
    let x = Math.floor(vec.x())
    let y = Math.floor(vec.y())
    let z = Math.floor(vec.z())
    let blockpos = new BlockPos(x, y, z)
    let entity = level.getBlockEntity(blockpos)
    let state = level.getBlockState(blockpos)
    let cost = ActionJS.helpers.requireMedia(env, 10)
    if (entity != null) {
        let ticker = state.getTicker(level, entity.getType())
        if (ticker != null) ticker.tick(level, blockpos, state, entity)
    }
    if (state.isRandomlyTicking() && level.random.nextInt(64) === 0) {
        state.randomTick(level, blockpos, level.random)
    }
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(Vec3d.atCenterOf(blockpos), 0.5, 10))
    ]
    return effects
}

// 反制
global.PatternOperateMap["reflection"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let server = player.server
    if (!player.persistentData.contains('reflection') && !player.persistentData.contains('re_cold')) {
        let cost = ActionJS.helpers.requireMedia(env, 64000)
        player.persistentData.putBoolean('reflection', true)
        server.scheduleInTicks(20, () => {
            player.persistentData.remove('reflection')
            if (player.persistentData.contains('reflect')) {
                player.persistentData.remove('reflect')
                return
            }
            player.persistentData.putBoolean('re_cold', true)
            server.scheduleInTicks(120, () => {
                player.persistentData.remove('re_cold')
            })
        })
        let effects = [
            OperatorSideEffect.ConsumeMedia(cost),
            OperatorSideEffect.Particles(ParticleSpray.burst(player.position(), 0.5, 60))
        ]
        return effects
    } else {
        player.potionEffects.add("minecraft:wither", 20, 1)
    }
}

// 罅隙
function spaceMediaCost(counts) {
    let copied = counts[0]
    let transferCost = copied > 0 ? Math.pow(Math.log10(copied) + 1, 2) * 100000 : 0
    return transferCost + counts[1] * 10
}

global.PatternOperateMap["space"] = (stack, env) => {
    let args = new Args(stack, 5)
    let sourcePos1 = args.vec3(0)
    let sourcePos2 = args.vec3(1)
    let destPos = args.vec3(2)
    let filter = args.list(3)
    let bool = args.bool(4)
    let minX = Math.min(sourcePos1.x(), sourcePos2.x())
    let minY = Math.min(sourcePos1.y(), sourcePos2.y())
    let minZ = Math.min(sourcePos1.z(), sourcePos2.z())
    let min = new BlockPos(Math.floor(minX), Math.floor(minY), Math.floor(minZ))
    let max = new BlockPos(
        Math.floor(Math.max(sourcePos1.x(), sourcePos2.x())),
        Math.floor(Math.max(sourcePos1.y(), sourcePos2.y())),
        Math.floor(Math.max(sourcePos1.z(), sourcePos2.z()))
    )
    let offset = new BlockPos(
        Math.floor(destPos.x()),
        Math.floor(destPos.y()),
        Math.floor(destPos.z())
    )
    // 黑白名单含义沿用手册，由 bool 决定过滤方向。
    let filterIds = []
    for (let list = filter; list.getNonEmpty(); list = list.getCdr()) {
        let id = list.getCar()
        if (!(id instanceof StringIota)) throw MishapValue(args.get(3), 1, '一个只包含字符串的过滤列表')
        filterIds.push(RL(id.string))
    }
    let level = env.world
    let preview = AutumnFloods.worldedit.preview(level, min, max, offset, filterIds, bool)
    let budget = ActionJS.helpers.requireMedia(env, spaceMediaCost(preview))
    let actual = AutumnFloods.worldedit.move(level, min, max, offset, filterIds, bool)

    // 区域内的实体一并偏移，不受名单限制；先收集再传送。乘客随同在区域内的坐骑走。
    let inRegion = entity => !entity.isSpectator()
        && Math.floor(entity.x) >= min.getX() && Math.floor(entity.x) <= max.getX()
        && Math.floor(entity.y) >= min.getY() && Math.floor(entity.y) <= max.getY()
        && Math.floor(entity.z) >= min.getZ() && Math.floor(entity.z) <= max.getZ()
    let movers = []
    level.getEntities().forEach(entity => {
        let vehicle = entity.getVehicle()
        if (inRegion(entity) && !(vehicle !== null && inRegion(vehicle))) movers.push(entity)
    })
    movers.forEach(entity => {
        entity.teleportTo(entity.x + offset.getX(), entity.y + offset.getY(), entity.z + offset.getZ())
    })
    let effects = [
        OperatorSideEffect.ConsumeMedia(Math.min(budget, spaceMediaCost(actual)))
    ]
    return effects
}

// 升华
global.PatternOperateMap["infinite"] = (stack, env) => {
    let args = new Args(stack, 1)
    let entity = args.entity(0)
    ActionJS.helpers.assertEntityInRange(env, entity)
    let cost = ActionJS.helpers.requireMedia(env, 64000)
    // 升华等待下一次伤害才记录数值。
    entity.persistentData.putBoolean('finite', true)
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost),
        OperatorSideEffect.Particles(ParticleSpray.burst(entity.position(), 0.5, 60))
    ]
    return effects
}

//升华
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingHurtEvent', event => {
    if (AutumnFloods.ascend.locked(event.entity)) event.setAmount(AutumnFloods.ascend.damage(event.entity))
})
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingDeathEvent', event => {
    event.entity.persistentData.remove('finite')
})

// 俄罗斯轮盘
let AfExtractMediaPre = Java.loadClass('at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent$ExtractMedia$Pre')
let AfEnvComponentKey = Java.loadClass('at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent$Key')
let AfRouletteFrame = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame')
let AfRouletteFrameType = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame$Type')
let AfRouletteCastResult = Java.loadClass('at.petrak.hexcasting.api.casting.eval.CastResult')
let AfRouletteResolution = Java.loadClass('at.petrak.hexcasting.api.casting.eval.ResolvedPatternType')
let AfRoulettePair = Java.loadClass('kotlin.Pair')
let AfArrayList = Java.loadClass('java.util.ArrayList')
let AfWeakHashMap = Java.loadClass('java.util.WeakHashMap')

let afRouletteKey = new JavaAdapter(AfEnvComponentKey, {})
// 赌局按施法环境只存在服务端；续延里的扳机帧只带局号，另一次施法里对不上。
let afRouletteGames = new AfWeakHashMap()

let afRouletteFrameType = new JavaAdapter(AfRouletteFrameType, {
    deserializeFromNBT(tag, level) {
        return afRouletteTrigger(tag.getString('id'))
    },
})

// 从身上取媒质：绕过消耗倍率和赢头抵扣，返回没取到的量。
function afRouletteBody(env, game, amount, simulate) {
    let modifier = global.getField(env, 'costModifier')
    global.setField(env, 'costModifier', 1.0)
    game.raw = true
    let remain = env.extractMedia(amount, simulate)
    game.raw = false
    global.setField(env, 'costModifier', modifier)
    return remain
}

// 扣一次扳机。numberStake 为栈顶的数（紫水晶粉），没有时押全部赌本。返回是否响。
function afRoulettePull(env, game, numberStake) {
    let bankroll = game.limit + game.won - game.lost
    let stake = numberStake == null ? bankroll : Math.max(0, Math.min(Math.floor(numberStake * 10000), bankroll))
    if (stake > game.credit) {
        // 媒质量是 long，赌本可以超出它。
        let want = Math.min(stake - game.credit, 9.2e18)
        stake = game.credit + want - Math.max(0, afRouletteBody(env, game, want, true))
    }
    let bang = game.chambers[game.next]
    game.next++
    if (bang) {
        let fromCredit = Math.min(stake, game.credit)
        game.credit -= fromCredit
        if (stake > fromCredit) afRouletteBody(env, game, stake - fromCredit, false)
        game.lost += stake
    } else {
        let win = Math.floor(stake * game.bullets / (6 - game.bullets))
        game.credit += win
        game.won += win
    }
    return bang
}

function afRouletteTrigger(id) {
    return new JavaAdapter(AfRouletteFrame, {
        evaluate(continuation, level, vm) {
            let env = vm.getEnv()
            let image = vm.getImage()
            let game = afRouletteGames.get(env)
            // 另一次施法的扳机、打空六膛之后：什么都不做。
            if (game == null || game.id !== id || game.next >= 6) {
                return new AfRouletteCastResult(new NullIota(), continuation, image, [], AfRouletteResolution.EVALUATED, HexEvalSounds.NOTHING)
            }
            let oldStack = image.getStack()
            let top = oldStack.length > 0 ? oldStack[oldStack.length - 1] : null
            let isNumber = top instanceof DoubleIota
            let bang = afRoulettePull(env, game, isNumber ? top.getDouble() : null)
            let stack = new AfArrayList()
            let kept = isNumber ? oldStack.length - 1 : oldStack.length
            for (let i = 0; i < kept; i++) stack.add(oldStack[i])
            stack.add(new BooleanIota(bang))
            let nextImage = image.copy(stack, image.getParenCount(), image.getParenthesized(),
                image.getEscapeNext(), image.getOpsConsumed(), image.getUserData())
            return new AfRouletteCastResult(new NullIota(), continuation, nextImage, [], AfRouletteResolution.EVALUATED, HexEvalSounds.THOTH)
        },
        breakDownwards(stack) {
            return new AfRoulettePair(false, stack)
        },
        serializeToNBT() {
            let tag = new CompoundTag()
            tag.putString('id', id)
            return tag
        },
        size() {
            return 1
        },
        getType() {
            return afRouletteFrameType
        },
    })
}

global.PatternOperateMap["roulette"] = (stack, env, img, cont) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 3)
    let limit = args.double(0)
    let bullets = args.double(1)
    let list = args.list(2)
    if (limit < 0) throw MishapValue(args.get(0), 2, '一个非负数')
    if (!Number.isInteger(bullets) || bullets < 1 || bullets > 5) throw MishapValue(args.get(1), 1, '1 到 5 的整数')
    // 一次施法只开一局。
    if (env.getExtension(afRouletteKey) != null) return

    let chambers = [false, false, false, false, false, false]
    for (let loaded = 0; loaded < bullets;) {
        let slot = Math.floor(Math.random() * 6)
        if (chambers[slot]) continue
        chambers[slot] = true
        loaded++
    }
    // limit、won、lost、credit 均为媒质单位；credit 是尚未花掉的赢头。
    let game = { id: String(Math.random()), limit: Math.floor(limit * 10000), bullets: bullets,
        chambers: chambers, next: 0, won: 0, lost: 0, credit: 0, raw: false }
    afRouletteGames.put(env, game)
    env.addExtension(new JavaAdapter(AfExtractMediaPre, {
        getKey: () => afRouletteKey,
        onExtractMedia: (cost, simulate) => {
            if (game.raw) return cost
            let used = Math.max(0, Math.min(cost, game.credit))
            if (!simulate) game.credit -= used
            return cost - used
        }
    }))
    // FrameFinishEval 让列表里的卡戎只结束列表本身，之后仍扣扳机。
    return {
        newCont: cont.pushFrame(afRouletteTrigger(game.id))
            .pushFrame(FrameFinishEval.INSTANCE)
            .pushFrame(new FrameEvaluate(list, true)),
        sideEffects: [OperatorSideEffect.Particles(ParticleSpray.burst(player.eyePosition, 1, 20))]
    }
}

StartupEvents.registry('hexcasting:continuation_type', event => {
    event.custom('homo:roulette', afRouletteFrameType)
})

function avadaTerminal(value) {
    return [0, 1, 2, 3, 5, 7, 11, 13].includes(value)
}

function avadaDecompose(args, stack, img, entity) {
    let layers = [[], [], []]
    let count = 0
    for (let layer = 0; layer < layers.length; layer++) {
        for (let list = args.list(layer); list.getNonEmpty(); list = list.getCdr()) {
            let iota = list.getCar()
            if (!(iota instanceof Vec3Iota)) {
                throw MishapInvalidIota.of(iota, 3 - layer, 'class.vector')
            }
            let vec = iota.vec3
            layers[layer].push([vec.x(), vec.y(), vec.z()])
        }
        count += layers[layer].length
    }

    let localX = entity.x - Math.floor(entity.x / 16) * 16
    let localY = entity.y - Math.floor(entity.y / 16) * 16
    let localZ = entity.z - Math.floor(entity.z / 16) * 16
    let health = entity.getHealth()
    let distance = Math.sqrt(localX * localX + localY * localY + localZ * localZ)
    let ticks = getEntityAgeTicks(entity)
    let stackSpace = 0
    for (let iota of stack) {
        let size = iota.size()
        stackSpace += size
    }
    let values = [
        Math.ceil(health),
        Math.ceil(distance),
        Math.ceil(ticks / 20),
        count,
        Math.ceil(stackSpace),
        Math.ceil(img.opsConsumed)
    ]

    let pairs = []
    for (let left = 0; left < values.length; left++) {
        for (let right = left + 1; right < values.length; right++) pairs.push([left, right])
    }
    let choices = []
    let owners = []
    function assign(vector, seen) {
        for (let pair of choices[vector]) {
            if (seen.has(pair)) continue
            seen.add(pair)
            if (owners[pair] === undefined || assign(owners[pair], seen)) {
                owners[pair] = vector
                return true
            }
        }
        return false
    }

    for (let layer = 0; layer < layers.length; layer++) {
        let representation = values[layer]
        let remaining = representation
        for (let vector of layers[layer]) {
            let [x, y, divisor] = vector
            if (!Number.isInteger(divisor) || divisor <= 0 || x % divisor !== 0 || y % divisor !== 0) {
                throw MishapValue(args.get(layer), 3 - layer, '一个由两项参数及其正公因数组成的向量列表')
            }
            let matches = []
            for (let pair = 0; pair < pairs.length; pair++) {
                let [left, right] = pairs[pair]
                if (left === layer || right === layer) continue
                let a = values[left], b = values[right]
                if ((x === a && y === b) || (x === b && y === a)) matches.push(pair)
            }
            if (!matches.length) {
                throw MishapValue(args.get(layer), 3 - layer, '一个使用本层参数值的向量列表')
            }
            choices.push(matches)
            if (!assign(choices.length - 1, new Set())) {
                throw MishapValue(args.get(layer), 3 - layer, '一个可与本次所有向量分配到不同参数对的列表')
            }
            remaining /= divisor
        }
        if (!avadaTerminal(representation) && !avadaTerminal(remaining)) {
            throw MishapValue(args.get(layer), 3 - layer, '一个能将本层表征分解为 0、1 或小于 16 的质数的列表')
        }
    }
    return count
}

// 阿瓦达索命
global.PatternOperateMap["avada_kedavra"] = (stack, env, img) => {
    let player = env.caster
    if (!player || !player.isPlayer() || player.mainHandItem.id !== 'hexcasting:staff/quenched') throw MishapBadCaster()

    let targetArgs = new Args(stack, 1, true)
    let entity = targetArgs.entity(0)
    let level = env.world
    if (entity.isPlayer()) {
        throw MishapTarget(targetArgs.get(0), 0, '一个非玩家的实体')
    }
    let layered = entity instanceof Mob
    let count = 0
    if (layered) {
        let args = new Args(stack, 4, true)
        count = avadaDecompose(args, stack, img, entity)
    }

    let targetProblem = global.avadaTargetCheck(player, entity, level)
    if (targetProblem) {
        throw MishapTarget(targetArgs.get(0), 0,
            targetProblem === 'too_far' ? '一个距施法者不超过 64 格的实体' : '一个同维度且无遮挡的实体')
    }

    let cost = ActionJS.helpers.requireMedia(env, Math.pow(2, count) * 100)
    stack.splice(layered ? -4 : -1)
    let spell = new JavaAdapter(RenderedSpell, {
        cast(castEnv, image) {
            global.avadaVisual(player, entity, level)
            AutumnFloods.avada.kill(player, entity, level)
            return image
        }
    })
    return [OperatorSideEffect.AttemptSpell(spell, true, true), OperatorSideEffect.ConsumeMedia(cost)]
}

// 全视
global.PatternOperateMap["eye_of_providence"] = (stack, env) => {
    let args = new Args(stack, 1)
    let dimension = args.string(0)
    let server = env.caster?.server??Utils.server
    let dimensionKeys = server.levelKeys()
    let dimensionNames = []
    dimensionKeys.forEach(key => {
        dimensionNames.push(key.location().toString())
    })
    let namespace = RL(dimension)
    if (!dimensionNames.includes(namespace)) throw MishapValue(args.get(0), 1, '一个已有维度的 ID')
    let locals = global.PatternOperateMap.eye_of_providence
    if (!locals.protoComp) {
        let key = new JavaAdapter(CastingEnvironmentComponent.Key, {})
        locals.protoComp = {
            onIsVecInRange(vec, current) {
                return true
            },
            getKey() {
                return key
            }
        }
    }
    // 固定代价：施法者血量降为 0.01，并消耗 100000 媒质。
    let cost = ActionJS.helpers.requireMedia(env, 100000)
    let effects = [
        OperatorSideEffect.ConsumeMedia(cost)
    ]
    let player = env.caster
    if (player !== null && player.health) {
        player.health = 0.01
    }
    env.addExtension(new JavaAdapter(CastingEnvironmentComponent.IsVecInRange, locals.protoComp))
    AutumnFloods.ambit.liftWorldBounds(env)
    global.setCastingWorld(env, server.getLevel(namespace))
    AutumnFloods.ambit.gatherMoves(env)
    return effects
}

// 忘我
global.PatternOperateMap["stealth"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    // 再画一次即解除，不查媒质。
    if (AutumnFloods.stealth.deep(player)) {
        AutumnFloods.stealth.leave(player)
        return []
    }
    let cost = ActionJS.helpers.requireMedia(env, 100000)
    let spell = new JavaAdapter(RenderedSpell, {
        cast(castEnv) {
            if (player.isAlive()) AutumnFloods.stealth.enter(player)
        }
    })
    return [OperatorSideEffect.ConsumeMedia(cost), OperatorSideEffect.AttemptSpell(spell, true, true)]
}

// 忘我期间，来源为自己的伤害无效
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingAttackEvent', event => {
    if (AutumnFloods.stealth.deep(event.getSource().getActual())) event.setCanceled(true)
})

// 流转
global.PatternOperateMap["focus"] = (stack, env) => {
    let args = new Args(stack, 2)
    let entity = args.entity(0)
    ActionJS.helpers.assertEntityInRange(env, entity)
    // 流转免费，计时分支只在施法当刻归零速度。
    let movement = args.get(1)
    if (movement instanceof Vec3Iota) {
        let direction = movement.vec3
        let currentVelocity = entity.getDeltaMovement()
        let currentSpeed = currentVelocity.length()
        let directionLength = direction.length()
        if (directionLength === 0) throw MishapValue(args.get(1), 0, '一个非零向量')
        let vec = new Vec3d(
            direction.x() * currentSpeed / directionLength,
            direction.y() * currentSpeed / directionLength,
            direction.z() * currentSpeed / directionLength
        )
        entity.setDeltaMovement(vec)
        entity.hurtMarked = true
    } else if (movement instanceof EntityIota) {
        let target = movement.entity
        ActionJS.helpers.assertEntityInRange(env, target)
        let velocityA = entity.getDeltaMovement()
        let velocityB = target.getDeltaMovement()
        entity.setDeltaMovement(velocityB)
        target.setDeltaMovement(velocityA)
        entity.hurtMarked = true
        target.hurtMarked = true
    } else if (movement instanceof DoubleIota) {
        let time = movement.double
        if (time < 1 || !Number.isInteger(time)) throw MishapValue(args.get(1), 0, '一个正整数')
        let server = env.caster?.server ?? Utils.server
        let currentTick = server.getTickCount()
        let restoreTick = currentTick + time
        let uuid = entity.uuid.toString()
        let currentVelocity = entity.getDeltaMovement()
        if (global.ZERO.has(uuid)) {
            let entry = global.ZERO.get(uuid)
            entry.velocity = new Vec3d(
                entry.velocity.x() + currentVelocity.x(),
                entry.velocity.y() + currentVelocity.y(),
                entry.velocity.z() + currentVelocity.z()
            )
            entry.restoreTick = restoreTick
        } else {
            global.ZERO.set(uuid, {
                velocity: currentVelocity,
                restoreTick: restoreTick,
                entity : entity
            })
        }
        // 数字模式只在施放时归零，不冻结其后的速度变化。
        entity.setDeltaMovement(Vec3d.ZERO)
        entity.hurtMarked = true
    } else throw MishapInvalidIota.of(args.get(1), 0, 'class.double_vector_entity')
}

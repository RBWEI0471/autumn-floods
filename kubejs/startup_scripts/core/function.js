// priority:10

// 命名空间
function RL(string) {
    let value = String(string)
    let quote = value[0]
    if (value.length > 1 && (quote === "'" || quote === '"') && value[value.length - 1] === quote) {
        return value.slice(1, -1)
    }
    return value
}

// 指定伤害
function typeHurt(level, player, entity, type, num) {
    let key = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(type))
    let registry = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
    let damageType = registry.getHolderOrThrow(key)
    let source = player !== null && player.isPlayer()
        ? new DamageSource(damageType, player, player)
        : new DamageSource(damageType)
    entity.attack(source, num)
}

// Forge 1.20.1 的 Entity.tickCount 字段未以 Mojang 名称暴露给 Rhino。
let $EntityAgeTickCount = global.getDeclaredField('net.minecraft.world.entity.Entity', 'f_19797_', true)

function getEntityAgeTicks(entity) {
    return $EntityAgeTickCount.getInt(entity)
}

// 索命与万物之终结共用的击杀核心
let $AvadaClipContext = Java.loadClass('net.minecraft.world.level.ClipContext')
let $AvadaClipBlock = Java.loadClass('net.minecraft.world.level.ClipContext$Block')
let $AvadaClipFluid = Java.loadClass('net.minecraft.world.level.ClipContext$Fluid')
let $AvadaHitType = Java.loadClass('net.minecraft.world.phys.HitResult$Type')

global.avadaVisible = (player, entity, level) => {
    if (!player.level.equals(level) || !entity.level.equals(level)) return false
    let ray = new $AvadaClipContext(player.getEyePosition(), entity.getEyePosition(),
        $AvadaClipBlock.COLLIDER, $AvadaClipFluid.NONE, player)
    return level.clip(ray).getType().equals($AvadaHitType.MISS)
}

global.avadaTargetCheck = (player, entity, level) => {
    if (!player.level.equals(level) || !entity.level.equals(level)) return 'obstructed'
    let dx = entity.x - player.x, dy = entity.y - player.y, dz = entity.z - player.z
    if (dx * dx + dy * dy + dz * dz > 64 * 64) return 'too_far'
    return global.avadaVisible(player, entity, level) ? null : 'obstructed'
}

// 完整击杀序列由 AutumnFloods.avada.kill 接管。

function Args(stack, n, keep) {
    if (stack.length < n) throw MishapNotEnoughArgs(n, stack.length)
    this.data = keep ? stack.slice(-n) : stack.splice(-n)
}

let _buildGetter = (key, keyMishap) => {
    keyMishap = keyMishap || key
    keyMishap = 'class.' + keyMishap
    return function (i) {
        let iota = this.data[i]
        let res = iota[key]
        if (res === undefined) throw MishapInvalidIota.of(iota, this.data.length - i - 1, keyMishap)
        return res
    }
}

Args.prototype = {
    get(i) {
        return this.data[i]
    },
    brainmerge_target(i) {
        let entity = this.entity(i)
        if (entity instanceof Villager || entity instanceof WanderingTrader) return entity
        throw MishapTarget(this.data[i], this.data.length - i - 1, '一个村民或流浪商人')
    },
    villager(i) {
        let entity = this.entity(i)
        if (entity instanceof Villager) return entity
        throw MishapTarget(this.data[i], this.data.length - i - 1, '一个村民')
    }
}

for (let pair of ['double', 'entity', 'list', 'string', 'pattern', 'vec3/vector', 'bool/boolean']) {
    let [key, keyMishap] = pair.split('/')
    Args.prototype[key] = _buildGetter(key, keyMishap)
}

// 适配层在秋水核心（script 包）：栈按需读取，返回值与事故在那里处理。
function ActionJS(id, pattern) {
    return AutumnFloods.script.action(pattern, id, (stack, env, img, cont) => global.PatternOperateMap[id](stack, env, img, cont))
}

ActionJS.mishapResult = (mishap, pattern, actionId, image, continuation) =>
    AutumnFloods.script.mishapResult(mishap, pattern, actionId, image, continuation)

// 脚本自建的法杖环境施法结束不写回法杖栈，入栈、出栈要靠记号把它和手画区分开。
let $AfWeakHashMap = Java.loadClass('java.util.WeakHashMap')
let afScriptStaffEnvs = new $AfWeakHashMap()
global.afScriptStaffEnv = (player, hand) => {
    let env = new StaffCastEnv(player, hand)
    afScriptStaffEnvs.put(env, true)
    return env
}
global.afIsHandDrawn = env => env instanceof StaffCastEnv && !afScriptStaffEnvs.containsKey(env)

ActionJS.helpers = {
    requirePlayer(player) {
        if (player == null || !player.isPlayer()) throw MishapBadCaster()
    },
    requireMedia(env, cost) {
        if (cost > 0 && env.extractMedia(cost, true) > 0) throw new MishapNotEnoughMedia(cost)
        return cost
    },
    assertVecInRange(ctx, vec) {
        if (!ctx.isVecInWorld(vec)) throw new MishapBadLocation(vec, 'out_of_world')
        if (!ctx.isVecInRange(vec)) throw new MishapBadLocation(vec, 'too_far')
    },
    assertEntityInRange(ctx, entity) {
        if (!ctx.isEntityInRange(entity)) throw new MishapEntityTooFarAway(entity)
    },
    // 解析「向量或由向量与法向量组成的列表」，返回 { pos, side }；checkRange 为 true 时检查位置在影响范围内
    sidedPos(ctx, iota, index, checkRange) {
        let pos, side
        if (iota instanceof Vec3Iota) {
            pos = iota.vec3
            side = Vec3d.ZERO
        } else if (iota instanceof ListIota) {
            let list = afListValues(iota.list)
            if (list.length != 2 || !(list[0] instanceof Vec3Iota) || !(list[1] instanceof Vec3Iota))
                throw MishapValue(iota, index, '一个由向量与法向量组成的列表')
            pos = list[0].vec3
            side = list[1].vec3
        } else throw MishapInvalidIota.of(iota, index, 'class.vector_sided')
        if (checkRange) ActionJS.helpers.assertVecInRange(ctx, pos)
        return { pos: pos, side: side }
    },
    // 槽位编号：0 到 40 之间的整数（快捷栏、背包、盔甲、副手）
    assertSlot(iota, index) {
        let slot = iota.double
        if (!Number.isInteger(slot) || slot < 0 || slot > 40) throw MishapValue(iota, index, '一个有效的槽位编号')
        return slot
    }
}
// 自定义事故：parts 依次拼接，字符串按原文，iota 按其显示文本，Component 原样
function MishapJS(parts, options) {
    let { color, execute } = options || {}
    let message = Text.empty()
    for (let part of parts) {
        if (part instanceof Iota) message.append(part.display())
        else if (typeof part === 'string') message.append(Text.of(part))
        else message.append(part)
    }
    let pigment = new FrozenPigment(Item.of('hexcasting:dye_colorizer_' + (color || 'red')), new JavaUUID(0, 0))
    return new JavaAdapter(Mishap, {
        accentColor(env, ctx) { return pigment },
        errorMessage(env, ctx) { return message },
        execute(env, ctx, stack) { if (execute) execute(env, ctx, stack) },
    })
}
// 把栈下标 index 处（0 为栈顶）的 iota 换成垃圾，同原版类型错误
let _garbageAt = index => (env, ctx, stack) => {
    let i = stack.size() - 1 - index
    if (i >= 0) stack.set(i, new GarbageIota())
}
// 值不对：类型对，但值不满足条件。expected 写成「一个……」
function MishapValue(iota, index, expected) {
    return MishapJS([`本应在栈下标为${index}处接受${expected}，而实际为`, iota], { color: 'gray', execute: _garbageAt(index) })
}
// 目标不对：实体、方块、物品的状态不满足。actual 省略时显示 iota 本身
function MishapTarget(iota, index, expected, actual) {
    return MishapJS([`需要${expected}，而实际是`, actual === undefined ? iota : actual], { color: 'brown', execute: _garbageAt(index) })
}

// 指向已删记录（整份拆走、用光）的物元读数量、物品、标签会抛内部错误，读之前先过这里。
function requireMoteRecord(mote, depth) {
    let record = mote.getRecord()
    if (record == null || record.getCount() <= 0) throw MishapTarget(mote, depth, '一个有物品且储存器已加载的物元')
    return record
}

let autumnMediaValues = {
    'hexcasting:amethyst_dust': 10000,
    'minecraft:amethyst_shard': 50000,
    'hexcasting:charged_amethyst': 100000
}
global.autumnMediaValue = id => autumnMediaValues[id]
let $AutumnEffectRegistry = Java.loadClass('net.minecraftforge.registries.ForgeRegistries').MOB_EFFECTS
global.autumnEffectId = instance => $AutumnEffectRegistry.getKey(instance.getEffect())

// priority: 9

global.PatternOperateMap = global.PatternOperateMap || {}

// 反观
let $AfQuoteState = Java.loadClass('com.yhy.autumnfloods.hex.QuoteState')
let $AfQuotedIota = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.CastingImage$ParenthesizedIota')
let $AfUnquoteMishap = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell')
let $AfQuoteList = Java.loadClass('java.util.ArrayList')

global.PatternOperateMap['requote'] = (stack, env, image) => {
    let saved = $AfQuoteState.savedQuote(image)
    if (saved.isEmpty()) throw new $AfUnquoteMishap('invalid_unquote', new ResourceLocation('homo:requote'))

    let previous = CastingImage.loadFromNbt(saved, env.getWorld())
    let quoted = new $AfQuoteList(previous.getParenthesized())
    stack.forEach(iota => quoted.add(new $AfQuotedIota(iota, false)))
    // 恢复到内化时保存的操作数。
    let restored = previous.copy(previous.getStack(), previous.getParenCount(), quoted, previous.getEscapeNext(),
        previous.getOpsConsumed(), previous.getUserData())
    return { newImage: restored, sound: HexEvalSounds.THOTH }
}

// 溯游
global.PatternOperateMap["media"] = (stack, env, img, cont) => {
    let player = env.caster
    if (player && player.isPlayer()) {
        if (!player.stages.has('everBook')) {
            let url = 'https://www.mcmod.cn/post/4857.html'
            player.tell(
                Text.of('真 · 永恒之书')
                .gold()
                .underlined()
                .clickOpenUrl(url)
                .hover('咒术机理的书写艺术')
            )
            player.stages.add('everBook')
        }
    }
    // 门关篇：前七段都过了才授予，只认玩家自己施放。
    if (!AutumnFloods.trial.isHandCast(env)) return
    let chain = global.afTrialChain
    for (let i = 0; i < chain.length - 1; i++) {
        if (!global.afAdvancementDone(player, chain[i])) return
    }
    if (global.afAdvancementDone(player, chain[chain.length - 1])) return
    global.afAwardTrial(player, chain[chain.length - 1])
    player.tell(Text.of('序章至此完成，正文未完待续。').gold())
}

global.afAdvancement = (player, id) => player.server.getAdvancements().getAdvancement(new ResourceLocation(id))
global.afAdvancementDone = (player, id) => player.getAdvancements().getOrStartProgress(global.afAdvancement(player, id)).isDone()
// 启迪的条件名沿用原版 brainsweep，其余是 judged。
global.afAwardTrial = (player, id) => player.getAdvancements().award(global.afAdvancement(player, id), id === 'hexcasting:enlightenment' ? 'brainsweep' : 'judged')

global.restoreAutumnSpirit = player => {
    let stateTag = player.persistentData.getCompound('the_spirit')
    let type = player.persistentData.getList('type', 8)
    let long = player.persistentData.getList('long', 3)
    let deep = player.persistentData.getList('deep', 3)
    player.maxHealth = stateTag.getDouble('max_health')
    player.health = stateTag.getDouble('health')
    player.teleportTo(
        stateTag.getString('dimension'),
        stateTag.getDouble('pos_x'),
        stateTag.getDouble('pos_y'),
        stateTag.getDouble('pos_z'),
        stateTag.getDouble('yaw'),
        stateTag.getDouble('pitch')
    )
    player.foodLevel = stateTag.getDouble('food')
    player.airSupply = stateTag.getDouble('air')
    let zero = new Vec3d(0, 0, 0)
    player.setDeltaMovement(zero)
    player.removeAllEffects()
    player.hurtMarked = true
    player.extinguish()

    for (let i = 0; i < type.size(); i++) {
        let effectId = type.getString(i)
        let duration = long.getInt(i)
        let amplifier = deep.getInt(i)
        if (effectId) {
            player.potionEffects.add(effectId, duration, amplifier)
        }
    }
    player.persistentData.remove('type')
    player.persistentData.remove('long')
    player.persistentData.remove('deep')
    player.persistentData.remove('the_spirit')

    // 回溯成功的副作用：秋水手册已解锁的图案里随机一个，使用计数加一。再次施放与濒死回溯都走这里。
    let unlocked = AutumnFloods.pattern.unlocked(player)
    if (!unlocked.isEmpty()) {
        AutumnFloods.count.add(player.server, player.uuid, unlocked.get(Math.floor(Math.random() * unlocked.size())))
    }
}

// 溯洄免费。全视中按施法环境的维度留痕，恢复药水时不还原原来的显示设置。
global.PatternOperateMap["the_spirit"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let hasStage = player.stages.has("oneInSpirit")
    if (!hasStage) {
        player.stages.add("oneInSpirit")
        player.tell("溯洄刻印于此，使用或谬误时回溯")
    }
    if (player.persistentData.contains('the_spirit')) {
        global.restoreAutumnSpirit(player)
    } else {
        let stateTag = player.persistentData.getCompound('the_spirit')
        stateTag.putDouble('max_health', player.getAttribute('minecraft:generic.max_health').getBaseValue())
        stateTag.putString('dimension', env.world.dimension)
        stateTag.putDouble('health', player.getHealth())
        stateTag.putDouble('food', player.foodLevel)
        stateTag.putDouble('air', player.airSupply)
        stateTag.putDouble('pitch', player.pitch)
        stateTag.putDouble('yaw', player.yaw)
        stateTag.putDouble('pos_x', player.x)
        stateTag.putDouble('pos_y', player.y)
        stateTag.putDouble('pos_z', player.z)

        let type = player.persistentData.getList('type', 8)
        let long = player.persistentData.getList('long', 3)
        let deep = player.persistentData.getList('deep', 3)
        let potions = player.getActiveEffects().toArray()
        let size = potions.length
        for (let i = 0; i < size; i++) {
            let result = String(global.autumnEffectId(potions[i]))
            type.add(i, result)
            long.add(i, potions[i].duration)
            deep.add(i, potions[i].amplifier)
        }
        player.persistentData.put('type', type)
        player.persistentData.put('long', long)
        player.persistentData.put('deep', deep)
        player.persistentData.put('the_spirit', stateTag)
    }
}

// 斡维
global.PatternOperateMap["rotate"] = (stack, env) => {
    let args = new Args(stack, 3)
    let entity = args.entity(0)
    let axis = args.vec3(1)
    let angle = args.double(2)
    let fullTurn = 2 * KMath.PI
    let axisScale = Math.max(Math.abs(axis.x()), Math.abs(axis.y()), Math.abs(axis.z()))
    if (axisScale === 0) throw MishapValue(args.get(1), 1, '一个非零向量')
    if (!(angle >= 0 && angle <= fullTurn)) throw MishapValue(args.get(2), 0, '一个在 0 到 2π 之间的数')
    ActionJS.helpers.assertEntityInRange(env, entity)
    if (angle === 0 || angle === fullTurn) return

    let scaledAxis = new Vec3d(axis.x() / axisScale, axis.y() / axisScale, axis.z() / axisScale)
    let unitAxis = scaledAxis.normalize()
    let pos = entity.position()
    let cosine = Math.cos(angle)
    let rotated = pos.scale(cosine)
        .add(pos.cross(unitAxis).scale(Math.sin(angle)))
        .add(unitAxis.scale(unitAxis.dot(pos) * (1 - cosine)))
    // 原版会在下一刻把仍在乘坐的目标移回载具。
    entity.removeVehicle()
    if (entity.isPlayer()) {
        // 相对传送让玩家客户端保留速度。
        let offset = rotated.subtract(pos)
        entity.teleportRelative(offset.x(), offset.y(), offset.z())
    } else {
        entity.teleportToWithTicket(rotated.x(), rotated.y(), rotated.z())
    }
}

// 造物免费。
global.PatternOperateMap["artifact"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 2)
    let slot = args.double(0)
    ActionJS.helpers.assertSlot(args.get(0), 1)
    let patterns = args.list(1)
    
    let artifact = player.offHandItem
    if (artifact.isEmpty()) {
        throw MishapBadOffhandItem.of(artifact, 'artifact')
    }
    let media = player.getInventory().getItem(slot)

    if (artifact.id !== "hexcasting:trinket" && artifact.id !== "hexcasting:artifact") {
        throw MishapBadOffhandItem.of(artifact, 'artifact')
    }

    let hexHolder = IXplatAbstractions.INSTANCE.findHexHolder(artifact)
    if (!hexHolder) {
        throw MishapBadOffhandItem.of(artifact, 'artifact')
    }

    let hexmedia = 0
    let startMedia = 0
    let nbt = artifact.nbt || {}
    if (nbt["hexcasting:media"] !== undefined) {
        hexmedia = nbt["hexcasting:media"]
    }
    if (nbt["hexcasting:start_media"] !== undefined) {
        startMedia = nbt["hexcasting:start_media"]
    }

    let mediaValue = global.autumnMediaValue(media.id)
    if (!media.isEmpty() && mediaValue) {
        let omega = mediaValue * media.count + hexmedia
        hexHolder.writeHex(patterns, env.pigment, omega)
        artifact.nbt.putLong('hexcasting:start_media', Math.max(startMedia, omega))
        player.getInventory().setItem(slot, 'minecraft:air')
    } else {
        hexHolder.writeHex(patterns, env.pigment, hexmedia)
        artifact.nbt.putLong('hexcasting:start_media', Math.max(startMedia, hexmedia))
    }
}

// 制作试剂瓶免费。
global.PatternOperateMap["battery"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 1)
    let slot = args.double(0)
    ActionJS.helpers.assertSlot(args.get(0), 0)
    
    let media = player.getInventory().getItem(slot)

    let mediaValue = global.autumnMediaValue(media.id)
    if (!media.isEmpty() && mediaValue) {
        let omega = mediaValue * media.count
        let battery = Item.of('hexcasting:battery', {
                "hexcasting:media": omega,
                "hexcasting:start_media": omega
            }
        )
        player.getInventory().setItem(slot, battery)
    } else {
        throw MishapValue(args.get(0), 0, '一个装有紫水晶粉、紫水晶碎片或充能紫水晶的槽位编号')
    }
}

// 明晰
global.PatternOperateMap["grid"] = (stack, env) => {
    let args = new Args(stack, 1)
    let num = args.double(0)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    if (!(num >= 0.5 && num <= 4)) throw MishapValue(args.get(0), 0, '一个 0.5 至 4.0 的数')
    player.getAttribute('hexcasting:grid_zoom').setBaseValue(num)
}

// ==== meta ====

// IotaType 的方法表包含客户端 Font，专用服务端由列表和施法栈间接调用同一套 NBT 编解码。
global.saveExtensionIota = iota => ListIota([iota]).serialize().getCompound(0)
global.loadExtensionIota = (tag, level) => {
    let stack = new ListTag()
    stack.add(tag)
    let image = new CompoundTag()
    image.put('stack', stack)
    return CastingImage.loadFromNbt(image, level).stack[0]
}

// 界面法术
let $CanvasServerPlayer = Java.loadClass('net.minecraft.server.level.ServerPlayer')
let $CanvasUUID = Java.loadClass('java.util.UUID')
let afCanvasSessions = new Map()
let afCanvasControlLimit = 64
let afCanvasTextLimit = 256
let afCanvasIotaBytes = 4096
let afCanvasButtonSteps = 128
let afCanvasSnapshotBytes = 16384
let afCanvasSnapshotVersion = 4
let afCanvasControlKinds = ['display', 'input', 'checkbox', 'button']

// 外观列表的绘彩编号，1 起依次对应；0 是玩家自己当前的绘彩。新增的往后接。
global.afCanvasPigmentItems = [
    'dye_colorizer_red', 'dye_colorizer_orange', 'dye_colorizer_yellow', 'dye_colorizer_green', 'dye_colorizer_cyan',
    'dye_colorizer_blue', 'dye_colorizer_purple', 'dye_colorizer_white', 'dye_colorizer_black',
    'pride_colorizer_aroace', 'pride_colorizer_pansexual', 'pride_colorizer_lesbian', 'pride_colorizer_genderfluid',
    'pride_colorizer_bisexual', 'pride_colorizer_gay', 'pride_colorizer_intersex',
    'uuid_colorizer', 'default_colorizer', 'ancient_colorizer'
]

function afCanvasCaster(env) {
    let player = env.caster
    if (!(player instanceof $CanvasServerPlayer) || !player.equals(env.castingEntity)) throw MishapBadCaster()
    return player
}

function afCanvasSession(player) {
    return afCanvasSessions.get(String(player.uuid))
}

function afCanvasClose(player, notify) {
    let canvas = afCanvasSession(player)
    afCanvasSessions.delete(String(player.uuid))
    if (canvas && canvas.visible && notify) player.sendData('homo:canvas_close', { session: canvas.visible })
}

function afCanvasLookup(player, data) {
    let canvas = afCanvasSession(player)
    if (player.isAlive() && canvas && canvas.blocking && canvas.token === canvas.visible &&
        canvas.token === String(data.getString('session'))) {
        return canvas
    }
}

function afCanvasEncoded(iota, depth) {
    if (iota.size() <= afCanvasButtonSteps + 1) {
        let tag = global.saveExtensionIota(iota)
        if (tag.sizeInBytes() <= afCanvasIotaBytes) return tag
    }
    throw MishapValue(iota, depth, '一个不超过界面长度上限的内容')
}

// NBT 的字符串采用 Java modified UTF-8，包含一个两字节长度字段。
function afCanvasUtfBytes(text) {
    let bytes = 2
    for (let i = 0; i < text.length; i++) {
        // Rhino 的 charCodeAt 返回 Character；逐个 UTF-16 单元迭代，代理对仍计 6 字节。
        let unit = text.codePointAt(i)
        bytes += unit > 0 && unit <= 0x7F ? 1 : unit <= 0x7FF ? 2 : 3
    }
    return bytes
}

function afCanvasTagBytes(tag, limit) {
    switch (tag.getId()) {
        case 0: return 0
        case 1: return 1
        case 2: return 2
        case 3:
        case 5: return 4
        case 4:
        case 6: return 8
        case 7: return 4 + tag.size()
        case 8: return afCanvasUtfBytes(String(tag.getAsString()))
        case 9: {
            let bytes = 5
            for (let i = 0; i < tag.size() && bytes <= limit; i++) {
                bytes += afCanvasTagBytes(tag.get(i), limit - bytes)
            }
            return bytes
        }
        case 10: {
            let bytes = 1
            for (let key of tag.getAllKeys()) {
                bytes += 1 + afCanvasUtfBytes(String(key)) + afCanvasTagBytes(tag.get(key), limit - bytes)
                if (bytes > limit) break
            }
            return bytes
        }
        case 11: return 4 + tag.size() * 4
        case 12: return 4 + tag.size() * 8
    }
}

function afCanvasFitsBytes(iota, limit) {
    // NBT 根节点另有类型字节与空名称。
    return afCanvasTagBytes(global.saveExtensionIota(iota), limit - 3) <= limit - 3
}

// 界面区域与思绪的屏幕点共用：参照区域划成 162 个单位，返回区块中心。
// 0 是正中，1—81 是 9×9 粗格（左上角起先左右后上下），82 起是 81×81 细格。
function afScreenCell(position) {
    if (position === 0) return [81, 81]
    let cells = position <= 81 ? 9 : 81
    let index = position <= 81 ? position - 1 : position - 82
    let half = 81 / cells
    return [(2 * (index % cells) + 1) * half, (2 * Math.floor(index / cells) + 1) * half]
}

function afCanvasRegion(iota, depth) {
    if (!(iota instanceof Vec3Iota)) throw MishapInvalidIota.of(iota, depth, 'class.vector')
    let vector = iota.vec3
    let width = vector.x(), height = vector.y(), position = vector.z()
    if (!Number.isInteger(width) || !Number.isInteger(height) || !Number.isInteger(position) ||
        width < 1 || width > 81 || height < 1 || height > 81 || position < 0 || position > 6642) {
        throw MishapValue(iota, depth, '一个宽高为 1 至 81、位置为 0 至 6642 的整数区域向量')
    }
    let center = afScreenCell(position)
    let x = center[0], y = center[1]
    let bounds = { x0: x - width, y0: y - height, x1: x + width, y1: y + height }
    if (bounds.x0 < 0 || bounds.y0 < 0 || bounds.x1 > 162 || bounds.y1 > 162) {
        throw MishapValue(iota, depth, '一个完全位于参照区域内的区域向量')
    }
    return bounds
}

function afCanvasAppearanceVector(iota, depth, limits, description) {
    if (!(iota instanceof Vec3Iota)) throw MishapInvalidIota.of(iota, depth, 'class.vector')
    let vector = iota.vec3
    let components = [vector.x(), vector.y(), vector.z()]
    if (!components.every((value, index) => Number.isInteger(value) && value >= 0 && value <= limits[index])) {
        throw MishapValue(iota, depth, description)
    }
    return components
}

// 外观项为 [区域向量, 绘彩编号, 不透明度]，编号对应的绘彩物品见本文件的 global.afCanvasPigmentItems。
function afCanvasAppearanceNumber(iota, depth, limit, description) {
    if (!(iota instanceof DoubleIota)) throw MishapInvalidIota.of(iota, depth, 'class.double')
    let value = iota.double
    if (!Number.isInteger(value) || value < 0 || value > limit) throw MishapValue(iota, depth, description)
    return value
}

function afCanvasReadAppearance(iota, depth) {
    if (iota === null) return null
    let list = iota.list
    if (list.size() > 32) throw MishapValue(iota, depth, '一个最多包含 32 项的外观列表')
    let appearance = []
    for (let i = 0; i < list.size(); i++) {
        let entry = list.getAt(i)
        if (!(entry instanceof ListIota) || entry.list.size() !== 3) {
            throw MishapValue(entry, depth, '一个包含区域、绘彩编号和不透明度的外观项')
        }
        let fields = entry.list
        appearance.push({
            bounds: afCanvasRegion(fields.getAt(0), depth),
            pigment: afCanvasAppearanceNumber(fields.getAt(1), depth, 19, '一个 0 至 19 的整数绘彩编号'),
            alpha: afCanvasAppearanceNumber(fields.getAt(2), depth, 64, '一个 0 至 64 的整数不透明度')
        })
    }
    return appearance
}

function afCanvasNewPanel(region, regionDepth, blocking, appearanceIota, appearanceDepth) {
    return {
        region: region, bounds: afCanvasRegion(region, regionDepth), token: String($CanvasUUID.randomUUID()),
        blocking: blocking, appearanceIota: appearanceIota, appearance: afCanvasReadAppearance(appearanceIota, appearanceDepth),
        controls: new Map(), dirty: new Map(), publishedIds: new Set(), sequence: 0
    }
}

function afCanvasReplacePanel(player, canvas) {
    let previous = afCanvasSession(player)
    canvas.visible = previous && previous.visible
    afCanvasSessions.set(String(player.uuid), canvas)
}

function afCanvasMark(canvas, control) {
    canvas.dirty.set(control.id, control)
}

function afCanvasValueTag(kind, value, depth) {
    if (kind === 'input') {
        if (!(value instanceof StringIota)) throw MishapInvalidIota.of(value, depth, 'class.string')
        if (String(value.string).length > afCanvasTextLimit) {
            throw MishapValue(value, depth, '一个不超过 256 个字符的字符串')
        }
    } else if (kind === 'checkbox') {
        if (!(value instanceof BooleanIota)) throw MishapInvalidIota.of(value, depth, 'class.boolean')
    } else {
        return afCanvasEncoded(value, depth)
    }
}

function afCanvasCountPatterns(iota) {
    if (iota instanceof PatternIota) return 1
    if (!(iota instanceof ListIota)) return 0
    let list = iota.list, count = 0
    for (let i = 0; i < list.size(); i++) {
        count += afCanvasCountPatterns(list.getAt(i))
        if (count > afCanvasButtonSteps) break
    }
    return count
}

function afCanvasAddControl(canvas, kind, args, img, restore) {
    let depth = index => restore ? 0 : args.length - index - 1
    let region = args[0], idIota = args[1]
    if (!canvas.blocking && kind !== 'display') {
        throw MishapTarget(region, depth(0), '一个阻挡玩家游戏的界面（非阻挡界面只允许显示屏）')
    }
    let bounds = afCanvasRegion(region, depth(0))
    if (!(idIota instanceof DoubleIota)) throw MishapInvalidIota.of(idIota, depth(1), 'class.double')
    let id = idIota.double
    let existing = canvas.controls.get(id)
    if (restore && existing) throw MishapValue(idIota, 0, '一个面板内未重复的控件编号')
    if (!existing && canvas.controls.size >= afCanvasControlLimit) {
        throw MishapTarget(idIota, depth(1), '一个已有的控件编号（界面控件已满）')
    }
    for (let other of canvas.controls.values()) {
        if (other === existing) continue
        if (bounds.x0 < other.x1 && other.x0 < bounds.x1 && bounds.y0 < other.y1 && other.y0 < bounds.y1) {
            throw MishapValue(region, depth(0), '一个不与其他控件重叠的区域向量')
        }
    }

    let value = args[2]
    if (args.length === 2) value = kind === 'input' ? StringIota.makeUnchecked('') : BooleanIota(false)
    let control = Object.assign({ id: id, kind: kind, region: region, value: value }, bounds)
    control.encoded = afCanvasValueTag(kind, value, depth(2))
    if (kind === 'button') {
        let code = args[3]
        if (!(code instanceof ListIota)) throw MishapInvalidIota.of(code, depth(3), 'class.list')
        if (afCanvasCountPatterns(code) > afCanvasButtonSteps || !afCanvasFitsBytes(code, afCanvasIotaBytes)) {
            throw MishapValue(code, depth(3), '一个不超过 4096 字节且最多包含 128 个图案的列表')
        }
        control.code = code
        control.raven = img.userData.copy()
    }
    control.order = ++canvas.sequence
    control.version = control.order
    canvas.controls.delete(id)
    canvas.controls.set(id, control)
    afCanvasMark(canvas, control)
}

global.PatternOperateMap['prototype/canvas_open'] = (stack, env) => {
    let player = afCanvasCaster(env)
    let index = stack.length - 1
    // 传入空值即关闭界面。
    if (stack[index] instanceof NullIota) {
        new Args(stack, 1)
        afCanvasClose(player, true)
        return
    }
    let appearance = stack[index] instanceof ListIota ? stack[index--] : null
    let blocking = stack[index] instanceof BooleanIota ? stack[index--].bool : true
    let regionDepth = stack.length - index - 1
    let args = new Args(stack, regionDepth + 1)
    afCanvasReplacePanel(player, afCanvasNewPanel(args.get(0), regionDepth, blocking, appearance, 0))
}

afCanvasControlKinds.forEach(kind => {
    global.PatternOperateMap['prototype/canvas_' + kind] = (stack, env, img) => {
        let player = afCanvasCaster(env)
        let count = kind === 'button' ? 4 : kind === 'display' ? 3 : 2
        let args = new Args(stack, count)
        let canvas = afCanvasSession(player)
        if (!canvas) throw MishapTarget(args.get(1), count - 2, '一个已打开的界面')
        afCanvasAddControl(canvas, kind, args.data, img, false)
    }
})

// 传入编号读控件；真返回整个面板列表，假返回所有编号。
global.PatternOperateMap['prototype/canvas_read'] = (stack, env) => {
    let canvas = afCanvasSession(afCanvasCaster(env))
    let args = new Args(stack, 1)
    let target = args.get(0)
    if (target instanceof BooleanIota) {
        if (!canvas) stack.push(NullIota())
        else if (target.bool) stack.push(afCanvasSnapshot(canvas))
        else stack.push(ListIota(Array.from(canvas.controls.keys(), id => DoubleIota(id))))
        return
    }
    let control = canvas && canvas.controls.get(args.double(0))
    stack.push(control ? control.value : NullIota())
}

// (编号, 任意值) 写控件；(假, 编号) 抹除控件；(真, 面板列表) 取出面板。
global.PatternOperateMap['prototype/canvas_write'] = (stack, env, img) => {
    let player = afCanvasCaster(env)
    let canvas = afCanvasSession(player)
    let args = new Args(stack, 2)
    let first = args.get(0)
    if (first instanceof BooleanIota) {
        if (first.bool) afCanvasRestore(player, args, img)
        else afCanvasErase(canvas, args.double(1))
        return
    }
    let id = args.double(0)
    let control = canvas && canvas.controls.get(id)
    if (!control) throw MishapTarget(first, 1, '一个已有的控件编号')
    let value = args.get(1)
    let encoded = afCanvasValueTag(control.kind, value, 0)
    if (encoded) {
        if (!encoded.equals(control.encoded)) {
            control.encoded = encoded
            afCanvasMark(canvas, control)
        }
    } else {
        // 法术写入优先于客户端尚未提交的编辑。
        control.version = ++canvas.sequence
        afCanvasMark(canvas, control)
    }
    control.value = value
}

function afCanvasErase(canvas, id) {
    if (!canvas || !canvas.controls.delete(id)) return
    if (canvas.publishedIds.has(id)) canvas.dirty.set(id, { id: id, kind: 'erase' })
    else canvas.dirty.delete(id)
}

// [版本, 面板区域, [[类型, ID, 区域, 当前值, 按钮代码（仅按钮）], ...], 阻挡, 外观或 null]
function afCanvasSnapshot(canvas) {
    let controls = Array.from(canvas.controls.values(), control => {
        let fields = [StringIota.makeUnchecked(control.kind), DoubleIota(control.id), control.region, control.value]
        if (control.kind === 'button') fields.push(control.code)
        return ListIota(fields)
    })
    let snapshot = ListIota([
        DoubleIota(afCanvasSnapshotVersion), canvas.region, ListIota(controls),
        BooleanIota(canvas.blocking), canvas.appearanceIota === null ? NullIota() : canvas.appearanceIota
    ])
    if (!afCanvasFitsBytes(snapshot, afCanvasSnapshotBytes)) {
        throw MishapJS(['面板列表不得超过 16384 字节'], { color: 'gray' })
    }
    return snapshot
}

function afCanvasRestore(player, args, img) {
    let snapshot = args.get(1)
    let fields = args.list(1)
    let badFormat = () => MishapValue(snapshot, 0, '一个格式正确的面板列表')
    if (fields.size() < 3 || !(fields.getAt(0) instanceof DoubleIota) || !(fields.getAt(2) instanceof ListIota)) {
        throw badFormat()
    }
    let version = fields.getAt(0)
    if (version.double !== afCanvasSnapshotVersion) {
        throw MishapValue(version, 0, '一个受支持的面板格式版本号')
    }
    if (fields.size() !== 5) throw badFormat()
    let mode = fields.getAt(3), style = fields.getAt(4)
    if (!(mode instanceof BooleanIota) || !(style instanceof NullIota || style instanceof ListIota)) throw badFormat()
    let blocking = mode.bool
    let appearance = style instanceof ListIota ? style : null
    let controls = fields.getAt(2).list
    if (controls.size() > afCanvasControlLimit) throw MishapValue(snapshot, 0, '一个最多包含 64 个控件的面板列表')
    if (!afCanvasFitsBytes(snapshot, afCanvasSnapshotBytes)) {
        throw MishapValue(snapshot, 0, '一个不超过 16384 字节的面板列表')
    }

    let canvas = afCanvasNewPanel(fields.getAt(1), 0, blocking, appearance, 0)
    for (let i = 0; i < controls.size(); i++) {
        let entry = controls.getAt(i)
        if (!(entry instanceof ListIota)) throw badFormat()
        let record = entry.list
        if (record.size() < 4 || !(record.getAt(0) instanceof StringIota)) throw badFormat()
        let kind = String(record.getAt(0).string)
        if (!afCanvasControlKinds.includes(kind) || record.size() !== (kind === 'button' ? 5 : 4)) throw badFormat()
        let control = [record.getAt(2), record.getAt(1), record.getAt(3)]
        if (kind === 'button') control.push(record.getAt(4))
        afCanvasAddControl(canvas, kind, control, img, true)
    }
    afCanvasReplacePanel(player, canvas)
}

function afCanvasPutBounds(tag, bounds) {
    tag.putDouble('x0', bounds.x0)
    tag.putDouble('y0', bounds.y0)
    tag.putDouble('x1', bounds.x1)
    tag.putDouble('y1', bounds.y1)
}

function afCanvasPanelTag(packet, canvas) {
    afCanvasPutBounds(packet, canvas.bounds)
    packet.putBoolean('blocking', canvas.blocking)
    if (canvas.appearance === null) return
    let list = new ListTag()
    canvas.appearance.forEach(layer => {
        let tag = new CompoundTag()
        afCanvasPutBounds(tag, layer.bounds)
        tag.putInt('pigment', layer.pigment)
        tag.putInt('alpha', layer.alpha)
        list.add(tag)
    })
    packet.put('appearance', list)
}

function afCanvasControlTag(control) {
    let tag = new CompoundTag()
    tag.putDouble('id', control.id)
    tag.putString('kind', control.kind)
    if (control.kind === 'erase') return tag
    afCanvasPutBounds(tag, control)
    tag.putDouble('order', control.order)
    tag.putDouble('version', control.version)
    if (control.kind === 'input') tag.putString('text', control.value.string)
    else if (control.kind === 'checkbox') tag.putBoolean('checked', control.value.bool)
    else tag.put('iota', control.encoded)
    return tag
}

global.afCanvas = {
    close: afCanvasClose,
    reset: () => afCanvasSessions.clear(),
    flush(player) {
        let canvas = afCanvasSession(player)
        if (!canvas) return
        if (!player.isAlive()) {
            afCanvasClose(player, true)
            return
        }
        let open = canvas.visible !== canvas.token
        if (!open && canvas.dirty.size === 0) return
        let packet = new CompoundTag()
        packet.putString('session', canvas.token)
        packet.putBoolean('open', open)
        if (open) afCanvasPanelTag(packet, canvas)
        let controls = new ListTag()
        let updates = open ? canvas.controls : canvas.dirty
        updates.forEach(control => controls.add(afCanvasControlTag(control)))
        packet.put('controls', controls)
        player.sendData('homo:canvas_sync', packet)
        canvas.visible = canvas.token
        canvas.publishedIds = new Set(canvas.controls.keys())
        canvas.dirty.clear()
    },
    dismiss(player, data) {
        if (afCanvasLookup(player, data)) afCanvasClose(player, false)
    },
    edit(player, data) {
        let canvas = afCanvasLookup(player, data)
        if (!canvas || !data.contains('id', 6) || !data.contains('version', 6)) return
        let control = canvas.controls.get(data.getDouble('id'))
        if (!control || control.version !== data.getDouble('version')) return
        if (control.kind === 'input' && data.contains('text', 8)) {
            let text = String(data.getString('text'))
            if (text.length <= afCanvasTextLimit) control.value = StringIota.makeUnchecked(text)
        } else if (control.kind === 'checkbox' && data.contains('checked', 1)) {
            control.value = BooleanIota(data.getBoolean('checked'))
        }
    },
    button(player, data) {
        let canvas = afCanvasLookup(player, data)
        if (!canvas || !data.contains('id', 6)) return
        let control = canvas.controls.get(data.getDouble('id'))
        if (control && control.kind === 'button') return control
    }
}

// 狄俄尼索斯之策略
function dionysusTask(spell, img) {
    let task = new CompoundTag()
    task.put('spell', global.saveExtensionIota(spell))
    task.put('image', img.userData.copy())
    return task
}

global.runDionysusTask = (player, task) => {
    let level = player.getLevel()
    let spell = global.loadExtensionIota(task.getCompound('spell'), level)
    let env = global.afScriptStaffEnv(player, InteractionHand.MAIN_HAND)
    let vm = CastingVM.empty(env)
    let imageTag = new CompoundTag()
    imageTag.put('userdata', task.getCompound('image'))
    vm.setImage(vm.image.loadFromNbt(imageTag, level))
    vm.queueExecuteAndWrapIotas(spell.list, level)
}

global.PatternOperateMap["forever"] = (stack, env, img) => {
    let player = env.caster
    if (!player || !player.isPlayer()) throw MishapBadCaster()

    let top = new Args(stack, 1, true).get(0)
    let data = player.persistentData
    let named = data.getCompound('hex_loops')
    if (top instanceof NullIota) {
        stack.pop()
        let ids = []
        for (let id of named.getAllKeys()) ids.push(StringIota.makeUnchecked(id))
        stack.push(ListIota(ids))
        return
    }
    if (!(top instanceof StringIota || top instanceof DoubleIota)) {
        throw MishapInvalidIota.of(top, 0, 'class.double_string_null')
    }

    let second = new Args(stack, 2, true).get(0)
    if (top instanceof DoubleIota) {
        if (second instanceof NullIota || second instanceof BooleanIota) {
            throw MishapInvalidIota.of(top, 0, 'class.string')
        }
        let args = new Args(stack, 2)
        args.list(0)
        let count = Math.ceil(args.double(1))
        if (!Number.isFinite(count)) throw MishapValue(top, 0, '一个有限的次数')
        if (count <= 0) return
        let task = dionysusTask(args.get(0), img)
        if (count > 1) {
            let finite = data.getCompound('hex_loops_finite')
            task.putDouble('remaining', count - 1)
            task.putLong('next_tick', player.server.overworld().getTime() + 1)
            finite.put(String(JavaUUID.randomUUID()), task)
            data.put('hex_loops_finite', finite)
        }
        global.runDionysusTask(player, task)
        return
    }

    let id = top.string
    if (second instanceof DoubleIota) {
        let interval = second.double
        if (!Number.isSafeInteger(interval) || interval < 0) throw MishapValue(second, 1, '一个非负整数')
        if (interval === 0) {
            new Args(stack, 2)
            named.remove(id)
            if (named.isEmpty()) data.remove('hex_loops')
        } else if (!(stack[stack.length - 3] instanceof ListIota)) {
            // 下面不是图案列表：只改已有循环的间隔。
            new Args(stack, 2)
            if (!named.contains(id)) return
            let task = named.getCompound(id)
            task.putLong('interval', interval)
            task.putLong('wait', interval)
            named.put(id, task)
            data.put('hex_loops', named)
        } else {
            let args = new Args(stack, 3)
            args.list(0)
            let task = dionysusTask(args.get(0), img)
            task.putLong('interval', interval)
            task.putLong('wait', 1)
            task.putInt('since', player.server.getTickCount())
            named.put(id, task)
            data.put('hex_loops', named)
        }
    } else if (second instanceof NullIota) {
        new Args(stack, 2)
        stack.push(BooleanIota(named.contains(id)))
    } else {
        throw MishapInvalidIota.of(second, 1, 'class.double')
    }
}

// 匝格瑞俄斯之策略
// KubeJS 没有这两个时机的事件，转给服务端脚本。
ForgeEvents.onEvent('net.minecraftforge.event.entity.player.PlayerInteractEvent$LeftClickBlock', event => {
    if (global.afHexLeftClick) global.afHexLeftClick(event)
})
ForgeEvents.onEvent('net.minecraftforge.event.entity.living.LivingDamageEvent', event => {
    if (global.afHexDamage) global.afHexDamage(event)
})
global.PatternOperateMap["event"] = (stack, env, img) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    let size = stack.length
    if (size < 2) throw MishapNotEnoughArgs(2, size)

    let consumeAndGet = count => new Args(stack, count).data
    let pre_first = stack[size - 1]
    let pre_second = stack[size - 2]
    let pre_third = null
    let isEventNumber = n => Number.isInteger(n) && n >= 1 && n <= 16
    // 登记的键换过前缀，旧写法的登记随之作废。
    let eventKeyOf = n => 'HexEventV2_' + n

    if (pre_second instanceof StringIota) {
        if (size < 3) throw MishapNotEnoughArgs(3, size)
        if (!(pre_first instanceof DoubleIota)) throw MishapInvalidIota.of(pre_first, 0, 'class.double')
        if (!isEventNumber(pre_first.double)) throw MishapValue(pre_first, 0, '一个有效的事件编号')
        pre_third = stack[size - 3]
        if (!(pre_third instanceof ListIota) && !(pre_third instanceof BooleanIota) && !(pre_third instanceof NullIota))
            throw MishapInvalidIota.of(pre_third, 2, 'class.boolean_patterns_null')
    } else if (pre_second instanceof DoubleIota) {
        if (!isEventNumber(pre_second.double)) throw MishapValue(pre_second, 1, '一个有效的事件编号')
        if (!(pre_first instanceof BooleanIota) && !(pre_first instanceof NullIota) && !(pre_first instanceof StringIota))
            throw MishapInvalidIota.of(pre_first, 0, 'class.boolean_string_null')
    } else {
        throw MishapInvalidIota.of(pre_second, 1, 'class.double_string')
    }

    if (pre_third instanceof ListIota && pre_second instanceof StringIota && pre_first instanceof DoubleIota) {
        if (size < 4) throw MishapNotEnoughArgs(4, size)
        let condition = stack[size - 4]
        if (!(condition instanceof ListIota) && !(condition instanceof NullIota))
            throw MishapInvalidIota.of(condition, 3, 'class.boolean_patterns_null')
        let consumed = consumeAndGet(4)
        let name = consumed[2].string
        let entry = new CompoundTag()
        if (condition instanceof ListIota) entry.put('condition', global.saveExtensionIota(consumed[0]))
        entry.put('spell', global.saveExtensionIota(consumed[1]))
        entry.put('enabled', true)
        let eventKey = eventKeyOf(consumed[3].double)
        let entries = player.persistentData.getCompound(eventKey)
        entries.put(name, entry)
        player.persistentData.put(eventKey, entries)
    } else if (pre_third instanceof BooleanIota && pre_second instanceof StringIota && pre_first instanceof DoubleIota) {
        let consumed = consumeAndGet(3)
        let enabled = consumed[0].bool
        let idoub = consumed[1].string
        let event = consumed[2].double
        let eventKey = eventKeyOf(event)
        if (player.persistentData.contains(eventKey)) {
            let eventData = player.persistentData.getCompound(eventKey)
            if (eventData.contains(idoub)) {
                let subCompound = eventData.getCompound(idoub)
                subCompound.putBoolean('enabled', enabled)
                eventData.put(idoub, subCompound)
                player.persistentData.put(eventKey, eventData)
            }
        }
    } else if (pre_third instanceof NullIota && pre_second instanceof StringIota && pre_first instanceof DoubleIota) {
        let consumed = consumeAndGet(3)
        let idoub = consumed[1].string
        let event = consumed[2].double
        let eventKey = eventKeyOf(event)
        if (player.persistentData.contains(eventKey)) {
            let eventData = player.persistentData.getCompound(eventKey)
            if (eventData.contains(idoub)) {
                eventData.remove(idoub)
                player.persistentData.put(eventKey, eventData)
            }
        }
    } else if (pre_second instanceof DoubleIota && pre_first instanceof BooleanIota) {
        let consumed = consumeAndGet(2)
        let event = consumed[0].double
        let enabled = consumed[1].bool
        let eventKey = eventKeyOf(event)
        let idList = []
        if (player.persistentData.contains(eventKey)) {
            let eventData = player.persistentData.getCompound(eventKey)
            let keys = eventData.getAllKeys()
            for (let key of keys) {
                let subCompound = eventData.getCompound(key)
                if (subCompound.getBoolean('enabled') === enabled) {
                    idList.push(StringIota.makeUnchecked(key))
                }
            }
        }
        stack.push(ListIota(idList))
    } else if (pre_second instanceof DoubleIota && pre_first instanceof NullIota) {
        let consumed = consumeAndGet(2)
        let event = consumed[0].double
        let eventKey = eventKeyOf(event)
        let idList = []
        if (player.persistentData.contains(eventKey)) {
            let eventData = player.persistentData.getCompound(eventKey)
            let keys = eventData.getAllKeys()
            for (let key of keys) {
                idList.push(StringIota.makeUnchecked(key))
            }
        }
        stack.push(ListIota(idList))
    } else if (pre_second instanceof DoubleIota && pre_first instanceof StringIota) {
        let consumed = consumeAndGet(2)
        let event = consumed[0].double
        let id = consumed[1].string
        let eventKey = eventKeyOf(event)
        let entry = player.persistentData.getCompound(eventKey).getCompound(id)
        if (!entry.contains('spell')) throw MishapValue(consumed[1], 0, '一个已登记的咒术 ID')
        stack.push(global.loadExtensionIota(entry.getCompound('spell'), env.world))
    }
}

// 厄科之策略
global.PatternOperateMap["echo"] = (stack, env, img, cont) => {
    let args = new Args(stack, 2)
    let iota = args.list(0)
    let num = args.double(1)
    if (num < 1 || !Number.isInteger(num)) throw MishapValue(args.get(1), 0, '一个正整数')
    let newCont = cont
    if (!(cont instanceof SpellContinuation.NotDone && cont.frame instanceof FrameFinishEval)) {
        newCont = cont.pushFrame(FrameFinishEval.INSTANCE)
    }
    for (let i = 0; i < num; i++) {
        let frame = FrameEvaluate(iota, true)
        newCont = newCont.pushFrame(frame)
    }
    return { newCont: newCont }
}

// 厄洛斯之策略
global.PatternOperateMap["key"] = (stack, env, img) => {
    let player = env.caster
    if (!player) throw MishapBadCaster()
    if (!player.isPlayer()) throw MishapBadCaster()
    let args = new Args(stack, 1)
    args.list(0)
    let spell = args.get(0)
    
    let bindingData = new CompoundTag()
    bindingData.put('image', img.userData.copy())
    bindingData.put('spell', global.saveExtensionIota(spell))

    let bindings = player.persistentData.getCompound('hex_key')
    bindings.put('G_key', bindingData)
    player.persistentData.put('hex_key', bindings)
}

// 法玛之策略：聊天栏链接，点击后像厄洛斯之策略那样执行
global.PatternOperateMap["link"] = (stack, env, img) => {
    let player = env.caster
    if (!player) throw MishapBadCaster()
    if (!player.isPlayer()) throw MishapBadCaster()
    // 栈顶是字符串：整段可点；否则为 [pattern], str, num.1, num.2。
    let ranged = !(new Args(stack, 1, true).get(0) instanceof StringIota)
    let args = new Args(stack, ranged ? 4 : 2)
    args.list(0)
    let text = String(args.string(1))
    let from = 0
    let to = text.length
    if (ranged) {
        let a = args.double(2)
        let b = args.double(3)
        if (!Number.isInteger(a) || a < 0 || a > text.length) throw MishapValue(args.get(2), 1, '一个不超过字数的非负整数')
        if (!Number.isInteger(b) || b < 0 || b > text.length) throw MishapValue(args.get(3), 0, '一个不超过字数的非负整数')
        if (a === b) throw MishapValue(args.get(3), 0, '一个与另一下标不同的非负整数')
        from = Math.min(a, b)
        to = Math.max(a, b)
    }
    global.afSendSpellLink(player, text, from, to, global.saveExtensionIota(args.get(0)), img.userData.copy())
}

// 赫柏之策略
global.PatternOperateMap["depth"] = (stack, env, img) => {
    return { opsConsumed: 0 }
}

//卡厄斯之策略
global.PatternOperateMap["otherworld"] = (stack, env, img, cont) => {
    while (cont.next) cont = cont.next
    stack.push(AutumnFloods.chaos.jump(cont))
}

// 修普诺斯之策略
global.PatternOperateMap["time"] = (stack, env, img) => {
    let args = new Args(stack, 2)
    let code = args.list(0)
    let timeout = args.double(1)
    if (!Number.isInteger(timeout) || timeout < 0) throw MishapValue(args.get(1), 0, '一个非负整数')
    let server = env.caster?.server??Utils.server
    let casterId = env.caster ? env.caster.getUuid() : null
    let executor = () => {
        // 到点按 UUID 取在线玩家：下线或死亡就放弃，重生后用新对象。
        let caster = casterId ? server.playerList.getPlayer(casterId) : null
        if (casterId && (!caster || !caster.isAlive())) return
        // 按原类型和手重建环境：扣费方式不变，不带全视等临时效果。拖延之策略里的静默环境取其内层，不静默。
        let Env = env instanceof SilencedCastingEnv ? env.master : env
        if (Env instanceof StaffCastEnv) {
            Env = global.afScriptStaffEnv(caster, Env.castingHand)
        } else if (Env instanceof PackagedItemCastEnv) {
            Env = new PackagedItemCastEnv(caster, Env.castingHand)
        }
        let harness = CastingVM.empty(Env)
        let Tag = new CompoundTag()
        Tag.put("userdata", img.userData)
        let image = harness.image.loadFromNbt(Tag, env.world)
        harness.setImage(image)
        harness.queueExecuteAndWrapIotas(code, env.world)
    }
    if (timeout === 0) {
        executor()
        return
    }
    server.scheduleInTicks(timeout, () => {
        executor()
    })
}

// ==== read_and_write ====
// 入栈之策略
global.PatternOperateMap["stack/push"] = (stack, env) => {
    let args = new Args(stack, 1)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    // 法杖手画结束时会拿这次的栈盖掉存档，所以只能压回这次的栈
    if (global.afIsHandDrawn(env)) {
        stack.push(args.get(0))
        return
    }
    let img = IXplatAbstractions.INSTANCE.getStaffcastVM(player, env.castingHand).image
    img.stack.add(args.get(0))
    IXplatAbstractions.INSTANCE.setStaffcastImage(player, img)
}

// 出栈之策略
global.PatternOperateMap["stack/pop"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    // 同上，手画时弹出再压回等于没动
    if (global.afIsHandDrawn(env)) {
        if (!stack.length) throw MishapNotEnoughArgs(1, 0)
        return
    }
    let img = IXplatAbstractions.INSTANCE.getStaffcastVM(player, env.castingHand).image
    let removeIdx = img.stack.length - 1
    if (removeIdx < 0) throw MishapNotEnoughArgs(1, 0)
    stack.push(img.stack.remove(img.stack.length - 1))
    IXplatAbstractions.INSTANCE.setStaffcastImage(player, img)
}

// 数读之纯化
global.PatternOperateMap["num_read"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 1)
    let num = args.double(0)
    ActionJS.helpers.assertSlot(args.get(0), 0)
    let hotbarStack = player.getInventory().getItem(num)
    // 报错条件与书吏之精思一致。
    let dataHolder = hotbarStack.isEmpty() ? null : IXplatAbstractions.INSTANCE.findDataHolder(hotbarStack)
    let iota = dataHolder ? dataHolder.readIota(env.world) || dataHolder.emptyIota() : null
    if (!iota) throw MishapBadOffhandItem.of(hotbarStack, 'iota.read')
    stack.push(iota)
}

// 数写之纯化
global.PatternOperateMap["num_write"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 2)
    let any = args.get(0)
    let num = args.double(1)
    ActionJS.helpers.assertSlot(args.get(1), 0)
    let hotbarStack = player.getInventory().getItem(num)
    let dataHolder = hotbarStack.isEmpty() ? null : IXplatAbstractions.INSTANCE.findDataHolder(hotbarStack)
    if (!dataHolder || !dataHolder.writeIota(any, true)) throw MishapBadOffhandItem.of(hotbarStack, 'iota.write')
    
    // 与咒法学书写图案一致，不许写入他人真名。
    let trueName = MishapOthersName.getTrueNameFromDatum(any, player)
    if (trueName) throw new MishapOthersName(trueName)
    dataHolder.writeIota(any, false)
}

// 博尔颂之策略
global.PatternOperateMap["id_write"] = (stack, env, img) => {
    let args = new Args(stack, 2)
    let id = args.double(0)
    let iota = args.get(1)
    let userData = img.userData
    let localBindings
    if (userData.contains("local_bindings")) {
        localBindings = userData.getCompound("local_bindings")
    } else {
        localBindings = new CompoundTag()
    }
    let serializedTag = global.saveExtensionIota(iota)
    let bindingData = new CompoundTag()
    bindingData.put("iota", serializedTag)
    localBindings.put(id, bindingData)
    userData.put("local_bindings", localBindings)
}

// 密米尔之纯化
global.PatternOperateMap["id_read"] = (stack, env, img) => {
    let args = new Args(stack, 1)
    let id = args.double(0)
    let userData = img.userData
    if (!userData.contains("local_bindings")) {
        stack.push(NullIota())
        return
    }
    let localBindings = userData.getCompound("local_bindings")
    if (!localBindings.contains(id)) {
        stack.push(NullIota())
        return
    }
    let bindingData = localBindings.getCompound(id)
    let iotaTag = bindingData.getCompound("iota")
    let level = env.world
    let iota = global.loadExtensionIota(iotaTag, level)
    stack.push(iota)
}

// 克洛托、拉克西丝、阿特洛波斯的数字 ID 与同名字符串共用条目。
function afBindingId(id, depth) {
    if (id instanceof DoubleIota) return id.double.toString()
    if (id instanceof StringIota) return id.getString()
    throw MishapInvalidIota.of(id, depth, 'class.double_string')
}

// 取仍可用的条目；次数耗尽的当场删掉并当作没有。
function afLiveBinding(server, idStr) {
    let bindings = server.persistentData.getCompound('hex_let')
    if (!bindings.contains(idStr)) return null
    let data = bindings.getCompound(idStr)
    if (!data.getBoolean('unlimited') && data.getDouble('count') <= 0) {
        bindings.remove(idStr)
        return null
    }
    return { bindings: bindings, data: data }
}
global.PatternOperateMap["let_in"] = (stack, env) => {
    let args = new Args(stack, 2)
    let iota = args.get(0)
    let id = args.get(1)
    let server = env.caster?.server??Utils.server
    let idStr = afBindingId(id, 0)
    
    let bindings = server.persistentData.getCompound('hex_let')
    if (iota instanceof NullIota) {
        bindings.remove(idStr)
        server.persistentData.put('hex_let', bindings)
        return
    }
    
    let serializedTag = global.saveExtensionIota(iota)
    let bindingData = new CompoundTag()
    bindingData.put('iota', serializedTag)
    bindingData.putBoolean('unlimited', true)
    bindings.put(idStr, bindingData)
    server.persistentData.put('hex_let', bindings)
}

// 拉克西丝之馏化
global.PatternOperateMap["let_read"] = (stack, env) => {
    let args = new Args(stack, 2)
    let id = args.get(0)
    let num = args.double(1)
    let server = env.caster?.server??Utils.server
    if (!Number.isInteger(num)) throw MishapValue(args.get(1), 0, '一个整数')
    
    let found = afLiveBinding(server, afBindingId(id, 1))
    if (!found) {
        stack.push(NullIota())
        return
    }
    
    let bindings = found.bindings, bindingData = found.data, idStr = afBindingId(id, 1)
    let unlimited = bindingData.getBoolean('unlimited')
    let currentCount = bindingData.getDouble('count')
    let newCount = unlimited ? num : currentCount + num
    if (newCount <= 0) {
        bindings.remove(idStr)
    } else {
        bindingData.remove('unlimited')
        bindingData.putDouble('count', newCount)
    }
    stack.push(DoubleIota(newCount))
}

// 阿特洛波斯之纯化
global.PatternOperateMap["let_out"] = (stack, env) => {
    let args = new Args(stack, 1)
    let id = args.get(0)
    let server = env.caster?.server??Utils.server
    let level = env.world
    
    let idStr = afBindingId(id, 0)
    let found = afLiveBinding(server, idStr)
    if (!found) {
        stack.push(NullIota())
        return
    }
    
    let bindings = found.bindings, bindingData = found.data
    let unlimited = bindingData.getBoolean('unlimited')
    let currentCount = bindingData.getDouble('count')
    let iotaTag = bindingData.getCompound('iota')
    let iota = global.loadExtensionIota(iotaTag, level)
    
    if (unlimited) {
        stack.push(iota)
        return
    }
    
    let newCount = currentCount - 1
    if (newCount <= 0) {
        bindings.remove(idStr)
    } else {
        bindingData.putDouble('count', newCount)
    }
    stack.push(iota)
}

// 唯识
global.PatternOperateMap["ever_read"] = (stack, env) => {
    let player = env.caster
    if (!player || !player.isPlayer()) throw MishapBadCaster()
    let args = new Args(stack, 1)
    let key = args.pattern(0)
    let iota = HexalIXplatAbstractions.INSTANCE.getEverbookIota(player, key)
    stack.push(iota ?? NullIota())
}

// 我执
global.PatternOperateMap["ever_write"] = (stack, env) => {
    let player = env.caster
    if (!player || !player.isPlayer()) throw MishapBadCaster()
    let args = new Args(stack, 2)
    let key = args.pattern(0)
    let any = args.get(1)
    HexalIXplatAbstractions.INSTANCE.setEverbookIota(player, key, any)
}

// 忘川
global.PatternOperateMap["ever_dele"] = (stack, env) => {
    let player = env.caster
    if (!player || !player.isPlayer()) throw MishapBadCaster()
    let args = new Args(stack, 1)
    let key = args.pattern(0)
    HexalIXplatAbstractions.INSTANCE.removeEverbookIota(player, key)
}

// 秋水
global.PatternOperateMap["ever_meta"] = (stack, env) => {
    let player = env.caster
    if (!player || !player.isPlayer()) throw MishapBadCaster()
    let args = new Args(stack, 1)
    let key = args.pattern(0)
    HexalIXplatAbstractions.INSTANCE.toggleEverbookMacro(player, key)
}

// 限有之精思
global.PatternOperateMap["stack/size"] = (stack, env, img) => {
    stack.push(DoubleIota(img.stack.length))
}

// 实存之精思
global.PatternOperateMap["stack/all_size"] = (stack, env, img) => {
    let totalSize = 0
    let size = img.stack.length
    for (let i = 0; i < size; i++) {
        let iota = img.stack[i]
        totalSize += iota.size()
    }
    stack.push(DoubleIota(totalSize))
}

// 干涉之纯化
global.PatternOperateMap["range"] = (stack, env) => {
    let args = new Args(stack, 1)
    let range = args.get(0)
    if (range instanceof Vec3Iota) {
        stack.push(
            BooleanIota(
                env.isVecInRange(range.vec3)
            )
        )
    } else if (range instanceof EntityIota) {
        stack.push(
            BooleanIota(
                env.isEntityInRange(range.entity)
            )
        )
    } else throw MishapInvalidIota.of(args.get(0), 0, 'class.vector_entity')
}

// 制图之馏化
global.PatternOperateMap["exhaustive"] = (stack, env) => {
    let args = new Args(stack, 2)
    let pattern = args.pattern(0)
    let num = args.double(1)
    if (!Number.isInteger(num)) throw MishapValue(args.get(1), 0, '一个整数')
    stack.push(PatternIota(EulerPathFinder.findAltDrawing(pattern, num)))
}

// 累进之策略
global.PatternOperateMap["data_add"] = (stack, env, img) => {
    let userData = img.userData
    let currentCount = userData.getInt("use_count")
    let newCount = currentCount + 1
    userData.putInt("use_count", newCount)
}

// 消减之策略
global.PatternOperateMap["data_sub"] = (stack, env, img) => {
    let userData = img.userData
    let currentCount = userData.getInt("use_count")
    let newCount = currentCount - 1
    userData.putInt("use_count", newCount)
}

// 计量之精思
global.PatternOperateMap["data_get"] = (stack, env, img) => {
    let userData = img.userData
    let currentCount = userData.getInt("use_count")
    stack.push(DoubleIota(currentCount))
}

// 覆写之纯化
global.PatternOperateMap["data_set"] = (stack, env, img) => {
    let args = new Args(stack, 1)
    let num = args.double(0)
    if (!Number.isInteger(num)) throw MishapValue(args.get(0), 0, '一个整数')
    img.userData.putInt("use_count", num)
}

// 法术书和秋水手册（咒术笔记）都分页。
function isPagedBook(stack) {
    return !stack.isEmpty() && (stack.id == "hexcasting:spellbook" || AutumnFloods.notebook.isNotebook(stack))
}

// 页码之精思
global.PatternOperateMap["page_num"] = (stack, env) => {
    let spellbook = global.slateJarCastingOffhand(env)
    if (!isPagedBook(spellbook)) {
        stack.push(NullIota())
        return
    }
    let currentPage = ItemSpellbook.getPage(spellbook, 0)
    stack.push(DoubleIota(currentPage))
}

// 落笔之精思
global.PatternOperateMap["page_highest"] = (stack, env) => {
    let spellbook = global.slateJarCastingOffhand(env)
    if (!isPagedBook(spellbook)) {
        stack.push(NullIota())
        return
    }
    let currentPage = ItemSpellbook.highestPage(spellbook)
    stack.push(DoubleIota(currentPage))
}

// 书签之纯化
let $BookmarkComponentSerializer = Java.loadClass('net.minecraft.network.chat.Component$Serializer')

global.PatternOperateMap["page_name"] = (stack, env) => {
    let spellbook = global.slateJarCastingOffhand(env)
    let args = new Args(stack, 1)
    let pageNum = args.double(0)
    
    if (!isPagedBook(spellbook)) {
        stack.push(NullIota())
        return
    }
    
    let maxPage = ItemSpellbook.highestPage(spellbook)
    
    if (!Number.isInteger(pageNum) || pageNum < 1 || pageNum > maxPage) {
        stack.push(NullIota())
        return
    }
    
    let nbt = spellbook.getNbt()
    let pageNamesTag = nbt && nbt.getCompound("page_names")
    let pageNumStr = String(pageNum)
    if (!pageNamesTag || !pageNamesTag.contains(pageNumStr)) {
        stack.push(NullIota())
        return
    }
    
    let name = $BookmarkComponentSerializer.fromJsonLenient(pageNamesTag.getString(pageNumStr))
    stack.push(name ? StringIota.makeUnchecked(name.getString()) : NullIota())
}

// 书签之策略
global.PatternOperateMap["page_to"] = (stack, env) => {
    let args = new Args(stack, 1)
    let targetPage = args.double(0)
    let spellbook = global.slateJarCastingOffhand(env)

    if (!isPagedBook(spellbook)) return

    if (!Number.isInteger(targetPage) || targetPage < 1) return

    let highestPage = ItemSpellbook.highestPage(spellbook)
    if (targetPage > highestPage) return

    if (AutumnFloods.notebook.isNotebook(spellbook)) {
        AutumnFloods.notebook.setPage(spellbook, targetPage)
        return
    }

    let currentPage = ItemSpellbook.getPage(spellbook, 1)

    let flipCount = Math.abs(targetPage - currentPage)
    let flipDirection = targetPage > currentPage

    for (let i = 0; i < flipCount; i++) {
        ItemSpellbook.rotatePageIdx(spellbook, flipDirection)
    }
}

// 重新充能只消耗物元中的材料，施法本身免费。
global.PatternOperateMap["charge"] = (stack, env) => {
    let artifact = global.slateJarCastingOffhand(env)
    let args = new Args(stack, 1)
    let input = args.get(0)
    if (artifact.isEmpty()) {
        throw MishapBadOffhandItem.of(artifact, 'artifact.rechargeable')
    }
    
    if (artifact.id !== "hexcasting:trinket" && artifact.id !== "hexcasting:artifact" && artifact.id !== "hexcasting:battery") {
        throw MishapBadOffhandItem.of(artifact, 'artifact.rechargeable')
    }
    
    let nbt = artifact.nbt || {}
    if (nbt["hexcasting:start_media"] === undefined) {
        throw MishapBadOffhandItem.of(artifact, 'artifact.rechargeable')
    }
    
    let media = 0
    if (artifact.nbt["hexcasting:media"] !== undefined) {
        media = artifact.nbt["hexcasting:media"]
    }

    let start = artifact.nbt["hexcasting:start_media"]
    
    
    if (input instanceof MoteIota) {
        requireMoteRecord(input, 0)
        let itemId = input.getItem().getId()
        let mediaValue = global.autumnMediaValue(itemId)
        if (!mediaValue) {
            throw MishapValue(args.get(0), 0, '一个紫水晶粉、紫水晶碎片或充能紫水晶的物元')
        }
        let count = input.getCount()
        let needed = Math.ceil((start - media) / mediaValue)
        let actualUse = Math.min(needed, count)
        if (actualUse <= 0) {
            return
        }
        
        let newMedia = media + (actualUse * mediaValue)
        if (newMedia > start) {
            newMedia = start
        }

        if (input.removeItems(actualUse) != actualUse) {
            throw MishapValue(input, 0, '一个可扣除充能材料的物元')
        }
        artifact.nbt["hexcasting:media"] = newMedia

    } else throw MishapInvalidIota.of(args.get(0), 0, 'class.mote')
}

// ==== 完结撒花~ ====
// 万物之终结
let $AfOmegaMth = Java.loadClass('net.minecraft.util.Mth')
let $AfOmegaRandom = Java.loadClass('net.minecraft.util.RandomSource')
let $AfOmegaItems = Java.loadClass('net.minecraftforge.registries.ForgeRegistries').ITEMS

// 装满随机物品的箱子。内容只由坐标决定，同一坐标反复开出同样的东西，允许反复刷。
global.omegaChest = (level, x, y, z) => {
    let ids = global.omegaChest.ids
    if (!ids) {
        ids = []
        $AfOmegaItems.getKeys().forEach(key => ids.push(String(key)))
        ids = ids.filter(id => id !== 'minecraft:air')
        ids.sort()
        global.omegaChest.ids = ids
    }
    // 收进建筑高度内，再往上找第一个可替换的格子，不改写原有方块和容器。
    let top = level.getMaxBuildHeight() - 1
    y = Math.min(Math.max(y, level.getMinBuildHeight()), top)
    while (y < top && !level.getBlockState(new BlockPos(x, y, z)).canBeReplaced()) y++
    let pos = new BlockPos(x, y, z)
    if (!level.getBlockState(pos).canBeReplaced()) return
    level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3)
    let chest = level.getBlockEntity(pos)
    let random = $AfOmegaRandom.create($AfOmegaMth.getSeed(x, y, z))
    for (let slot = 0; slot < 27; slot++) chest.setItem(slot, Item.of(ids[random.nextInt(ids.length)]))
    chest.setChanged()
}

global.omegaParticle = (server, level, particle, x, y, z, spread, speed, count) => {
    server.runCommandSilent(`execute in ${level.dimension} run particle ${particle} ${x} ${y} ${z} ${spread} ${spread} ${spread} ${speed} ${count} force`)
}

// 水平粒子圆环
global.omegaRing = (server, level, particle, x, y, z, radius, points) => {
    for (let i = 0; i < points; i++) {
        let angle = KMath.PI * 2 * i / points
        global.omegaParticle(server, level, particle, x + Math.cos(angle) * radius, y, z + Math.sin(angle) * radius, 0.1, 0.02, 2)
    }
}
global.PatternOperateMap["omega"] = (stack, env) => {
    let player = env.caster
    let args = new Args(stack, 1)
    let omega_entity = args.entity(0)
    if (!(omega_entity instanceof Mob || omega_entity.isPlayer())) throw MishapTarget(args.get(0), 0, '一个生物或玩家')
    ActionJS.helpers.assertEntityInRange(env, omega_entity)
    let server = env.caster?.server??Utils.server
    let sky = AutumnFloods.skyfire

    // 轮数
    let totalRounds = 64
    // 开场：天幕暗下，稍后闪电，再落陨石（tick）
    let lightningAt = 25
    let openingTicks = 50
    // 轮间隔由快到更快（tick）
    let firstInterval = 14
    let lastInterval = 7
    // 下落时间（tick）：普通陨石、含矿陨石、收尾特大陨石
    let fallTicks = 17
    let boulderFall = 30
    let giantFall = 45
    // 伤害随轮次递增：陨石直击（坠落方块伤害）与天雷
    let impactDamage = round => 80 + 25 * round
    let boltDamage = round => 20 + 8 * round
    // 含矿陨石：每隔几轮一颗，各颗的球体半径
    let boulderEvery = 8
    let boulderRadii = [3, 5, 2, 6, 4, 3, 6, 7]
    // 砸中目标的爆破强度、爆心在脚下多深、掀起时给的竖直速度
    let hitStrength = 5
    let hitDepth = 2.5
    let hitLaunch = 0.6
    // 各种陨石在直击之外附带的伤害，按种类 0 白炽、1 金橙、2 暗红
    let kindDamage = ['magic', 'fire', 'lava']
    // 喷发泉：每隔几轮一处（共 9 处）
    let fountainEvery = 7
    // 收尾矿物平台半径
    let platformRadius = 7

    // 非玩家跨维度时原版会重建实体，经实体 iota 取回新的那个。
    let follow = () => {
        if (!omega_entity.isPlayer()) omega_entity = new EntityIota(omega_entity).entity
    }
    // 散落的陨石不伤施法者，除非施法者自己成了目标
    let spared = () => !player || String(player.uuid) === String(omega_entity.uuid) ? null : player
    let skyTicks = (level, ticks, density) => sky.ambience(level, omega_entity.x, omega_entity.y, omega_entity.z, ticks, density)

    // 在目标周围 [minRadius, maxRadius] 的环上取一个落点；区块未加载或下面什么都没有时返回 null。
    let pick = (level, minRadius, maxRadius) => {
        let angle = Math.random() * KMath.PI * 2
        let radius = minRadius + Math.random() * (maxRadius - minRadius)
        let x = Math.floor(omega_entity.x + Math.cos(angle) * radius)
        let z = Math.floor(omega_entity.z + Math.sin(angle) * radius)
        return sky.land(level, x + 0.5, omega_entity.y, z + 0.5, spared())
    }

    // 在目标脚边真爆破，再掀上天
    let smash = (level, strength) => {
        let target = omega_entity
        sky.burst(level, target.x + Math.random() - 0.5, target.y - hitDepth, target.z + Math.random() - 0.5, strength, null)
        sky.launch(level, target, hitLaunch)
    }

    // 落点被锁到空中生物身上时只打伤害，不在半空造地形。
    let grounded = (level, at) => !level.isEmptyBlock(new BlockPos(at.x(), at.y() - 1, at.z()))

    // 一颗砸向地面的小陨石。effect：''（只砸出坑）、'stone'（留下小石球）、'lava'（地表化岩浆）
    let scattered = 0
    let scatter = (level, round, kind, point) => {
        if (!point) return
        let effect = ['', 'stone', '', '', 'lava', 'stone', '', ''][scattered++ % 8]
        // 下落快慢略有差别
        let fall = fallTicks + Math.floor(Math.random() * 5) - 2
        sky.meteor(level, kind, point.x(), point.y(), point.z(), -1, fall, 1.5)
        server.scheduleInTicks(fall, () => {
            // 落地瞬间重新找地面，下落途中别的陨石可能已把下面挖空。
            let at = sky.land(level, point.x(), point.y(), point.z(), spared())
            if (!at) return
            sky.strike(level, at.x(), at.y(), at.z(), 3, impactDamage(round) * 0.4, 'impact', spared(), 0.4)
            sky.strike(level, at.x(), at.y(), at.z(), 3, impactDamage(round) * 0.2, kindDamage[kind], spared(), 0)
            sky.boom(level, at.x(), at.y(), at.z())
            if (!grounded(level, at)) return
            sky.crater(level, at.x(), at.y(), at.z(), 3, 2)
            if (effect === 'stone') sky.body(level, at.x(), at.y() - 2, at.z(), 2, false)
            if (effect === 'lava') sky.lava(level, at.x(), at.y() - 1, at.z())
        })
    }

    // 含矿陨石：砸出大坑，石球半埋在坑里
    let boulder = (level, round) => {
        let size = boulderRadii[Math.floor(round / boulderEvery)]
        let point = pick(level, 14, 36)
        if (!point) return
        sky.meteor(level, 3, point.x(), point.y(), point.z(), -1, boulderFall, size)
        server.scheduleInTicks(boulderFall, () => {
            let at = sky.land(level, point.x(), point.y(), point.z(), spared())
            if (!at || !sky.loaded(level, at.x(), at.z(), size * 2 + 2)) return
            sky.strike(level, at.x(), at.y(), at.z(), size + 3, impactDamage(round), 'anvil', spared(), 0.9)
            sky.strike(level, at.x(), at.y(), at.z(), size + 3, impactDamage(round) * 0.5, 'lava', spared(), 0)
            sky.strike(level, at.x(), at.y(), at.z(), size + 5, boltDamage(round), 'lightning', spared(), 0)
            sky.boom(level, at.x(), at.y(), at.z())
            if (!grounded(level, at)) return
            let depth = size * 0.8 + 1
            sky.crater(level, at.x(), at.y(), at.z(), size * 1.8 + 1, depth)
            sky.body(level, at.x(), at.y() - depth + size * 0.7, at.z(), size, true)
        })
    }

    // 喷发泉
    let fountain = level => {
        let point = pick(level, 10, 40)
        if (!point) return
        sky.meteor(level, 0, point.x(), point.y(), point.z(), -1, fallTicks, 1.5)
        server.scheduleInTicks(fallTicks, () => {
            let at = sky.land(level, point.x(), point.y(), point.z(), spared())
            if (!at || !grounded(level, at) || !sky.loaded(level, at.x(), at.z(), 4)) return
            sky.fountain(level, at.x(), at.y(), at.z(), 10 + Math.floor(Math.random() * 6), Math.floor(Math.random() * 3))
        })
    }

    // 轰炸结束后的收尾：最后一大波与阿瓦达同时落下，随即生成矿物平台放箱子。
    let finale = () => {
        follow()
        let level = omega_entity.level
        if (!omega_entity.isAlive()) {
            skyTicks(level, 0, 0)
            return
        }
        sky.meteor(level, 4, omega_entity.x, omega_entity.y, omega_entity.z, omega_entity.getId(), giantFall, 6)
        sky.meteor(level, 5, omega_entity.x, omega_entity.y, omega_entity.z, omega_entity.getId(), giantFall, 6)
        let ring = []
        for (let i = 0; i < 6; i++) {
            let point = pick(level, 14, 30)
            if (!point) continue
            ring.push(point)
            sky.meteor(level, i % 2, point.x(), point.y(), point.z(), -1, giantFall, 2.5)
        }
        skyTicks(level, giantFall + 60, 1.2)
        server.scheduleInTicks(giantFall, () => {
            follow()
            let level = omega_entity.level
            if (!omega_entity.isAlive()) return
            let x = omega_entity.x
            let y = omega_entity.y
            let z = omega_entity.z

            omega_entity.removeAllEffects()
            ring.forEach(point => {
                let at = sky.land(level, point.x(), point.y(), point.z(), spared())
                if (!at) return
                sky.strike(level, at.x(), at.y(), at.z(), 4, impactDamage(totalRounds) * 0.4, 'impact', spared(), 0.6)
                sky.boom(level, at.x(), at.y(), at.z())
                sky.crater(level, at.x(), at.y(), at.z(), 4, 3)
            })
            sky.strike(level, x, y, z, 10, impactDamage(totalRounds), 'impact', null, 0)
            sky.strike(level, x, y, z, 10, boltDamage(totalRounds), 'lightning', null, 0)
            sky.strike(level, x, y, z, 10, impactDamage(totalRounds) * 0.5, 'lava', null, 0)
            sky.strike(level, x, y, z, 10, impactDamage(totalRounds) * 0.5, 'magic', null, 0)
            sky.burst(level, x, y + 0.2, z, 8, null)

            // 平台铺在目标脚下的地面上；下面是虚空就托在目标脚下。
            let cx = Math.floor(x)
            let cz = Math.floor(z)
            let cy = Math.floor(y)
            while (cy > level.minBuildHeight && level.isEmptyBlock(new BlockPos(cx, cy - 1, cz))) cy--
            if (cy <= level.minBuildHeight) cy = Math.floor(y)
            // 炸穿到底时抬高一些，平台才放得下
            cy = Math.max(cy, level.minBuildHeight + 4)
            sky.drain(level, x, cy, z, 12)
            sky.platform(level, x, cy, z, platformRadius)
            sky.launch(level, omega_entity, hitLaunch)
            AutumnFloods.avada.kill(player, omega_entity, level)
            global.omegaChest(level, cx, cy, cz)
            for (let dy = 0; dy < 48; dy += 1.5) global.omegaParticle(server, level, 'minecraft:end_rod', x, cy + dy, z, 0.2, 0.01, 8)
            global.omegaParticle(server, level, 'minecraft:flash', x, cy + 2, z, 1, 0, 4)
            global.omegaParticle(server, level, 'minecraft:totem_of_undying', x, cy + 1, z, 1, 0.8, 300)
            global.omegaRing(server, level, 'minecraft:end_rod', x, cy + 0.5, z, 6, 36)
            server.runCommandSilent(`execute in ${level.dimension} positioned ${cx} ${cy} ${cz} run playsound minecraft:ui.toast.challenge_complete master @a[distance=..96] ~ ~ ~ 4 0.8`)
        })
    }

    // 你牛小了
    let index = 0
    let omega = () => {

        // 难逃一杀
        if (index >= totalRounds) {
            finale()
            return
        }
        follow()
        if (!omega_entity.isAlive()) {
            // 目标生物提前被炸死，剩下的轮数转到施法者头上。
            if (omega_entity.isPlayer() || !omega_entity.isDeadOrDying() || !player || !player.isAlive()) {
                skyTicks(omega_entity.level, 0, 0)
                return
            }
            omega_entity = player
        }
        let level = omega_entity.level
        let round = index
        let interval = Math.round(firstInterval - (firstInterval - lastInterval) * round / (totalRounds - 1))
        // 定期续上天色，让换维和后到的玩家也看得到；画面陨石越往后越密。
        if (round % 4 === 0) skyTicks(level, 200, 0.5 + 0.7 * round / (totalRounds - 1))

        // 砸向目标的主陨石和天雷
        sky.meteor(level, round % 3, omega_entity.x, omega_entity.y, omega_entity.z, omega_entity.getId(), fallTicks, 2)
        sky.meteor(level, 5, omega_entity.x, omega_entity.y, omega_entity.z, omega_entity.getId(), fallTicks, 2)
        server.scheduleInTicks(fallTicks, () => {
            let here = omega_entity.level
            let x = omega_entity.x
            let y = omega_entity.y
            let z = omega_entity.z
            if (!sky.loaded(here, x, z, 7)) return
            omega_entity.removeAllEffects()
            sky.strike(here, x, y, z, 3, impactDamage(round), 'impact', null, 0)
            sky.strike(here, x, y, z, 4, boltDamage(round), 'lightning', null, 0)
            sky.strike(here, x, y, z, 3, impactDamage(round) * 0.3, kindDamage[round % 3], null, 0)
            smash(here, hitStrength)
        })

        // 三圈散落：近处密，远处稀
        for (let i = 0; i < 2 + Math.floor(round / 24); i++) scatter(level, round, i % 2 === 0 ? 2 : 1, pick(level, 5, 16))
        for (let i = 0; i < 1 + Math.floor(round / 40); i++) scatter(level, round, 2, pick(level, 16, 48))
        if (round % 3 === 1) scatter(level, round, 1, pick(level, 48, 96))
        if (round % boulderEvery === boulderEvery - 1) boulder(level, round)
        if (round % fountainEvery === 3) fountain(level)

        server.scheduleInTicks(interval, () => {
            index++
            omega()
        })
    }
    // 你牛大了
    skyTicks(omega_entity.level, 200, 0)
    server.scheduleInTicks(lightningAt, () => {
        follow()
        let level = omega_entity.level
        for (let i = 0; i < 6; i++) {
            server.scheduleInTicks(i * 3, () => {
                let point = pick(level, 8, 32)
                if (point) sky.meteor(level, 5, point.x(), point.y(), point.z(), -1, 0, 2)
            })
        }
    })
    server.scheduleInTicks(openingTicks, omega)
}

// 海奎特之策略
let HeqetFrame = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame')
let HeqetFrameType = Java.loadClass('at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame$Type')
let HeqetCastResult = Java.loadClass('at.petrak.hexcasting.api.casting.eval.CastResult')
let HeqetResolution = Java.loadClass('at.petrak.hexcasting.api.casting.eval.ResolvedPatternType')
let HeqetEvalTooMuch = Java.loadClass('at.petrak.hexcasting.api.casting.mishaps.MishapEvalTooMuch')
let HeqetPair = Java.loadClass('kotlin.Pair')

let heqetFrameType = new JavaAdapter(HeqetFrameType, {
    deserializeFromNBT(tag, level) {
        let evaluationTag = new CompoundTag()
        evaluationTag.put('patterns', tag.getList('loop', 10))
        let evaluation = FrameEvaluate.TYPE.deserializeFromNBT(evaluationTag, level)
        let iotas = []
        let iterator = evaluation.getList().iterator()
        while (iterator.hasNext()) iotas.push(iterator.next())
        return heqetFrame(new ListIota(iotas))
    },
})

function heqetFrame(body) {
    let instructions = body.getList()
    let evaluation = new FrameEvaluate(instructions, true)
    let frame = new JavaAdapter(HeqetFrame, {
        evaluate(continuation, level, vm) {
            let image = vm.getImage()
            let stack = image.getStack()
            if (stack.length === 0 || !stack[stack.length - 1].isTruthy()) {
                return new HeqetCastResult(body, continuation, image, [], HeqetResolution.EVALUATED, HexEvalSounds.THOTH)
            }
            let nextImage = image.withUsedOp()
            // 括号由 VM 提前处理，可能绕过普通图案的运算上限检查。
            if (!instructions.getNonEmpty() || nextImage.getOpsConsumed() > vm.getEnv().maxOpCount()) {
                let mishap = new OperatorSideEffect.DoMishap(new HeqetEvalTooMuch(), new Mishap.Context(null, null))
                return new HeqetCastResult(body, continuation, null, [mishap], HeqetResolution.ERRORED, HexEvalSounds.MISHAP)
            }
            // 先保留循环帧，再让 VM 执行这一轮。下一轮从当时的栈顶读取条件。
            let next = continuation.pushFrame(frame).pushFrame(evaluation)
            return new HeqetCastResult(body, next, nextImage, [], HeqetResolution.EVALUATED, HexEvalSounds.THOTH)
        },
        breakDownwards(stack) {
            return new HeqetPair(true, stack)
        },
        serializeToNBT() {
            let tag = new CompoundTag()
            // 交给原生执行帧按 Hex Casting 的大小限制编码图案列表。
            tag.put('loop', evaluation.serializeToNBT().getList('patterns', 10))
            return tag
        },
        size() {
            // 续延的大小包括循环体中的每个 iota 及其子项。
            let pending = [body]
            let count = -1
            while (pending.length > 0) {
                let children = pending.pop().subIotas()
                count++
                if (children == null) continue
                let iterator = children.iterator()
                while (iterator.hasNext()) pending.push(iterator.next())
            }
            return count
        },
        getType() {
            return heqetFrameType
        },
    })
    return frame
}

global.PatternOperateMap['while'] = (stack, env, image, continuation) => {
    let body = new Args(stack, 1).get(0)
    if (!(body instanceof ListIota)) body = new ListIota([body])
    return {
        newCont: continuation.pushFrame(heqetFrame(body)),
        opsConsumed: image.getOpsConsumed(),
        sound: HexEvalSounds.THOTH,
    }
}

StartupEvents.registry('hexcasting:continuation_type', event => {
    event.custom('homo:while', heqetFrameType)
})

// ===== 天问判定：段落成就与施法记录 =====
// 按段落先后。前六段在施法中判定；善恶由剥离意识授予，门关由溯游授予。
global.afTrialChain = [
    'hexcasting:root',
    'homo:zhouye',
    'homo:xinwu',
    'homo:daoshu',
    'hexcasting:opened_eyes',
    'hexcasting:y_u_no_cast_angy',
    'hexcasting:enlightenment',
    'homo:menguan'
]
AutumnFloods.trial.stages(global.afTrialChain.slice(0, 6))

// 判定内容在 server_scripts/pattern/patterns.js，改完 /reload 生效。
ForgeEvents.onEvent('com.yhy.autumnfloods.trial.TrialStartEvent', event => {
    if (global.afTrialStart) global.afTrialStart(event)
})
ForgeEvents.onEvent('com.yhy.autumnfloods.trial.TrialEndEvent', event => {
    if (global.afTrialEnd) global.afTrialEnd(event)
})

// priority: -2
let $AutumnQuoteState = Java.loadClass('com.yhy.autumnfloods.hex.QuoteState')

// 内化深度
let afStaffQuoteDepths = new Map()
// Rhino 的同名接口读的是 KubeJS 自己的存档。法杖映像存在 Forge 的实体数据里。
let afForgePlayerData = global.loadRawClass('net.minecraft.world.entity.Entity').getMethod('getPersistentData', [])

function afReadStaffQuoteDepth(player) {
    let data = afForgePlayerData.invoke(player, [])
    if (!data.contains('hexcasting:spell_harness', 10)) return 0
    let state = data.getCompound('hexcasting:spell_harness').getCompound('userdata')
    return $AutumnQuoteState.depth(state)
}

function afSendStaffQuoteDepth(player, depth, force) {
    let key = String(player.uuid)
    if (!force && afStaffQuoteDepths.get(key) === depth) return
    player.sendData('homo:unquote_depth', { depth: depth })
    afStaffQuoteDepths.set(key, depth)
}

function afSyncStaffQuoteDepth(player, force) {
    afSendStaffQuoteDepth(player, afReadStaffQuoteDepth(player), force)
}

function afForgetStaffQuoteDepth(player) {
    afStaffQuoteDepths.delete(String(player.uuid))
}

PlayerEvents.loggedIn(event => afSyncStaffQuoteDepth(event.player, true))
PlayerEvents.tick(event => afSyncStaffQuoteDepth(event.player, false))
PlayerEvents.loggedOut(event => afForgetStaffQuoteDepth(event.player))
ServerEvents.unloaded(() => afStaffQuoteDepths.clear())

// 紫色闪电：在两点之间画一道，只有画面。from、to 为 [x, y, z]，ms 为持续毫秒。
global.violetLightning = (level, from, to, ms) => {
    let data = {
        dim: String(level.dimension), ms: ms,
        x0: from[0], y0: from[1], z0: from[2],
        x1: to[0], y1: to[1], z1: to[2]
    }
    level.players.forEach(watcher => watcher.sendData('homo:violet_lightning', data))
}

// 麻痹电弧：两端取在身体表面，整体向外拱，客户端画细电（只有画面）。
global.paralysisArc = (entity) => {
    let radius = entity.getBbWidth() * 0.55, height = entity.getBbHeight()
    let angle = Math.random() * 6.283185
    let turn = (0.8 + Math.random() * 1.8) * (Math.random() < 0.5 ? -1 : 1)
    let point = a => [entity.x + Math.cos(a) * radius, entity.y + (0.05 + Math.random() * 0.95) * height,
        entity.z + Math.sin(a) * radius]
    let from = point(angle), to = point(angle + turn)
    let data = {
        dim: String(entity.level.dimension), ms: 150,
        x0: from[0], y0: from[1], z0: from[2],
        x1: to[0], y1: to[1], z1: to[2],
        ox: Math.cos(angle + turn / 2), oz: Math.sin(angle + turn / 2)
    }
    entity.level.players.forEach(watcher => watcher.sendData('homo:paralysis_arc', data))
}

ServerEvents.tick(event => {
    if (event.server.getTickCount() % 3 !== 0) return
    AutumnFloods.paralysis.list(event.server).forEach(entity => {
        let count = Math.random() < 0.5 ? 2 : 3
        for (let i = 0; i < count; i++) global.paralysisArc(entity)
    })
})

// 索命
global.avadaVisual = (player, entity, level) => {
    let data = {
        dim: String(level.dimension), caster: player.getId(),
        x0: player.x, y0: player.getEyeY(), z0: player.z,
        x1: entity.x, y1: entity.y + entity.bbHeight * 0.5, z1: entity.z,
        half: entity.bbHeight * 0.5, width: entity.bbWidth
    }
    level.players.forEach(watcher => watcher.sendData('homo:avada', data))
    // 雷声对齐落雷时刻
    let at = `${data.x1} ${data.y1} ${data.z1}`
    let thunder = () => {
        for (let sound of ['minecraft:entity.lightning_bolt.thunder', 'minecraft:entity.lightning_bolt.impact']) {
            level.runCommandSilent(`playsound ${sound} weather @a ${at} 3 0.8`)
        }
    }
    level.server.scheduleInTicks(5, thunder)
}

function clearLoginSpellState(player) {
    for (let key of ['reflection', 're_cold', 'finite']) {
        player.persistentData.remove(key)
    }
}
PlayerEvents.loggedIn(event => clearLoginSpellState(event.player))

// 厄洛斯之策略
let $ErosPostCast = Java.loadClass('at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent$PostCast')
let $ErosPostCastKey = Java.loadClass('at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent$Key')
let $ErosSpiralPacket = Java.loadClass('at.petrak.hexcasting.common.msgs.MsgNewSpiralPatternsS2C')
let $AutumnStaffListTag = Java.loadClass('net.minecraft.nbt.ListTag')
let erosSpiralKey = new JavaAdapter($ErosPostCastKey, {})
let $AutumnPostExecution = Java.loadClass('at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent$PostExecution')
let $AutumnDoMishap = Java.loadClass('at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect$DoMishap')
let autumnMishapKey = new JavaAdapter($ErosPostCastKey, {})

function runErosBinding(player) {
    let level = player.getLevel()
    let binding = player.persistentData.getCompound('hex_key').getCompound('G_key')
    if (!binding.contains('spell')) return
    let spell = global.loadExtensionIota(binding.getCompound('spell'), level)
    return global.runAutumnStaffBinding(player, spell.list, binding.getCompound('image').copy(), [])
}

global.runAutumnStaffBinding = (player, spell, raven, stack, onMishap) => {
    let level = player.getLevel()
    let env = global.afScriptStaffEnv(player, InteractionHand.MAIN_HAND)
    env.addExtension(new JavaAdapter($ErosPostCast, {
        getKey: () => erosSpiralKey,
        onPostCast: image => {
            // 法杖收尾会另行清除长期图案。按键没有该收尾，直接采用清除时的 140 tick 寿命。
            let patterns = global.getField(env, 'castPatterns')
            if (patterns.isEmpty()) return
            let packet = new $ErosSpiralPacket(player.uuid, patterns.stream().toList(), 140)
            patterns.clear()
            IXplatAbstractions.INSTANCE.sendPacketToPlayer(player, packet)
            IXplatAbstractions.INSTANCE.sendPacketTracking(player, packet)
        }
    }))
    // 脚本图案出事故时结果类型仍可能是成功，只能从事故副作用认。
    if (onMishap) {
        env.addExtension(new JavaAdapter($AutumnPostExecution, {
            getKey: () => autumnMishapKey,
            onPostExecution: result => result.getSideEffects().forEach(effect => {
                if (effect instanceof $AutumnDoMishap) onMishap()
            })
        }))
    }
    let vm = CastingVM.empty(env)
    let imageTag = new CompoundTag()
    imageTag.put('userdata', raven)
    if (stack.length) {
        let stackTag = new $AutumnStaffListTag()
        stack.forEach(iota => stackTag.add(global.saveExtensionIota(iota)))
        imageTag.put('stack', stackTag)
    }
    vm.setImage(vm.image.loadFromNbt(imageTag, level))
    return vm.queueExecuteAndWrapIotas(spell, level)
}

NetworkEvents.dataReceived('global.GKey.consumeClick', event => runErosBinding(event.player))

// 法玛之策略：链接只记在内存里，重新登录或重启后失效
let $AutumnClickEvent = Java.loadClass('net.minecraft.network.chat.ClickEvent')
let $AutumnClickAction = Java.loadClass('net.minecraft.network.chat.ClickEvent$Action')
let $AutumnLinkStyle = Java.loadClass('net.minecraft.network.chat.Style')
let $AutumnLinkColor = Java.loadClass('net.minecraft.ChatFormatting')
let $AutumnLinkUUID = Java.loadClass('java.util.UUID')
let $AutumnLinkArgument = Java.loadClass('com.mojang.brigadier.arguments.StringArgumentType')
let afSpellLinks = new Map()

global.afSendSpellLink = (player, text, from, to, spell, raven) => {
    let id = String($AutumnLinkUUID.randomUUID())
    afSpellLinks.set(id, { owner: String(player.uuid), spell: spell, raven: raven })
    let click = new $AutumnClickEvent($AutumnClickAction.RUN_COMMAND, '/af_link ' + id)
    let message
    if (from === 0 && to === text.length) {
        message = Component.literal('[' + text + ']')
        message.setStyle($AutumnLinkStyle.EMPTY.withUnderlined(true).withClickEvent(click))
    } else {
        // 只有选中的几个字标紫可点，不加下划线。可点的部分两侧加方括号。
        let link = Component.literal('[' + text.substring(from, to) + ']')
        link.setStyle($AutumnLinkStyle.EMPTY.applyFormat($AutumnLinkColor.DARK_PURPLE).withClickEvent(click))
        message = Component.literal(text.substring(0, from)).append(link).append(Component.literal(text.substring(to)))
    }
    player.sendSystemMessage(message)
}

// 指令人人可用，但只认收到链接的玩家本人。
// 指令只在建指令树时注册，脚本之后可能再加载：回调只转发给全局函数，查链接表与发链接用同一次加载的脚本。
ServerEvents.commandRegistry(event => {
    let Commands = event.commands
    event.register(Commands.literal('af_link')
        .then(Commands.argument('id', $AutumnLinkArgument.word()).executes(ctx =>
            global.afClickSpellLink(ctx.source, String($AutumnLinkArgument.getString(ctx, 'id'))))))
})

global.afClickSpellLink = (source, id) => {
    let player = source.player
    let link = afSpellLinks.get(id)
    if (!player || !link || link.owner !== String(player.uuid)) {
        source.sendFailure(Component.literal('这个链接已经失效'))
        return 0
    }
    let spell = global.loadExtensionIota(link.spell, player.getLevel())
    global.runAutumnStaffBinding(player, spell.list, link.raven.copy(), [])
    return 1
}

PlayerEvents.loggedOut(event => {
    let owner = String(event.player.uuid)
    afSpellLinks.forEach((link, id) => {
        if (link.owner === owner) afSpellLinks.delete(id)
    })
})

// 界面法术
let afCanvasLastClick = new Map()

PlayerEvents.tick(event => global.afCanvas.flush(event.player))
EntityEvents.death(event => {
    if (event.entity.isPlayer()) global.afCanvas.close(event.entity, true)
})
PlayerEvents.loggedOut(event => {
    afCanvasLastClick.delete(String(event.player.uuid))
    global.afCanvas.close(event.player, false)
})
ServerEvents.unloaded(() => {
    afCanvasLastClick.clear()
    global.afCanvas.reset()
})
NetworkEvents.dataReceived('homo:canvas_dismiss', event => global.afCanvas.dismiss(event.player, event.data))
NetworkEvents.dataReceived('homo:canvas_edit', event => {
    let changes = event.data.getList('changes', 10)
    if (changes.size() > 64) return
    changes.forEach(change => global.afCanvas.edit(event.player, change))
})
NetworkEvents.dataReceived('homo:canvas_click', event => global.afCanvasClick(event.player, event.data))
global.afCanvasClick = (player, data) => {
    let button = global.afCanvas.button(player, data)
    if (!button) return
    let tick = player.server.getTickCount()
    let uuid = String(player.uuid)
    if (afCanvasLastClick.get(uuid) === tick) return
    afCanvasLastClick.set(uuid, tick)
    let session = String(data.getString('session'))
    let id = button.id
    let failed = false
    global.runAutumnStaffBinding(player, button.code.list, button.raven.copy(), [DoubleIota(id)], () => { failed = true })
    if (failed) player.sendData('homo:canvas_mishap', { session: session, id: id })
}

// 狄俄尼索斯之策略
function tickDionysus(player) {
    let data = player.persistentData
    if (!player.isAlive()) {
        data.remove('hex_loops')
        data.remove('hex_loops_finite')
        return
    }
    let named = data.getCompound('hex_loops')
    let finite = data.getCompound('hex_loops_finite')
    let now = player.server.overworld().getTime()
    let tick = player.server.getTickCount()
    // 咒术本身也能新增或删除循环，所以只遍历本刻开始时的 ID。
    for (let id of named.getAllKeys().toArray()) {
        if (!named.contains(id)) continue
        let task = named.getCompound(id)
        // 间隔按施法者实际经过的刻倒数：时停中游戏时间不走，施法者仍在行动。登记的当刻不执行。
        if (task.getInt('since') === tick) continue
        let wait = task.getLong('wait') - 1
        if (wait > 0) {
            task.putLong('wait', wait)
            continue
        }
        // 先排下一次再执行，咒术里覆盖本循环时以新登记为准。
        task.putLong('wait', task.getLong('interval'))
        global.runDionysusTask(player, task)
    }
    if (finite.isEmpty()) return
    for (let id of finite.getAllKeys().toArray()) {
        let task = finite.getCompound(id)
        if (task.getLong('next_tick') > now) continue
        let remaining = task.getDouble('remaining') - 1
        if (remaining <= 0) {
            finite.remove(id)
            if (finite.isEmpty()) data.remove('hex_loops_finite')
        } else {
            task.putDouble('remaining', remaining)
            task.putLong('next_tick', now + 1)
        }
        global.runDionysusTask(player, task)
    }
}

PlayerEvents.tick(event => {
    let player = event.player
    if (player.persistentData.contains('hex_loops') || player.persistentData.contains('hex_loops_finite')) {
        tickDionysus(player)
    }
})

//流转
ServerEvents.tick(event => {
    let server = event.server
    let currentTick = server.getTickCount()
    for (let [uuid, data] of global.ZERO.entries()) {
        let entity = data.entity
        if (!entity || !entity.isAlive() || entity.isRemoved()) {
            global.ZERO.delete(uuid)
            continue
        }
        if (currentTick >= data.restoreTick) {
            let vec = entity.getDeltaMovement().add(data.velocity)
            entity.setDeltaMovement(vec)
            entity.hurtMarked = true
            global.ZERO.delete(uuid)
        }
    }
})

// 示现
let manifestationState = global.manifestationState ||
    (global.manifestationState = { markers: new Map(), tick: 0, nextId: 0 })

function sendManifestationMarker(player, marker) {
    player.sendData('homo:manifestation', {
        dim: marker.dim, id: marker.id, x: marker.x, y: marker.y, z: marker.z
    })
}

global.addManifestationMarker = (level, pos, ticks) => {
    let marker = {
        level: level, dim: String(level.dimension), id: ++manifestationState.nextId,
        x: pos.x(), y: pos.y(), z: pos.z(), expires: manifestationState.tick + ticks
    }
    manifestationState.markers.set(marker.id, marker)
    level.players.forEach(player => sendManifestationMarker(player, marker))
}

global.syncManifestationMarkers = player => {
    let dim = String(player.level.dimension)
    for (let marker of manifestationState.markers.values())
        if (marker.dim === dim) sendManifestationMarker(player, marker)
}

PlayerEvents.loggedIn(event => global.syncManifestationMarkers(event.player))
ServerEvents.tick(() => {
    manifestationState.tick++
    for (let marker of manifestationState.markers.values()) {
        if (marker.expires > manifestationState.tick) continue
        manifestationState.markers.delete(marker.id)
        let data = { dim: marker.dim, id: marker.id, expired: true }
        marker.level.players.forEach(player => player.sendData('homo:manifestation', data))
    }
})
ServerEvents.unloaded(() => {
    manifestationState.markers.clear()
    manifestationState.tick = 0
    manifestationState.nextId = 0
})

//升华
EntityEvents.hurt(event => {
    let entity = event.entity
    let amount = Math.max(event.damage, 1)
    if (entity.persistentData.getBoolean('finite')) {
        entity.persistentData.remove('finite')
        AutumnFloods.ascend.lock(entity, amount, 120)
    }
})

//反制
EntityEvents.hurt(event => {
    let player = event.entity
    let entity = event.source.actual
    if (!player.isPlayer()) return
    if (player.persistentData.contains('reflection')) {
        if (entity && entity.isAlive() && entity.getId() !== player.getId()) {
            entity.attack(player.damageSources().generic(), event.damage)
            player.persistentData.putBoolean('reflect', true)
        }
        event.cancel()
    }
})

//溯洄
EntityEvents.death(event => {
    let player = event.entity
    if (!player.isPlayer()) return
    if (player.persistentData.contains('the_spirit')) {
        global.restoreAutumnSpirit(player)
        event.cancel()
    }
})

//心灵感应
NetworkEvents.dataReceived('afSenseKey', event => {
    event.player.persistentData.putLong('last_sense_key_' + event.data.getInt('index'), Date.now())
})

// 匝格瑞俄斯之策略
let $HexEventDictionary = Java.loadClass('com.yhy.autumnfloods.hex.DictionaryIota')

// 条件与动作各跑一个新环境：依次是深思、事件键值表、咒术列表、tail，返回最终的栈。
// 深思使下一个 iota 原样入栈。
let hexEventEscape = () => PatternIota(HexPattern.fromAnglesUnchecked('wdeee', HexDir.SOUTH_EAST))

function runHexEventCode(player, level, spell, data, tail) {
    let table = new $HexEventDictionary()
    for (let key in data) table.put(StringIota.makeUnchecked(key), data[key])
    let code = [hexEventEscape(), table]
    for (let iota of spell.getList().list) code.push(iota)
    if (tail) tail.forEach(iota => code.push(iota))
    let vm = CastingVM.empty(global.afScriptStaffEnv(player, InteractionHand.MAIN_HAND))
    vm.queueExecuteAndWrapIotas(code, level)
    return vm.image.stack
}

// 脚本图案出事故时结果类型仍算成功，只是后续被跳过：在条件后垫一个记号，认它在不在。
function hexEventHolds(player, level, condition, data) {
    let done = 'hex_event_done'
    let stack = runHexEventCode(player, level, condition, data, [hexEventEscape(), StringIota.makeUnchecked(done)])
    let size = stack.size()
    if (size < 2) return false
    let top = stack.get(size - 1), value = stack.get(size - 2)
    return top instanceof StringIota && top.string == done && value instanceof BooleanIota && value.bool
}

// data 的键就是交给咒术的键值表的键。
function runStoredHexEvent(player, number, data) {
    let dataKey = 'HexEventV2_' + number
    if (!player.persistentData.contains(dataKey)) return
    let level = player.getLevel()
    let entries = player.persistentData.getCompound(dataKey)
    // 咒术本身能增删同编号登记，只遍历触发时的名单。
    for (let key of entries.getAllKeys().toArray()) {
        if (!entries.contains(key)) continue
        let entry = entries.getCompound(key)
        if (!entry.getBoolean('enabled')) continue
        let spell = global.loadExtensionIota(entry.getCompound('spell'), level)
        if (entry.contains('condition') &&
            !hexEventHolds(player, level, global.loadExtensionIota(entry.getCompound('condition'), level), data)) continue
        runHexEventCode(player, level, spell, data)
    }
}

function listensHexEvent(player, number) {
    return player && player.isPlayer() && player.persistentData.contains('HexEventV2_' + number)
}

//零参

//玩家维度改变事件.1
CommonAddedEvents.playerChangeDimension(event => {
    if (listensHexEvent(event.player, 1)) runStoredHexEvent(event.player, 1, {})
})

//玩家重生事件.2
PlayerEvents.respawned(event => {
    if (listensHexEvent(event.player, 2)) runStoredHexEvent(event.player, 2, {})
})

//玩家登入游戏事件.3
PlayerEvents.loggedIn(event => {
    if (listensHexEvent(event.player, 3)) runStoredHexEvent(event.player, 3, {})
})

//玩家退出游戏事件.4
PlayerEvents.loggedOut(event => {
    if (listensHexEvent(event.player, 4)) runStoredHexEvent(event.player, 4, {})
})

//一参

//物品右键事件.5
ItemEvents.rightClicked(event => {
    let player = event.player
    if (!listensHexEvent(player, 5) || event.hand == "OFF_HAND") return
    runStoredHexEvent(player, 5, { '物品': StringIota.makeUnchecked(event.item.id) })
})

//玩家聊天事件.6
PlayerEvents.chat(event => {
    if (!listensHexEvent(event.player, 6)) return
    runStoredHexEvent(event.player, 6, { '内容': StringIota.makeUnchecked(event.message) })
})

//物品捡起事件.7
ItemEvents.pickedUp(event => {
    if (!listensHexEvent(event.player, 7)) return
    runStoredHexEvent(event.player, 7, { '物品': StringIota.makeUnchecked(event.item.id) })
})

//物品丢弃事件.8
ItemEvents.dropped(event => {
    if (!listensHexEvent(event.player, 8)) return
    runStoredHexEvent(event.player, 8, { '物品': StringIota.makeUnchecked(event.item.id) })
})

//两参

//实体交互事件.9
ItemEvents.entityInteracted(event => {
    let player = event.player
    if (!listensHexEvent(player, 9) || event.hand == "OFF_HAND") return
    runStoredHexEvent(player, 9, { '实体': EntityIota(event.target), '物品': StringIota.makeUnchecked(event.item.id) })
})

function hexEventBlockData(block) {
    return {
        '方块': StringIota.makeUnchecked(block.id),
        '位置': Vec3Iota(new Vec3d(block.x + 0.5, block.y + 0.5, block.z + 0.5))
    }
}

//方块放置.10
BlockEvents.placed(event => {
    if (listensHexEvent(event.player, 10)) runStoredHexEvent(event.player, 10, hexEventBlockData(event.block))
})

//方块破坏.11
BlockEvents.broken(event => {
    if (listensHexEvent(event.player, 11)) runStoredHexEvent(event.player, 11, hexEventBlockData(event.block))
})

//击杀.12：按原版击杀归属。注册在溯洄之后，被溯洄救回的不算。
EntityEvents.death(event => {
    let victim = event.entity
    let killer = victim.getKillCredit()
    if (!listensHexEvent(killer, 12)) return
    let typeKey = event.source.typeHolder().unwrapKey().orElse(null)
    runStoredHexEvent(killer, 12, {
        '实体': EntityIota(victim),
        '伤害类型': StringIota.makeUnchecked(typeKey ? String(typeKey.location()) : '')
    })
})

//三参

//方块右键.13
BlockEvents.rightClicked(event => {
    let player = event.player
    if (!listensHexEvent(player, 13) || event.hand == "OFF_HAND") return
    let data = hexEventBlockData(event.block)
    data['物品'] = StringIota.makeUnchecked(event.item.id)
    runStoredHexEvent(player, 13, data)
})

//方块左键.14：由启动脚本转来的 Forge 事件，只认开始挖掘的那一次。
global.afHexLeftClick = event => {
    let player = event.getEntity()
    if (event.getLevel().isClientSide() || String(event.getAction()) !== 'START' || !listensHexEvent(player, 14)) return
    let data = hexEventBlockData(player.level.getBlock(event.getPos()))
    data['物品'] = StringIota.makeUnchecked(player.mainHandItem.id)
    runStoredHexEvent(player, 14, data)
}

// 受到伤害.15、进行攻击.16：受击时记下结算前的数值，伤害真正生效时才触发。
let hexEventHits = new Map()

// 注册在反制之后，被反制取消的攻击不记录。
EntityEvents.hurt(event => {
    let attacker = event.source.actual
    let victim = event.entity
    if (!listensHexEvent(attacker, 16) && !listensHexEvent(victim, 15)) return
    hexEventHits.set(String(victim.uuid), { source: event.source, damage: Math.fround(Number(event.damage)) })
})

global.afHexDamage = event => {
    if (hexEventHits.size === 0) return
    let victim = event.getEntity()
    let id = String(victim.uuid)
    let hit = hexEventHits.get(id)
    if (!hit || !hit.source.equals(event.getSource())) return
    hexEventHits.delete(id)
    let attacker = hit.source.actual
    let typeKey = hit.source.typeHolder().unwrapKey().orElse(null)
    let type = StringIota.makeUnchecked(typeKey ? String(typeKey.location()) : '')
    if (listensHexEvent(attacker, 16)) {
        runStoredHexEvent(attacker, 16, { '实体': EntityIota(victim), '伤害类型': type, '数值': DoubleIota(hit.damage) })
    }
    if (listensHexEvent(victim, 15)) {
        runStoredHexEvent(victim, 15,
            { '实体': attacker ? EntityIota(attacker) : NullIota(), '伤害类型': type, '数值': DoubleIota(hit.damage) })
    }
}

// 译名之纯化、译号之纯化
global.afDisplayNameLanguageTables = global.afDisplayNameLanguageTables || new Map()
global.afDisplayNamePlayerLanguages = global.afDisplayNamePlayerLanguages || new Map()
let displayNamePendingUploads = new Map()

global.afDisplayNameLookup = (player, text, reverse) => {
    if (!player) return null
    let language = global.afDisplayNamePlayerLanguages.get(String(player.uuid))
    let table = global.afDisplayNameLanguageTables.get(language)
    return table ? (reverse ? table.ids.get(text) : table.names.get(text)) : null
}

function displayNamePreferId(id, current) {
    if (current === undefined) return true
    let vanilla = id.startsWith('minecraft:')
    return vanilla === current.startsWith('minecraft:') ? id < current : vanilla
}

global.afReceiveDisplayNames = (player, data) => {
    if (!data.contains('language', 8) || !data.contains('index', 3)
        || !data.contains('count', 3) || !data.contains('names', 10)) return
    let language = String(data.getString('language'))
    let index = data.getInt('index')
    let count = data.getInt('count')
    if (!language || index < 0 || index >= count || count > 256) return

    let playerId = String(player.uuid)
    let hasTable = global.afDisplayNameLanguageTables.has(language)
    if (index === 0) {
        // 切语言从首包生效，即使新语言的表还未收齐。
        global.afDisplayNamePlayerLanguages.set(playerId, language)
        if (!hasTable) displayNamePendingUploads.set(playerId, { names: new Map(), count: count, next: 0 })
    }
    if (global.afDisplayNamePlayerLanguages.get(playerId) !== language) return
    if (hasTable) {
        displayNamePendingUploads.delete(playerId)
        return
    }
    let pending = displayNamePendingUploads.get(playerId)
    if (!pending || index !== pending.next || count !== pending.count) return

    let entries = data.getCompound('names')
    for (let key of entries.getAllKeys()) {
        let id = String(key)
        let name = String(entries.getString(id))
        if (name && /^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(id)) pending.names.set(id, name)
    }
    pending.next++
    if (pending.next === count) {
        let ids = new Map()
        pending.names.forEach((name, id) => {
            if (displayNamePreferId(id, ids.get(name))) ids.set(name, id)
        })
        global.afDisplayNameLanguageTables.set(language, { names: pending.names, ids: ids })
        displayNamePendingUploads.delete(playerId)
    }
}

NetworkEvents.dataReceived('homo:display_names', event => global.afReceiveDisplayNames(event.player, event.data))
PlayerEvents.loggedOut(event => {
    let playerId = String(event.player.uuid)
    global.afDisplayNamePlayerLanguages.delete(playerId)
    displayNamePendingUploads.delete(playerId)
})

// ===== 天问判定：各段条件、允许图案、失败提示 =====
// 日月篇可用的图案：序章到日月篇各篇附过的。
let afRiyuePatterns = [
    'hexcasting:get_caster', 'hexcasting:print',
    'hexcasting:entity_pos/eye', 'hexcasting:swap', 'hexcasting:conjure_light',
    'hexcasting:number', 'hexcasting:construct_vec', 'hexcasting:add', 'hexcasting:mul', 'hexcasting:add_motion',
    'hexcasting:open_paren', 'hexcasting:close_paren', 'hexcasting:runtime_escape', 'hexcasting:write',
    'hexcasting:read', 'hexcasting:halt', 'hexcasting:eval',
    'hexcasting:for_each', 'hexal:running/sum', 'homo:range_list', 'hexcasting:modulo', 'hexcasting:const/double/pi',
    'hexcasting:div', 'hexcasting:cos', 'hexcasting:sin', 'hexcasting:duplicate', 'hexcasting:rotate', 'hexcasting:beep'
]
// 名单只建一次，每次施法直接用。
let afRiyueSet = AutumnFloods.trial.ids(afRiyuePatterns)
// 名象篇只许本页给出的图案。
let afMingxiangSet = AutumnFloods.trial.ids([
    'hexcasting:construct', 'hexcasting:sub', 'hexcasting:bool_coerce', 'hexcasting:if', 'hexcasting:number',
    'hexcasting:swap', 'hexcasting:open_paren', 'hexcasting:close_paren', 'hexcasting:runtime_escape',
    'hexcasting:eval', 'hexcasting:halt', 'hexcasting:duplicate', 'hexcasting:print'
])

let afRiyueNotes = 575
let afRiyueHintNotes = 23      // 一次施法奏出这么多音才给失败提示
let afRiyueTolerance = 0.001   // 位置容差：相对该层半径
let afMingxiangGenerations = 7
let afMingxiangHintRuns = 2    // 一次施法自我运行这么多次才给失败提示

global.afTrialStart = event => {
    let stage = event.getStage()
    let record = event.record()
    if (stage === 0) record.watch('hexcasting:get_caster')
    else if (stage === 4) {
        record.limit(afRiyueSet)
        record.recordNotes(afRiyueNotes)
    } else if (stage === 5) {
        record.limit(afMingxiangSet)
        record.checkSelfRuns()
    }
}

// 特殊图案（簿记之策略等）的名称带参数，由记录给出。
let afOutsideText = (head, record) => {
    let name = record.outsideName()
    return Text.of(head).append(name !== null ? name : Text.translate('hexcasting.action.' + record.outside()))
}

// 次序：乐器、音高与个数。返回 null 表示通过。
let afRiyueOrder = record => {
    let kept = record.keptNotes()
    for (let n = 0; n < kept; n++) {
        let note = record.note(n)
        if (note[0] !== n % 23) return Text.of('第 ' + (n + 1) + ' 声的音色不合次序')
        if (note[1] !== n % 25) return Text.of('第 ' + (n + 1) + ' 声的音高不合次序')
    }
    let count = record.noteCount()
    if (count !== afRiyueNotes) return Text.of('共 ' + count + ' 声，' + (count < afRiyueNotes ? '不足' : '已过') + '五百七十五')
    return null
}

// 位置：layerTilt 为每层转过的角度，0 即全部水平。次序通过后才调用。
let afRiyueShape = (record, layerTilt) => {
    let radius = []
    for (let n = 0; n < afRiyueNotes; n++) {
        let note = record.note(n)
        let instrument = n % 23
        let pitch = n % 25
        let x = note[2], y = note[3], z = note[4]
        let length = Math.sqrt(x * x + y * y + z * z)
        let which = '第 ' + (n + 1) + ' 声'
        // 前 25 声定出各层半径，须逐层增大。
        if (n < 25) {
            if (!(length > 0)) return Text.of(which + '落在眼上，不能成环')
            if (n > 0 && !(length > radius[n - 1] * (1 + afRiyueTolerance))) return Text.of(which + '的环不大于里层')
            radius[n] = length
        }
        let r = radius[pitch]
        if (!(Math.abs(length - r) <= r * afRiyueTolerance)) return Text.of(which + '偏离了同层的环')
        let around = instrument * 2 * KMath.PI / 23
        let tilt = pitch * layerTilt
        if (!(Math.abs(y * Math.cos(tilt) - z * Math.sin(tilt)) <= r * afRiyueTolerance)) {
            return Text.of(layerTilt === 0 || pitch === 0 ? which + '不在水平的环上' : which + '所在的环斡旋不合')
        }
        let dx = x - r * Math.cos(around)
        let dy = y - r * Math.sin(around) * Math.sin(tilt)
        let dz = z - r * Math.sin(around) * Math.cos(tilt)
        if (!(Math.sqrt(dx * dx + dy * dy + dz * dz) <= r * afRiyueTolerance)) return Text.of(which + '在环上的弧位不合')
    }
    return null
}

// 三步：次序、水平环、倾角。分步标记记在玩家阶段 af_riyue_1..3。
let afRiyueJudge = (record, player) => {
    let failure = record.outside() !== null ? afOutsideText('进度中不曾有此图案：', record) : afRiyueOrder(record)
    if (failure === null) {
        let tilted = afRiyueShape(record, KMath.PI / 48)
        let flat = tilted === null ? null : afRiyueShape(record, 0)
        let reached = tilted === null ? 3 : flat === null ? 2 : 1
        let had = player.stages.has('af_riyue_1')
        if (reached === 3) {
            // 第一步还没过就一次达成三步的，不给分步标记。
            if (had) [1, 2, 3].forEach(step => player.stages.add('af_riyue_' + step))
            global.afAwardTrial(player, global.afTrialChain[4])
            return
        }
        let gained = false
        for (let step = 1; step <= reached; step++) {
            if (!player.stages.has('af_riyue_' + step)) {
                player.stages.add('af_riyue_' + step)
                gained = true
            }
        }
        if (gained) {
            global.afGrantExplore(player)
            return
        }
        let raised = false
        for (let n = 0; n < afRiyueNotes && !raised; n++) {
            let note = record.note(n)
            raised = Math.abs(note[3]) > Math.sqrt(note[2] * note[2] + note[3] * note[3] + note[4] * note[4]) * afRiyueTolerance
        }
        failure = reached === 2 || raised ? tilted : flat
    }
    if (record.noteCount() >= afRiyueHintNotes) player.tell(failure.red())
}

let afMingxiangFailure = record => {
    if (record.outside() !== null) return afOutsideText('名象篇不曾给出此图案：', record)
    if (record.dirtyStack()) return Text.of('自我运行时，栈上还有列表或图案')
    if (!record.success()) return Text.of('咒术因事故停下，不算作自行停下')
    if (record.generations() < afMingxiangGenerations) return Text.of('自我运行只有 ' + record.generations() + ' 层，不够七层')
    return null
}

// 临时成就「探索」只作反馈，10 秒后撤回；退服和进服时也撤，关服、崩溃不残留。
let afExploreToken = new Map()
let afRevokeExplore = player => player.getAdvancements().revoke(global.afAdvancement(player, 'homo:tansuo'), 'judged')

global.afGrantExplore = player => {
    let uuid = player.getUuid()
    let key = String(uuid)
    let token = (afExploreToken.get(key) || 0) + 1
    afExploreToken.set(key, token)
    afRevokeExplore(player)
    player.getAdvancements().award(global.afAdvancement(player, 'homo:tansuo'), 'judged')
    let server = player.server
    server.scheduleInTicks(200, () => {
        let online = server.getPlayerList().getPlayer(uuid)
        if (online !== null && afExploreToken.get(key) === token) afRevokeExplore(online)
    })
}

PlayerEvents.loggedIn(event => afRevokeExplore(event.player))
PlayerEvents.loggedOut(event => afRevokeExplore(event.player))

global.afTrialEnd = event => {
    let stage = event.getStage()
    let record = event.getRecord()
    let player = event.getPlayer()
    if (stage === 4) {
        afRiyueJudge(record, player)
    } else if (stage === 5) {
        let failure = afMingxiangFailure(record)
        if (failure === null) global.afAwardTrial(player, global.afTrialChain[stage])
        else if (record.selfRuns() >= afMingxiangHintRuns) player.tell(failure.red())
    } else {
        let passed = stage === 0 ? record.ran('hexcasting:get_caster')
            : stage === 1 ? record.conjuredLight()
            : stage === 2 ? record.movedSelf()
            : record.ranPatternList()
        if (!passed) return
        global.afAwardTrial(player, global.afTrialChain[stage])
        if (stage > 0) global.afGrantExplore(player)
    }
}

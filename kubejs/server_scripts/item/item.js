// 无限媒质瓶回复：每秒回复量与“戴在身上”的范围改这里
let afInfiniteFlaskRate = 100000
// 返回要回复的物品堆：背包任意格，含快捷栏与副手
function afInfiniteFlaskStacks(player) {
    let stacks = []
    let inventory = player.inventory
    for (let slot = 0; slot < inventory.getContainerSize(); slot++) stacks.push(inventory.getItem(slot))
    return stacks
}

PlayerEvents.tick(event => {
    let player = event.player
    // 按玩家刻倒数：时停中游戏时间不走，玩家仍在行动。
    let data = player.persistentData
    let wait = data.getInt('autumnfloods_flask_wait') - 1
    if (wait > 0) {
        data.putInt('autumnfloods_flask_wait', wait)
        return
    }
    data.putInt('autumnfloods_flask_wait', 20)
    afInfiniteFlaskStacks(player).forEach(stack => {
        if (stack.id !== 'hexcasting:battery' || !stack.nbt || !stack.nbt.getBoolean('autumnfloods_infinite_flask')) return
        let tag = stack.nbt
        let capacity = tag.getLong('hexcasting:start_media')
        let current = tag.getLong('hexcasting:media')
        if (current >= capacity) return
        // 到顶时直接照抄容量标签：脚本里的数是 double，写不回接近 Long 上限的值。
        if (current + afInfiniteFlaskRate < capacity) tag.putLong('hexcasting:media', current + afInfiniteFlaskRate)
        else tag.put('hexcasting:media', tag.get('hexcasting:start_media'))
    })
})

// 副手充能：左击方块、实体或空气都算。
ItemEvents.firstLeftClicked(event => {
    let player = event.player
    let main = player.mainHandItem
    if (main.id !== 'hexcasting:battery' && main.id !== 'hexcasting:trinket' && main.id !== 'hexcasting:artifact') return
    let tag = main.nbt
    let capacity = tag ? tag.getLong('hexcasting:start_media') : 0
    if (capacity <= 0) return
    let current = tag.getLong('hexcasting:media')
    if (current >= capacity) return

    let off = player.offHandItem
    let mediaPerItem = off.id === 'hexcasting:quenched_allay_shard' ? 300000 : global.autumnMediaValue(off.id)
    if (!mediaPerItem) return
    let consumed = Math.min(off.count, Math.ceil((capacity - current) / mediaPerItem))
    tag.putLong('hexcasting:media', Math.min(capacity, current + consumed * mediaPerItem))
    off.shrink(consumed)
})

// 染色器
ItemEvents.entityInteracted(event => {
    let { player, target, hand } = event
    if (hand !== 'MAIN_HAND' || player.mainHandItem.id !== 'hexcasting:uuid_colorizer') return
    let colorizer = {
        'minecraft:parrot': 'aroace',
        'minecraft:axolotl': 'pansexual',
        'minecraft:cat': 'lesbian',
        'minecraft:snow_golem': 'genderfluid',
        'minecraft:dolphin': 'bisexual',
        'minecraft:fox': 'gay',
        'minecraft:ocelot': 'intersex'
    }[target.type]
    if (!colorizer) return
    player.mainHandItem.shrink(1)
    player.give('hexcasting:pride_colorizer_' + colorizer)
})

// 核心
//当讲台中有书时，手持有内容之核心潜行右击以将核心内容写入书与笔中，手持无内容之核心潜行右击以从书中读取内容。
let ParserMain = Java.loadClass("io.yukkuric.hexparse.parsers.ParserMain");

BlockEvents.rightClicked('minecraft:lectern', event => {
    let { item, block, player } = event
    if (event.hand != 'MAIN_HAND' || block.entityData == null || !block.entityData.contains("Book") || !player.isCrouching() || item.id != 'hexcasting:focus') return
    if (item.nbt != null && item.nbt.contains("data")) {
        let alpha = []
        let linenum = 0
        let linenow = ""
        let pagenow = []
        let StringProcessors=Java.tryLoadClass('io.yukkuric.hexparse.misc.StringProcessors')
        let text = ParserMain.ParseIotaNbt(item.nbt["data"], player, StringProcessors.READ_DEFAULT)
        for (let char of text) {
            if (char === ',' || char === '(' || char === ')') {
                linenow += char
                pagenow.push(linenow)
                linenow = ""
                linenum ++
                if (linenum >= 14) {
                    alpha.push(pagenow.join('\n'))
                    pagenow = []
                    linenum = 0
                }
            } else {
                linenow += char
            }
        }
        if (linenow.length > 0) {
            pagenow.push(linenow)
        }
        if (pagenow.length > 0) {
            alpha.push(pagenow.join('\n'))
        }
        let book = Item.of('minecraft:writable_book', {pages: alpha.map(p => p.replace(/\n$/, ""))})
        player.give(book)}
    else {
        let omega = []
        let tag = block.entityData.getCompound("Book").getCompound("tag")
        // 导入时补回换行处的空格，并把整段文本作为引号内的一个命令参数。
        for (let i = 0; i < tag.getList("pages", 8).size(); i++) {
        let lines = tag.getList("pages", 8).getString(i).split('\n')
        for (let I = 0; I < lines.length; I++) {omega.push(lines[I].trim())
        if (I < lines.length - 1 && !/[,\\)]$/.test(lines[I].trim())) {omega.push(' ')}}}
        player.runCommandSilent(`hexParse ${'"' + omega.join('') + '"'}`)}})

// 透镜
//被动技能
PlayerEvents.tick(event => {
    if (event.getServer().getTickCount() % 20 !== 0) return
    let player = event.player
    if (player.getHeadArmorItem().id !== 'hexcasting:lens') return
    player.potionEffects.add("minecraft:night_vision", 240, 0, true, true)
    if (event.player.getMainHandItem().id === 'patchouli:guide_book' && 
        event.player.getMainHandItem().nbt && event.player.getMainHandItem().nbt["patchouli:book"] === "patchouli:autumn_floods") {
        event.player.potionEffects.add("minecraft:regeneration", 40, 1, true, true)
    }
})

// 透镜改名为自己的用户名后右击，记下标签；戴着带标签的透镜时施法范围无限
ItemEvents.rightClicked('hexcasting:lens', event => {
    let { player, item, hand } = event
    if (hand != 'MAIN_HAND' || !item.hasCustomHoverName()) return
    if (item.nbt.getBoolean('autumnfloods_boundless') || String(item.hoverName.getString()) !== String(player.gameProfile.name)) return
    player.mainHandItem.nbt.putBoolean('autumnfloods_boundless', true)
    event.cancel()
})

PlayerEvents.tick(event => {
    let player = event.player
    let head = player.getHeadArmorItem()
    let boundless = head.id === 'hexcasting:lens' && head.nbt != null && head.nbt.getBoolean('autumnfloods_boundless')
    if (boundless === AutumnFloods.ambit.isExtended(player, 'lens')) return
    if (boundless) AutumnFloods.ambit.extend(player, 'lens')
    else AutumnFloods.ambit.retract(player, 'lens')
})

// 手册改名为谜底后右击变成媒质立方。潜行右击由核心的编辑器入口先拦下。
ItemEvents.rightClicked('patchouli:guide_book', event => {
    let { player, item, hand } = event
    if (hand != 'MAIN_HAND' || !item.nbt || item.nbt["patchouli:book"] !== "patchouli:autumn_floods") return
    if (!item.hasCustomHoverName() || String(item.hoverName.getString()) !== '！！！') return
    player.setMainHandItem(Item.of('hexcasting:creative_unlocker'))
    event.cancel()
})

// 残卷：右击按权重抽一档（记忆、剧透、法术、密文），没有东西可给的一档不参与。法术与密文见 spell_pool.js
let $RemnantCodeCutter = Java.loadClass('io.yukkuric.hexparse.parsers.CodeCutter')
let $RemnantCodeHelpers = Java.loadClass('io.yukkuric.hexparse.misc.CodeHelpers')
let $RemnantParserMain = Java.loadClass('io.yukkuric.hexparse.parsers.ParserMain')
let $RemnantListTag = Java.loadClass('net.minecraft.nbt.ListTag')
let $RemnantStringTag = Java.loadClass('net.minecraft.nbt.StringTag')
let $RemnantArrayList = Java.loadClass('java.util.ArrayList')
let $RemnantPatterns = Java.loadClass('at.petrak.hexcasting.xplat.IXplatAbstractions').INSTANCE.getActionRegistry()
let $RemnantResource = Java.loadClass('net.minecraft.resources.ResourceLocation')

let AF_REMNANT_WEIGHTS = { memory: 60, spoil: 20, spell: 15, cipher: 5 }
let AF_REMNANT_RECALL = 6
let AF_REMNANT_SPOIL_TICKS = 1200
let AF_REMNANT_SPELL_KEY = 'autumnfloods_remnant_spell'
let AF_REMNANT_CIPHER_KEY = 'autumnfloods_remnant_cipher'
let AF_REMNANT_PENDING = 'autumnfloods_pending'
// 待抄录残卷的到期时刻：主世界游戏刻，随存档保存；暂停、退出存档时不走
let AF_REMNANT_EXPIRE = 'autumnfloods_expire_tick'
let AF_REMNANT_EXPIRE_TICKS = 1200

function afRemnantList(items) {
    let tag = new CompoundTag()
    tag.putString('hexcasting:type', 'hexcasting:list')
    tag.put('hexcasting:data', items)
    return tag
}

// 照代码编辑器（editor/CodeBridge）逐个记号解析：认不出的记号整条作废，不扣解析费，不用玩家的宏。
function afRemnantParse(player, code) {
    $RemnantCodeHelpers.autoRefresh(player.server)
    // 空解析一次，让各解析器认下当前玩家
    $RemnantParserMain['ParseCode(java.util.List,net.minecraft.server.level.ServerPlayer)'](new $RemnantArrayList(), player)
    let stack = [new $RemnantListTag()]
    $RemnantCodeCutter.splitCode(code).forEach(raw => {
        let token = String(raw)
        if (token === '[') stack.push(new $RemnantListTag())
        else if (token === ']') {
            if (stack.length < 2) throw new Error('多余的右括号')
            let inner = stack.pop()
            stack[stack.length - 1].add(afRemnantList(inner))
        } else {
            let parsed = $RemnantParserMain.ParseSingleNode(token)
            if (parsed === null) throw new Error('认不出的记号 ' + token)
            // 被解析器忽略的记号返回空标签；comment_ 和缩进照 /hexParse 一样保留
            if (!parsed.isEmpty()) stack[stack.length - 1].add(parsed)
        }
    })
    if (stack.length !== 1) throw new Error('缺少右括号')
    return afRemnantList(stack[0])
}

function afRemnantCipherTag(index) {
    let tag = new CompoundTag()
    tag.putString('hexcasting:type', 'moreiotas:string')
    tag.put('hexcasting:data', $RemnantStringTag.valueOf(afRemnantCiphers[index]))
    return tag
}

// 写进副手的空元件；副手没有、不空或写不进时返回 false
function afRemnantWrite(player, tag) {
    let holder = IXplatAbstractions.INSTANCE.findDataHolder(player.offHandItem)
    if (holder === null || holder.readIotaTag() !== null) return false
    let iota = global.loadExtensionIota(tag, player.getLevel())
    if (!holder.writeIota(iota, true)) return false
    holder.writeIota(iota, false)
    return true
}

// 深紫斜体（神秘时代的扭曲提示），准星与快捷栏之间；文字是组件，图案名由客户端翻译
function afRemnantSay(player, text) {
    AutumnFloods.apparition.component(player, 'remnant', Text.of(text).italic(), [0.5, 0.75, 0, 0])
    AutumnFloods.apparition.style(player, 'remnant', 0xAA00AA, 5, 1.5)
}

function afRemnantSayLater(player, text) {
    let server = player.server
    let uuid = player.uuid
    server.scheduleInTicks(40, () => {
        let current = server.getPlayerList().getPlayer(uuid)
        if (current !== null) afRemnantSay(current, text)
    })
}

function afRemnantUnused(player) {
    let server = player.server
    let unused = []
    AutumnFloods.pattern.unlocked(player).forEach(id => {
        if (AutumnFloods.count.get(server, player.uuid, id) == 0) unused.push(String(id))
    })
    return unused
}

function afRemnantEnlightened(player) {
    if (!player.isAdvancementDone('hexcasting:enlightenment')) return false
    let server = player.server
    let all = AutumnFloods.pattern.manual()
    for (let i = 0; i < all.size(); i++) {
        if (AutumnFloods.count.get(server, player.uuid, all.get(i)) == 0) return false
    }
    return true
}

function afRemnantPatternName(id) {
    let kind = $RemnantPatterns.containsKey(new $RemnantResource(id)) ? 'action' : 'special'
    return Text.translate(`hexcasting.${kind}.${id}`)
}

// 当前还有东西可给的档位
function afRemnantAvailable(player, unused, locked) {
    let data = player.persistentData
    let tiers = []
    if (unused.length > 0) tiers.push('memory')
    if (locked.size() > 0) tiers.push('spoil')
    if (data.getInt(AF_REMNANT_SPELL_KEY) < afRemnantSpells.length) tiers.push('spell')
    if (data.getInt(AF_REMNANT_CIPHER_KEY) < afRemnantCiphers.length) tiers.push('cipher')
    return tiers
}

function afRemnantRoll(tiers) {
    let total = 0
    tiers.forEach(tier => total += AF_REMNANT_WEIGHTS[tier])
    let roll = Math.random() * total
    for (let i = 0; i < tiers.length; i++) {
        roll -= AF_REMNANT_WEIGHTS[tiers[i]]
        if (roll < 0) return tiers[i]
    }
    return null
}

function afRemnantRecall(player, unused) {
    let names = []
    while (names.length < AF_REMNANT_RECALL && unused.length > 0) {
        let id = unused.splice(Math.floor(Math.random() * unused.length), 1)[0]
        AutumnFloods.count.add(player.server, player.uuid, id)
        names.push(afRemnantPatternName(id))
    }
    let text = Text.of('一些关于')
    names.forEach((name, i) => {
        if (i > 0) text.append('、')
        text.append(name)
    })
    afRemnantSay(player, text.append('的记忆涌入脑海'))
}

// 按本人的次序给下一张法术或下一篇密文。返回 'done' 写好了，'wait' 副手没有空元件，'fail' 解析失败
function afRemnantGive(player, kind) {
    let data = player.persistentData
    let key = kind === 'spell' ? AF_REMNANT_SPELL_KEY : AF_REMNANT_CIPHER_KEY
    let index = data.getInt(key)
    let tag
    if (kind === 'cipher') tag = afRemnantCipherTag(index)
    else {
        try {
            tag = afRemnantParse(player, afRemnantSpells[index].code)
        } catch (error) {
            console.error(`残卷法术 ${afRemnantSpells[index].id} 解析失败：${error}`)
            player.tell(`残卷字迹无法辨认（${afRemnantSpells[index].id}）`)
            return 'fail'
        }
    }
    if (!afRemnantWrite(player, tag)) return 'wait'
    data.putInt(key, index + 1)
    return 'done'
}

let AF_REMNANT_NOTE = '我想起来了，不，太多了，快抄下来！'
let AF_REMNANT_DENY = '不，我看不懂！'

function afRemnantNow(server) {
    return server.getLevel('minecraft:overworld').getTime()
}

function afRemnantExpired(server, stack) {
    return stack.id === 'kubejs:remnant' && stack.nbt !== null && stack.nbt.contains(AF_REMNANT_PENDING)
        && stack.nbt.getLong(AF_REMNANT_EXPIRE) <= afRemnantNow(server)
}

// 打上待抄录标记、到期时刻和物品说明
function afRemnantMark(server, stack, kind) {
    let tag = stack.getOrCreateTag()
    tag.putString(AF_REMNANT_PENDING, kind)
    tag.putLong(AF_REMNANT_EXPIRE, afRemnantNow(server) + AF_REMNANT_EXPIRE_TICKS)
    let lore = new $RemnantListTag()
    lore.add($RemnantStringTag.valueOf(JSON.stringify({ text: '待抄录，将存储元件置于副手使用，一分钟后消失', color: 'gray', italic: false })))
    let display = new CompoundTag()
    display.put('Lore', lore)
    tag.put('display', display)
}

// 身上和正打开的容器里过期的待抄录残卷清掉；别处的到下次接触时清
PlayerEvents.tick(event => {
    let player = event.player
    if (event.server.getTickCount() % 20 !== 0) return
    let drop = stack => { if (afRemnantExpired(event.server, stack)) stack.setCount(0) }
    let inventory = player.inventory
    for (let i = 0; i < inventory.getContainerSize(); i++) drop(inventory.getItem(i))
    player.containerMenu.slots.forEach(slot => drop(slot.getItem()))
    drop(player.containerMenu.getCarried())
})

// 返回是否消耗手里的这一枚
function afRemnantUse(player) {
    let stack = player.mainHandItem
    let pending = stack.nbt ? String(stack.nbt.getString(AF_REMNANT_PENDING)) : ''
    let data = player.persistentData

    if (afRemnantExpired(player.server, stack)) {
        stack.setCount(0)
        return false
    }
    if (pending === 'spell' || pending === 'cipher') {
        let left = pending === 'spell'
            ? data.getInt(AF_REMNANT_SPELL_KEY) < afRemnantSpells.length
            : data.getInt(AF_REMNANT_CIPHER_KEY) < afRemnantCiphers.length
        if (!left) afRemnantSay(player, '……')
        else if (pending === 'cipher' && !afRemnantEnlightened(player)) afRemnantSay(player, AF_REMNANT_DENY)
        else {
            let result = afRemnantGive(player, pending)
            if (result === 'wait') afRemnantSay(player, AF_REMNANT_NOTE)
            return result === 'done'
        }
        return false
    }

    let unused = afRemnantUnused(player)
    let locked = AutumnFloods.pattern.lockedChapters(player)
    let tiers = afRemnantAvailable(player, unused, locked)
    if (tiers.length === 0) {
        afRemnantSay(player, '……')
        return false
    }
    let tier = afRemnantRoll(tiers)

    if (tier === 'memory') {
        afRemnantRecall(player, unused)
        return true
    }
    if (tier === 'spoil') {
        AutumnFloods.spoiler.reveal(player, locked.get(Math.floor(Math.random() * locked.size())), AF_REMNANT_SPOIL_TICKS)
        afRemnantSay(player, '一些关于伟大之作的记忆涌入脑海，他们即将消散！')
        return true
    }
    if (tier === 'cipher') {
        if (!afRemnantEnlightened(player)) {
            afRemnantSay(player, AF_REMNANT_DENY)
            return true
        }
        afRemnantSay(player, '我……不对，这是什么？')
    }
    let result = afRemnantGive(player, tier)
    if (result === 'wait') {
        // 变为待抄录；叠放的先分出一枚
        if (stack.count > 1) {
            stack.shrink(1)
            let single = Item.of('kubejs:remnant')
            afRemnantMark(player.server, single, tier)
            player.give(single)
        } else afRemnantMark(player.server, stack, tier)
        if (tier === 'cipher') afRemnantSayLater(player, AF_REMNANT_NOTE)
        else afRemnantSay(player, AF_REMNANT_NOTE)
    }
    return result === 'done'
}

ItemEvents.rightClicked('kubejs:remnant', event => {
    let player = event.player
    if (String(event.hand) !== 'MAIN_HAND') return
    if (afRemnantUse(player)) player.mainHandItem.shrink(1)
    player.swing('MAIN_HAND', true)
})

// priority: 0
// ===== 手册按图案用量分批解锁 =====
// 某一大类已解锁的章合在一起，用过 percent%（向上取整，同一图案只算一次）就给下一批的进度。
// 每批还要先过对应的段。哪一页归哪批写在手册条目和页面的 advancement 字段里。
// chapters 是算总数的章，只算其中已解锁的页，随解谜给的也算。
let AF_UNLOCK_KINDS = [
    {
        category: 'patchouli:patterns/stack',
        percent: 20,
        chapters: ['patterns/stack/order', 'patterns/stack/math', 'patterns/stack/lists',
            'patterns/stack/logic', 'patterns/stack/matrices',
            'patterns/stack/dict', 'patterns/stack/strings'],
        batches: [
            { id: 'homo:unlock/stack_1', stage: 'homo:daoshu' }
        ]
    },
    {
        category: 'patchouli:patterns',
        percent: 20,
        chapters: ['patterns/storage', 'patterns/memory', 'patterns/pattern_parsing', 'patterns/everbook',
            'patterns/constants', 'patterns/entity', 'patterns/information', 'patterns/elements',
            'patterns/meta', 'patterns/circle', 'patterns/jump'],
        batches: [
            { id: 'homo:unlock/storage_1', stage: 'homo:daoshu' }
        ]
    },
    {
        category: 'patchouli:patterns/spells',
        percent: 60,
        chapters: ['patterns/spells/blocks', 'patterns/spells/entity', 'patterns/spells/summon',
            'patterns/spells/world', 'patterns/spells/status', 'patterns/spells/motes',
            'patterns/spells/logistics', 'patterns/spells/gates', 'patterns/spells/screen',
            'patterns/spells/light'],
        batches: [
            { id: 'homo:unlock/spell_1', stage: 'homo:daoshu' },
            { id: 'homo:unlock/spell_2', stage: 'homo:daoshu' },
            { id: 'homo:unlock/spell_3', stage: 'homo:daoshu' }
        ]
    }
]
// 簿记之策略-初始就是簿记的一种画法
let AF_UNLOCK_UNCOUNTED = ['hexcasting:pseudo-novice']

// 返回 [总数, 要用过几个, 已用过几个]
let afUnlockTally = (player, kind, counts) => {
    let total = 0
    let used = 0
    AutumnFloods.pattern.unlockedIn(player, kind.chapters).forEach(id => {
        if (AF_UNLOCK_UNCOUNTED.indexOf(String(id)) >= 0) return
        total++
        if (counts.containsKey(id)) used++
    })
    return [total, Math.ceil(total * kind.percent / 100), used]
}

global.afUnlockCheck = player => {
    let counts = AutumnFloods.count.all(player.server, player.uuid)
    let needs = {}
    AF_UNLOCK_KINDS.forEach(kind => {
        for (let i = 0; i < kind.batches.length; i++) {
            if (player.isAdvancementDone(kind.batches[i].id)) continue
            if (!player.isAdvancementDone(kind.batches[i].stage)) return
            let tally = afUnlockTally(player, kind, counts)
            if (tally[2] < tally[1]) {
                needs[kind.category] = `${tally[2]} / ${tally[1]}`
                return
            }
            player.getAdvancements().award(global.afAdvancement(player, kind.batches[i].id), 'judged')
        }
    })
    AutumnFloods.count.setNeeds(player, needs)
}

// 首次用某图案。法术环、咒灵在主人离线时记的数没有玩家，进服时补查。
global.afUnlockFirst = event => {
    let player = event.getPlayer()
    if (player !== null) global.afUnlockCheck(player)
}

PlayerEvents.loggedIn(event => global.afUnlockCheck(event.player))

// 过段时补查：这一批的图案可能早就用过了
PlayerEvents.advancement(event => {
    let id = String(event.advancement.getId())
    if (AF_UNLOCK_KINDS.some(kind => kind.batches.some(batch => batch.stage === id))) global.afUnlockCheck(event.player)
})

// ===== 媒质立方：吃下即全部解锁 =====
// 每个图案计数加一，并给八段进度和各批进度。
let AF_UNLOCK_XPLAT = Java.loadClass('at.petrak.hexcasting.xplat.IXplatAbstractions')

ItemEvents.foodEaten('hexcasting:creative_unlocker', event => {
    let player = event.player
    if (player === null) return
    let platform = AF_UNLOCK_XPLAT.INSTANCE
    ;[platform.getActionRegistry(), platform.getSpecialHandlerRegistry()].forEach(registry => {
        registry.keySet().forEach(id => AutumnFloods.count.add(player.server, player.uuid, String(id)))
    })
    global.afTrialChain.forEach(id => global.afAwardTrial(player, id))
    let advancements = player.getAdvancements()
    AF_UNLOCK_KINDS.forEach(kind => kind.batches.forEach(batch => advancements.award(global.afAdvancement(player, batch.id), 'judged')))
    global.afUnlockCheck(player)
})

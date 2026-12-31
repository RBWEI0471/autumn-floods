// 手册分批解锁：判定内容在 server_scripts/pattern/unlock.js，改完 /reload 生效。
ForgeEvents.onEvent('com.yhy.autumnfloods.count.PatternFirstCountEvent', event => {
    if (global.afUnlockFirst) global.afUnlockFirst(event)
})

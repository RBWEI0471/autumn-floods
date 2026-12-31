// priority: -1
// 三件物品的谜语：按单个键或三键同按时显示，两键与不按键一样不做改动
function afRiddleKey(event) {
    let count = (event.shift ? 1 : 0) + (event.alt ? 1 : 0) + (event.ctrl ? 1 : 0)
    if (count === 3) return 'all'
    if (count !== 1) return null
    return event.shift ? 'shift' : event.alt ? 'alt' : 'ctrl'
}

function afRiddleLine(key, line) {
    return key === 'all' ? Text.gold(line) : Text.of(line).color('#B38EF3')
}

function afRiddleImage(char) {
    return Text.of(char).font('kubejs:texture_font')
}

//法杖
ItemEvents.tooltip((event) => {
    event.addAdvanced("hexcasting:staff/quenched", (item, advanced, text) => {
        let key = afRiddleKey(event)
        if (!key) return
        let line = {
            shift: '右击打开画布，画布左上方展示法杖栈，左下方说明用法。Shift + 右击清空画布和法杖栈。不是 Alt，也不是 Ctrl。',
            alt: '名字是一个他者，他者是一个中介。',
            ctrl: '中介是一个真理，真理是一个名字。',
            all: '我是谁？'
        }[key]
        let image = { shift: '\u0066', alt: '\u0064', ctrl: '\u0065', all: '\u0067' }[key]
        text.add(1, afRiddleLine(key, line))
        text.add(2, afRiddleImage(image))
    })
})

//水晶花种子
ItemEvents.tooltip((event) => {
    event.add('kubejs:hexmedia_seed', Text.gray('可种植于板岩块。'))
})

//咒法学原版手册
ItemEvents.tooltip((event) => {
    event.addAdvanced("patchouli:guide_book", (item, advanced, text) => {
        if (!item.nbt || item.nbt["patchouli:book"] !== "hexcasting:thehexbook") return
        text.add(1, Text.gray("咒法学原版手册，收录咒法学与附属模组的原始条目，不含秋水的内容与改动。"))
        text.add(2, Text.gray("供自行修改整合包时对照；秋水的手册由书与笔合成。"))
    })
})

//山海经
ItemEvents.tooltip((event) => {
    event.addAdvanced("patchouli:guide_book", (item,advanced,text) => {
        if (!item.nbt || item.nbt["patchouli:book"] !== "patchouli:autumn_floods") return
        let key = afRiddleKey(event)
        if (!key) return
        let image = afRiddleImage(key === 'all' ? '\u0074' : '\u0072')
        text.remove(0)
        text.add(0, Text.of(key === 'all' ? '？？？' : '？'))
        text.add(1, afRiddleLine(key, {
            shift: '视作法术书，Shift + 右击打开咒术编辑页面。不是 Alt，也不是 Ctrl。',
            alt: '答案是一个结束，只是没人求教。',
            ctrl: '结束是一个答案，只是没人惊叹。',
            all: '他不在！他不在？！'
        }[key]))
        text.add(2, image)
    })
})

//透镜
ItemEvents.tooltip((event) => {
    event.addAdvanced("hexcasting:lens", (item,advanced,text) => {
        let key = afRiddleKey(event)
        if (!key) return
        let line = {
            shift: '透镜将偏转表象。按住 Shift 查看全部信息，无需右击。不是 Alt，也不是 Ctrl。',
            alt: '眼睛构造了世界，只是没看到自身。',
            ctrl: '世界构造了眼睛，只是要看清自己。',
            all: '你在透过谁的梦，讲述谁的一生？'
        }[key]
        text.add(1, afRiddleLine(key, line))
        text.add(2, afRiddleImage(key === 'all' ? '\u0076' : '\u0075'))
        if (key === 'shift') text.add(3, Text.gray('芦雪归身天忘我，白露横江此未名。'))
    })
})

//无限媒质瓶：只把咒法学自带那一行的容量换成“无限”，实际数值不动
ItemEvents.tooltip((event) => {
    event.addAdvanced("hexcasting:battery", (item, advanced, text) => {
        if (!item.nbt || !item.nbt.getBoolean('autumnfloods_infinite_flask')) return
        for (let i = 0; i < text.size(); i++) {
            let contents = text.get(i).getContents()
            if (String(contents).indexOf('hexcasting.tooltip.media_amount.advanced') < 0) continue
            text.set(i, Text.of('含有：').append(contents.getArgs()[0]).append('/无限'))
        }
    })
})

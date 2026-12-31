// priority: 9
// 改写其他模组图案的笔顺：一行一个，咒法学建表前由核心校验并生效（手册、界面显示随之更新）。
//   rewritePattern('hexal:某图案', 'qaq', 'EAST')
// 参数：图案注册名、新笔顺（只含 aqweds）、起笔方向（可省，默认东，只影响手册里的画法）。
// 新笔顺与其他图案重合、注册名不存在、卓越类（每个世界笔画随机）图案会在日志里报错并跳过该条。
// 只改注册在 hexcasting:action 里的图案；已存进法术物品、卷轴的旧笔顺图案改后识别不出来。

function rewritePattern(id, seq, dir) {
    AutumnFloods.pattern.rewrite(String(id), String(seq), dir == null ? null : String(dir))
}

// ——登记——

// 连锁之策略
rewritePattern('hexflow:for_range/floodfill', 'dadadwawaawaaw', 'NORTH_EAST')

// 纯·连锁之策略
rewritePattern('hexflow:for_range/floodfill/pure', 'dadadadwawaawaaw', 'NORTH_EAST')

// 音符
rewritePattern('hexcasting:beep', 'dwqaq', 'EAST')

// 卓越传送
rewritePattern('hexcasting:teleport/great', 'aawqqaqwwaawwqaqq', 'NORTH_EAST')

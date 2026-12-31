// 索命
let $AvadaClientFailable = Java.loadClass('org.apache.commons.lang3.function.Failable')
let $AvadaClientForge = Java.loadClass('net.minecraftforge.common.MinecraftForge')
let $AvadaClientPriority = Java.loadClass('net.minecraftforge.eventbus.api.EventPriority')
let $AvadaClientRenderEvent = Java.loadClass('net.minecraftforge.client.event.RenderLevelStageEvent')
let $AvadaClientStage = Java.loadClass('net.minecraftforge.client.event.RenderLevelStageEvent$Stage')
let $AvadaClientMinecraft = Java.loadClass('net.minecraft.client.Minecraft')
let $AvadaClientRenderType = Java.loadClass('net.minecraft.client.renderer.RenderType')
let $AvadaClientResource = Java.loadClass('net.minecraft.resources.ResourceLocation')
let avadaClientEffects = []
NetworkEvents.dataReceived('homo:avada', event => {
    let data = event.data
    avadaClientEffects.push({
        dim: String(data.getString('dim')),
        caster: data.getInt('caster'),
        from: [data.getDouble('x0'), data.getDouble('y0'), data.getDouble('z0')],
        to: [data.getDouble('x1'), data.getDouble('y1'), data.getDouble('z1')],
        half: data.getDouble('half'),
        width: data.getDouble('width'),
        started: Date.now(),
        seed: Math.random() * 10000
    })
})

// 通用紫色闪电，由服务端 global.violetLightning 发来
let violetBolts = []
NetworkEvents.dataReceived('homo:violet_lightning', event => {
    let data = event.data
    violetBolts.push({
        dim: String(data.getString('dim')),
        from: [data.getDouble('x0'), data.getDouble('y0'), data.getDouble('z0')],
        to: [data.getDouble('x1'), data.getDouble('y1'), data.getDouble('z1')],
        duration: data.getInt('ms'),
        started: Date.now(),
        seed: Math.random() * 10000
    })
})

// 麻痹电弧，由服务端 global.paralysisArc 发来；(ox, oz) 是整道电弧外拱的水平方向。
let paralysisArcs = []
NetworkEvents.dataReceived('homo:paralysis_arc', event => {
    let data = event.data
    paralysisArcs.push({
        dim: String(data.getString('dim')),
        from: [data.getDouble('x0'), data.getDouble('y0'), data.getDouble('z0')],
        to: [data.getDouble('x1'), data.getDouble('y1'), data.getDouble('z1')],
        out: [data.getDouble('ox'), data.getDouble('oz')],
        duration: data.getInt('ms'),
        started: Date.now(),
        seed: Math.random() * 10000
    })
})

global.avadaClientEffectFor = player => {
    let now = Date.now()
    return avadaClientEffects.find(effect => effect.caster === player.getId()
        && now - effect.started < 900)
}

function avadaClientSegment(vertices, matrix, camera, from, to, width, color, alpha, widthTo) {
    let dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2]
    let length = Math.sqrt(dx * dx + dy * dy + dz * dz)
    if (length === 0) return
    dx /= length; dy /= length; dz /= length
    let horizontal = Math.sqrt(dx * dx + dz * dz)
    let ux = horizontal < 0.001 ? 1 : -dz / horizontal
    let uz = horizontal < 0.001 ? 0 : dx / horizontal
    let vx = dy * uz, vy = dz * ux - dx * uz, vz = -dy * ux
    let corners = [[1, 1], [1, -1], [-1, -1], [-1, 1]]
    let endWidth = widthTo === undefined ? width : widthTo
    let point = (center, corner, size) => {
        let u = corner[0] * size, v = corner[1] * size
        vertices.vertex(matrix, center[0] + ux * u + vx * v - camera[0],
            center[1] + vy * v - camera[1], center[2] + uz * u + vz * v - camera[2])
            .color(color[0], color[1], color[2], alpha).endVertex()
    }
    for (let i = 0; i < 4; i++) {
        let a = corners[i], b = corners[(i + 1) % 4]
        point(from, a, width); point(from, b, width); point(to, b, endWidth); point(to, a, endWidth)
    }
}

function avadaClientLightning(vertices, matrix, camera, from, to, phase, alpha) {
    let dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2]
    let length = Math.sqrt(dx * dx + dy * dy + dz * dz)
    if (length === 0) return
    dx /= length; dy /= length; dz /= length
    let horizontal = Math.sqrt(dx * dx + dz * dz)
    let ux = horizontal < 0.001 ? 1 : -dz / horizontal
    let uz = horizontal < 0.001 ? 0 : dx / horizontal
    let vx = dy * uz, vy = dz * ux - dx * uz, vz = -dy * ux
    let count = Math.min(96, Math.max(2, Math.round(length / 0.6)))
    let noise = (index, axis) => {
        let n = Math.sin(phase + index * 41.73 + axis * 19.19) * 43758.5453
        return n - Math.floor(n)
    }
    let stroke = (a, b, width, opacity) => {
        avadaClientSegment(vertices, matrix, camera, a, b, width, [0.45, 0.02, 0.8], opacity * 0.3)
        avadaClientSegment(vertices, matrix, camera, a, b, width * 0.6, [0.72, 0.4, 1], opacity * 0.65)
        avadaClientSegment(vertices, matrix, camera, a, b, width * 0.25, [1, 0.9, 1], opacity)
    }
    let last = from
    for (let i = 1; i <= count; i++) {
        let t = i / count
        let bend = (noise(i, 0) * 2 - 1) * 0.15
        let rise = (noise(i, 1) * 2 - 1) * 0.15
        let next = i === count ? to : [from[0] + dx * length * t + ux * bend + vx * rise,
            from[1] + dy * length * t + vy * rise, from[2] + dz * length * t + uz * bend + vz * rise]
        stroke(last, next, 0.21, alpha)
        if (i < count && noise(i, 2) < 0.3) {
            let branch = next
            let branches = 1 + Math.floor(noise(i, 3) * 2)
            for (let j = 0; j < branches; j++) {
                let step = 0.2 + noise(i * 3 + j, 4) * 0.4
                let side = (noise(i * 3 + j, 5) * 2 - 1) * 0.15
                let up = (noise(i * 3 + j, 6) * 2 - 1) * 0.15
                let end = [branch[0] + dx * step + ux * side + vx * up,
                    branch[1] + dy * step + vy * up, branch[2] + dz * step + uz * side + vz * up]
                stroke(branch, end, 0.12, alpha * 0.7)
                branch = end
            }
        }
        last = next
    }
}

// 每 50 毫秒换一次折线，最后 200 毫秒淡出
function violetBolt(vertices, matrix, camera, from, to, seed, age, remaining) {
    avadaClientLightning(vertices, matrix, camera, from, to,
        seed + Math.floor(age / 50) * 97, Math.min(1, remaining / 200))
}

// 麻痹身上的蓝白细电：固定 6 到 8 段，折幅和分叉随长度放大。每 50 毫秒换一次形状。
function paralysisArc(vertices, matrix, camera, arc, age) {
    let from = arc.from, to = arc.to, out = arc.out
    let phase = arc.seed + Math.floor(age / 50) * 97
    let noise = (index, axis) => {
        let n = Math.sin(phase + index * 41.73 + axis * 19.19) * 43758.5453
        return n - Math.floor(n)
    }
    let swing = (index, axis) => noise(index, axis) * 2 - 1
    let dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2]
    let length = Math.sqrt(dx * dx + dy * dy + dz * dz)
    let alpha = Math.min(1, (arc.duration - age) / 60)
    let stroke = (a, b, size) => {
        avadaClientSegment(vertices, matrix, camera, a, b, 0.022 * size, [0.05, 0.3, 0.9], alpha * 0.35)
        avadaClientSegment(vertices, matrix, camera, a, b, 0.012 * size, [0.45, 0.75, 1], alpha * 0.75)
        avadaClientSegment(vertices, matrix, camera, a, b, 0.005 * size, [0.95, 0.98, 1], alpha)
    }
    let count = 6 + Math.floor(noise(0, 0) * 3)
    let points = [from]
    for (let i = 1; i < count; i++) {
        let t = i / count, bulge = Math.sin(t * 3.14159265) * length * 0.3
        points.push([from[0] + dx * t + out[0] * bulge + swing(i, 1) * length * 0.1,
            from[1] + dy * t + swing(i, 2) * length * 0.1,
            from[2] + dz * t + out[1] * bulge + swing(i, 3) * length * 0.1])
    }
    points.push(to)
    for (let i = 0; i < count; i++) stroke(points[i], points[i + 1], 1)
    let forks = 1 + Math.floor(noise(1, 4) * 2)
    for (let j = 0; j < forks; j++) {
        let start = points[1 + Math.floor(noise(j, 5) * (count - 1))]
        for (let k = 0; k < 2; k++) {
            let end = [start[0] + (out[0] * 0.5 + swing(j * 2 + k, 6)) * length * 0.15,
                start[1] + swing(j * 2 + k, 7) * length * 0.15,
                start[2] + (out[1] * 0.5 + swing(j * 2 + k, 8)) * length * 0.15]
            stroke(start, end, 0.7)
            start = end
        }
    }
}

// 索命特效的绘制：闪电、脚下法阵与离魂归阵。圆周率写数值：本实例脚本引擎里 Math.PI 取不到。
function avadaClientEase(start, end, value) {
    let t = Math.max(0, Math.min(1, (value - start) / (end - start)))
    return t * t * (3 - 2 * t)
}

function avadaClientQuad(vertices, matrix, camera, points, color, alpha) {
    // 正反两种绕向都画，从哪一面看都可见
    for (let i of [0, 1, 2, 3, 3, 2, 1, 0]) {
        let point = points[i]
        vertices.vertex(matrix, point[0] - camera[0], point[1] - camera[1], point[2] - camera[2])
            .color(color[0], color[1], color[2], alpha).endVertex()
    }
}

// 反复取中点并随机推开，得到曲折的放电路径
function avadaClientJagged(from, to, levels, rough) {
    let path = [from, to]
    for (let level = 0; level < levels; level++) {
        let next = [path[0]]
        for (let i = 1; i < path.length; i++) {
            let a = path[i - 1], b = path[i]
            let dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2]
            let reach = Math.sqrt(dx * dx + dy * dy + dz * dz) * (rough || 0.19)
            next.push([(a[0] + b[0]) / 2 + (Math.random() * 2 - 1) * reach,
                (a[1] + b[1]) / 2 + (Math.random() * 2 - 1) * reach * 0.4,
                (a[2] + b[2]) / 2 + (Math.random() * 2 - 1) * reach])
            next.push(b)
        }
        path = next
    }
    return path
}

// 一道天雷的形状：主干自天顶劈到目标，上粗下细；枝杈斜向下伸出，末端收尖，部分再分小杈。
// 每一股记下折点、两端半宽和在主干上的起始位置。
function avadaClientStrikeShape(to, ground) {
    let strands = []
    let add = (path, width, at, rank) => strands.push({ path: path, width: width, at: at, rank: rank })
    let taper = (from, end) => t => from + (end - from) * t
    let branch = (origin, angle, size, width, at, rank) => {
        let end = [origin[0] + Math.cos(angle) * size * 0.72,
            Math.max(ground + 0.3, origin[1] - size * (0.45 + Math.random() * 0.5)),
            origin[2] + Math.sin(angle) * size * 0.72]
        let path = avadaClientJagged(origin, end, rank === 1 ? 4 : 3)
        add(path, taper(width, 0.012), at, rank)
        return path
    }
    let top = [to[0] + (Math.random() * 2 - 1) * 9, to[1] + 52, to[2] + (Math.random() * 2 - 1) * 9]
    let trunk = avadaClientJagged(top, to, 6)
    let trunkWidth = t => 0.2 + 0.95 * Math.pow(1 - t, 1.3)
    add(trunk, trunkWidth, -1, 0)
    let angle = Math.random() * 6.2831853
    for (let k = 0; k < 11; k++) {
        let index = 4 + k * 5 + Math.floor(Math.random() * 3)
        let t = index / 64
        angle += 2.4 + Math.random() * 0.8
        let size = (9 + Math.random() * 13) * (1 - 0.5 * t)
        let width = trunkWidth(t) * 0.55
        let limb = branch(trunk[index], angle, size, width, t, 1)
        let fork = 5 + Math.floor(Math.random() * 6)
        branch(limb[fork], angle + (Math.random() < 0.5 ? 1.1 : -1.1), size * 0.5, width * (1 - fork / 16) * 0.75, t, 2)
    }
    return strands
}

// 朝向镜头的连续光带：相邻线段共用折点处的横边，粗线转折时不会裂开或叠块。
// 内层朝镜头略微前移，保证盖在外层上面。
function avadaClientRibbon(vertices, matrix, camera, path, sides, widths, count, scale, lift, color, alpha) {
    let edge = (i, sign) => {
        let p = path[i], side = sides[i], w = widths[i] * scale * sign
        let dx = camera[0] - p[0], dy = camera[1] - p[1], dz = camera[2] - p[2]
        let near = lift / Math.max(1, Math.sqrt(dx * dx + dy * dy + dz * dz))
        return [p[0] + side[0] * w + dx * near, p[1] + side[1] * w + dy * near, p[2] + side[2] * w + dz * near]
    }
    let left = edge(0, 1), right = edge(0, -1)
    for (let i = 1; i < count; i++) {
        let nextLeft = edge(i, 1), nextRight = edge(i, -1)
        avadaClientQuad(vertices, matrix, camera, [left, right, nextRight, nextLeft], color, alpha)
        left = nextLeft; right = nextRight
    }
}

// 光带在每个折点处的横向：垂直于走向和视线
function avadaClientSides(camera, path, count) {
    let sides = []
    for (let i = 0; i < count; i++) {
        let before = path[Math.max(0, i - 1)], after = path[Math.min(path.length - 1, i + 1)]
        let tx = after[0] - before[0], ty = after[1] - before[1], tz = after[2] - before[2]
        let vx = path[i][0] - camera[0], vy = path[i][1] - camera[1], vz = path[i][2] - camera[2]
        let x = ty * vz - tz * vy, y = tz * vx - tx * vz, z = tx * vy - ty * vx
        let length = Math.sqrt(x * x + y * y + z * z) || 1
        sides.push([x / length, y / length, z / length])
    }
    return sides
}

// reveal 为先导已经下探到的比例；branches 是枝杈相对主干的明度
function avadaClientStrikeDraw(vertices, matrix, camera, strands, reveal, swell, alpha, branches) {
    for (let strand of strands) {
        let path = strand.path, last = path.length - 1
        if (strand.at > reveal) continue
        let a = strand.rank === 0 ? alpha : alpha * branches
        if (a <= 0.01) continue
        let count = strand.rank === 0 ? Math.floor(reveal * last) + 1 : path.length
        if (count < 2) continue
        let sides = avadaClientSides(camera, path, count), widths = []
        for (let i = 0; i < count; i++) widths.push(strand.width(i / last) * swell)
        let layer = (scale, lift, color, opacity) =>
            avadaClientRibbon(vertices, matrix, camera, path, sides, widths, count, scale, lift, color, opacity)
        if (strand.rank === 0) layer(3.6, 0, [0.32, 0.0, 0.78], a * 0.14)
        layer(2.0, 0.05, [0.45, 0.05, 0.95], a * 0.38)
        layer(1.0, 0.1, [0.72, 0.38, 1], a * 0.88)
        if (strand.rank < 2) layer(0.48, 0.15, [1, 0.97, 1], a)
    }
}

// 索命的法杖闪电：折纹以固定速度从杖尖涌向目标，叠一层快速跳动的细碎折角和短杈。
// 大弯是连续流动的，不整条重排，免得看上去在眼前左右平移。reach 为已窜出的比例。
function avadaClientSurge(vertices, matrix, camera, from, to, seed, age, reach, alpha) {
    let dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2]
    let length = Math.sqrt(dx * dx + dy * dy + dz * dz)
    if (length === 0) return
    dx /= length; dy /= length; dz /= length
    let horizontal = Math.sqrt(dx * dx + dz * dz)
    let ux = horizontal < 0.001 ? 1 : -dz / horizontal
    let uz = horizontal < 0.001 ? 0 : dx / horizontal
    let vx = dy * uz, vy = dz * ux - dx * uz, vz = -dy * ux
    let count = Math.min(110, Math.max(3, Math.round(length / 0.38)))
    let tick = Math.floor(age / 32)
    let hash = (a, b) => {
        let n = Math.sin(seed + a * 41.73 + b * 19.19) * 43758.5453
        return (n - Math.floor(n)) * 2 - 1
    }
    let wave = (x, axis) => {
        let i = Math.floor(x), f = x - i
        return hash(i, axis) + (hash(i + 1, axis) - hash(i, axis)) * f
    }
    let point = (s, side, up) => [from[0] + dx * s + ux * side + vx * up, from[1] + dy * s + vy * up,
        from[2] + dz * s + uz * side + vz * up]
    let node = (i, strand) => {
        let s = length * i / count
        let hold = Math.max(0, Math.min(1, s / 1.4, (length - s) / 0.9))
        let flow = (s - age * 0.028) / 1.15
        let jag = strand === 0 ? 0.15 : 0.3
        return point(s, (wave(flow, 1 + strand * 5) * 0.34 + hash(i, tick * 7 + 2 + strand * 5) * jag) * hold,
            (wave(flow, 3 + strand * 5) * 0.34 + hash(i, tick * 7 + 4 + strand * 5) * jag) * hold)
    }
    // 贴近杖尖的一小段收细
    let near = s => Math.min(1, 0.1 + s * 0.2)
    let shown = Math.ceil(count * reach)
    let trunk = [], thread = [], widths = [], thin = []
    for (let i = 0; i <= shown; i++) {
        let s = length * i / count
        trunk.push(node(i, 0)); thread.push(node(i, 1))
        // 一团团亮结沿着闪电向前冲
        let knot = Math.pow(Math.max(0, Math.cos((s - age * 0.034) * 1.7)), 6)
        widths.push(0.27 * near(s) * (1 + 0.35 * knot))
        thin.push(0.035 * near(s))
    }
    let sides = avadaClientSides(camera, trunk, trunk.length)
    let layer = (scale, lift, color, opacity) =>
        avadaClientRibbon(vertices, matrix, camera, trunk, sides, widths, trunk.length, scale, lift, color, opacity)
    layer(1.3, 0, [0.43, 0.0, 0.9], alpha * 0.44)
    layer(0.7, 0.05, [0.72, 0.3, 1], alpha * 0.95)
    layer(0.34, 0.1, [1, 0.95, 1], alpha)
    avadaClientRibbon(vertices, matrix, camera, thread, avadaClientSides(camera, thread, thread.length), thin,
        thread.length, 1, 0.12, [0.9, 0.7, 1], alpha * 0.85)
    for (let i = 2; i < Math.min(shown, count - 1); i++) {
        if (hash(i, tick * 7 + 11) <= 0.62) continue
        let s = length * i / count, from = trunk[i]
        let size = 0.3 + Math.abs(hash(i, tick * 7 + 12)) * 0.65
        let side = hash(i, tick * 7 + 13), up = hash(i, tick * 7 + 14)
        let elbow = [from[0] + (dx * 0.7 + ux * side + vx * up) * size, from[1] + (dy * 0.7 + vy * up) * size,
            from[2] + (dz * 0.7 + uz * side + vz * up) * size]
        let end = [elbow[0] + (dx * 0.8 + ux * up * 0.6) * size, elbow[1] + (dy * 0.8 - side * 0.5) * size,
            elbow[2] + (dz * 0.8 + uz * up * 0.6) * size]
        avadaClientSegment(vertices, matrix, camera, from, elbow, 0.06 * near(s), [0.75, 0.4, 1], alpha * 0.9, 0.035 * near(s))
        avadaClientSegment(vertices, matrix, camera, elbow, end, 0.035 * near(s), [0.9, 0.7, 1], alpha * 0.75, 0.007)
    }
}

let avadaMarkTexture = new $AvadaClientResource('autumnfloods:textures/effect/avada_mark.png')

// 开头击杀时法杖闪电引下天雷；avadaAgain 是魂珠第二次挣扎的起点
let avadaAgain = 2150

// 一次双闪电：法杖闪电瞬间窜到目标，随即引下天雷。round 保存这一次天雷的形状
function avadaClientVolley(vertices, matrix, camera, effect, age, round) {
    let ground = effect.to[1] - effect.half
    if (age >= 70 && age < 270) {
        avadaClientSurge(vertices, matrix, camera, effect.tip || effect.from, effect.to, round.seed, age,
            Math.min(1, (age - 70) / 60), Math.min(1, (270 - age) / 70))
    }
    if (age < 180) return
    if (!round.strike) round.strike = avadaClientStrikeShape(effect.to, ground)
    if (age < 250) {
        // 先导：细弱的电光由天顶向下探
        avadaClientStrikeDraw(vertices, matrix, camera, round.strike, (age - 180) / 70, 0.28, 0.55, 0.7)
        return
    }
    // 主放电后两次回击，明暗骤变；回击沿主干走，枝杈明显变暗
    let beat = age < 350 ? [1.4, 1, 1] : age < 385 ? [0.5, 0.3, 0.5] : age < 465 ? [1.18, 0.95, 0.6]
        : age < 505 ? [0.42, 0.22, 0.4] : age < 600 ? [1, 0.9, 0.45] : null
    if (beat === null) {
        let rest = 1 - avadaClientEase(600, 1030, age)
        if (rest <= 0) return
        beat = [0.25 + 0.55 * rest, 0.75 * rest, 0.3]
    }
    avadaClientStrikeDraw(vertices, matrix, camera, round.strike, 1, beat[0], beat[1], beat[2])
}

function avadaClientStorm(vertices, matrix, camera, effect, age) {
    if (!effect.round) effect.round = { seed: effect.seed }
    if (age < 1100) avadaClientVolley(vertices, matrix, camera, effect, age, effect.round)
}

// 击中特效：天雷劈到时一瞬强光，索命法阵烙在脚下，余电在身上乱窜，随后离魂归阵。
function avadaClientDisc(vertices, matrix, camera, center, size, color, alpha) {
    let dx = center[0] - camera[0], dy = center[1] - camera[1], dz = center[2] - camera[2]
    let flat = Math.sqrt(dx * dx + dz * dz)
    let distance = Math.sqrt(dx * dx + dy * dy + dz * dz)
    if (flat < 0.001) return
    let rx = -dz / flat, rz = dx / flat
    let ux = -rz * dy / distance, uy = (rz * dx - rx * dz) / distance, uz = rx * dy / distance
    let edge = k => {
        let right = size * Math.cos(k * 0.78539816), up = size * Math.sin(k * 0.78539816)
        return [center[0] + rx * right + ux * up, center[1] + uy * up, center[2] + rz * right + uz * up]
    }
    for (let k = 0; k < 8; k += 2) {
        avadaClientQuad(vertices, matrix, camera, [center, edge(k), edge(k + 1), edge(k + 2)], color, alpha)
    }
}

function avadaClientSoulSeeds(count) {
    let seeds = []
    for (let i = 0; i < count; i++) {
        seeds.push({ angle: Math.random() * 6.2831853, out: Math.sqrt(Math.random()), height: Math.random(),
            delay: Math.random(), speed: Math.random(), size: Math.random() })
    }
    return seeds
}

// 脚下法阵的坐标系。贴图里的骷髅原本斜着约 30 度，这里转正，使它对着施法者看是端正的
function avadaClientGroundMark(effect, age) {
    let t = Math.max(0, Math.min(1, (age - 250) / 160))
    let spread = 1 - (1 - t) * (1 - t) * (1 - t)
    let shrink = 1 - avadaClientEase(3400, 3760, age)
    let half = (1.35 + Math.max(effect.width, effect.half) * 0.68) * (0.2 + 0.8 * spread) * shrink
    let ground = effect.to[1] - effect.half + 0.04
    let fx = effect.to[0] - effect.from[0], fz = effect.to[2] - effect.from[2]
    let flat = Math.sqrt(fx * fx + fz * fz)
    if (flat < 0.001) { fx = 0; fz = 1; flat = 1 }
    fx /= flat; fz /= flat
    // x、y 是贴图上的位置：中心为原点，边缘为 1，y 向上
    let at = (x, y, lift) => {
        let right = (x * 0.8660254 + y * 0.5) * half, up = (-x * 0.5 + y * 0.8660254) * half
        return [effect.to[0] - fz * right + fx * up, ground + (lift || 0), effect.to[2] + fx * right + fz * up]
    }
    return { at: at, half: half }
}

// 贴图上两眼和嘴的轮廓。贴图坐标：中心为原点，边缘为 1，y 向上
let avadaSkullHoles = (() => {
    let local = (px, py) => [(px - 256) / 256, (256 - py) / 256]
    let hexagon = (cx, cy) => [[28, 0], [14, 24], [-14, 24], [-28, 0], [-14, -24], [14, -24]]
        .map(p => local(cx + p[0], cy + p[1]))
    // 嘴沿两眼连线方向拉长
    let mouth = [[42, 0], [22, 15], [-22, 15], [-42, 0], [-22, -15], [22, -15]]
        .map(p => local(310 + p[0] * 0.866 + p[1] * 0.5, 325 - p[0] * 0.5 + p[1] * 0.866))
    return [hexagon(214, 256), hexagon(298, 208), mouth]
})()

// 下实上虚的竖直光面：顶点颜色上下不同，两面可见
function avadaClientVeil(vertices, matrix, camera, low0, low1, height0, height1, color, alpha, topColor) {
    let corners = [[low0, 0, color, alpha], [low1, 0, color, alpha], [low1, height1, topColor, 0], [low0, height0, topColor, 0]]
    for (let i of [0, 1, 2, 3, 3, 2, 1, 0]) {
        let at = corners[i], p = at[0], tint = at[2]
        vertices.vertex(matrix, p[0] - camera[0], p[1] + at[1] - camera[1], p[2] - camera[2])
            .color(tint[0], tint[1], tint[2], at[3]).endVertex()
    }
}

// 眼窝与嘴里涌出的传送门边缘式光芒：沿轮廓升起光幕，根部最亮，向上渐隐并缓缓起伏
function avadaClientSkullGlow(vertices, matrix, camera, mark, age, lit, rise) {
    for (let n = 0; n < avadaSkullHoles.length; n++) {
        let outline = avadaSkullHoles[n]
        let base = outline.map(p => mark.at(p[0], p[1], 0.04))
        let middle = [0, 1, 2].map(k => base.reduce((sum, p) => sum + p[k], 0) / base.length)
        for (let i = 0; i < base.length; i++) {
            let a = base[i], b = base[(i + 1) % base.length]
            avadaClientQuad(vertices, matrix, camera, [middle, a, b, middle], [0.5, 0.1, 1], lit * 0.38)
            avadaClientSegment(vertices, matrix, camera, a, b, 0.022, [0.95, 0.82, 1], lit)
            let along = t => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t]
            let wave = k => 0.74 + 0.26 * Math.sin(age * 0.007 + (n * 6 + i) * 1.7 + k * 2.3)
            for (let k = 0; k < 2; k++) {
                // 相邻两列共用边上的高度，光幕才连得起来
                let low0 = along(k / 2), low1 = along((k + 1) / 2)
                let h0 = k === 0 ? wave(0) : wave(1), h1 = k === 0 ? wave(1) : 0.74 + 0.26 * Math.sin(age * 0.007 + (n * 6 + (i + 1) % 6) * 1.7)
                let tall = mark.half * 0.8 * rise, short = mark.half * 0.24 * rise
                avadaClientVeil(vertices, matrix, camera, low0, low1, tall * h0, tall * h1, [0.6, 0.18, 1], lit * 0.55, [0.25, 0.0, 0.6])
                avadaClientVeil(vertices, matrix, camera, low0, low1, short * h0, short * h1, [0.93, 0.75, 1], lit * 0.85, [0.6, 0.2, 1])
            }
        }
    }
}

// 离魂归阵：九颗魂珠拖着长尾沿弧线升起，将散未散时被脚下骷髅的眼和嘴逐个拽回阵中。

// 在若干 [时刻, 数值] 节点之间平滑过渡
function avadaClientKeys(keys, age) {
    if (age <= keys[0][0]) return keys[0][1]
    for (let i = 1; i < keys.length; i++) {
        if (age < keys[i][0]) {
            return keys[i - 1][1] + (keys[i][1] - keys[i - 1][1]) * avadaClientEase(keys[i - 1][0], keys[i][0], age)
        }
    }
    return keys[keys.length - 1][1]
}

// 魂珠第几颗在何时离体、何时开始被拽回
function avadaClientSoulBorn(effect, i) {
    return 330 + i * 45 + effect.seeds[i].delay * 70
}

function avadaClientSoulReel(i) {
    return 1450 + i * 80
}

// 魂珠第二次挣扎时僵住的时刻，以及之后第几颗何时开始坠回阵中
function avadaClientSoulStun() {
    return avadaAgain + 70
}

function avadaClientSoulDrop(i) {
    return avadaClientSoulStun() + 260 + i * 45
}

// 劈中之前：缓缓升起，将散未散时被拽住，下陷与挣回交替
function avadaClientSoulFlight(effect, wide, hole, i, age) {
    let seed = effect.seeds[i], center = effect.to
    let rise = Math.max(0, Math.min(1, (age - avadaClientSoulBorn(effect, i)) / 2300))
    let out = 1 - (1 - rise) * (1 - rise)
    let angle = i * 0.698131 + seed.angle * 0.12 + (age - 330) * (0.0014 + seed.speed * 0.0003)
    let radius = wide * 0.25 + (0.75 + seed.out * 0.75) * out
    let start = center[1] + (seed.height - 0.6) * effect.half
    let y = start + (1.7 + seed.size * 1.5 + effect.half * 0.4) * out
        + Math.sin(angle * 1.3 + seed.height * 6) * 0.26 * rise
    let begin = avadaClientSoulReel(i)
    let swallow = avadaClientKeys([[begin, 0], [begin + 300, 0.2], [begin + 470, 0.12], [begin + 760, 0.38],
        [begin + 930, 0.28], [begin + 1220, 0.56]], age)
    let x = center[0] + Math.cos(angle) * radius, z = center[2] + Math.sin(angle) * radius
    let near = swallow * swallow
    return [x + (hole[0] - x) * swallow, y + (hole[1] - y) * near, z + (hole[2] - z) * swallow]
}

// 第 i 颗魂珠在某一时刻的位置；拖尾就是它在稍早各时刻的位置。
// 被劈中后僵在原处震颤、微微下坠，缓过劲之前就被逐颗吸走
function avadaClientSoulPath(effect, wide, hole, i, age) {
    let stun = avadaClientSoulStun()
    if (age <= stun) return avadaClientSoulFlight(effect, wide, hole, i, age)
    let held = avadaClientSoulFlight(effect, wide, hole, i, stun)
    let shake = 0.17 * (1 - avadaClientEase(stun + 80, stun + 400, age))
    let x = held[0] + Math.sin(age * 0.131 + i * 2.1) * shake
    let y = held[1] + Math.sin(age * 0.173 + i * 4.7) * shake * 0.8 - 0.22 * avadaClientEase(stun, stun + 420, age)
    let z = held[2] + Math.sin(age * 0.149 + i * 3.3) * shake
    let begin = avadaClientSoulDrop(i)
    let swallow = avadaClientEase(begin, begin + 430, age)
    let near = swallow * swallow
    return [x + (hole[0] - x) * swallow, y + (hole[1] - y) * near, z + (hole[2] - z) * swallow]
}

function avadaClientSoulClaim(vertices, matrix, camera, effect, age, wide) {
    if (!effect.seeds) effect.seeds = avadaClientSoulSeeds(9)
    if (age < 330) return
    let mark = avadaClientGroundMark(effect, age)
    let holes = avadaSkullHoles.map(outline => mark.at(outline.reduce((s, p) => s + p[0], 0) / outline.length,
        outline.reduce((s, p) => s + p[1], 0) / outline.length, 0.05))
    for (let i = 0; i < effect.seeds.length; i++) {
        let born = avadaClientSoulBorn(effect, i)
        if (age <= born) continue
        let hole = holes[i % 3]
        // 每颗拖尾长短不同；最后被吸进去时收短
        let drop = avadaClientSoulDrop(i)
        let span = (10 + 15 * ((i * 0.618034) % 1)) * (1 - 0.55 * avadaClientEase(drop, drop + 330, age))
        let path = [], widths = []
        for (let j = 19; j >= 0; j--) {
            path.push(avadaClientSoulPath(effect, wide, hole, i, Math.max(born, age - j * span)))
            widths.push(0.004 + 0.07 * Math.pow(1 - j / 20, 1.4))
        }
        let head = path[path.length - 1], tail = path[0]
        let moved = Math.abs(head[0] - tail[0]) + Math.abs(head[1] - tail[1]) + Math.abs(head[2] - tail[2])
        let gone = Math.abs(head[0] - hole[0]) + Math.abs(head[1] - hole[1]) + Math.abs(head[2] - hole[2]) < 0.03
        if (gone && moved < 0.05) continue
        let appear = avadaClientEase(born, born + 220, age)
        let sides = avadaClientSides(camera, path, path.length)
        avadaClientRibbon(vertices, matrix, camera, path, sides, widths, path.length, 1.5, 0, [0.42, 0.06, 0.95], appear * 0.4)
        avadaClientRibbon(vertices, matrix, camera, path, sides, widths, path.length, 0.72, 0.04, [0.72, 0.34, 1], appear * 0.75)
        avadaClientRibbon(vertices, matrix, camera, path, sides, widths, path.length, 0.24, 0.08, [1, 0.93, 1], appear * 0.9)
        if (!gone) {
            // 刚被劈中时魂珠炸亮，身周缠着细电丝
            let struck = age >= avadaClientSoulStun() ? 1 - avadaClientEase(avadaClientSoulStun(), avadaClientSoulStun() + 420, age) : 0
            avadaClientDisc(vertices, matrix, camera, head, 0.2 * (1 + 1.1 * struck), [0.5, 0.1, 1], appear * 0.4)
            avadaClientDisc(vertices, matrix, camera, head, 0.095 * (1 + 0.7 * struck), [0.84, 0.56, 1], appear * 0.85)
            avadaClientDisc(vertices, matrix, camera, head, 0.045 * (1 + 0.5 * struck), [1, 0.97, 1], appear)
            if (struck > 0.05) {
                for (let n = 0; n < 2; n++) {
                    let spot = () => [head[0] + (Math.random() - 0.5) * 0.5, head[1] + (Math.random() - 0.5) * 0.5,
                        head[2] + (Math.random() - 0.5) * 0.5]
                    let a = spot(), b = spot()
                    avadaClientSegment(vertices, matrix, camera, a, head, 0.012, [0.95, 0.82, 1], struck)
                    avadaClientSegment(vertices, matrix, camera, head, b, 0.012, [0.95, 0.82, 1], struck)
                }
            }
        }
    }
    let lit = avadaClientEase(1520, 1720, age) * (1 - avadaClientEase(3300, 3560, age))
    if (lit > 0) {
        // 每次下拽时光幕跟着窜高
        let tug = avadaClientKeys([[1550, 0], [1850, 0.4], [2020, 0.1], [2220, 0.5], [2420, 0.15], [2750, 0.65], [3100, 0.45],
            [3400, 0]], age)
        let rise = avadaClientEase(1540, 1800, age) * (1 + tug) * (1 - 0.7 * avadaClientEase(3270, 3560, age))
        avadaClientSkullGlow(vertices, matrix, camera, mark, age, lit, rise)
    }
    if (age >= 3240 && age < 3600) {
        let t = (age - 3240) / 360
        avadaClientDisc(vertices, matrix, camera, [effect.to[0], effect.to[1] - effect.half + 0.2, effect.to[2]], 0.3 + t * 1.4,
            [0.8, 0.45, 1], (1 - t) * (1 - t) * 0.85)
    }
}

function avadaClientImpact(vertices, matrix, camera, effect, age) {
    if (age < 250) return
    let center = effect.to
    let wide = Math.max(0.35, effect.width * 0.65)
    // 一瞬强光：90 毫秒内收完
    if (age < 340) {
        let t = (age - 250) / 90
        let size = (0.9 + effect.half) * (1 + 0.8 * t)
        let fade = (1 - t) * (1 - t)
        avadaClientDisc(vertices, matrix, camera, center, size * 1.7, [0.45, 0.05, 0.95], fade * 0.45)
        avadaClientDisc(vertices, matrix, camera, center, size, [0.75, 0.4, 1], fade * 0.8)
        avadaClientDisc(vertices, matrix, camera, center, size * 0.5, [1, 0.96, 1], fade)
    }
    // 余电：贴着身体的短电弧，每 45 毫秒换一处
    if (age < 680) {
        let fade = 1 - avadaClientEase(480, 680, age)
        let body = () => {
            let angle = Math.random() * 6.2831853
            return [center[0] + Math.cos(angle) * wide, center[1] + (Math.random() * 2 - 1) * effect.half,
                center[2] + Math.sin(angle) * wide]
        }
        let beat = Math.floor(age / 45)
        if (effect.arcBeat !== beat) {
            effect.arcBeat = beat
            effect.arcs = []
            for (let i = 0; i < 4; i++) effect.arcs.push(avadaClientJagged(body(), body(), 3, 0.3))
        }
        for (let path of effect.arcs) {
            for (let i = 1; i < path.length; i++) {
                avadaClientSegment(vertices, matrix, camera, path[i - 1], path[i], 0.045, [0.6, 0.15, 1], fade * 0.6)
                avadaClientSegment(vertices, matrix, camera, path[i - 1], path[i], 0.014, [1, 0.93, 1], fade)
            }
        }
    }
    avadaClientSoulClaim(vertices, matrix, camera, effect, age, wide)
}

// 法阵贴图：加色混合只看颜色，明暗靠颜色系数。corners 依次为左上、左下、右下、右上
function avadaClientMarkQuad(vertices, matrix, camera, corners, bright) {
    let k = Math.min(0.999, bright)
    let uv = [[0, 0], [0, 1], [1, 1], [1, 0]]
    for (let i of [0, 1, 2, 3, 3, 2, 1, 0]) {
        let at = corners[i]
        vertices.vertex(matrix, at[0] - camera[0], at[1] - camera[1], at[2] - camera[2])
            .color(k, k, k, 0.999).uv(uv[i][0], uv[i][1])
            .overlayCoords(655360).uv2(15728880).normal(0, 1, 0).endVertex()
    }
}

function avadaClientMarks(vertices, matrix, camera, effect, age) {
    // 烙印：天雷劈到时在脚下猛地扩开，随后慢慢暗下去
    if (age < 250) return
    let mark = avadaClientGroundMark(effect, age)
    if (mark.half <= 0.01) return
    let bright = age < 520 ? 1 - 0.28 * avadaClientEase(340, 520, age) : 0.72
    bright += 0.28 * avadaClientEase(1520, 1760, age)
    bright *= 1 - avadaClientEase(3480, 3760, age)
    avadaClientMarkQuad(vertices, matrix, camera, [mark.at(-1, 1), mark.at(-1, -1), mark.at(1, -1), mark.at(1, 1)], bright)
}

function avadaClientRender(event) {
    if (!event.getStage().equals($AvadaClientStage.AFTER_PARTICLES)) return
    if (avadaClientEffects.length === 0 && violetBolts.length === 0 && paralysisArcs.length === 0) return
    let now = Date.now()
    avadaClientEffects = avadaClientEffects.filter(effect => now - effect.started < 3850)
    violetBolts = violetBolts.filter(bolt => now - bolt.started < bolt.duration)
    paralysisArcs = paralysisArcs.filter(arc => now - arc.started < arc.duration)
    let mc = $AvadaClientMinecraft.getInstance()
    if (!mc.level || (avadaClientEffects.length === 0 && violetBolts.length === 0 && paralysisArcs.length === 0)) return
    let dimension = String(mc.level.dimension)
    let cameraPosition = event.getCamera().getPosition()
    let camera = [cameraPosition.x(), cameraPosition.y(), cameraPosition.z()]
    let matrix = event.getPoseStack().last().pose()
    let renderType = $AvadaClientRenderType.lightning()
    let buffers = mc.renderBuffers().bufferSource()
    let vertices = buffers.getBuffer(renderType)
    for (let effect of avadaClientEffects) {
        if (effect.dim !== dimension) continue
        let age = now - effect.started
        avadaClientStorm(vertices, matrix, camera, effect, age)
        avadaClientImpact(vertices, matrix, camera, effect, age)
    }
    for (let bolt of violetBolts) {
        if (bolt.dim !== dimension) continue
        let age = now - bolt.started
        violetBolt(vertices, matrix, camera, bolt.from, bolt.to, bolt.seed, age, bolt.duration - age)
    }
    for (let arc of paralysisArcs) {
        if (arc.dim === dimension) paralysisArc(vertices, matrix, camera, arc, now - arc.started)
    }
    buffers.endBatch(renderType)
    if (avadaClientEffects.length === 0) return
    let markType = $AvadaClientRenderType.eyes(avadaMarkTexture)
    let marks = buffers.getBuffer(markType)
    for (let effect of avadaClientEffects) {
        if (effect.dim === dimension) avadaClientMarks(marks, matrix, camera, effect, now - effect.started)
    }
    buffers.endBatch(markType)
}

if (global.avadaClientListener) $AvadaClientForge.EVENT_BUS.unregister(global.avadaClientListener)
// 通过接口参数转换进入 Rhino 的同步调用，避免 JavaAdapter 与重载争用上下文。
let avadaClientListener = $AvadaClientFailable.asConsumer(avadaClientRender)
global.avadaClientListener = avadaClientListener
$AvadaClientForge.EVENT_BUS.addListener(
    $AvadaClientPriority.NORMAL, false, $AvadaClientRenderEvent, avadaClientListener
)

let $AvadaPoseHandEvent = Java.loadClass('net.minecraftforge.client.event.RenderHandEvent')
let $AvadaPosePreEvent = Java.loadClass('net.minecraftforge.client.event.RenderPlayerEvent$Pre')
let $AvadaPosePostEvent = Java.loadClass('net.minecraftforge.client.event.RenderPlayerEvent$Post')
let $AvadaPoseArm = Java.loadClass('net.minecraft.world.entity.HumanoidArm')
let $AvadaPoseHand = Java.loadClass('net.minecraft.world.InteractionHand')
let $AvadaPoseArmPose = Java.loadClass('net.minecraft.client.model.HumanoidModel$ArmPose')
let $AvadaPoseDisplay = Java.loadClass('net.minecraft.world.item.ItemDisplayContext')
let $AvadaPoseStack = Java.loadClass('com.mojang.blaze3d.vertex.PoseStack')
let $AvadaPoseAxis = Java.loadClass('com.mojang.math.Axis')
let $AvadaPoseVector = Java.loadClass('org.joml.Vector3f')

function avadaPoseEffect(player) {
    if (!player || String(player.mainHandItem.id) !== 'hexcasting:staff/quenched') return null
    return global.avadaClientEffectFor(player)
}

function avadaPoseTip(mc, player, item, display, left, pose) {
    pose.pushPose()
    try {
        let model = mc.getItemRenderer().getModel(item, mc.level, player, 0)
        model.getTransforms().getTransform(display).apply(left, pose)
        let tip = new $AvadaPoseVector(0.4375, 0.4375, 0)
        pose.last().pose().transformPosition(tip)
        return tip
    } finally { pose.popPose() }
}

function avadaPoseHand(event) {
    let mc = $AvadaClientMinecraft.getInstance()
    let effect = avadaPoseEffect(mc.player)
    if (!effect || !event.getHand().equals($AvadaPoseHand.MAIN_HAND)) return
    let age = Date.now() - effect.started
    let strength = Math.max(0, Math.min(1, age / 120, (900 - age) / 130))
    let left = mc.player.getMainArm().equals($AvadaPoseArm.LEFT)
    let sign = left ? -1 : 1
    let display = left ? $AvadaPoseDisplay.FIRST_PERSON_LEFT_HAND : $AvadaPoseDisplay.FIRST_PERSON_RIGHT_HAND
    let pose = event.getPoseStack()
    pose.pushPose()
    try {
        pose.translate(sign * 0.56, -0.52 + 0.34 * strength, -0.72 - 0.08 * strength)
        pose.mulPose($AvadaPoseAxis.XP.rotationDegrees(-35 * strength))
        let item = event.getItemStack()
        let tip = avadaPoseTip(mc, mc.player, item, display, left, pose)
        let camera = mc.gameRenderer.getMainCamera()
        tip.rotate(camera.rotation())
        let position = camera.getPosition()
        effect.tip = [position.x() + tip.x(), position.y() + tip.y(), position.z() + tip.z()]
        mc.gameRenderer.itemInHandRenderer.renderItem(mc.player, item, display, left,
            pose, event.getMultiBufferSource(), event.getPackedLight())
        event.setCanceled(true)
    } finally { pose.popPose() }
}

function avadaPosePre(event) {
    let player = event.getEntity()
    let effect = avadaPoseEffect(player)
    if (!effect) return
    let model = event.getRenderer().getModel()
    effect.armPoses = [model.rightArmPose, model.leftArmPose]
    if (player.getMainArm().equals($AvadaPoseArm.RIGHT)) model.rightArmPose = $AvadaPoseArmPose.BLOCK
    else model.leftArmPose = $AvadaPoseArmPose.BLOCK
}

function avadaPosePost(event) {
    let player = event.getEntity()
    let effect = avadaPoseEffect(player)
    if (!effect || !effect.armPoses) return
    let mc = $AvadaClientMinecraft.getInstance()
    let model = event.getRenderer().getModel()
    try {
        let left = player.getMainArm().equals($AvadaPoseArm.LEFT)
        let arm = left ? $AvadaPoseArm.LEFT : $AvadaPoseArm.RIGHT
        let display = left ? $AvadaPoseDisplay.THIRD_PERSON_LEFT_HAND : $AvadaPoseDisplay.THIRD_PERSON_RIGHT_HAND
        let pose = new $AvadaPoseStack()
        let yaw = player.yBodyRotO + (((player.yBodyRot - player.yBodyRotO + 540) % 360) - 180) * event.getPartialTick()
        pose.translate(player.x, player.y - (player.isCrouching() ? 0.125 : 0), player.z)
        pose.mulPose($AvadaPoseAxis.YP.rotationDegrees(180 - yaw))
        pose.scale(-0.9375, -0.9375, 0.9375)
        pose.translate(0, -1.501, 0)
        model.translateToHand(arm, pose)
        pose.mulPose($AvadaPoseAxis.XP.rotationDegrees(-90))
        pose.mulPose($AvadaPoseAxis.YP.rotationDegrees(180))
        pose.translate((left ? -1 : 1) / 16, 0.125, -0.625)
        let tip = avadaPoseTip(mc, player, player.mainHandItem, display, left, pose)
        effect.tip = [tip.x(), tip.y(), tip.z()]
    } finally {
        model.rightArmPose = effect.armPoses[0]
        model.leftArmPose = effect.armPoses[1]
        effect.armPoses = null
    }
}

if (global.avadaPoseListeners) {
    for (let listener of global.avadaPoseListeners) $AvadaClientForge.EVENT_BUS.unregister(listener)
}
global.avadaPoseListeners = []
for (let entry of [[$AvadaPoseHandEvent, avadaPoseHand], [$AvadaPosePreEvent, avadaPosePre], [$AvadaPosePostEvent, avadaPosePost]]) {
    let listener = $AvadaClientFailable.asConsumer(entry[1])
    global.avadaPoseListeners.push(listener)
    $AvadaClientForge.EVENT_BUS.addListener($AvadaClientPriority.NORMAL, false, entry[0], listener)
}

// 译名之纯化、译号之纯化
let $DisplayNameMinecraft = Java.loadClass('net.minecraft.client.Minecraft')
let $DisplayNameLanguage = Java.loadClass('net.minecraft.locale.Language')
let $DisplayNameTranslations = Java.loadClass('net.minecraft.network.chat.contents.TranslatableContents')
let $DisplayNameForge = Java.loadClass('net.minecraftforge.registries.ForgeRegistries')
let $DisplayNameRegistries = Java.loadClass('net.minecraft.core.registries.Registries')
let $DisplayNameTag = Java.loadClass('net.minecraft.nbt.CompoundTag')

let displayNameLanguage = null
let displayNameConnection = null

function displayNameCollect(player, language) {
    let names = new Map()
    let add = (rawId, component) => {
        let id = String(rawId)
        if (names.has(id)) return
        let contents = component.getContents()
        if (contents instanceof $DisplayNameTranslations && !language.has(contents.getKey())) return
        let name = String(component.getString())
        if (name) names.set(id, name)
    }
    let addRegistry = (registry, displayName) => {
        for (let rawId of registry.getKeys()) {
            if (!names.has(String(rawId))) add(rawId, displayName(registry.getValue(rawId)))
        }
    }

    // 同一个 ID 可能在多个注册表出现，按这里的顺序取第一个已有译名。
    addRegistry($DisplayNameForge.ITEMS, item => item.getDefaultInstance().getHoverName())
    addRegistry($DisplayNameForge.BLOCKS, block => block.getName())
    addRegistry($DisplayNameForge.ENTITY_TYPES, type => type.getDescription())
    addRegistry($DisplayNameForge.MOB_EFFECTS, effect => effect.getDisplayName())
    addRegistry($DisplayNameForge.ENCHANTMENTS, enchantment => Component.translatable(enchantment.getDescriptionId()))
    let biomes = player.level.registryAccess().registryOrThrow($DisplayNameRegistries.BIOME)
    for (let id of biomes.keySet()) add(id, Component.translatable(id.toLanguageKey('biome')))
    // 客户端脚本加载时 Hex Casting 仍在注册，进世界后才能读取图案注册表。
    let actions = Java.loadClass('at.petrak.hexcasting.common.lib.hex.HexActions').REGISTRY
    for (let id of actions.keySet()) {
        add(id, Component.translatable('hexcasting.action.' + String(id)))
    }
    return names
}

function displayNameSend(player, languageCode, names) {
    let chunks = []
    let entries = new $DisplayNameTag()
    let size = 0
    // NBT 每个 UTF-16 单元最多占三个字节，字段开销一起计入 8,000 单元预算。
    names.forEach((name, id) => {
        let cost = id.length + name.length + 8
        if (cost > 8000) return
        if (size + cost > 8000) {
            chunks.push(entries)
            entries = new $DisplayNameTag()
            size = 0
        }
        entries.putString(id, name)
        size += cost
    })
    chunks.push(entries)
    for (let index = 0; index < chunks.length; index++) {
        let packet = new $DisplayNameTag()
        packet.putString('language', languageCode)
        packet.putInt('index', index)
        packet.putInt('count', chunks.length)
        packet.put('names', chunks[index])
        player.sendData('homo:display_names', packet)
    }
}

ClientEvents.tick(event => {
    let player = event.player
    let minecraft = $DisplayNameMinecraft.getInstance()
    let connection = minecraft.getConnection()
    if (!player || !connection) return
    let language = $DisplayNameLanguage.getInstance()
    if (connection.equals(displayNameConnection) && language.equals(displayNameLanguage)) return
    let languageCode = minecraft.getLanguageManager().getSelected()
    displayNameSend(player, languageCode, displayNameCollect(player, language))
    displayNameLanguage = language
    displayNameConnection = connection
})

// 界面法术
let $CanvasScreen = Java.loadClass('net.minecraft.client.gui.screens.Screen')
let $CanvasEditBox = Java.loadClass('net.minecraft.client.gui.components.EditBox')
let $CanvasClientCompound = Java.loadClass('net.minecraft.nbt.CompoundTag')
let $CanvasClientList = Java.loadClass('net.minecraft.nbt.ListTag')
let $CanvasIotaType = Java.loadClass('at.petrak.hexcasting.api.casting.iota.IotaType')
let $CanvasPattern = Java.loadClass('at.petrak.hexcasting.api.casting.math.HexPattern')
let $CanvasVec2 = Java.loadClass('net.minecraft.world.phys.Vec2')
let $CanvasVec3 = Java.loadClass('net.minecraft.world.phys.Vec3')
let $CanvasArrayList = Java.loadClass('java.util.ArrayList')
let $CanvasRenderLib = Java.loadClass('at.petrak.hexcasting.client.render.RenderLib')
let $CanvasDrawHelper = Java.loadClass('at.petrak.hexcasting.client.render.VCDrawHelper')
let $CanvasBasicHelper = Java.loadClass('at.petrak.hexcasting.client.render.VCDrawHelper$Basic')
// 按序号取 QUADS，避开枚举字段名的运行时映射。
let $CanvasQuads = Java.loadClass('com.mojang.blaze3d.vertex.VertexFormat$Mode').values()[7]
let $CanvasPigment = Java.loadClass('at.petrak.hexcasting.api.pigment.FrozenPigment')
let $CanvasHexXplat = Java.loadClass('at.petrak.hexcasting.xplat.IXplatAbstractions')
let afCanvasClient = null
let afCanvasClosing = null
let afCanvasHelper = null
let afCanvasProviders = new Map()
// 从未用过绘彩时的配色：法杖界面原本的蓝粉色。
let afCanvasPlain = {
    idle: [0xA7A7A7, 0xA7A7A7], faint: [0x77737F, 0x77737F],
    draw: [0x64C8FF, 0xFECBE6], done: [0x7385DE, 0xFECBE6], dot: 0xB9C4C8, hot: 0x9FE6D8, guide: 0x7FFFE0, head: 0xFFE9F6
}
let afCanvasUnlitPattern = [0xD8D8D8, 0xD8D8D8]
let afCanvasBad = [0xDE6262, 0xFFC7A0]
let afCanvasTextColor = 0xFFF4EEF2 | 0
let afCanvasEdgeColor = 0x0E0B14
// 正六边形（尖顶）六个顶点相对中心的位置，以外接圆半径为单位。
let afCanvasHexCorners = [[0, 1], [0.866, 0.5], [0.866, -0.5], [0, -1], [-0.866, -0.5], [-0.866, 0.5]]
let afCanvasCell = 13
let afCanvasTextSteps = [0.5, 2 / 3, 5 / 6, 1, 1.5, 2, 3, 4, 6, 8]

global.afCanvasIsOpen = () => afCanvasClient !== null && afCanvasClient.blocking

function afCanvasReadBounds(tag) {
    return { x0: tag.getDouble('x0'), y0: tag.getDouble('y0'), x1: tag.getDouble('x1'), y1: tag.getDouble('y1') }
}

function afCanvasClientRect(reference, bounds) {
    let width = reference.right - reference.left
    let height = reference.bottom - reference.top
    return {
        left: Math.round(reference.left + bounds.x0 * width / 162),
        right: Math.round(reference.left + bounds.x1 * width / 162),
        top: Math.round(reference.top + bounds.y0 * height / 162),
        bottom: Math.round(reference.top + bounds.y1 * height / 162)
    }
}

function afCanvasClientLayout(canvas) {
    let window = $AvadaClientMinecraft.getInstance().getWindow()
    let screen = { left: 0, top: 0, right: window.getGuiScaledWidth(), bottom: window.getGuiScaledHeight() }
    let content = afCanvasClientRect(screen, canvas.bounds)
    if (canvas.appearance !== null) return { screen: screen, content: content, close: null }
    let frame = {
        left: Math.max(0, content.left - 10), right: Math.min(screen.right, content.right + 10),
        top: Math.max(0, content.top - 16), bottom: Math.min(screen.bottom, content.bottom + 8)
    }
    let x = Math.max(7, Math.min(screen.right - 7, frame.right - 13))
    let y = Math.max(10, Math.min(screen.bottom - 10, frame.top + 14))
    return {
        screen: screen, content: content, frame: frame,
        close: canvas.blocking ? { left: x - 6, top: y - 9, right: x + 6, bottom: y + 9 } : null
    }
}

function afCanvasEditor(control, rect, font) {
    let width = Math.max(1, rect.right - rect.left - 6)
    let x = rect.left + 3
    let y = Math.floor((rect.top + rect.bottom - 9) / 2)
    if (!control.box) {
        control.box = new $CanvasEditBox(font, x, y, width, 9, Text.of(''))
        control.box.setBordered(false)
        // EditBox 的 frame、displayPos 和 highlightPos 分别控制光标闪烁、滚动和选区。
        control.blinkField = global.getDeclaredField(control.box, 'f_94095_')
        control.scrollField = global.getDeclaredField(control.box, 'f_94100_')
        control.selectionField = global.getDeclaredField(control.box, 'f_94102_')
        control.box.setMaxLength(256)
        control.box.setValue(control.text)
    }
    control.box.setX(x)
    control.box.setY(y)
    control.box.setWidth(width)
    return control.box
}

function afCanvasClientPattern(pattern) {
    let points = []
    let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity
    pattern.positions().forEach(point => {
        let row = point.getR()
        let x = point.getQ() + row / 2
        let y = row * Math.sqrt(3) / 2
        points.push([x, y])
        x0 = Math.min(x0, x)
        y0 = Math.min(y0, y)
        x1 = Math.max(x1, x)
        y1 = Math.max(y1, y)
    })
    return { points: points, x0: x0, y0: y0, x1: x1, y1: y1 }
}

function afCanvasClientContent(tag) {
    let type = String(tag.getString('hexcasting:type'))
    if (type === 'hexcasting:pattern') {
        return afCanvasClientPattern($CanvasPattern.fromNBT(tag.getCompound('hexcasting:data')))
    }
    let text = type === 'moreiotas:string'
        ? String(tag.getString('hexcasting:data')) : String($CanvasIotaType.getDisplay(tag).getString())
    return { lines: text.split(/\r?\n/) }
}

function afCanvasFlatText(graphics, font, text, x, y, color) {
    // Forge 的字符串和组件重载对 Rhino 的字符串与数字参数有歧义。
    graphics['drawString(net.minecraft.client.gui.Font,java.lang.String,float,float,int,boolean)'](
        font, text, x, y, color, false)
}

// 背景太透时给文字垫一圈细深边。
function afCanvasInkText(graphics, font, text, x, y, outline, scale) {
    if (outline) {
        let d = 0.6 / scale
        let edge = 0xD00E0B14 | 0
        afCanvasFlatText(graphics, font, text, x - d, y, edge)
        afCanvasFlatText(graphics, font, text, x + d, y, edge)
        afCanvasFlatText(graphics, font, text, x, y - d, edge)
        afCanvasFlatText(graphics, font, text, x, y + d, edge)
    }
    afCanvasFlatText(graphics, font, text, x, y, afCanvasTextColor)
}

// 文字只按几档比例缩放。
function afCanvasSnapScale(scale) {
    let result = scale
    for (let i = 0; i < afCanvasTextSteps.length; i++) {
        if (afCanvasTextSteps[i] <= scale + 0.01) result = afCanvasTextSteps[i]
    }
    return result
}

function afCanvasDrawText(graphics, font, content, x, y, width, height, outline, hoverSeconds) {
    let lines = content.lines
    let naturalHeight = lines.length * 10 - 1
    let baseScale = afCanvasSnapScale(Math.min(height / naturalHeight, height / 10))
    let minScale = afCanvasSnapScale(baseScale * 0.6)
    let pose = graphics.pose()
    let ellipsis = '…'
    lines.forEach((line, index) => {
        let naturalWidth = font.width(line)
        let scale = Math.max(minScale, afCanvasSnapScale(Math.min(baseScale, width / Math.max(1, naturalWidth))))
        let lineX = x - naturalWidth * scale / 2
        let overflow = naturalWidth * minScale - width
        if (overflow > 0) {
            if (hoverSeconds !== null) {
                let scrollTime = overflow / 20
                let distance = Math.min(overflow, (hoverSeconds % (scrollTime + 0.75)) * 20)
                lineX = x - width / 2 - distance
            } else {
                let available = Math.max(0, Math.floor(width / scale) - font.width(ellipsis))
                line = String(font.plainSubstrByWidth(line, available)) + ellipsis
                lineX = x - font.width(line) * scale / 2
            }
        }
        pose.pushPose()
        let lineY = y - naturalHeight * baseScale / 2 + (index * 10 + 4.5) * baseScale - 4.5 * scale
        pose.translate(lineX, lineY, 0)
        pose.scale(scale, scale, 1)
        afCanvasInkText(graphics, font, line, 0, 0, outline, scale)
        pose.popPose()
    })
}

function afCanvasArgb(rgb, alpha) {
    return (Math.round(alpha) << 24) | rgb
}

function afCanvasMix(from, to, t) {
    let r = from >> 16 & 255, g = from >> 8 & 255, b = from & 255
    return (Math.round(r + ((to >> 16 & 255) - r) * t) << 16) |
        (Math.round(g + ((to >> 8 & 255) - g) * t) << 8) | Math.round(b + ((to & 255) - b) * t)
}

// 暗色绘彩的笔画向白色提亮，在暗底上看得见。
function afCanvasBright(color) {
    for (let i = 0; i < 16; i++) {
        if (0.2126 * (color >> 16 & 255) + 0.7152 * (color >> 8 & 255) + 0.0722 * (color & 255) >= 120) break
        color = afCanvasMix(color, 0xFFFFFF, 0.12)
    }
    return color
}

// 返回 null 表示玩家从未用过绘彩（空无绘彩加全零 UUID）。
function afCanvasProvider(number) {
    if (number === 0) {
        let pigment = $CanvasHexXplat.INSTANCE.getPigment(Client.player)
        let id = String(pigment.item().id)
        let owner = String(pigment.owner())
        if (id === 'hexcasting:default_colorizer' && owner === '00000000-0000-0000-0000-000000000000') return null
        let key = id + owner
        if (!afCanvasProviders.has(key)) afCanvasProviders.set(key, pigment.getColorProvider())
        return afCanvasProviders.get(key)
    }
    let key = number + String(Client.player.uuid)
    if (!afCanvasProviders.has(key)) {
        let pigment = new $CanvasPigment(Item.of('hexcasting:' + global.afCanvasPigmentItems[number - 1]), Client.player.uuid)
        afCanvasProviders.set(key, pigment.getColorProvider())
    }
    return afCanvasProviders.get(key)
}

function afCanvasSample(provider, x, y) {
    // 时间取游戏刻；每 1000000 毫秒恰为整数个流动周期，取模不跳色。
    return provider.getColor(Date.now() % 1000000 / 50, new $CanvasVec3(x * 0.8 / 23, y / 23, 0)) & 0xFFFFFF
}

function afCanvasPalette(number, x, y) {
    let provider = afCanvasProvider(number)
    if (provider === null) return afCanvasPlain
    let a = afCanvasBright(afCanvasSample(provider, x, y))
    let b = afCanvasBright(afCanvasSample(provider, x + 63, y))
    let dim = afCanvasMix(a, 0x96929C, 0.72)
    return {
        idle: [afCanvasMix(dim, 0xFFFFFF, 0.18), afCanvasMix(dim, 0xFFFFFF, 0.18)], faint: [dim, dim],
        draw: [a, b], done: [b, a], dot: afCanvasMix(a, 0xBEBEC4, 0.7), hot: a, guide: a,
        head: afCanvasMix(b, 0xFFFFFF, 0.6)
    }
}

// 同一批里的填色和圆点合并提交。
function afCanvasBatch(graphics, quads) {
    if (!quads.length) return
    let matrix = graphics.pose().last().pose()
    let vc = afCanvasHelper.vcSetupAndSupply($CanvasQuads)
    quads.forEach(quad => {
        let points = quad.points, color = quad.color
        afCanvasHelper.vertex(vc, color, points[0], matrix)
        afCanvasHelper.vertex(vc, color, points[1], matrix)
        afCanvasHelper.vertex(vc, color, points[2], matrix)
        afCanvasHelper.vertex(vc, color, points[3], matrix)
    })
    afCanvasHelper.vcEndDrawer(vc)
}

function afCanvasHexPoints(x, y, radius) {
    return afCanvasHexCorners.map(corner => new $CanvasVec2(x + corner[0] * radius, y + corner[1] * radius))
}

// 六个顶点的凸多边形拆成两个四边形。
function afCanvasPushHexagon(quads, p, color) {
    quads.push({ points: [p[0], p[1], p[2], p[3]], color: color })
    quads.push({ points: [p[0], p[3], p[4], p[5]], color: color })
}

function afCanvasSpot(quads, x, y, radius, rgb, alpha) {
    afCanvasPushHexagon(quads, afCanvasHexPoints(x, y, radius), afCanvasArgb(rgb, alpha))
}

// 逐段抖动，使长短不同的边幅度一致。
function afCanvasZappy(points, amplitude, seed) {
    let list = new $CanvasArrayList()
    list.add(new $CanvasVec2(points[0][0], points[0][1]))
    for (let i = 1; i < points.length; i++) {
        let from = points[i - 1], to = points[i]
        let dx = to[0] - from[0], dy = to[1] - from[1]
        let length = Math.sqrt(dx * dx + dy * dy)
        if (length < 0.5) continue
        let end = new $CanvasVec2(to[0], to[1])
        if (amplitude <= 0) {
            list.add(end)
            continue
        }
        let hops = Math.max(1, Math.round(length / 5))
        let segment = new $CanvasArrayList()
        segment.add(new $CanvasVec2(from[0], from[1]))
        segment.add(end)
        let zappy = $CanvasRenderLib.makeZappy(segment, null, hops, amplitude * hops / length, 0.1, 0.2, 0, 1, seed + i)
        for (let j = 1; j < zappy.size(); j++) list.add(zappy.get(j))
    }
    return list
}

// 咒法学的 drawLineSeq 平时用尾色盖掉头色，按住 Ctrl 或改配置才渐变，所以每次只传一种颜色。
function afCanvasLine(matrix, list, width, color) {
    $CanvasRenderLib['drawLineSeq(org.joml.Matrix4f,java.util.List,float,float,int,int)'](matrix, list, width, 0, color, color)
}

// 把点列切成几段逐段给插值色，段间共用端点。
function afCanvasSteps(list, colors) {
    let last = list.size() - 1
    let count = colors[0] === colors[1] ? 1 : Math.min(8, last)
    if (count < 2) return [{ points: list, color: colors[0] }]
    let steps = []
    for (let i = 0; i < count; i++) {
        steps.push({
            points: list.subList(Math.round(i * last / count), Math.round((i + 1) * last / count) + 1),
            color: afCanvasMix(colors[0], colors[1], i / (count - 1))
        })
    }
    return steps
}

// style: width、alpha、amp，可选 glow、core、outline。
function afCanvasStroke(graphics, points, colors, style, seed) {
    let matrix = graphics.pose().last().pose()
    let list = afCanvasZappy(points, style.amp, seed)
    if (list.size() < 2) return
    let width = style.width
    if (style.outline) afCanvasLine(matrix, list, width + 1.1, afCanvasArgb(afCanvasEdgeColor, 200))
    if (style.glow) afCanvasLine(matrix, list, width * 2.6, afCanvasArgb(afCanvasMix(colors[0], colors[1], 0.5), 45))
    let steps = afCanvasSteps(list, colors)
    // 分段处的圆头互相重叠，渐变线用不透明色才没有接缝。
    let alpha = style.outline || steps.length > 1 ? 255 : style.alpha
    steps.forEach(step => afCanvasLine(matrix, step.points, width, afCanvasArgb(step.color, alpha)))
    if (style.core) {
        steps.forEach(step => afCanvasLine(matrix, step.points, width * 0.4,
            afCanvasArgb(afCanvasMix(step.color, 0xFFFFFF, 0.5), 255)))
    }
}

function afCanvasNodes(quads, points, color, width, outline) {
    let light = afCanvasMix(color, 0xFFFFFF, 0.5)
    points.forEach(point => {
        if (outline) afCanvasSpot(quads, point[0], point[1], width * 0.8 + 0.6, afCanvasEdgeColor, 200)
        afCanvasSpot(quads, point[0], point[1], width * 0.8, light, 255)
    })
}

function afCanvasDrawPattern(graphics, quads, drawing, x, y, width, height, colors, amp, outline, seed) {
    let scale = Math.min(width / Math.max(1, drawing.x1 - drawing.x0), height / Math.max(1, drawing.y1 - drawing.y0))
    let startX = x - (drawing.x0 + drawing.x1) * scale / 2
    let startY = y - (drawing.y0 + drawing.y1) * scale / 2
    let points = drawing.points.map(point => [startX + point[0] * scale, startY + point[1] * scale])
    afCanvasStroke(graphics, points, colors, { width: 2, alpha: 225, amp: amp, core: true, outline: outline }, seed)
    afCanvasNodes(quads, points, colors[1], 2, outline)
}

// 一块由六边形格铺成的底：box 内满铺，向外 spread 个单位渐浅。
function afCanvasCells(screen, box, spread) {
    let cells = []
    let pitch = afCanvasCell, rowHeight = pitch * 0.866, radius = pitch / 1.732
    let originX = screen.right / 2, originY = screen.bottom / 2
    let reach = spread * 1.25 + 9
    let firstRow = Math.ceil((Math.max(-pitch, box.top - reach) - originY) / rowHeight)
    let lastRow = Math.floor((Math.min(screen.bottom + pitch, box.bottom + reach) - originY) / rowHeight)
    for (let j = firstRow; j <= lastRow; j++) {
        let y = originY + j * rowHeight
        let first = Math.ceil((Math.max(-pitch, box.left - reach) - originX) / pitch - j / 2)
        let last = Math.floor((Math.min(screen.right + pitch, box.right + reach) - originX) / pitch - j / 2)
        for (let i = first; i <= last; i++) {
            let x = originX + (i + j / 2) * pitch
            let dx = Math.max(box.left - x, x - box.right, 0), dy = Math.max(box.top - y, y - box.bottom, 0)
            let hash = Math.sin(i * 12.9898 + j * 78.233) * 43758.5453
            hash -= Math.floor(hash)
            let p = afCanvasHexPoints(x, y, radius)
            cells.push({
                x: x, y: y, distance: Math.sqrt(dx * dx + dy * dy), hash: hash,
                first: { points: [p[0], p[1], p[2], p[3]], color: 0 },
                second: { points: [p[0], p[3], p[4], p[5]], color: 0 },
                rgb: 0, level: 0
            })
        }
    }
    return cells
}

function afCanvasRefreshCells(layer, now) {
    let provider = afCanvasProvider(layer.pigment)
    let t = now / 1000
    let spread = layer.spread
    layer.cells.forEach(cell => {
        let o = cell.distance
        if (o > 2) {
            // 岸线随缓慢起伏的噪声进退。
            o += (Math.sin(cell.x * 0.047 + t * 0.8) + Math.sin(cell.y * 0.061 - t * 0.6) +
                Math.sin((cell.x + cell.y) * 0.031 + t * 0.5) + Math.sin((cell.x - cell.y) * 0.083 - t * 0.7)) *
                spread / 8 + cell.hash * 3 - 1.5
        }
        cell.level = o < spread * 0.3 ? 1 : o < spread * 0.62 ? 0.74 : o < spread * 0.95 ? 0.44 : o < spread * 1.25 ? 0.18 : 0
        if (!cell.level) return
        cell.rgb = provider === null ? afCanvasEdgeColor :
            afCanvasMix(0x0D0A12, afCanvasSample(provider, cell.x, cell.y), 0.17 + cell.hash * 0.024 - 0.012)
    })
    layer.refreshAt = now + 100
}

function afCanvasBackLayers(canvas, layout) {
    let key = [layout.screen.right, layout.screen.bottom].join()
    if (canvas.layersKey === key) return canvas.layers
    canvas.layersKey = key
    if (canvas.appearance === null) {
        let frame = layout.frame
        let box = { left: frame.left + 6, top: frame.top + 6, right: frame.right - 6, bottom: frame.bottom - 6 }
        canvas.layers = [{ box: box, pigment: 0, alpha: 222, spread: 17 }]
    } else {
        canvas.layers = canvas.appearance.map(entry => ({
            box: afCanvasClientRect(layout.content, entry.bounds), pigment: entry.pigment,
            alpha: entry.alpha * 255 / 64, spread: 6
        }))
    }
    canvas.layers.forEach(layer => {
        layer.cells = layer.alpha > 0 ? afCanvasCells(layout.screen, layer.box, layer.spread) : []
        layer.refreshAt = 0
    })
    return canvas.layers
}

// reveal 从 0 到 1：底从中间漫开；关闭时反向。
function afCanvasDrawBack(canvas, graphics, layout, now, reveal) {
    let centerX = (layout.content.left + layout.content.right) / 2
    let centerY = (layout.content.top + layout.content.bottom) / 2
    let width = layout.content.right - layout.content.left, height = layout.content.bottom - layout.content.top
    let extent = Math.sqrt(width * width + height * height) / 2 + 40
    afCanvasBackLayers(canvas, layout).forEach(layer => {
        if (now >= layer.refreshAt) afCanvasRefreshCells(layer, now)
        let quads = []
        layer.cells.forEach(cell => {
            if (!cell.level) return
            let k = 1
            if (reveal < 1) {
                let dx = cell.x - centerX, dy = cell.y - centerY
                k = Math.max(0, Math.min(1, (reveal * (extent + 30) - Math.sqrt(dx * dx + dy * dy)) / 30))
                if (!k) return
            }
            let color = afCanvasArgb(cell.rgb, layer.alpha * cell.level * k)
            cell.first.color = color
            cell.second.color = color
            quads.push(cell.first, cell.second)
        })
        afCanvasBatch(graphics, quads)
    })
}

// 控件取盖住它中心的最上一层区域的绘彩；没盖住的用玩家自己的。
function afCanvasStyleAt(canvas, rect) {
    let x = (rect.left + rect.right) / 2, y = (rect.top + rect.bottom) / 2
    let pigment = 0, cover = canvas.appearance === null ? 222 : 0
    if (canvas.appearance !== null) {
        canvas.layers.forEach(layer => {
            if (!afCanvasInside(layer.box, x, y)) return
            pigment = layer.pigment
            cover = Math.max(cover, layer.alpha)
        })
    }
    return { pigment: pigment, outline: cover < 128, x: x, y: y }
}

function afCanvasLook(canvas, control, rect, now) {
    let style = afCanvasStyleAt(canvas, rect)
    if (!control.look || now >= control.look.until) {
        control.look = { palette: afCanvasPalette(style.pigment, style.x, style.y), until: now + 100 }
    }
    return { palette: control.look.palette, outline: style.outline }
}

// 按 120 度折角收口的长六边形，从左端起顺着上边走。
function afCanvasHexagon(left, top, right, bottom) {
    let inset = Math.min((bottom - top) * 0.2887, (right - left) / 4)
    let middle = (top + bottom) / 2
    return [[left, middle], [left + inset, top], [right - inset, top], [right, middle],
        [right - inset, bottom], [left + inset, bottom], [left, middle]]
}

// 沿折线取前 portion 部分。
function afCanvasPartial(points, portion) {
    let lengths = []
    let total = 0
    for (let i = 1; i < points.length; i++) {
        let dx = points[i][0] - points[i - 1][0], dy = points[i][1] - points[i - 1][1]
        lengths.push(Math.sqrt(dx * dx + dy * dy))
        total += lengths[i - 1]
    }
    let left = total * portion
    let result = [points[0]]
    for (let i = 1; i < points.length; i++) {
        let length = lengths[i - 1]
        if (left <= length) {
            let t = length ? left / length : 0
            result.push([points[i - 1][0] + (points[i][0] - points[i - 1][0]) * t,
                points[i - 1][1] + (points[i][1] - points[i - 1][1]) * t])
            break
        }
        result.push(points[i])
        left -= length
    }
    return result
}

function afCanvasRenderInput(graphics, quads, control, rect, font, focused, look) {
    let { left, top, right, bottom } = rect
    if (right - left <= 4 || bottom - top <= 2) return
    let palette = look.palette, outline = look.outline
    let editor = afCanvasEditor(control, rect, font)
    let lineY = Math.max(top + 1, bottom - 3)
    // 文字尽量让到线的上方；编辑框本身的位置不变。
    let x = editor.getX(), y = Math.max(top, Math.min(editor.getY(), lineY - 10))
    let start = control.scrollField.getInt(editor)
    let visible = String(font.plainSubstrByWidth(String(editor.getValue()).slice(start), editor.getInnerWidth()))
    let cursor = editor.getCursorPosition() - start
    let selection = control.selectionField.getInt(editor) - start
    let cursorX = x + font.width(visible.slice(0, Math.max(0, cursor)))
    let selectionX = x + font.width(visible.slice(0, Math.max(0, selection)))
    let lineStart = left + 2
    let textEnd = visible.length ? Math.min(right - 2, x + font.width(visible)) : lineStart

    for (let dot = lineStart; dot <= right - 1; dot += 9) {
        if (visible.length && dot <= textEnd + 4) continue
        if (outline) afCanvasSpot(quads, dot, lineY, 1.6, afCanvasEdgeColor, 200)
        afCanvasSpot(quads, dot, lineY, 1, palette.dot, 170)
    }
    let grey = { width: 1.3, alpha: 200, amp: 0.25, outline: outline }
    if (!focused) {
        if (textEnd > lineStart) afCanvasStroke(graphics, [[lineStart, lineY], [textEnd, lineY]], palette.idle, grey, control.order)
    } else {
        let head = Math.max(lineStart, Math.min(right - 2, cursorX))
        if (head < textEnd) afCanvasStroke(graphics, [[head, lineY], [textEnd, lineY]], palette.idle, grey, control.order)
        if (head > lineStart) {
            afCanvasStroke(graphics, [[lineStart, lineY], [head, lineY]], palette.draw,
                { width: 2, alpha: 220, amp: 0.65, core: true, glow: true, outline: outline }, control.order)
        }
        afCanvasSpot(quads, head, lineY, 2.1, palette.head, 255)
    }

    graphics.enableScissor(left + 1, top, right - 1, bottom)
    if (cursorX !== selectionX) {
        graphics.fill(Math.min(cursorX, selectionX), y - 1, Math.max(cursorX, selectionX), y + 9, afCanvasArgb(palette.head, 96))
    }
    afCanvasInkText(graphics, font, visible, x, y, outline, 1)
    if (focused && cursor >= 0 && cursor <= visible.length && Math.floor(control.blinkField.getInt(editor) / 6) % 2 === 0) {
        graphics.fill(cursorX, y - 1, cursorX + 1, Math.min(y + 8, lineY), afCanvasArgb(palette.head, 220))
    }
    graphics.disableScissor()
}

function afCanvasRenderCheckbox(graphics, quads, control, rect, hovered, look) {
    let size = Math.min(rect.right - rect.left, rect.bottom - rect.top)
    let x = (rect.left + rect.right) / 2, y = (rect.top + rect.bottom) / 2
    let palette = look.palette
    let step = size * 0.36
    let radius = Math.max(0.6, Math.min(2.2, size / 18))
    // 正中与周围六点：东、东南、西南、西、西北、东北。
    let dots = [[x, y], [x + step, y], [x + step / 2, y + step * 0.866], [x - step / 2, y + step * 0.866],
        [x - step, y], [x - step / 2, y - step * 0.866], [x + step / 2, y - step * 0.866]]
    dots.forEach(dot => {
        if (look.outline) afCanvasSpot(quads, dot[0], dot[1], radius + 0.6, afCanvasEdgeColor, 200)
        afCanvasSpot(quads, dot[0], dot[1], hovered ? radius * 1.25 : radius, hovered ? palette.hot : palette.dot,
            hovered ? 255 : control.checked ? 120 : 225)
    })
    if (!control.checked) return
    let tick = [dots[4], dots[3], dots[0], dots[6]]
    afCanvasStroke(graphics, tick, palette.done,
        { width: 2, alpha: 235, amp: 0.4, core: true, glow: true, outline: look.outline }, control.order)
    afCanvasNodes(quads, tick, palette.done[1], 2, false)
}

function afCanvasRenderControl(canvas, graphics, quads, control, rect, font, mouseX, mouseY, now) {
    let { left, top, right, bottom } = rect
    let width = right - left, height = bottom - top
    if (width <= 0 || height <= 0) return
    let hovered = afCanvasInside(rect, mouseX, mouseY)
    let look = afCanvasLook(canvas, control, rect, now)
    if (control.kind === 'input') {
        afCanvasRenderInput(graphics, quads, control, rect, font, canvas.focus === control, look)
        return
    }
    if (control.kind === 'checkbox') {
        afCanvasRenderCheckbox(graphics, quads, control, rect, hovered, look)
        return
    }

    let button = control.kind === 'button'
    let palette = look.palette, outline = look.outline
    let shake = 0, lit = false
    if (button) {
        // 悬停时亮线约 0.3 秒画一圈，移开按同样速度退回。
        let elapsed = control.frameAt ? now - control.frameAt : 0
        control.frameAt = now
        control.drawn = Math.max(0, Math.min(1, (control.drawn || 0) + (hovered ? elapsed : -elapsed) / 300))
        let badFor = control.mishapAt ? now - control.mishapAt : Infinity
        let bad = badFor < 1200
        let pressed = hovered && canvas.pressed === control || now - (control.pressedAt || 0) < 150
        if (badFor < 300) shake = Math.sin(badFor / 18) * 2 * (1 - badFor / 300)
        lit = bad || pressed

        let points = afCanvasHexagon(left + 1 + shake, top + 1, right - 1 + shake, bottom - 1)
        let corners = points.slice(0, 6)
        let fill = corners.map(point => new $CanvasVec2(point[0], point[1]))
        let fillColor = bad ? afCanvasArgb(afCanvasBad[0], 80) : pressed ? afCanvasArgb(palette.done[0], 85) :
            afCanvasArgb(0x303030, 70)
        let fillQuads = []
        afCanvasPushHexagon(fillQuads, fill, fillColor)
        afCanvasBatch(graphics, fillQuads)

        if (lit) {
            let colors = bad ? afCanvasBad : palette.done
            afCanvasStroke(graphics, points, colors,
                { width: 2.3, alpha: 235, amp: 0.55, core: true, glow: true, outline: outline }, control.order)
            afCanvasNodes(quads, corners, colors[1], 2.3, outline)
        } else {
            let drawing = control.drawn > 0
            afCanvasStroke(graphics, points, drawing ? palette.faint : palette.idle,
                { width: drawing ? 0.8 : 1.1, alpha: drawing ? 110 : 185, amp: 0.22, outline: outline }, control.order)
            corners.forEach(point => afCanvasSpot(quads, point[0], point[1], 0.9, palette.idle[1], drawing ? 110 : 200))
            if (drawing) {
                let partial = afCanvasPartial(points, control.drawn)
                afCanvasStroke(graphics, partial, palette.draw,
                    { width: 2.2, alpha: 215, amp: 0.75, core: true, glow: true, outline: outline }, control.order)
                afCanvasNodes(quads, partial.slice(0, -1), palette.draw[1], 2.2, false)
            }
        }
    }

    let x = (left + right) / 2 + shake, y = (top + bottom) / 2
    let contentWidth = width * 0.84
    if (button) contentWidth = Math.min(contentWidth, width - height * 0.5)
    if (control.content.points) {
        let shown = !button || lit || control.drawn > 0
        afCanvasDrawPattern(graphics, quads, control.content, x, y, width * (button ? 0.55 : 0.8),
            height * (button ? 0.55 : 0.8), shown ? palette.done : afCanvasUnlitPattern,
            shown ? 0.4 : 0.15, outline, control.order + 100)
        return
    }
    if (hovered && control.hoverSince == null) control.hoverSince = now
    if (!hovered) control.hoverSince = null
    let textLeft = Math.ceil(x - contentWidth / 2), textRight = Math.floor(x + contentWidth / 2)
    if (textLeft >= textRight) return
    graphics.enableScissor(textLeft, top, textRight, bottom)
    afCanvasDrawText(graphics, font, control.content, x, y, textRight - textLeft, height * 0.72, outline,
        hovered ? (now - control.hoverSince) / 1000 : null)
    graphics.disableScissor()
}

// 光标附近浮现的导引点，避开控件、文字和关闭键。
function afCanvasGuide(canvas, quads, layout, mouseX, mouseY) {
    let pitch = afCanvasCell, rowHeight = pitch * 0.866, reach = pitch * 4
    let originX = layout.screen.right / 2, originY = layout.screen.bottom / 2
    let areas = canvas.appearance === null ? [layout.frame] : canvas.layers.map(layer => layer.box)
    let taken = canvas.ordered.map(control => afCanvasClientRect(layout.content, control.bounds))
    if (layout.close) taken.push(layout.close)
    let color = null
    for (let j = Math.ceil((mouseY - reach - originY) / rowHeight); originY + j * rowHeight <= mouseY + reach; j++) {
        let y = originY + j * rowHeight
        for (let i = Math.ceil((mouseX - reach - originX) / pitch - j / 2); originX + (i + j / 2) * pitch <= mouseX + reach; i++) {
            let x = originX + (i + j / 2) * pitch
            let dx = x - mouseX, dy = y - mouseY
            let k = Math.min(1, 1 - (Math.sqrt(dx * dx + dy * dy) - pitch) / (3 * pitch))
            if (k <= 0 || !areas.some(area => afCanvasInside(area, x, y))) continue
            if (taken.some(r => x > r.left - 3 && x < r.right + 3 && y > r.top - 3 && y < r.bottom + 3)) continue
            if (color === null) color = afCanvasPalette(afCanvasStyleAt(canvas,
                { left: mouseX, right: mouseX, top: mouseY, bottom: mouseY }).pigment, mouseX, mouseY).guide
            afCanvasSpot(quads, x, y, 0.5 + 1.1 * k, color, 225 * k)
        }
    }
}

function afCanvasRenderClose(graphics, quads, close, hovered) {
    let colors = hovered ? afCanvasBad : afCanvasPalette(0, close.left, close.top).idle
    let width = hovered ? 2 : 1.3
    let strokes = [
        [[close.left + 1.5, close.top + 1], [close.right - 1.5, close.bottom - 1]],
        [[close.right - 1.5, close.top + 1], [close.left + 1.5, close.bottom - 1]]
    ]
    strokes.forEach((points, index) => {
        afCanvasStroke(graphics, points, colors,
            { width: width, alpha: 230, amp: hovered ? 0.4 : 0.2, glow: hovered, core: hovered, outline: true }, index + 7)
        afCanvasNodes(quads, points, colors[1], width, true)
    })
}

function afCanvasRender(canvas, graphics, mouseX, mouseY) {
    let layout = afCanvasClientLayout(canvas)
    let font = $AvadaClientMinecraft.getInstance().font
    let now = Date.now()
    if (canvas.blocking && canvas.appearance === null) {
        graphics.fill(0, 0, layout.screen.right, layout.screen.bottom, 0x3808060C)
    }
    let reveal = canvas.openedAt ? Math.min(1, (now - canvas.openedAt) / 250) : 1
    afCanvasDrawBack(canvas, graphics, layout, now, reveal)
    let quads = []
    if (canvas.blocking) afCanvasGuide(canvas, quads, layout, mouseX, mouseY)
    canvas.ordered.forEach(control => {
        let rect = afCanvasClientRect(layout.content, control.bounds)
        afCanvasRenderControl(canvas, graphics, quads, control, rect, font, mouseX, mouseY, now)
    })
    let close = layout.close
    if (close) afCanvasRenderClose(graphics, quads, close, afCanvasInside(close, mouseX, mouseY))
    afCanvasBatch(graphics, quads)
}

// 界面已关掉后在 HUD 上叠画退回过程，不挡操作。
function afCanvasRenderClosing(graphics) {
    let closing = afCanvasClosing
    if (!closing) return
    let now = Date.now()
    let reveal = 1 - (now - closing.start) / 200
    if (reveal <= 0) {
        afCanvasClosing = null
        return
    }
    afCanvasDrawBack(closing.canvas, graphics, afCanvasClientLayout(closing.canvas), now, reveal)
}

function afCanvasStartClosing(canvas) {
    afCanvasClosing = { canvas: canvas, start: Date.now() }
}

function afCanvasInside(rect, x, y) {
    return x >= rect.left && x < rect.right && y >= rect.top && y < rect.bottom
}

function afCanvasFlushClient(canvas) {
    if (canvas.pending.size === 0 || !Client.player) return
    let packet = new $CanvasClientCompound()
    let changes = new $CanvasClientList()
    canvas.pending.forEach(control => {
        let change = new $CanvasClientCompound()
        change.putString('session', canvas.token)
        change.putDouble('id', control.id)
        change.putDouble('version', control.version)
        if (control.kind === 'input') change.putString('text', control.text)
        else change.putBoolean('checked', control.checked)
        changes.add(change)
    })
    packet.put('changes', changes)
    Client.player.sendData('homo:canvas_edit', packet)
    canvas.pending.clear()
}

function afCanvasClientChange(canvas, control) {
    canvas.pending.set(control.id, control)
    canvas.sendAt = Date.now() + 150
}

function afCanvasCaptureText(canvas, control) {
    let value = String(control.box.getValue())
    if (control.text === value) return
    control.text = value
    afCanvasClientChange(canvas, control)
}

function afCanvasFocus(canvas, control) {
    if (canvas.focus) canvas.focus.box.setFocused(false)
    canvas.focus = control
    if (control) control.box.setFocused(true)
}

function afCanvasMouse(canvas, x, y, button) {
    if (button !== 0) return false
    let layout = afCanvasClientLayout(canvas)
    if (layout.close && afCanvasInside(layout.close, x, y)) {
        $AvadaClientMinecraft.getInstance().setScreen(null)
        return true
    }
    for (let i = canvas.ordered.length - 1; i >= 0; i--) {
        let control = canvas.ordered[i]
        let rect = afCanvasClientRect(layout.content, control.bounds)
        if (!afCanvasInside(rect, x, y)) continue
        if (control.kind === 'input') {
            let box = afCanvasEditor(control, rect, $AvadaClientMinecraft.getInstance().font)
            afCanvasFocus(canvas, control)
            box.mouseClicked(x, y, button)
        } else {
            afCanvasFocus(canvas, null)
            if (control.kind === 'checkbox') {
                control.checked = !control.checked
                afCanvasClientChange(canvas, control)
                afCanvasFlushClient(canvas)
            } else if (control.kind === 'button' && Client.player) {
                canvas.pressed = control
                control.pressedAt = Date.now()
                afCanvasFlushClient(canvas)
                let click = new $CanvasClientCompound()
                click.putString('session', canvas.token)
                click.putDouble('id', control.id)
                Client.player.sendData('homo:canvas_click', click)
            }
        }
        return true
    }
    afCanvasFocus(canvas, null)
    return true
}

function afCanvasScreen(canvas) {
    let title = Text.of('界面法术')
    // JavaAdapter 按 Forge 运行时的 SRG 方法名覆盖虚方法。
    return new JavaAdapter($CanvasScreen, {
        m_7043_: () => false, // isPauseScreen
        m_88315_: (graphics, x, y) => afCanvasRender(canvas, graphics, x, y), // render
        m_6375_: (x, y, button) => afCanvasMouse(canvas, x, y, button), // mouseClicked
        m_6348_: (x, y, button) => { // mouseReleased
            if (button === 0) canvas.pressed = null
            return false
        },
        m_7933_: (key, scan, mods) => { // keyPressed
            if (key === 256) {
                $AvadaClientMinecraft.getInstance().setScreen(null)
                return true
            }
            if (!canvas.focus) return false
            let handled = canvas.focus.box.keyPressed(key, scan, mods)
            afCanvasCaptureText(canvas, canvas.focus)
            return handled
        },
        m_5534_: (character, mods) => { // charTyped
            if (!canvas.focus) return false
            let handled = canvas.focus.box.charTyped(character, mods)
            afCanvasCaptureText(canvas, canvas.focus)
            return handled
        },
        m_86600_: () => { // tick
            if (canvas.focus) canvas.focus.box.tick()
            if (canvas.pending.size && Date.now() >= canvas.sendAt) afCanvasFlushClient(canvas)
        },
        m_7861_: () => { // removed
            if (afCanvasClient !== canvas) return
            afCanvasClient = null
            afCanvasStartClosing(canvas)
            if (Client.player) Client.player.sendData('homo:canvas_dismiss', { session: canvas.token })
        }
    }, title)
}

function afCanvasApplyUpdate(canvas, tag) {
    let id = tag.getDouble('id')
    let kind = String(tag.getString('kind'))
    let old = canvas.controls.get(id)
    if (kind === 'erase') {
        if (old && canvas.focus === old) afCanvasFocus(canvas, null)
        canvas.controls.delete(id)
        canvas.pending.delete(id)
        return
    }
    let order = tag.getDouble('order')
    let version = tag.getDouble('version')
    let control = old && old.order === order ? old : {
        id: id, kind: kind, order: order, bounds: afCanvasReadBounds(tag)
    }
    if (old !== control && old && canvas.focus === old) afCanvasFocus(canvas, null)
    if (control.version !== version) canvas.pending.delete(id)
    control.version = version
    if (kind === 'input') {
        control.text = String(tag.getString('text'))
        if (control.box && String(control.box.getValue()) !== control.text) control.box.setValue(control.text)
    } else if (kind === 'checkbox') {
        control.checked = tag.getBoolean('checked')
    } else {
        control.content = afCanvasClientContent(tag.getCompound('iota'))
    }
    canvas.controls.set(id, control)
}

NetworkEvents.dataReceived('homo:canvas_sync', event => {
    if (!Client.player) return
    let data = event.data
    let token = String(data.getString('session'))
    let open = data.getBoolean('open')
    let previous = afCanvasClient, canvas = previous
    if (open) {
        let appearance = null
        if (data.contains('appearance', 9)) {
            appearance = []
            data.getList('appearance', 10).forEach(tag => appearance.push({
                bounds: afCanvasReadBounds(tag), pigment: tag.getInt('pigment'), alpha: tag.getInt('alpha')
            }))
        }
        canvas = {
            token: token, bounds: afCanvasReadBounds(data),
            blocking: !data.contains('blocking', 1) || data.getBoolean('blocking'), appearance: appearance,
            controls: new Map(), pending: new Map(), focus: null
        }
    } else if (!canvas || canvas.token !== token) return
    data.getList('controls', 10).forEach(tag => afCanvasApplyUpdate(canvas, tag))
    canvas.ordered = Array.from(canvas.controls.values()).sort((a, b) => a.order - b.order)
    if (open) {
        let minecraft = $AvadaClientMinecraft.getInstance()
        // 换页时不重播漫开。
        if (!previous) canvas.openedAt = Date.now()
        afCanvasClosing = null
        canvas.screen = canvas.blocking ? afCanvasScreen(canvas) : null
        afCanvasClient = canvas
        if (canvas.screen) minecraft.setScreen(canvas.screen)
        else if (previous && previous.screen && previous.screen.equals(minecraft.screen)) minecraft.setScreen(null)
    }
})

NetworkEvents.dataReceived('homo:canvas_close', event => {
    let canvas = afCanvasClient
    if (!canvas || canvas.token !== String(event.data.getString('session'))) return
    afCanvasClient = null
    afCanvasStartClosing(canvas)
    let minecraft = $AvadaClientMinecraft.getInstance()
    if (canvas.screen && canvas.screen.equals(minecraft.screen)) minecraft.setScreen(null)
})

NetworkEvents.dataReceived('homo:canvas_mishap', event => {
    let canvas = afCanvasClient
    if (!canvas || canvas.token !== String(event.data.getString('session'))) return
    let control = canvas.controls.get(event.data.getDouble('id'))
    if (control) control.mishapAt = Date.now()
})

afCanvasHelper = new $CanvasBasicHelper(0, $CanvasDrawHelper.Companion.getWHITE())

if (global.afCanvasClientListeners) {
    global.afCanvasClientListeners.forEach(listener => $AvadaClientForge.EVENT_BUS.unregister(listener))
}
global.afCanvasClientListeners = [
    ['net.minecraftforge.client.event.RenderGuiEvent$Post', event => {
        let canvas = afCanvasClient
        if (canvas && !canvas.blocking && Client.player) afCanvasRender(canvas, event.getGuiGraphics(), -1000, -1000)
        else if (!canvas && Client.player) afCanvasRenderClosing(event.getGuiGraphics())
    }],
    ['net.minecraftforge.client.event.ClientPlayerNetworkEvent$LoggingOut', () => {
        afCanvasClient = null
        afCanvasClosing = null
        global.afStaffQuoteDepth = 0
    }]
].map(([eventClass, callback]) => {
    let listener = $AvadaClientFailable.asConsumer(callback)
    $AvadaClientForge.EVENT_BUS.addListener($AvadaClientPriority.NORMAL, false, Java.loadClass(eventClass), listener)
    return listener
})

// 内化深度
let $QuoteCastingScreen = Java.loadClass('at.petrak.hexcasting.client.gui.GuiSpellcasting')
let $QuoteScreenRender = Java.loadClass('net.minecraftforge.client.event.ScreenEvent$Render$Post')

global.afStaffQuoteDepth = global.afStaffQuoteDepth || 0
NetworkEvents.dataReceived('homo:unquote_depth', event => {
    global.afStaffQuoteDepth = event.data.getInt('depth')
})

function afRenderQuoteDepth(event) {
    let screen = event.getScreen()
    if (!(screen instanceof $QuoteCastingScreen)) return
    let depth = global.afStaffQuoteDepth
    if (depth <= 0) return

    let minecraft = $AvadaClientMinecraft.getInstance()
    let graphics = event.getGuiGraphics()
    let font = minecraft.font
    let label = String(Text.translate('hexcasting.gui.homo_unquote_depth', depth).getString())
    let center = Math.floor(minecraft.getWindow().getGuiScaledWidth() / 2)
    let width = font.width(label)
    let left = center - width / 2
    $QuoteCastingScreen.Companion.drawBox(graphics.pose(), left - 4, 6, width + 7, 16, 2.5)
    afCanvasFlatText(graphics, font, label, left, 10, 0xFFFFFF)
}

if (global.afQuoteDepthListener) $AvadaClientForge.EVENT_BUS.unregister(global.afQuoteDepthListener)
global.afQuoteDepthListener = $AvadaClientFailable.asConsumer(afRenderQuoteDepth)
$AvadaClientForge.EVENT_BUS.addListener(
    $AvadaClientPriority.NORMAL, false, $QuoteScreenRender, global.afQuoteDepthListener
)

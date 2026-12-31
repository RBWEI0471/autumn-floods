# 秋水核心

本包自有 Forge 模组，版本随秋水整合包维护。

## 构建

将 `JAVA_HOME` 指向 JDK 17。在仓库根目录（含 `mods` 和 `秋水核心`）运行：

```powershell
.\秋水核心\gradlew.bat -p .\秋水核心 build
```

`build` 执行 `reobfJar` 并构建加载组件。产物为 `秋水核心/build/libs/focus-2.0.0.jar` 和同目录的 `blackhand-2.0.0.jar`。部署时，将这两个文件复制到 `mods/`，替换同名文件，再重启实例。

工程取自 Forge 1.20.1-47.4.10 官方 MDK，使用其 Gradle 8.8 Wrapper。ForgeGradle 固定为 6.0.54，MixinGradle 为 0.7.38，Mixin 注解处理器为 0.8.5。映射使用 Mojang 1.20.1 official。首次构建需要联网下载构建工具与 Minecraft 依赖。

HexParse（`hexParse-forge-1.20.1-1.12.1.1.jar`，SHA-256 见 `dependencies.sha256`）是编译期依赖（`compileOnly`），在 `mods.toml` 里是可选依赖（装了才查版本）：运行时没装它，代码编辑器的“代码”页签置灰并提示，名称页与其余功能不受影响；装了它才加载 `editor/CodeBridge` 等引用它的类。

编译依赖默认读取相对源码目录的 `../mods/`，由 `dependencies.sha256` 锁定。先按 `manifest.json` 把第三方模组放进去。需要指定其他位置时，传入 `"-PpackMods=<mods 绝对路径>"`。第三方依赖留在实例的 mods 目录。运行时版本约束见 `mods.toml`。

## 结构

Java 根包为 `com.yhy.autumnfloods`。

每个机制一个包，服务和它的数据、同步、客户端实现放在一起；注入入口在 `mixin/<机制>`。`AutumnFloods` 是模组生命周期入口和服务门面，`integration/kubejs` 经 `kubejs.plugins.txt` 注册插件把门面绑定给脚本，`network` 是唯一的网络通道 `autumnfloods:main`（协议版本 20）。

脚本从 `AutumnFloods` 调用 `time`、`imprison`、`guard`、`worldedit`、`illusion`、`signal`、`circle`、`avada`、`stealth`、`ascend`、`chaos`、`click` 和 `visual`、`spawnban`、`flight`、`editor`、`lightning`、`light` 等服务，启动脚本的 `ActionJS` 另用 `script`。`AutumnFloods.getVersion()` 返回核心版本。

源码使用正常映射名称，MixinGradle 和注解处理器生成 `autumnfloods.refmap.json` 及重混淆映射。包住调用点的注入用 MixinExtras 0.5.0：两个 JAR 放在 `libs/`（`MixinExtras-0.5.0.jar` 用于编译，`mixinextras-forge-0.5.0.jar` 随核心 JAR 以 jarJar 分发，元数据见 `jarjar-metadata.json`），由 `dependencies.sha256` 锁定。客户端实现只登记在 mixin 的 `client` 列表或客户端专用生命周期入口。

## 脚本接口

脚本从 `AutumnFloods` 取服务。除「范围」和「静音」外，下列调用不需要施法环境；都在服务端使用。持续性效果按脚本自取的字符串键归属（建议 `脚本名:用途`），数据由核心保存。图案脚本是这些接口的普通调用者，使用规则（费用、时长上限、谁能解除）写在脚本里。

### 光 `light`

同一个键的光源、部件和光合为一门炮，光源熄灭时一起消失；状态只在服务端内存，时停期间停住，光到未加载区块即止。颜色是红 1、绿 2、蓝 4 的组合，一份光只有一种状态：纯色、合色（两色等份）、修饰（两色二比一，辅色红穿透、绿筛选、蓝速度）或白。

- `emit(level, key, owner, pos, dir, seconds)`：放出白光，时长不设上限；`pos` 即光球。同一个键原有的整门炮（任何维度）先撤掉。`busy(key)` 为是否还有未熄的光源（任何维度），`lit(level, key)` 为本维度有没有。
- 部件须在自己亮着的光源周围放置，都正对光球、收下照来的光再送往指定去处，没有直行：`mirror(level, key, pos, target)` 原样送走；`shifter(level, key, pos, target, step)`（1、-1 或 0）移色结合后送走；`prism(level, key, pos, red, green, blue)` 三色各往一点；`disperser(level, key, pos, left, right)` 蓝拆两绿、绿拆两红、红平分后左右各一半（同一位置的分光对同一份光只降级一次，再经过只平分两路；随这门炮清空）。
- `fan(level, key, pos, amount, ways)` 与 `fanToward(level, key, pos, dir, ways)`：棱镜（`ways` 3）、分光（`ways` 2）的落点，在以光球为心、过 `pos` 的球面上绕中轴均分；`amount` 为张开，`dir` 为第一路方向。没有光源、或 `dir` 不指向球内时返回 null。
- 从光球或部件出发、64 格内会射进部件的一段是炮身内的光：不起作用、不被挡、直径 0.3 格，射进部件时耗射程 1 格加两端离光球远近之差；其余照常生效，按长度耗射程。
- `release(level, key)`、`count(level, key)`；`vulnerability(entity)`、`toughness(entity)`。
- `reading(level, pos)`、`endReading(level, key)`：照过某点、最后部件射出的光的份数与剩余射程。
- `tuning`：效果系数与几何数值，脚本直接改字段。除速度、射程、伤害、推拉、挖掘、烧炼、加速、催生、进度保留时间外，还有部件间距 `spacing`、原处替换距离 `replace`、部件半径 `partRadius`、光柱半径 `radiusBase`/`radiusStep`/`radiusMax`、炮身内查找距离 `aim`、蓝辅色倍数 `blueFactor`。`profile(level)`、`resetProfile(level)`、`describe(level)`：性能读数与光束段。

### 施法记录 `trial`

只对玩家自己用法杖或手持物品发起的施法开记录（分身不算）；判定条件、名单、数值都在脚本里（`startup_scripts/pattern/other.js`、`server_scripts/pattern/patterns.js` 的天问判定段）。

- `stages(list)`：按先后给出要判定的段落成就（启动脚本调用）；每次施法开始只找第一个未完成的。`stage(player)` 返回其下标，全完成为 -1。`isHandCast(env)`。
- `TrialStartEvent`（`getPlayer()`、`getStage()`、`record()`）：调用 `record()` 才开记录，再按需 `watch(图案ID)`、`limit(名单)`（名单用 `ids(图案ID数组)` 预先建好）、`recordNotes(保存上限)`、`checkSelfRuns()`。
- `TrialEndEvent`（`getPlayer()`、`getStage()`、`getRecord()`）：`ran(id)`、`conjuredLight()`、`movedSelf()`、`ranPatternList()`、`success()`、`outside()`、`outsideName()`（名单外是特殊图案时它自带参数的名称）、`noteCount()`、`keptNotes()`、`note(i)`（乐器、音高、相对眼部 x y z）、`selfRuns()`、`generations()`（自我运行一代套一代的最大层数；单个图案、或写在外层字面里的小列表中运行外层整个咒术仍算下一代）、`dirtyStack()`。

### 时停 `time`

全服同时只有一次时停，不跨重启。

- `start(level, key, caster, seconds, drains)`：开始时停。`caster` 可为 `null`；`seconds` 是现实时间秒数，`Infinity` 为不限时；`drains` 为 `true` 时施法者的行动速度在时停中每 20 秒下降 1.0，为 `false` 时照常恢复。已经停着或施法者已死亡时返回 `false`。
- `release(level)`：解除，原本未停时返回 `false`。
- `isStopped(level)`、`caster(level)`（UUID 或 `null`）、`isCaster(level, player)`、`key(level)`、`remainingSeconds(level)`（未停为 0，不限时为 `Infinity`）。
- `speed(player)`、`setSpeed(player, value)`：时停中行动速度，0 到 1。时停外按每 20 秒 1.0 恢复。
- 施法者下线、死亡和停服时时停结束。
- 结束事件在启动脚本监听，任何原因结束都发一次：

```js
ForgeEvents.onEvent('com.yhy.autumnfloods.time.TimeStopEndEvent', event => {
    // getKey()、getCasterId()、getCaster()（无或不在线为 null）、isExpired()（时长自然耗尽）、getLevel()（主世界）
})
```

图案时停的键是 `autumnfloods:stop`，耗尽致死在 `startup_scripts/pattern/spells.js` 的结束事件里。

### 天火 `skyfire`

只有画面与单次结算，轮次和落点规则在脚本里（`startup_scripts/pattern/other.js` 的 `omega`）。

- `meteor(level, kind, x, y, z, entityId, fallTicks, radius)`：客户端画一颗下落陨石（0～2 是光点，3、4 画石球），来向随机。kind：0 白炽，1 金橙，2 暗红带烟，3 含矿，4 特大，5 只劈雷；`entityId` 不为 -1 时落点跟着该实体，否则下落途中按脚下地面修正。迟到的轰鸣和碎屑由客户端在落地时做。
- `ambience(level, x, y, z, ticks, density)`：天色转暗红，并在周围落只有画面的陨石，`density` 为每刻颗数；`ticks` 传 0 提前结束。
- `land(level, x, y, z, spare)`：落地瞬间的落点（向下找到世界底部的地面；下面全空时改到 24 格内最近的生物）；取消时返回 `null`。
- `burst(level, x, y, z, radius, spare)`：打在生物身上的真爆破：原版伤害、声音、画面并炸地形，方块不掉落；`spare` 不受伤。
- `boom(level, x, y, z)`：砸在地上的陨石，只有爆炸粒子和声音。
- `launch(level, entity, up)`：直接给向上速度（不受击退抗性影响）；离地 24 格以上只轻推，横向不推向未加载区块。
- `strike(level, x, y, z, range, amount, type, spare, launch)`：范围内生物受 `impact`、`anvil`、`lightning`、`magic`、`fire`、`lava` 伤害（原版类型，后两种让目标着火，不放火方块），清无敌时间；`launch` 大于 0 时掀起。
- 改地形（都不产生掉落物，跳过基岩一类不可破坏方块，拒斥区照常拦）：`crater` 碟形弹坑、`body` 嵌地石球（可含矿和哭泣黑曜石核；矿物从 `forge:ores` 标签均匀抽取）、`platform` 收尾矿物平台、`lava` 小片岩浆、`fountain` 喷发泉（三档粗细）、`drain` 清掉周围岩浆。
- `loaded(level, x, z, radius)`：范围内区块是否都已加载。

客户端同时存在的陨石上限 110 颗（其中随机画面陨石在 75 颗以内时才生成）。

### 屏幕绘图 `apparition`

在某个玩家的屏幕上画文字、点、线、折线和圆，按自取的字符串键归属（每个玩家各一套）。下线和死亡时清空，不存档。

屏幕点是 4 个数 `[fx, fy, dx, dy]`：屏宽、屏高的比例，再加以屏高 1/81 为单位的偏移（x 向右、y 向下）。

- `text(player, key, text, point)`：以该点为中心写文字，`\n` 换行。
- `path(player, key, points, level, anchor)`：`points` 是依次排列的屏幕点（长度为 4 的倍数）；一个点画圆点，两个画线段，更多画折线。
- `circle(player, key, center, radius, level, anchor)`：半径以屏高 1/81 为单位。
- `anchor`：`null` 按屏幕摆；`Vec3`（`level` 中的坐标）或实体时，把它的投影点当作屏幕正中（实体取眼部）。锚点离相机超过 128 格时不画；锚定实体卸载或处于深层隐身时隐藏，回来后再显示；锚点在相机背后时不画。锚定的图形整体近大远小：默认视场 70°、距锚点 8 格时按所写大小显示，随距离和视场缩放；按屏幕摆放的图形和文字不缩放。
- 同一键重画时沿用原有样式。`style(player, key, rgb, seconds, size)`：改颜色、剩余时长（`Infinity` 常驻）和大小倍率；默认白色、常驻、1。键不存在返回 `false`。
- `has(player, key)`、`remove(player, key)`、`clear(player)`。

### 拒斥 `guard`

- `protect(level, key, pos1, pos2)`：保护两个对角方块围成的长方体（两点相同即单格），随世界保存；已有相同区域时返回 `false`。
- `unprotect(level, key, pos1, pos2)`：撤销完全相同的一个区域。`clear(server, key)`：撤销该键所有维度的区域，返回数量。
- `hasRegion(level, key, pos1, pos2)`、`regions(server, key)`（元素有 `dimension()`、`minX()` … `maxZ()`）、`isGuarded(level, pos)`、`blocksChange(level, pos, before, after)`。

图案以玩家 UUID 为键，数据在服务端持久数据 `guard_regions`。

### 隐身 `stealth`

- `hide(entity, key)`、`unhide(entity, key)`、`isHiding(entity, key)`：对任意生物施加“对生物隐藏”（不被敌对索敌，别的生物思考时把它当作旁观者），随实体保存，到撤销或实体死亡。
- 玩家头部物品带物品标签 `autumnfloods:hides_from_mobs` 时同样生效；透镜由 `kubejs/data/autumnfloods/tags/items/hides_from_mobs.json` 加入。
- `hiddenFromMobs(entity)`；`reveal(entity, ticks)` 主动现身（覆盖原有现身时间，0 为结束现身）；`getDamageRevealTicks()`、`setDamageRevealTicks(ticks)` 全局设置造成伤害后的现身时长，默认 120。
- 深层只对玩家：`deep(entity)`、`enter(player)`、`leave(player)`。

### 静音 `silence`

- `silence(env)`：本次施法里待播和之后的施法音效都不响（法杖、法术物品、法术环；咒灵施法本来没有施法音效），法术效果本身的声音照常。法术环只静音这一次施法（当前这块板岩）。须在图案执行体里直接调用，放进法术副作用就晚了一步。
- `isSilent(env)`。

### 虚化 `phase`

- `set(entity, bool)`：开关咒灵（走 Hexal 移动判定的循环式、游走咒灵）的方块碰撞，随实体保存。其他实体设了没有效果。
- `isPhasing(entity)`。图案只认循环式咒灵，归属判定写在脚本里。

### 远看 `view`

- `start(player, entity)`：从另一个实体的位置观看，限身体视距以内且客户端拿得到它；已在观看时改看新目标。目标不合格返回 `false`。身体留在原地，只换镜头：画面仍以身体为中心决定画哪些区块，服务端不为观看点另行收发。`tooFar(player, entity)` 为同一维度但超出视距。观看者的画面按有夜视渲染（只在客户端，不添加药水效果），镜头在方块里时照常画出后面的地形；镜头与咒灵 4 格内的咒法粒子不对观看者生成，其他玩家照常看到。
- `stop(player)`、`isViewing(player)`、`target(player)`。处于潜行、受伤、死亡、目标消失或超出视距、换维度、掉线时自动结束。

### 飞行 `flight`

创造或旁观、脚本登记、咒法学飞行记录，任一成立玩家就能飞；一个来源结束时只有没有别的来源才收回，正在飞的继续飞。

- `grant(player, key)`：以键登记飞行并立即许可，已登记时返回 `false`。随玩家保存，死亡后失效，需要时在重生后重新登记。
- `revoke(player, key)`：撤销登记；未登记时返回 `false`，不改动飞行状态。
- `isGranted(player, key)`、`canFly(player)`（任一来源）。
- `hover(player)`：让已获许可的玩家直接进入飞行状态，没有许可时返回 `false`。

咒法学的隐士之飞行、旅者之飞行改为施放总是写入新记录（两种互相替换、不累加），目标在空中时直接进入飞行状态。裁决只认上述三类来源：别的模组直接写原版飞行许可时，撤销登记或飞行到期可能一并收回。虚空维度的飞行在 `startup_scripts/world/flight.js`，键为 `autumn:void`。

### 禁生 `spawnban`

- `ban(server, key, type)`、`unban(server, key, type)`、`clear(server, key)`、`list(server, key)`、`isBanned(server, type)`。`type` 是实体类型 ID，不能是玩家。

### 范围 `ambit`

- `extend(entity, key)`、`retract(entity, key)`、`isExtended(entity, key)`：以 `key` 让该实体自身施法的距离不再受限（法杖、施法物品；法术环不在内），保持到撤销或实体死亡。世界边界、建筑高度、区块加载和其他组件的限制照常。改名透镜是一个调用者（键 `lens`）。

建筑高度和世界边界限制默认由咒法学裁决。以下两个调用的参数是施法环境：

- `liftWorldBounds(env)`：本次施法之后的坐标不再因“不在此世界内”失败，随施法环境结束；对原版、附属和脚本图案同样生效。放开后不做任何坐标检查，极大和非有限坐标同样放行。不改施法距离，建筑高度之外仍不能放置或破坏方块。
- `isWorldBoundsLifted(env)`。

全视图案是它的一个调用者。
- `gatherMoves(env)`、`isGatheringMoves(env)`：本次施法执行中，只给坐标、不给维度的实体移动（`teleportTo(x, y, z)`、相对传送及经由它们的传送法术）一律落到施法世界的对应坐标；带维度的传送不拦。随施法环境结束，延后执行的咒术不沿用。施法世界由调用方自己决定（全视脚本换掉后调用本接口）。门径关闭时一并查找其他维度里的标记实体。直接改坐标（`setPos`、`moveTo`）和只给速度的移动不在内。
- 非玩家实体跨维度后（不论经何种途径），原有的实体 iota 指向重建出的新实体。

### 键值 `data`

NBT 与「键值」iota（`hexthings:dict`）的转换和匹配，不需要施法环境。

- `fromNbt(tag)`：复合标签 → 键值，列表和数组 → 列表，各类数字 → 数（`0b`/`1b` 不转布尔），其余为字符串。
- `item(stack)`：整个物品的键值 `{id, Count, tag}`，无附加数据时没有 `tag` 键；`item(物品, 数量, tag|null)` 用于物元。
- `blockState(state)`：原版格式 `{Name, Properties}`。
- `contains(value, condition)`：`value` 是否包含 `condition`。键值须含有条件的全部键且各值递归包含；列表须让条件的每个元素都被某个元素包含；其余 iota 须相同。

### 咒术笔记 `notebook`

秋水手册能像法术书一样存 64 页 iota（`page_idx`、`pages` 标签，咒法学 iota 能力）。

- `isNotebook(stack)`。
- `turn(stack, forward)`、`setPage(stack, page)`：返回翻到的页；不改物品名称。
- 装了 HexParse 时（`notebook/NotebookParse`），它的指令、剪贴板与编解码图案按法术书的方式读写手册当前页，空手册写入第 1 页；指令的重命名参数对手册无效。双手都能读写时照 HexParse 规则取副手。

### 观测 `observe`

区块按区块坐标给出。

- `hold(level, x, z)`：区块实体运行并强制运行 20 tick，重复调用重新计时。`hold` 和 `force` 返回时区块里的实体已读完、可以立即选取和操作（首次读盘会阻塞服务端）。
- `force(level, owner, x, z)`、`release(level, owner, x, z)`：按 UUID 归属的永久强加载与撤销，重启后有效；没有变化时返回 `false`。
- `isForced(level, owner, x, z)`、`list(level, owner)`（该维度）、`count(level, owner)`（所有维度合计）。
- `status(level, x, z)`：0 未加载，1 已加载未运行，2 方块运行，3 实体运行；不加载区块。

### 其他

- `lightning.isSpell(entity)`：这道闪电是否由咒法学召雷放出（施放时打实体标签 `autumnfloods:spell_lightning`）。伤害等规则在 `startup_scripts/pattern/spells.js`。
- `paralysis.add(entity, ticks, breaksInvulnerability)`：麻痹生物，时长在剩余时间上累加；后一参数为 `true` 时到麻痹结束前受任何伤害都不受无敌帧限制。`release(entity)`、`isParalyzed(entity)`、`remaining(entity)`、`list(server)`。状态不是药水效果（免疫状态效果的生物同样生效），不随存档保存，死亡即解除。非玩家生物不运行自身 tick（AI、自主移动与攻击全停），燃烧、火方块、溺水、状态效果及其计时、重力与击退照常结算，玩家不能移动、跳跃、攻击、挖掘和使用物品。客户端让麻痹中的生物身体抖动。
- `avada.kill(player, entity, level)`：`player` 为 `null` 时归属服务端假玩家；不杀玩家。返回 `CompletableFuture`。
- `worldedit.preview/move(level, min, max, offset, ids, include[, keepUnmatched])`：返回 `[搬运数, 清除数]`；`keepUnmatched` 为 `true` 时不匹配过滤的方块原地保留，省略时清除。
- `signal.charge(level, pos, ticks, strong)`、`release(level, pos)`、`remaining(level, pos)`、`isStrong(level, pos)`。
- `imprison.begin(entity, ticks)`、`release(entity)`、`isImprisoned(entity)`。
- `ascend.lock(entity, damage, ticks)`、`release(entity)`、`locked(entity)`、`damage(entity)`（未锁定为 0）、`maxHealth(entity)`。
- `soul.run(owner, main, off, bag, body)`、`ownerOf(entity)`（不是分身为 null）、`isActive(owner)`：见「分身」。
- `count.get(server, uuid, id)`、`all(server, uuid)`：玩家每个图案成功运行的次数（事故、内省中只记下的不算）。`add(server, uuid, id)` 给该图案次数加一。
- `visual.impression(level, pos, facing, iota[, pigment])`、`isImpression(entity)`。
- `illusion.place(level, pos, source)`：在 `pos` 放一个外形照 `source` 方块状态的幻象方块；放置被拒（含原地已是幻象）时返回 `false`，原状不变。`source(world, pos)` 返回该处幻象的外形状态，没有则为 `null`；`isIllusionState(state)`。服务端区块与存档里是幻化方块；发给客户端的三类方块包（整区块、单格、整段多格）一律换成源状态，客户端只另记哪些坐标是幻象：移动和画面按原方块，交互预测（右键、挖掘、放置）临时按幻化方块，与服务端一致。
- `click.useSlot(player, slot, attack, entity, pos, side)`：用背包指定槽位的物品做一次左键（`attack` 为 `true`）或右键；`entity` 为 `null` 时点 `pos` 处方块朝向 `side` 的面。`click.useItem(player, item, attack, entity, pos, side)` 用背包外的一份物品点击，返回点击后手上剩下的物品。两者都可在 `player` 之后插入目标世界参数（省略时为玩家所在世界；目标为实体时一律取实体所在世界）。目标在别的维度时点击者不会被传送、上下载具或上床，原版因操作被拒回发的方块更新不下发。
- `pattern.rewrite(id, seq[, dir])`：改写图案 `id` 的笔顺，起笔方向省略时取东；须在启动脚本里登记。
- `pattern.unlocked(player)`：该玩家在秋水手册自写图案页里当前已解锁的图案 ID 列表（按条目与页的 `advancement` 判定，不含附属章节）。
- `apparition.component(viewer, key, component, point)`：同 `apparition.text`，内容是文本组件（图案名等翻译键由客户端解析），超出屏宽换行；字模一格按整数个屏幕像素绘制（字号取最接近的可行值）。
- `pattern.manual()`：秋水手册自写图案页收录的全部图案 ID，不看解锁状态。
- `pattern.lockedChapters(player)`：秋水手册里对该玩家还锁着的章节（条目 ID）；进度不存在的占位条目不算。
- `spoiler.reveal(player, chapter, ticks)`：在该玩家的手册里临时放开一个章节。只改客户端的手册锁，不授予进度；计时在客户端（暂停不走），到时锁回并抹掉阅读记录、历史与书签，下线即锁回。见 `spoiler/`、`mixin/spoiler/`。

## 印象

`visual` 注册实体 `autumnfloods:impression`。实体坐标是显示面中心，朝向记在原版 yRot、xRot；iota 与染色剂存在实体同步数据里并随区块保存，实体自身提供咒法学的 iota 能力，史家之纯化与史家之策略直接读写。客户端渲染器在正反两面画内容（背面看也是正读）：图案画法同界面显示屏；文字字号只按显示面高度和行数定，不限宽度，剔除箱随文字宽度横向扩开。参数与范围检查在脚本。

## 隐身

`stealth` 持有深层状态（不持久化，下线即清）和浅层的现身计时。隐身卡在两个提问口上：

- 取实体：咒法学 `EntityIota.getEntity` 对深层玩家返回全服唯一的空壳（`StealthShell`，不加入世界，固定在主世界建筑高度之下，类型显示为 `minecraft:marker`）。iota 载荷不改，解除后旧引用恢复；深层期间保存下来的引用读回是 Null。
- 问旁观：`StealthObserver` 记录服务端线程当前运算的实体。深层在别的实体整个运算（`ServerLevel` 的 `tick`、`rideTick` 调用点）里答“是”，对生物隐藏只在别的生物思考（`serverAiStep`）里答“是”；非玩家生物走基类 `Entity.isSpectator`。不在实体运算里的查找（方块机制、定时脚本、指令）和直接读游戏模式的代码盖不到。隐藏玩家的 `die` 期间摘掉记录，否则别人运算里结算的死亡会跳过掉落。

此外在核心的还有模型与名单过滤、取消自身引起的振动（Forge `VanillaGameEvent`）、深层的受击穿过和对生物的左右键拦截。范围查询走咒法学的统一选取判定（深层与旁观者同样对待）；敌对索敌另用通用接口（`canBeSeenAsEnemy`、目标变更事件、Mob 目标和脑记忆 `ATTACK_TARGET`），不为具体生物另写特判。图案、费用和来源为自己的伤害拦截在脚本。交互拦截放在核心是为了排在 KubeJS 交互回调之前。实体射线另在咒法学 `OpEntityRaycast` 和脚本 `homo:raye` 的候选里排除深层玩家。

## 分身

`soul.run` 造一个 `ServerPlayer`（名字是本体名字倒序），只照抄本体的位置、朝向和姿态，游戏模式用服务器默认，当作临时上线的新玩家：加入世界和在线名单，调用 `body(分身)` 后下线并移除。`main`、`off` 和 `bag`（至多 9 项）每项是本体背包格号、`MoteIota`（分身建好后取至多一组）、物品或 null；下线时物元来的物品退回原物元（记录没了或物品变了则给本体），其余退回本体（原格、空位、脚边）。分身不过 tick、不被任何客户端追踪、不参与区块加载，不收全服广播，玩家数据不存档，成就只读本体的；发下线事件但不发登录事件（整合包会给新玩家发初始套件），也没有常驻书。费用、生命值和施法由调用脚本决定。注入见 `mixin/soul/`。

## 图案计数

`count` 在 `PatternIota` 执行图案处记次数，按玩家 UUID 存主世界数据；法术环、咒灵记主人；分身施法以及分身召出的咒灵、法术环记在分身名下。施法时只在内存累加，刻末、查询（`get`/`all`）和存档时并账；某人某图案首次记数在并账后的刻末（停服时在存档前）在 Forge 总线发 `count.PatternFirstCountEvent`（`getOwner`、`getPlayer`（离线为 null）、`getId`）。秋水手册图案页模板用 `count.client.CountComponent` 显示，打开手册时向服务端取数。

## 升华

`ascend` 按世界时间记到期，状态按 UUID 记在内存（索命白板会清实体持久数据），死亡、登录和停服清除。生命值写入统一拦在 `SynchedEntityData`，只放行 `actuallyHurt` 里的那次写入；另拦最大生命值、未归零时的 `die` 和 `KILLED` 移除。锁定中的最大生命值从锁定时的读数起，随伤害结算实际掉的血一起减少（护甲、吸收挡掉的不算），结束后回到属性现值；生命值不返还。

## 扩栈

`chaos` 的 `ChaosIota` 是跳转 iota 的子类，`size()` 记 -1024，NBT 带 `autumnfloods:chaos` 标记；咒法学的栈上限按各 iota 的 `size()` 求和，所以判定本身无需改动。整栈保存和生成预览时放行单个超过 1024 的列表；单独写入核心、法术书等仍按原版上限。发给客户端的栈预览从栈顶起最多 512 KiB，避免超出网络包上限，只影响显示。脚本调用 `AutumnFloods.chaos.jump`。

## 禁生

各脚本按键的名单存在 KubeJS 服务端持久数据 `autumnfloods:spawn_bans`，禅定用键 `peace`。`spawnban` 在实体加入世界时拦截各键并集内的新生成，包括区块生成自带的生物；读档、跨维度传送和鹦鹉下肩放行。

## 脚本图案与扣费

`script` 实现脚本图案的 `Action`：图案体仍在 `global.PatternOperateMap`，拿到的栈是按需读取的 `ScriptStack`（支持 `push`、`pop`、`splice`、`slice`、下标和遍历，不是真数组，`Array.isArray` 为假），返回值与事故的处理在 Java。`mixin/media` 让玩家环境在费用为 0 时直接返回，不扫背包，也不记媒质统计和消耗进度。`AutumnFloods.media.available(env)`、`pay(env, cost)` 是不动用生命的读取与支付（启迪后也不过度施法）。

## 红石

`signal` 接管按维度的充能表、旧 `homo:redstone_charges` 存档键、到期与邻居通知。脚本保留图案参数和范围校验，只调用完整充能操作。加载和每刻维护通过 KubeJS 的 Java 监听器接入，以保留原来“延迟任务之后执行”的顺序；监听器随 server 脚本重载重新登记。

`getSignal`、`getBestNeighborSignal`、`hasNeighborSignal` 三个查询在 `ServerLevel` 上重写：先取原版与 Forge 的结果，再叠加核心信号。

## 支架与板岩罐

`circle` 注册原来的 `autumnfloodspedestal:pedestal`、`autumnfloodspedestal:slate_jar` 方块、物品和方块实体。支架使用 `data.Core`，罐使用 `attachments[0].items` 和 `ForgeData.autumnfloods_offhand_slot`，保持旧存档和现有掉落表可用。菜单沿用原版三行箱子；Forge 物品能力由自有罐实体提供。

`AutumnFloods.circle` 提供 `assignJar(env, pos)`、`hasJar(env)`、`offhand(env)`、`getOffhandSlot(jar)`、`markOrSwap(jar, first, second)`。图案保留类型、范围、权限和槽位校验；Java 维护库存、标记、法术环取物和染色器扣除。环绑定仍存于施法状态的 `autumnfloods:assigned_slate_jar`，不会强制加载罐所在区块。

空导向石板恢复原类，只有自有支架定义 `has_core`。IoticBlocks 通过公开 API 注册，原有配方、模型、标签和掉落表继续使用。

## 索命

将多部件目标归到父实体后，`AutumnFloods.avada.kill(player, entity, level)` 在服务端每刻末尾依次尝试温和击杀、强制死亡、白板击杀。将死目标下一刻仍在场时，最多快进 256 次自身死亡更新，再按白板原版死亡流程收尾。目标连续两刻不在场才确认退场。三步失败的目标留在世界中。船和矿车走原版破坏，其它非生物普通移除。

`avada` 包持有击杀流程与内部访问。脚本只保留目标规则、分解阶段、费用和图案，索命与万物之终结都调用同一个完整操作。

核心不向 HexCasting 包添加类，不给 Action 添加桥接。

## 代码编辑器

玩家入口是主手拿着秋水手册（`patchouli:guide_book`，书目 `patchouli:autumn_floods`）潜行右击空气或方块（`editor/EditorEntry`）：客户端和服务端都在最高优先级取消这次右击，使手册不翻开、方块不被交互；只有客户端那份发一个无内容的消息，服务端复核玩家在潜行且主手拿着秋水手册后才开编辑器，主副手各触发一次也只开一次。不潜行右击照常翻手册，副手拿手册不触发。脚本也可调用 `AutumnFloods.editor.open(player)` 让玩家打开编辑器，副手物品能存 iota 时直接载入。能编辑什么、能否写入由咒法学的 iota 存储接口决定；目标只限快捷栏和副手里的物品本身。

- 目标是法术书或咒术笔记时标题栏可翻页（法术书与手持翻页同一接口，笔记走 `NotebookService`，不动物品名称），换页清空撤销记录。
- 主、副两个核心。客户端只发意图（选槽位；插入、替换图案；删除、搬动、跨核心复制、剪贴板；撤销重做），操作只指位置，能带来的新内容只有图案。两端用同一套规则（`editor/Edits`）改内容，客户端先行显示。
- 服务端复核两件物品仍在原处、内容与客户端所见一致后写入；一次操作涉及两侧时都能写才写，撤销两边一起还原。把已有内容抄进或跨核心搬进物品时按咒法学的他人真名限制复核（`editor/TrueNames`）。外部改动会作废在途操作并发回现状。
- 改动直接作用在存储标签上（`editor/IotaTree`）；写回时反序列化会走样的 iota（卸载中的实体等）按原标签保存（`editor/StoredIota`）。
- 名称列表（`editor/client/ListView`）两侧共用：多选、拖动、收起内省段和子列表（按内容记住，同一次打开内有效）。
- 代码视图的文字由服务端用 HexParse 导出和解析（`editor/CodeBridge`，规则和配置照 HexParse）。解析任何一处出错就整体不写并报位置。HexParse 文字写不回原样的叶子改用完整精度写法或「保留#n」记号，导出后整段读回核对；起笔方向按原内容沿用。整段保存算名称视图的一步撤销；只要目标物品还在原槽位、页码未变就直接写回，写回前内容在外部变过也照覆盖。停下输入时走同一套检查做一次试解析，不写物品。
- HexParse 的解析费用只在内容确实改变并写进物品时收取；打开、试解析、只改排版都不收。
- 换行和缩进只是排版：按行分词，生成不出缩进项，`tab_N` 与旧内容里的缩进项写回时一并去掉，与 `IndentParsingMode` 无关。注释是否成为 iota 照 HexParse 配置。导出时去掉 `AttachCodeMeta` 添的说明行，再按 `editor/CodeText` 整理格式。
- 玩家的排版记在不可堆叠的核心物品上（NBT `autumnfloods:code`，法术书按页），重新打开时解析结果与现有内容一致才采用；「保留#n」只记指向内容里某项的指纹。单页超过 32000 字节或整件超过 96000 字节不记。
- 代码区（`editor/client/CodeEditor`、`CodeView`）按屏幕像素排版，与界面缩放无关；字号是名称列表的同一档位。西文用打包的 JetBrains Mono（`MonoFont` 自行栅格化），其余字用游戏字体占两格。补全只给图案，收录范围与网格搜索相同，写法由服务端用 HexParse 给出并核对能解析回原图案。
- 图案以外的数据写法列在 `editor/CodeForms`，只在“模板”速查表里选（带参数的插入后选中第一个参数，Tab / Shift+Tab 跳转）；打字补全不列它们，只在用户自己打出 `vec_` 等前缀后给格式提示和取坐标。字符串下有物品、方块、实体三个子选项：插入一对引号后在引号里按中文名、拼音或 ID 搜注册项（带图标），选中换成带命名空间的完整 ID，物品另可取主手物品；不再提供 `type/` 写法，服务端逐条用样例试解析，读不出应有类型的不给；新增写法在这里登记并补语言键。`vec_`、`num_` 里写不成数的部分算解析错误（HexParse 会当作 0）。脚下、眼睛、准星 32 格内方块坐标（按弓箭手之馏化取方块中心）和主手物品 ID 向服务端现取。速查表每行只留名称、写法和一句说明，只列常用写法；`prop_`、`myprop_`、`mask_`、垃圾等仍可手打，解析、写回和前缀的格式提示保留。
- 默认格式只按结构换行（内省与反思、列表、注释、空行），不限行宽。
- 网格是一个嵌入的 `GuiSpellcasting`：经 `StaffAccess` 的 `embed` 接走画完的图案，不施放。

## 图案补全

`patternsearch` 的思路来自 Hexcessible。

- 搜索包含动作注册表的全部图案。打了动作标签 `autumnfloods:search_blacklist` 的不进搜索（名单在 `kubejs/server_scripts/pattern/tags.js`），画出和悬停照常认得。每世界随机笔顺的图案不搜也不认。
- 说明取 `patchouli:autumn_floods` 的图案页，没有则取 `hexcasting:thehexbook` 的，都没有只显示名称和笔顺。只有秋水手册收录的图案按其条目解锁。手册内容重载时重建索引。
- 按笔画现场解释的图案只认簿记员和手画数字，由 `SpecialPatterns` 照服务端规则另认（服务端处理器要施法环境），升级咒法学时对照。
- 数字由 `NumberStrokes` 搜一个不自交的图案，只收整数和能连续减半得到的小数；长到屏幕放不下的不给。
- 拼音匹配反射调用 JECharacters；查找或调用出错时记一条日志警告并停用，搜索按普通匹配继续。
- 法杖界面会话只接管独占屏幕的法杖界面；空闲时只拦 W、S、A、D、空格（不带修饰键），其余按键和字符留给原界面与其他模组。
- 搜索框用滚轮选候选、左右键切换说明、Tab 确认。空闲时 W、S 平移网格，空格翻手册，A 消解、D 清空。A、D 不经施法，由 `staff/StaffEdit` 改服务端法杖数据后回发界面内容：A 在内省外只去掉栈顶、画布不动；内省中考察待生效时只撤考察，否则走 `OpUndo.operateInParens`，并抹掉最后画的图案；D 同潜行右键法杖。

编译依赖包含 Patchouli。

## 随附的第三方文件

- `assets/autumnfloods/font/jetbrains_mono_regular.ttf`、`jetbrains_mono_ofl.txt`：JetBrains Mono Regular 与其 SIL OFL 1.1 许可文本，取自 https://github.com/JetBrains/JetBrainsMono 标签 `v2.304` 的 `fonts/ttf/JetBrainsMono-Regular.ttf`（273900 字节）和 `OFL.txt`（4399 字节），仅改了文件名。SHA-256 锁在 `dependencies.sha256`：字体 `a0bf60ef0f83c5ed4d7a75d45838548b1f6873372dfac88f71804491898d138f`，许可文本 `30f0c136e3c88e422d0791acd97238870f9054a9729bc34cf2ff0d4ed8cac4ad`，构建时校验。

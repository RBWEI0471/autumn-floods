StartupEvents.registry('hexcasting:action', e => {
    function registerPatternWrap(seq, dir, id) {
        let resourceKey = 'homo:' + id
        let pattern = HexPattern.fromAngles(seq, dir)
        e.custom(resourceKey, ActionRegistryEntry(pattern, new ActionJS(id, pattern)))
    }
    
    // 拒斥
    registerPatternWrap('edwdwdewdwd', HexDir.NORTH_EAST, 'guard')

    // 日耀
    registerPatternWrap('qaqww', HexDir.NORTH_WEST, 'light_source')
    // 月虹
    registerPatternWrap('qaew', HexDir.SOUTH_WEST, 'light_prism')
    // 天枢
    registerPatternWrap('qaewqde', HexDir.SOUTH_WEST, 'light_mirror')
    // 星等
    registerPatternWrap('edeww', HexDir.NORTH_EAST, 'light_disperse')
    // 辰极
    registerPatternWrap('edqw', HexDir.SOUTH_EAST, 'light_shift')

    // 时停
    registerPatternWrap('qaeawedwdwwwawaqwdqde', HexDir.NORTH_WEST, 'stop')

// 卓越

    // 剥离意识
    registerPatternWrap('aeqqqeqqwqwqwqeqqqeqqqad', HexDir.SOUTH_WEST, 'enlightenment')
    // 溯游
    registerPatternWrap('wewdwewwqaqqwedeweewaqwedewwqwwedewwqeewaqawwedewewewdwewewedeweewaqwedewwqwwedewwqeeewedewewewdwewewedewwaqawewaqwedewwqwwedewwqeeewedew', HexDir.SOUTH_WEST, 'media')

// 栈操作

    // 标签之纯化
    registerPatternWrap('dwedewq', HexDir.EAST, 'get_tag')
    // 标签之馏化
    registerPatternWrap('dwedewd', HexDir.EAST, 'has_tag')
    // 判空之纯化
    registerPatternWrap('wwaqqqq', HexDir.NORTH_EAST, 'is_air')
    // 占位之纯化
    registerPatternWrap('wwaqqqqe', HexDir.NORTH_EAST, 'replaceable')
    // 推敲之纯化
    registerPatternWrap('wwaqqqqee', HexDir.NORTH_EAST, 'shape')
    // 俯仰之纯化
    registerPatternWrap('wd', HexDir.EAST, 'head')
    // 锚定之纯化
    registerPatternWrap('aawddedqeeeeqd', HexDir.EAST, 'entity_age')
    // 制图之馏化
    registerPatternWrap('qqaawwqa', HexDir.SOUTH_WEST, 'exhaustive')
    // 干涉之纯化
    registerPatternWrap('qae', HexDir.SOUTH_WEST, 'range')
    // 累进之策略
    registerPatternWrap('dwqae', HexDir.EAST, 'data_add')
    // 消减之策略
    registerPatternWrap('awedq', HexDir.WEST, 'data_sub')
    // 计量之精思
    registerPatternWrap('dqae', HexDir.EAST, 'data_get')
    // 覆写之纯化
    registerPatternWrap('aedq', HexDir.WEST, 'data_set')
    // 博尔颂之策略
    registerPatternWrap('qaeede', HexDir.WEST, 'id_write')
    // 密米尔之纯化
    registerPatternWrap('edqqaq', HexDir.EAST, 'id_read')
    // 手性之精思
    registerPatternWrap('wdde', HexDir.SOUTH_WEST, 'get_hand')
    // 物性之精思
    registerPatternWrap('waaq', HexDir.SOUTH_EAST, 'get_hand_slot')
    // 潜行之纯化
    registerPatternWrap('qad', HexDir.SOUTH_WEST, 'shift')
    // 射线之提整
    registerPatternWrap('dwaad', HexDir.EAST, 'ray_block')
    // 光圈之提整
    registerPatternWrap('dwaadq', HexDir.EAST, 'circle_block')
    // 对焦之提整
    registerPatternWrap('dwaade', HexDir.EAST, 'rectangle_block')
    // 风蚀之提整
    registerPatternWrap('qwddw', HexDir.SOUTH_WEST, '_nbt_')
    // 实体之纯化：非玩家
    registerPatternWrap('qqqqqwdedd', HexDir.SOUTH_EAST, 'get_entity/not_player')
    // 区域之馏化：方块
    registerPatternWrap('qqqqqwdeddwww', HexDir.SOUTH_EAST, 'zone_block')
    // 勘探之提整
    registerPatternWrap('wwa', HexDir.SOUTH_EAST, 'found')
    // 限有之精思
    registerPatternWrap('edwaq', HexDir.NORTH_EAST, 'stack/size')
    // 实存之精思
    registerPatternWrap('qedwaqe', HexDir.EAST, 'stack/all_size')
    // 天光之纯化
    registerPatternWrap('eeee', HexDir.EAST, 'sky')
    // 维度之精思
    registerPatternWrap('dwaq', HexDir.EAST, 'world')
    // 骑手之精思
    registerPatternWrap('edwwde', HexDir.WEST, 'ride_bool')
    // 侦察之精思
    registerPatternWrap('qqqq', HexDir.WEST, 'raye')
    // 建筑之精思
    registerPatternWrap('qqqqa', HexDir.WEST, 'rayb')
    // 数读之纯化
    registerPatternWrap('qeeeeed', HexDir.EAST, 'num_read')
    // 数写之纯化
    registerPatternWrap('eqqqqqa', HexDir.EAST, 'num_write')
    // 书签之策略
    registerPatternWrap('waqqqq', HexDir.SOUTH_WEST, 'page_to')
    // 书签之纯化
    registerPatternWrap('wdeeed', HexDir.SOUTH_EAST, 'page_num')
    // 落笔之精思
    registerPatternWrap('waqqqa', HexDir.SOUTH_WEST, 'page_highest')
    // 页码之精思
    registerPatternWrap('wdeeee', HexDir.SOUTH_EAST, 'page_name')
    // 波谱之纯化
    registerPatternWrap('qaeqde', HexDir.SOUTH_WEST, 'iota_str')
    // 数符之纯化
    registerPatternWrap('edewqa', HexDir.NORTH_WEST, 'num_to_str')
    // 符数之纯化
    registerPatternWrap('dewqaq', HexDir.NORTH_EAST, 'str_to_num')
    // 临摹之纯化
    registerPatternWrap('wwaaq', HexDir.SOUTH_EAST, 'pat_num')
    // 描摹之纯化
    registerPatternWrap('wwdde', HexDir.SOUTH_WEST, 'num_pat')
    // 译名之纯化
    registerPatternWrap('qaeedeee', HexDir.SOUTH_WEST, 'id_to_display_name')
    // 译号之纯化
    registerPatternWrap('qawedeaq', HexDir.SOUTH_WEST, 'display_name_to_id')
    // 地势之纯化
    registerPatternWrap('qaqqqq', HexDir.EAST, 'block_id')
    // 地貌之纯化
    registerPatternWrap('qaqqqqqe', HexDir.EAST, 'block_state')
    // 地质之纯化
    registerPatternWrap('qaqqqqqee', HexDir.EAST, 'block_data')
    // 探知之纯化
    registerPatternWrap('dwdwwdww', HexDir.NORTH_EAST, 'comparator_read')
    // 观物之纯化
    registerPatternWrap('awdee', HexDir.WEST, 'slot_name')
    // 分物之纯化
    registerPatternWrap('aawdee', HexDir.NORTH_EAST, 'slot_count')
    // 格物之纯化
    registerPatternWrap('qaawdee', HexDir.EAST, 'slot_nbt')
    // 名相之纯化
    registerPatternWrap('aqawdewd', HexDir.NORTH_WEST, 'entity_name')
    // 法相之纯化
    registerPatternWrap('aqawdewdd', HexDir.NORTH_WEST, 'entity_nbt')
    // 遥感之纯化
    registerPatternWrap('dewdwedeeedwwwde', HexDir.NORTH_EAST, 'mind')
    // 标位之馏化
    registerPatternWrap('wdewdqdwe', HexDir.EAST, 'all_index')
    // 选择之馏化
    registerPatternWrap('dweeewd', HexDir.NORTH_WEST, 'all_index_of')
    // 等差之纯化
    registerPatternWrap('qwaeawqa', HexDir.NORTH_WEST, 'range_list')
    // 等差之提整
    registerPatternWrap('ewdqdwed', HexDir.SOUTH_WEST, 'sequence_list')
    // 因数之纯化
    registerPatternWrap('dedwqaeaqeeqaeaq', HexDir.NORTH_EAST, 'factorize')
    // 重组之纯化
    registerPatternWrap('qwed', HexDir.NORTH_WEST, 'transposed_list')
    // 移植之提整
    registerPatternWrap('wqwaeawqw', HexDir.NORTH_WEST, 'insert')
    // 选拔之馏化
    registerPatternWrap('qaeaqwd', HexDir.NORTH_WEST, 'uiua_take')
    // 清洗之馏化
    registerPatternWrap('qaeaqda', HexDir.NORTH_WEST, 'uiua_drop')
    // 轮转之馏化
    registerPatternWrap('qaeaqweeee', HexDir.NORTH_WEST, 'uiua_rotate')
    // 演绎之纯化
    registerPatternWrap('qaeaqeaa', HexDir.NORTH_WEST, 'uiua_where')
    // 空值之精思
    registerPatternWrap('eaaea', HexDir.NORTH_WEST, 'empty_dict')
    // 键表之纯化
    registerPatternWrap('dqwaeawq', HexDir.SOUTH_WEST, 'dict_keys')
    // 值表之纯化
    registerPatternWrap('wqwaeawq', HexDir.NORTH_WEST, 'dict_vals')
    // 键值之纯化
    registerPatternWrap('dqwaeawqd', HexDir.SOUTH_WEST, 'dict_ents')
    // 判别哨卫
    registerPatternWrap('waeawaedade', HexDir.EAST, 'isgreatersent')
    // 反观
    registerPatternWrap('deee', HexDir.NORTH_WEST, 'requote')
    // 入栈之策略
    registerPatternWrap('wdwddwe', HexDir.EAST, 'stack/push')
    // 出栈之策略
    registerPatternWrap('wawaawq', HexDir.WEST, 'stack/pop')
    // 单引之精思
    registerPatternWrap('waawaqwe', HexDir.EAST, 'mark_a')
    // 双引之精思
    registerPatternWrap('waawaqwed', HexDir.EAST, 'mark_b')

// 法术

    // 指派
    registerPatternWrap('dqdwdqdeedeqdd', HexDir.EAST, 'assign_jar')

    // 伊西斯之策略
    registerPatternWrap('qaawedee', HexDir.EAST, 'split_soul')

    // 印象
    registerPatternWrap('wwdedwaqwed', HexDir.EAST, 'impression')
    // 屏蔽
    registerPatternWrap('qqqqqadewqaqwqedwwwde', HexDir.EAST, 'silence')
    // 虚化
    registerPatternWrap('ewwdewdwewdaqadaqwwweda', HexDir.EAST, 'phase')
    // 凭依
    registerPatternWrap('aqawdwaqawdd', HexDir.NORTH_WEST, 'wisp_view')
    // 契约
    registerPatternWrap('wddedqdwddedqdwddedq', HexDir.EAST, 'contract')

    // 幻化
    registerPatternWrap('aqwedqdedawqqeedqddawqaqqq', HexDir.NORTH_WEST, 'illusion')

    // 发射
    registerPatternWrap('ddwawad', HexDir.NORTH_WEST, 'dispenser')
    // 囚禁
    registerPatternWrap('dedwdwwwwqdeqedqwdwdedwweaqqwewqqaeawwd', HexDir.EAST, 'imprison')
    // 凝视
    registerPatternWrap('wwedewqaaq', HexDir.SOUTH_EAST, 'ender_pearl')
    // 寻思
    registerPatternWrap('waqwawad', HexDir.NORTH_EAST, 'backpack')
    // 傀影
    registerPatternWrap('ddwedewdd', HexDir.WEST, 'simulation')
    // 拆解
    registerPatternWrap('qaqqqqqwqqqeqqqeqqq', HexDir.SOUTH_EAST, 'uncrafting')
    // 明晰
    registerPatternWrap('eeedeee', HexDir.NORTH_EAST, 'grid')
    // 阐述
    registerPatternWrap('dq', HexDir.EAST, 'tell')
    // 瘟疫
    registerPatternWrap('qeeqweewweedqewqqe', HexDir.NORTH_WEST, 'plague')
    // 交互
    registerPatternWrap('qqqqe', HexDir.WEST, 'right_click')
    // 使用
    registerPatternWrap('eeeeq', HexDir.EAST, 'left_click')
    // 观测
    registerPatternWrap('aawwawa', HexDir.NORTH_WEST, 'chunk')
    // 观测之纯化
    registerPatternWrap('awwawa', HexDir.SOUTH_WEST, 'chunk_state')
    // 滴定之策略
    registerPatternWrap('qqqqqeawawaqa', HexDir.EAST, 'titrate')
    // 撕裂
    registerPatternWrap('wwewwedeadwdaedewweww', HexDir.SOUTH_EAST, 'tear')
    // 飞升
    registerPatternWrap('ewaad', HexDir.EAST, 'high')
    // 标识
    registerPatternWrap('dwwedwe', HexDir.EAST, 'tags')
    // 命名
    registerPatternWrap('dwede', HexDir.EAST, 'name')
    // 怨戾
    registerPatternWrap('weeeweedwaqaaq', HexDir.EAST, 'control')
    // 炼化
    registerPatternWrap('eeeeeddwdwd', HexDir.NORTH_WEST, 'effect')
    // 视向
    registerPatternWrap('wad', HexDir.SOUTH_EAST, 'yaw')
    // 示现
    registerPatternWrap('wddeaeddw', HexDir.SOUTH_WEST, 'vex')
    // 充能
    registerPatternWrap('qaqwwwaqww', HexDir.EAST, 'redstone_charge')
    // 思绪
    registerPatternWrap('wawwaawq', HexDir.SOUTH_WEST, 'eye')
    // 视象
    registerPatternWrap('wawwaaw', HexDir.SOUTH_WEST, 'eye_shape')
    // 蚀刻
    registerPatternWrap('wawwaawe', HexDir.SOUTH_WEST, 'eye_style')
    // 箭矢
    registerPatternWrap('awwwqaqw', HexDir.SOUTH_WEST, 'arrow')
    // 骑乘
    registerPatternWrap('qaeeaq', HexDir.SOUTH_WEST, 'ride')
    // 时序
    registerPatternWrap('eawdwawdq', HexDir.SOUTH_WEST, 'again')
    // 湮灭
    registerPatternWrap('edeeeee', HexDir.SOUTH_WEST, 'annihilation')
    // 制作试剂瓶
    registerPatternWrap('qaqwedeeeeweewee', HexDir.EAST, 'battery')
    // 造物
    registerPatternWrap('aeaeaeaeaea', HexDir.WEST, 'artifact')
    // 禅定
    registerPatternWrap('eewdeqqwedewwded', HexDir.SOUTH_EAST, 'peace')
    // 取样
    registerPatternWrap('qaqqqqqeawqwadaeqqqea', HexDir.EAST, 'coring')
    
// 其他

    // 画布
    registerPatternWrap('wawwawaa', HexDir.SOUTH_WEST, 'prototype/canvas_open')
    // 屏幕
    registerPatternWrap('wawwawaaw', HexDir.SOUTH_WEST, 'prototype/canvas_display')
    // 入口
    registerPatternWrap('wawwawaawa', HexDir.SOUTH_WEST, 'prototype/canvas_input')
    // 选择
    registerPatternWrap('wawwawaawq', HexDir.SOUTH_WEST, 'prototype/canvas_checkbox')
    // 按钮
    registerPatternWrap('wawwawaawe', HexDir.SOUTH_WEST, 'prototype/canvas_button')
    // 画布之纯化
    registerPatternWrap('wawwaqaaqa', HexDir.SOUTH_WEST, 'prototype/canvas_read')
    // 画布之策略
    registerPatternWrap('wawwaqdded', HexDir.SOUTH_WEST, 'prototype/canvas_write')

    // 斡维
    registerPatternWrap('wwwdwdwwwaawa', HexDir.SOUTH_WEST, 'rotate')
    // 检验
    registerPatternWrap('edeedqdweee', HexDir.SOUTH_EAST, 'recipes')
    // 补货
    registerPatternWrap('wwedewqqqqqwed', HexDir.WEST, 'restock')
    // 让度
    registerPatternWrap('wwqaqweeeeewqa', HexDir.EAST, 'merge')
    // 集成
    registerPatternWrap('qaqqaeawqqq', HexDir.SOUTH_WEST, 'recipe')
    // 上传
    registerPatternWrap('eaqaweeeee', HexDir.WEST, 'cloud')
    // 下载
    registerPatternWrap('qdedwqqqqq', HexDir.WEST, 'download')
    // 重新充能
    registerPatternWrap('waqqqqqwaeaeaeaeaea', HexDir.EAST, 'charge')
    // 质元之精思
    registerPatternWrap('qaqdqaqdqaq', HexDir.NORTH_WEST, 'motes')
    // 合质之精思
    registerPatternWrap('wwaqqwdedwqq', HexDir.EAST, 'get_all_motes')
    // 合质之纯化
    registerPatternWrap('wwdeewaqawee', HexDir.EAST, 'get_contained_motes')
    // 冲积之提整
    registerPatternWrap('eeeeedewdwd', HexDir.NORTH_EAST, 'get_contain')
    // 容止
    registerPatternWrap('eeeeedwwdwd', HexDir.EAST, 'contain_contain')
    // 物流
    registerPatternWrap('eeeeedawdwd', HexDir.SOUTH_WEST, 'contain_mote')
    // 枢送
    registerPatternWrap('eeeeedqwdwd', HexDir.SOUTH_EAST, 'mote_contain')
    // 唯识
    registerPatternWrap('qdeddwdeweeewe', HexDir.EAST, 'ever_read')
    // 我执
    registerPatternWrap('eaqaawaqwqqqwq', HexDir.EAST, 'ever_write')
    // 忘川
    registerPatternWrap('wwaqqqaqqqqqwq', HexDir.EAST, 'ever_dele')
    // 秋水
    registerPatternWrap('wwdeeedeeeeewe', HexDir.EAST, 'ever_meta')
    // 匝格瑞俄斯之策略
    registerPatternWrap('wawqwaqawqwaa', HexDir.SOUTH_WEST, 'event')
    // 厄科之策略
    registerPatternWrap('deaqqeawqwqwqwqwq', HexDir.SOUTH_EAST, 'echo')
    // 海奎特之策略
    registerPatternWrap('wdwadad', HexDir.NORTH_EAST, 'while')
    // 狄俄尼索斯之策略
    registerPatternWrap('qqqqqweeeee', HexDir.NORTH_WEST, 'forever')
    // 厄洛斯之策略
    registerPatternWrap('qqqwddwd', HexDir.WEST, 'key')
    // 法玛之策略
    registerPatternWrap('qqqwaawa', HexDir.WEST, 'link')
    // 修普诺斯之策略
    registerPatternWrap('dqa', HexDir.EAST, 'time')
    // 赫柏之策略
    registerPatternWrap('eedqa', HexDir.SOUTH_WEST, 'depth')
    // 克洛托之策略
    registerPatternWrap('dwdd', HexDir.EAST, 'let_in')
    // 拉克西丝之馏化
    registerPatternWrap('dwaa', HexDir.EAST, 'let_read')
    // 阿特洛波斯之纯化
    registerPatternWrap('ewaa', HexDir.EAST, 'let_out')
    // 卡厄斯之策略
    registerPatternWrap('ewdqdwedqdedd', HexDir.SOUTH_WEST, 'otherworld')
    
// 卓越

    // 爆破
    registerPatternWrap('eeeeeqdwdwawdwdwawdwdwa', HexDir.NORTH_EAST, 'creeper')
    // 流转
    registerPatternWrap('wwwwwawwwwwawwwqwwwawwwwwawwwwwaqwqdqdqdqdwedeewq', HexDir.WEST, 'focus')
    // 旅者传送
    registerPatternWrap('aawqqaqwdwqaqq', HexDir.NORTH_EAST, 'pos')
    // 万物之终结
    registerPatternWrap('aeeeea', HexDir.EAST, 'omega')
    // 俄罗斯轮盘
    registerPatternWrap('qaqqqqqewewwwwwwwdeqeeedeewwwwawdedqqqwqeqwqwawaed', HexDir.EAST, 'roulette')
    // 反制
    registerPatternWrap('wqwawqwweeeqeewqweeqeeedeeeqeewqweeqeedqweqqqewqqweqqqewaawdwqwdwwwdwqwdw', HexDir.NORTH_EAST, 'reflection')
    // 溯洄
    registerPatternWrap('edewwqqqawwwaqawqwawqewwaqqqwwedewwewaqawqwawqewwaqqqwwedewwewaqawqwawqeew', HexDir.NORTH_WEST, 'the_spirit')
    // 升华
    registerPatternWrap('daqwawqdqwqaeqdqeaqwqaqwwddwdweqedweweqwqeqeaeqeqwqewewdeqewaeeqwdadwqeedqdawwadqwwddw', HexDir.SOUTH_WEST, 'infinite')
    // 忘我
    registerPatternWrap('wqewqwweqwwwwwwwewweewwqewwewwwwewwwweqeewwewwwwwewqwweewewww', HexDir.EAST, 'stealth')
    // 全视
    registerPatternWrap('wwwdwwwdwewdwdwewwwewewewawqwawwwewewwwwwdwwdwdwewdwqdwwwwwewewwwawawwwewewwwwwdwwdwdwewdwqdwwwwwewewwwawqwawewewew', HexDir.NORTH_WEST, 'eye_of_providence')
    // 阿瓦达索命
    registerPatternWrap('wwwewwwwewwwwewwwewqaqwqaeqwweweeweeewdqeewwqedqqqqedwewqwewdeqqqqwqwqwwwqqqqqaeqwwqwqdqqeqwqwwawwdedwwawwqwdwewwewwewqeq', HexDir.NORTH_WEST, 'avada_kedavra')
    // 罅隙
    registerPatternWrap('wwwwwqwwwwwqwwwwwqwwwwwqwwwwwqwwwwwawwwwwqwwawwqwwqwwqwwqwwqwedewwwewwwedwaewwwedwewwqawwqeewwwedwwaewawwqawwweeeawqeeewwewdedwewwewdedwewwewdedwewweqewwewdedwewweaw', HexDir.SOUTH_WEST, 'space')
    // 冲刺（聚变）
    registerPatternWrap('wewqwwwaqwwawwwqwawqwqwqwqwqwwqqqqwqwedeeeweqedwewweeedwwwwwweweqwqwawq', HexDir.EAST, 'kcit')
})

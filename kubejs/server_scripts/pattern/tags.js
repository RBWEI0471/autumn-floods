// priority: -3
//法术标签
let removeList = [
    "hexcasting:lightning",
    "hexcasting:create_lava",
    "hexcasting:potion/regeneration",
    "hexcasting:potion/night_vision",
    "hexcasting:potion/absorption",
    "hexcasting:potion/haste",
    "hexcasting:potion/strength",
    "hexcasting:teleport/great",
    "hexcasting:flight",
    "hexcasting:craft/battery",
    "hexcasting:summon_rain",
    "hexcasting:dispel_rain",
    "hexal:wisp/consume",
    "hexal:wisp/seon/set",
    "hexcasting:sentinel/create/great",
    "hexoverpowered:yjsp_media",
    "hexparse:compile",
    "hexal:tick",
    "hexoverpowered:factor_cut",
    "hexcasting:brainsweep",
    "hexal:gate/make",
    "hexflow:for_range/floodfill",
    "hexflow:for_range/floodfill/pure"
]

// 溯洄和万物之终结无需领悟。
let addList = [
    "homo:avada_kedavra",
    "homo:infinite",
    "homo:space",
    "homo:kcit",
    "homo:reflection",
    "homo:focus",
    "homo:stealth",
    "homo:eye_of_providence"
]

let enlightenList = [
    "homo:media"
]

let tags = [
    'hexcasting:can_start_enlighten',
    'hexcasting:requires_enlightenment',
    'hexcasting:per_world_pattern'
]

ServerEvents.tags("hexcasting:action", e => {
    tags.forEach(tag => {
        removeList.forEach(id => e.remove(tag, id))
        
        enlightenList.forEach(id => e.add(tag, id))
    })
    addList.forEach(id => e.add('hexcasting:requires_enlightenment', id))
})

// ——图案搜索黑名单——
// 名单里的图案不进法杖搜索，画出和悬停照常认得；增删一行即可，/reload 后生效。
// 初始内容是秋水手册没有收录的图案。
let searchBlacklist = [
    "caduceus:eval/control_at",
    "caduceus:eval/prompt_at",
    "caduceus:read/mark/iota",
    "caduceus:read/mark/local",
    "caduceus:write/mark/local",
    "hexal:breath",
    "hexal:everbook/delete",
    "hexal:everbook/read",
    "hexal:everbook/toggle_macro",
    "hexal:everbook/write",
    "hexal:link",
    "hexal:link/comm/clear",
    "hexal:link/comm/close_transmit",
    "hexal:link/comm/num",
    "hexal:link/comm/open_transmit",
    "hexal:link/comm/read",
    "hexal:link/comm/send",
    "hexal:link/get",
    "hexal:link/get_index",
    "hexal:link/num",
    "hexal:link/others",
    "hexal:link/unlink",
    "hexal:link/unlink/others",
    "hexal:mote/contained/get",
    "hexal:mote/contained_type/get",
    "hexal:mote/craft/preview",
    "hexal:mote/use_on",
    "hexal:tick",
    "hexal:wisp/move/target/get",
    "hexal:wisp/owner",
    "hexal:wisp/seon/get",
    "hexal:wisp/seon/set",
    "hexal:wisp/transfer/allow",
    "hexal:wisp/transfer/disallow",
    "hexal:wisp/transfer/others/allow",
    "hexal:wisp/transfer/others/disallow",
    "hexal:wisp/trigger/comm",
    "hexcasting:brainsweep",
    "hexcasting:compare_block/lenient",
    "hexcasting:compare_block/strict",
    "hexcasting:compare_entity",
    "hexcasting:compare_item/lenient",
    "hexcasting:compare_item/strict",
    "hexcasting:const/double/tau",
    "hexcasting:const/vec/nx",
    "hexcasting:const/vec/ny",
    "hexcasting:const/vec/nz",
    "hexcasting:const/vec/px",
    "hexcasting:const/vec/py",
    "hexcasting:const/vec/pz",
    "hexcasting:craft/artifact",
    "hexcasting:craft/battery",
    "hexcasting:craft/cypher",
    "hexcasting:craft/trinket",
    "hexcasting:edify",
    "hexcasting:explode",
    "hexcasting:explode/fire",
    "hexcasting:extinguish",
    "hexcasting:get_entity/player",
    "hexcasting:readable",
    "hexcasting:readable/entity",
    "hexcasting:recharge",
    "hexcasting:type_equals",
    "hexcasting:type_not_equals",
    "hexcasting:writable",
    "hexcasting:writable/entity",
    "hexcasting:zone_entity/player",
    "hexflow:fsm",
    "hexflow:inf_loop",
    "hexflow:weak_escape",
    "hexoverpowered:factor_cut",
    "hexoverpowered:get_personal_media",
    "hexoverpowered:get_personal_media_max",
    "hexoverpowered:mind_patterns",
    "hexoverpowered:mind_stack/pop",
    "hexoverpowered:mind_stack/push",
    "hexoverpowered:mind_stack/size",
    "hexoverpowered:yjsp_media",
    "hexparse:donate",
    "hexparse:learn_patterns",
    "moreiotas:altadd",
    "moreiotas:get_entity/type",
    "moreiotas:item/inventory/items",
    "moreiotas:item/inventory/stacks",
    "moreiotas:item/main_hand",
    "moreiotas:item/make",
    "moreiotas:item/off_hand",
    "moreiotas:item/prop/size/set",
    "moreiotas:string/action",
    "moreiotas:string/chat/all",
    "moreiotas:string/name/get",
    "moreiotas:string/name/set",
    "moreiotas:type/entity",
    "moreiotas:type/iota",
    "moreiotas:type/item_held",
    "moreiotas:type/to_item",
    "moreiotas:zone_entity/not_type",
    "moreiotas:zone_entity/type"
]

ServerEvents.tags("hexcasting:action", e => {
    searchBlacklist.forEach(id => e.add("autumnfloods:search_blacklist", id))
})

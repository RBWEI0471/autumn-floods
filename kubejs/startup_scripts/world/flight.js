// 虚空飞行
const AUTUMN_VOID_FLIGHT = 'autumn:void'

// 在虚空时登记飞行并原地悬停，不在时撤销；别的飞行来源由核心裁决。
global.autumnVoidFlight = player => {
    if (String(player.level.dimension) !== 'minecraft:void') {
        AutumnFloods.flight.revoke(player, AUTUMN_VOID_FLIGHT)
        return
    }
    AutumnFloods.flight.grant(player, AUTUMN_VOID_FLIGHT)
    AutumnFloods.flight.hover(player)
}

ForgeEvents.onEvent('net.minecraftforge.event.entity.player.PlayerEvent$PlayerChangedDimensionEvent', event => {
    global.autumnVoidFlight(event.entity)
})

ForgeEvents.onEvent('net.minecraftforge.event.entity.player.PlayerEvent$PlayerLoggedInEvent', event => {
    global.autumnVoidFlight(event.entity)
})

ForgeEvents.onEvent('net.minecraftforge.event.entity.player.PlayerEvent$PlayerRespawnEvent', event => {
    global.autumnVoidFlight(event.entity)
})

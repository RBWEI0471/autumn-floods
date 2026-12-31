// priority:10

global.PatternOperateMap = global.PatternOperateMap || {}

function displayNameConversion(stack, env, reverse) {
    let args = new Args(stack, 1)
    let text = reverse ? String(args.string(0)) : RL(args.string(0))
    let result = global.afDisplayNameLookup(env.caster, text, reverse)
    stack.push(result == null ? NullIota() : StringIota.makeUnchecked(result))
}

global.PatternOperateMap['id_to_display_name'] = (stack, env) => displayNameConversion(stack, env, false)
global.PatternOperateMap['display_name_to_id'] = (stack, env) => displayNameConversion(stack, env, true)

function afListValues(list) {
    let values = []
    let iterator = list.iterator()
    while (iterator.hasNext()) values.push(iterator.next())
    return values
}

// 移植之提整
global.PatternOperateMap['insert'] = stack => {
    let args = new Args(stack, 3)
    let input = afListValues(args.list(0))
    let index = OperatorUtils.getPositiveIntUnder(args.data, 1, input.length, 3)
    let replacement = afListValues(args.list(2))
    stack.push(ListIota(input.slice(0, index).concat(replacement, input.slice(index + 1))))
}

function afTakeOrDrop(stack, take) {
    let args = new Args(stack, 2)
    let input = afListValues(args.list(0))
    let selection = OperatorUtils.getLongOrList(args.data, 1, 2)
    let number = selection.left()
    if (number.isPresent()) {
        let count = Number(number.get())
        let cutoff = Math.min(Math.abs(count), input.length)
        let from = count < 0 ? input.length - cutoff : 0
        let to = from + cutoff
        stack.push(ListIota(take ? input.slice(from, to) : input.slice(0, from).concat(input.slice(to))))
        return
    }

    let indices = afListValues(selection.right().get()).map(iota => {
        if (!(iota instanceof DoubleIota)) throw MishapInvalidIota.ofType(iota, 0, 'int_list')
        let index = Math.round(iota.getDouble())
        if (!Number.isFinite(index) || index < 0 || index >= input.length) {
            throw MishapInvalidIota.of(iota, 0, 'int.positive.less', input.length)
        }
        return index
    })
    if (take) stack.push(ListIota(indices.map(index => input[index])))
    else {
        let removed = new Set(indices)
        stack.push(ListIota(input.filter((iota, index) => !removed.has(index))))
    }
}

// 选拔之馏化、清洗之馏化
global.PatternOperateMap['uiua_take'] = stack => afTakeOrDrop(stack, true)
global.PatternOperateMap['uiua_drop'] = stack => afTakeOrDrop(stack, false)

// 轮转之馏化
global.PatternOperateMap['uiua_rotate'] = stack => {
    let args = new Args(stack, 2)
    let input = afListValues(args.list(0))
    let count = OperatorUtils.getPositiveInt(args.data, 1, 2)
    let split = input.length === 0 ? 0 : input.length - count % input.length
    stack.push(ListIota(input.slice(split).concat(input.slice(0, split))))
}

// 演绎之纯化
global.PatternOperateMap['uiua_where'] = stack => {
    let input = afListValues(new Args(stack, 1).list(0))
    let output = []
    for (let i = 0; i < input.length; i++) {
        if (input[i].isTruthy()) output.push(DoubleIota(i))
    }
    stack.push(ListIota(output))
}

let $AutumnDictionaryIota = Java.loadClass('com.yhy.autumnfloods.hex.DictionaryIota')

function afDictionaryArgument(stack) {
    let value = new Args(stack, 1).get(0)
    if (!(value instanceof $AutumnDictionaryIota)) {
        throw MishapInvalidIota.of(value, 0, 'class.map')
    }
    return value
}

// 空值之精思
global.PatternOperateMap['empty_dict'] = stack => {
    stack.push(new $AutumnDictionaryIota())
}

// 键表之纯化
global.PatternOperateMap['dict_keys'] = stack => {
    stack.push(afDictionaryArgument(stack).keys())
}

// 值表之纯化
global.PatternOperateMap['dict_vals'] = stack => {
    stack.push(afDictionaryArgument(stack).values())
}

// 键值之纯化
global.PatternOperateMap['dict_ents'] = stack => {
    stack.push(afDictionaryArgument(stack).pairs())
}

// 字典与列表对原有图案的重载。
StartupEvents.registry('hexcasting:arithmetic', event => {
    let Arithmetic = Java.loadClass('at.petrak.hexcasting.api.casting.arithmetic.Arithmetic')
    let OperatorBasic = Java.loadClass('at.petrak.hexcasting.api.casting.arithmetic.operator.OperatorBasic')
    let IotaPredicate = Java.loadClass('at.petrak.hexcasting.api.casting.arithmetic.predicates.IotaPredicate')
    let IotaMultiPredicate = Java.loadClass('at.petrak.hexcasting.api.casting.arithmetic.predicates.IotaMultiPredicate')
    let ArrayList = Java.loadClass('java.util.ArrayList')
    let LinkedHashMap = Java.loadClass('java.util.LinkedHashMap')
    let operators = new LinkedHashMap()
    let HexIotaTypes = Java.loadClass('at.petrak.hexcasting.common.lib.hex.HexIotaTypes')
    let dictionary = matchingType(new $AutumnDictionaryIota())
    let any = IotaPredicate.TRUE
    let dictionaryAndKey = IotaMultiPredicate.pair(dictionary, any)
    let twoLists = IotaMultiPredicate.all(matchingType(ListIota([])))

    function matchingType(sample) {
        return new JavaAdapter(IotaPredicate, { test(iota) { return Iota.typesMatch(iota, sample) } })
    }
    function register(pattern, count, predicate, apply) {
        let operator = new JavaAdapter(OperatorBasic, { apply(args) { return apply(afListValues(args)) } }, count, predicate)
        operators.put(pattern, operator)
    }
    function result() {
        let values = new ArrayList()
        for (let i = 0; i < arguments.length; i++) values.add(arguments[i])
        return values
    }

    register(Arithmetic.ABS, 1, IotaMultiPredicate.all(dictionary), args => result(DoubleIota(args[0].entryCount())))
    register(Arithmetic.INDEX_OF, 2, dictionaryAndKey, args => result(args[0].lookup(args[1])))
    register(Arithmetic.REMOVE, 2, dictionaryAndKey, args => {
        let dict = args[0]
        return result(dict, dict.remove(args[1]))
    })
    let replace = new JavaAdapter(OperatorBasic, {
        apply(iotas) {
            let [dict, key, value] = afListValues(iotas)
            dict.put(key, value)
            return result(dict)
        },
        operate(env, image, continuation) {
            let stack = image.getStack()
            let key = stack[stack.length - 2]
            if (!$AutumnDictionaryIota.isForbiddenKey(key)) return this.super$operate(env, image, continuation)

            let typeId = HexIotaTypes.REGISTRY.getKey(key.getType())
            let typeName = Text.translate(`hexcasting.iota.${typeId}`)
            let mishap = MishapJS([Text.translate('hexcasting.mishap.invalid_key_type', typeName)], {
                color: 'brown',
                execute(env, ctx, stack) { stack.add(new GarbageIota()) },
            })
            return ActionJS.mishapResult(mishap, Arithmetic.REPLACE, 'hexcasting:replace', image, continuation)
        },
    }, 3, IotaMultiPredicate.triple(dictionary, any, any))
    operators.put(Arithmetic.REPLACE, replace)
    register(Arithmetic.MUL, 2, twoLists, args => {
        let left = args[0].getList().iterator()
        let right = args[1].getList().iterator()
        let pairs = []
        while (left.hasNext() && right.hasNext()) pairs.push(ListIota([left.next(), right.next()]))
        return result(ListIota(pairs))
    })
    register(Arithmetic.DIV, 2, twoLists, args => {
        let left = afListValues(args[0].getList())
        let right = afListValues(args[1].getList())
        let pairs = []
        for (let first of left) {
            for (let second of right) pairs.push(ListIota([first, second]))
        }
        return result(ListIota(pairs))
    })

    event.custom('homo:ported_patterns', new JavaAdapter(Arithmetic, {
        arithName() { return 'homo_ported_patterns' },
        opTypes() { return operators.keySet() },
        getOperator(pattern) { return operators.get(pattern) },
    }))
})

// 判别哨卫
global.PatternOperateMap['isgreatersent'] = (stack, env) => {
    let caster = env.getCastingEntity()
    ActionJS.helpers.requirePlayer(caster)
    let sentinel = IXplatAbstractions.INSTANCE.getSentinel(caster)
    stack.push(sentinel == null ? NullIota() : BooleanIota(sentinel.extendsRange()))
}

// ==== stack ====
// 手性之精思
global.PatternOperateMap["get_hand"] = (stack, env) => {
    let hand = env.getCastingHand()
    stack.push(BooleanIota(hand == InteractionHand.MAIN_HAND))
}

// 物性之精思
global.PatternOperateMap["get_hand_slot"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let hand = player.selectedSlot
    stack.push(DoubleIota(hand))
}

// 潜行之纯化
global.PatternOperateMap["shift"] = (stack, env) => {
    let args = new Args(stack, 1)
    let player = args.entity(0)
    if (!player.isPlayer()) throw MishapTarget(args.get(0), 0, '一个玩家')
    ActionJS.helpers.assertEntityInRange(env, player)
    stack.push(BooleanIota(player.isCrouching()))
}

// 射线之提整
global.PatternOperateMap["ray_block"] = (stack, env) => {
    let args = new Args(stack, 3)
    let startPos = args.vec3(0)
    let secondVec = args.vec3(1)
    let isDirection = args.bool(2)

    let dirVec
    if (isDirection) {
        dirVec = secondVec
    } else {
        dirVec = new Vec3d(
            secondVec.x() - startPos.x(),
            secondVec.y() - startPos.y(),
            secondVec.z() - startPos.z()
        )
    }

    let dirMagnitude = Math.sqrt(dirVec.x() * dirVec.x() + dirVec.y() * dirVec.y() + dirVec.z() * dirVec.z())

    if (isDirection && dirMagnitude < 0.0001) throw MishapValue(args.get(1), 1, '一个非零向量')

    if (!isDirection && dirMagnitude < 1e-10) {
        let startBlock = new BlockPos(
            Math.floor(startPos.x() + 1e-10),
            Math.floor(startPos.y() + 1e-10),
            Math.floor(startPos.z() + 1e-10)
        )
        stack.push(ListIota([Vec3Iota(Vec3d.atCenterOf(startBlock))]))
        return
    }

    let unitDir = new Vec3d(
        dirVec.x() / dirMagnitude,
        dirVec.y() / dirMagnitude,
        dirVec.z() / dirMagnitude
    )

    let startBlock = new BlockPos(
        Math.floor(startPos.x() + 1e-10),
        Math.floor(startPos.y() + 1e-10),
        Math.floor(startPos.z() + 1e-10)
    )

    let blocks = []
    blocks.push(Vec3Iota(Vec3d.atCenterOf(startBlock)))
    let currentBlock = startBlock
    let count = 1

    let targetCount = null
    let targetBlockPos = null
    if (isDirection) {
        targetCount = Math.round(dirMagnitude)
        if (targetCount <= 0) {
            stack.push(ListIota([]))
            return
        }
        if (targetCount === 1) {
            stack.push(ListIota(blocks))
            return
        }
    } else {
        targetBlockPos = new BlockPos(
            Math.floor(secondVec.x() + 1e-10),
            Math.floor(secondVec.y() + 1e-10),
            Math.floor(secondVec.z() + 1e-10)
        )
    }

    let stepX = unitDir.x() > 0 ? 1 : (unitDir.x() < 0 ? -1 : 0)
    let stepY = unitDir.y() > 0 ? 1 : (unitDir.y() < 0 ? -1 : 0)
    let stepZ = unitDir.z() > 0 ? 1 : (unitDir.z() < 0 ? -1 : 0)

    let tMaxX, tMaxY, tMaxZ
    if (stepX !== 0) {
        let nextBoundary = stepX > 0 ? Math.floor(startPos.x()) + 1 : Math.floor(startPos.x())
        tMaxX = (nextBoundary - startPos.x()) / unitDir.x()
    } else {
        tMaxX = Infinity
    }
    if (stepY !== 0) {
        let nextBoundary = stepY > 0 ? Math.floor(startPos.y()) + 1 : Math.floor(startPos.y())
        tMaxY = (nextBoundary - startPos.y()) / unitDir.y()
    } else {
        tMaxY = Infinity
    }
    if (stepZ !== 0) {
        let nextBoundary = stepZ > 0 ? Math.floor(startPos.z()) + 1 : Math.floor(startPos.z())
        tMaxZ = (nextBoundary - startPos.z()) / unitDir.z()
    } else {
        tMaxZ = Infinity
    }

    let tDeltaX = stepX !== 0 ? Math.abs(1 / unitDir.x()) : Infinity
    let tDeltaY = stepY !== 0 ? Math.abs(1 / unitDir.y()) : Infinity
    let tDeltaZ = stepZ !== 0 ? Math.abs(1 / unitDir.z()) : Infinity

    let t = 0
    let iter = 0
    let maxIter = 1024

    while (iter < maxIter) {
        iter++

        let axis
        if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
            axis = 'x'
            t = tMaxX
            tMaxX += tDeltaX
        } else if (tMaxY <= tMaxX && tMaxY <= tMaxZ) {
            axis = 'y'
            t = tMaxY
            tMaxY += tDeltaY
        } else {
            axis = 'z'
            t = tMaxZ
            tMaxZ += tDeltaZ
        }

        if (t > dirMagnitude + 1e-10) break

        if (axis === 'x') {
            currentBlock = new BlockPos(currentBlock.getX() + stepX, currentBlock.getY(), currentBlock.getZ())
        } else if (axis === 'y') {
            currentBlock = new BlockPos(currentBlock.getX(), currentBlock.getY() + stepY, currentBlock.getZ())
        } else {
            currentBlock = new BlockPos(currentBlock.getX(), currentBlock.getY(), currentBlock.getZ() + stepZ)
        }

        blocks.push(Vec3Iota(Vec3d.atCenterOf(currentBlock)))
        count++

        if (isDirection && count >= targetCount) break
        if (!isDirection && currentBlock.equals(targetBlockPos)) {
            break
        }
    }

    stack.push(ListIota(blocks))
}

// 光圈之提整
global.PatternOperateMap["circle_block"] = (stack, env) => {
    let args = new Args(stack, 3)
    let center = args.vec3(0)
    let radius = args.double(1)
    let isSolid = args.bool(2)
    
    if (radius < 1 || !Number.isInteger(radius)) throw MishapValue(args.get(1), 1, '一个正整数')
    
    let minX = Math.floor(center.x() - radius - 1)
    let maxX = Math.floor(center.x() + radius + 1)
    let minY = Math.floor(center.y() - radius - 1)
    let maxY = Math.floor(center.y() + radius + 1)
    let minZ = Math.floor(center.z() - radius - 1)
    let maxZ = Math.floor(center.z() + radius + 1)
    
    let blockPositions = []
    for (let x = minX; x <= maxX; x++) {
        for (let y = minY; y <= maxY; y++) {
            for (let z = minZ; z <= maxZ; z++) {
                let blockCenter = new Vec3d(x + 0.5, y + 0.5, z + 0.5)
                
                let distance = blockCenter.distanceTo(center)
                
                if (isSolid) {
                    if (distance <= radius) {
                        blockPositions.push(Vec3Iota(blockCenter))
                    }
                } else {
                    if (distance >= radius - 0.5 && distance <= radius + 0.5) {
                        blockPositions.push(Vec3Iota(blockCenter))
                    }
                }
            }
        }
    }
    stack.push(ListIota(blockPositions))
}

// 对焦之提整
global.PatternOperateMap["rectangle_block"] = (stack, env) => {
    let args = new Args(stack, 3)
    let pos1 = args.vec3(0)
    let pos2 = args.vec3(1)
    let mode = args.get(2)
    if (mode instanceof BooleanIota) {
        mode = mode.bool
    } else if (mode instanceof NullIota) {
        mode = null
    } else throw MishapInvalidIota.of(args.get(2), 0, 'class.boolean_null')
    
    let minX = Math.min(Math.floor(pos1.x()), Math.floor(pos2.x()))
    let maxX = Math.max(Math.floor(pos1.x()), Math.floor(pos2.x()))
    let minY = Math.min(Math.floor(pos1.y()), Math.floor(pos2.y()))
    let maxY = Math.max(Math.floor(pos1.y()), Math.floor(pos2.y()))
    let minZ = Math.min(Math.floor(pos1.z()), Math.floor(pos2.z()))
    let maxZ = Math.max(Math.floor(pos1.z()), Math.floor(pos2.z()))
    
    let coords = []
    
    for (let x = minX; x <= maxX; x++) {
        for (let y = minY; y <= maxY; y++) {
            for (let z = minZ; z <= maxZ; z++) {
                if (mode === true) {
                    coords.push(Vec3Iota(new Vec3d(x + 0.5, y + 0.5, z + 0.5)))
                } else if (mode === false) {
                    if (x === minX || x === maxX || 
                        y === minY || y === maxY || 
                        z === minZ || z === maxZ) {
                        coords.push(Vec3Iota(new Vec3d(x + 0.5, y + 0.5, z + 0.5)))
                    }
                } else if (mode === null) {
                    let onEdge = false
                    if (x === minX || x === maxX) {
                        if (y === minY || y === maxY) {
                            onEdge = true
                        }
                        else if (z === minZ || z === maxZ) {
                            onEdge = true
                        }
                    }
                    else if (y === minY || y === maxY) {
                        if (z === minZ || z === maxZ) {
                            onEdge = true
                        }
                    }
                    if (onEdge) {
                        coords.push(Vec3Iota(new Vec3d(x + 0.5, y + 0.5, z + 0.5)))
                    }
                }
            }
        }
    }
    
    stack.push(ListIota(coords))
}

// 区域之馏化：方块实体
global.PatternOperateMap["zone_block"] = (stack, env) => {
    let args = new Args(stack, 2)
    let pos = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, pos)
    let x = pos.x(),
        y = pos.y(),
        z = pos.z()
    let radius = Math.abs(args.double(1))
    if (!Number.isFinite(radius)) throw MishapValue(args.get(1), 0, '一个有限半径')
    let distSq = radius * radius
    let minChunkX = Math.floor((x - radius) / 16)
    let maxChunkX = Math.floor((x + radius) / 16)
    let minChunkZ = Math.floor((z - radius) / 16)
    let maxChunkZ = Math.floor((z + radius) / 16)
    let level = env.world
    let chunkSource = level.getChunkSource()
    // ChunkMap#getChunks 只枚举服务端已有的可见区块记录。
    let chunkMap = chunkSource.chunkMap
    let getVisibleHolders = chunkMap.getClass().getDeclaredMethod('m_140416_', [])
    getVisibleHolders.setAccessible(true)
    let visibleHolders = getVisibleHolders.invoke(chunkMap, [])
    let positions = []
    for (let holder of visibleHolders) {
        let chunkPos = holder.getPos()
        if (chunkPos.x >= minChunkX && chunkPos.x <= maxChunkX && chunkPos.z >= minChunkZ && chunkPos.z <= maxChunkZ) {
            positions.push(chunkPos)
        }
    }
    positions.sort((first, second) => first.x - second.x || first.z - second.z)
    let targets = []
    for (let chunkPos of positions) {
        let chunk = chunkSource.getChunkNow(chunkPos.x, chunkPos.z)
        if (chunk == null) continue
        for (let bpos of chunk.getBlockEntitiesPos()) {
            let center = Vec3d.atCenterOf(bpos)
            if (center.distanceToSqr(pos) <= distSq && env.isVecInRange(center)) targets.push(Vec3Iota(center))
        }
    }
    stack.push(ListIota(targets))
}

// 遥感之纯化
global.PatternOperateMap["mind"] = (stack, env) => {
    let args = new Args(stack, 1)
    let index = args.double(0)
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    
    if (!Number.isInteger(index) || index < 0 || index > 9) throw MishapValue(args.get(0), 0, '一个 0 到 9 之间的整数')

    let dataKey = 'last_sense_key_' + index
    let lastPressTime = player.persistentData.contains(dataKey) ? player.persistentData.getLong(dataKey) : 0

    let currentTime = Date.now()
    let timeDiff = currentTime - lastPressTime
    let isPressed = timeDiff <= 80

    stack.push(BooleanIota(isPressed))
}

// 选择之馏化
global.PatternOperateMap["all_index"] = (stack, env) => {
    let args = new Args(stack, 2)
    let str_list = args.get(0)
    let any = args.get(1)
    if (str_list instanceof ListIota) {
        let input = afListValues(str_list.list)
        let output = []
        for (let i = 0; i < input.length; i++) {
            let out = input[i]
            if (Iota.tolerates(out, any)) {
                output.push(DoubleIota(i))
            }
        }
        stack.push(ListIota(output))
    } else if (str_list instanceof StringIota && any instanceof StringIota) {
        let input = str_list.getString()
        let anyput = any.getString()
        let inp = String(input)
        let anyp = String(anyput)
        if (anyp.length !== 1) throw MishapValue(args.get(1), 0, '一个单字符的字符串')
        let output = []
        for (let i = 0; i < inp.length; i++) {
            if (inp[i] == anyput) {
                output.push(DoubleIota(i))
            }
        }
        stack.push(ListIota(output))
    } else throw MishapInvalidIota.of(args.get(0), 1, 'class.string_list')
}

// 标位之馏化
global.PatternOperateMap["all_index_of"] = (stack, env) => {
    let args = new Args(stack, 2)
    let str_list = args.get(0)
    let numlist = afListValues(args.list(1))
    
    if (str_list instanceof ListIota) {
        let inputList = afListValues(str_list.list)
        let outputList = []
        for (let numIota of numlist) {
            let index = numIota?.double
            if (index >= 0 && index < inputList.length && Number.isInteger(index)) {
                let element = inputList[index]
                outputList.push(element)
            } else throw MishapValue(args.get(1), 0, '一个由有效下标组成的列表')
        }
        stack.push(ListIota(outputList))
    } else if (str_list instanceof StringIota) {
        let inputString = String(str_list.getString())
        let outputString = ""
        for (let numIota of numlist) {
            let index = numIota?.double
            if (index >= 0 && index < inputString.length && Number.isInteger(index)) {
                outputString += inputString[index]
            } else throw MishapValue(args.get(1), 0, '一个由有效下标组成的列表')
        }
        stack.push(StringIota.makeUnchecked(outputString))
    } else throw MishapInvalidIota.of(args.get(0), 1, 'class.string_list')
}

// 重组之纯化
global.PatternOperateMap["transposed_list"] = (stack, env) => {
    let args = new Args(stack, 1)
    let outerList = afListValues(args.list(0))
    
    let expected = '一个由两个及以上等长的子列表组成的列表'
    if (outerList.length < 2) throw MishapValue(args.get(0), 0, expected)
    
    let innerLists = []
    for (let i = 0; i < outerList.length; i++) {
        let item = outerList[i]
        
        if (!(item instanceof ListIota)) throw MishapValue(args.get(0), 0, expected)
        
        innerLists.push(afListValues(item.list))
    }
    
    let refLength = innerLists[0].length
    
    for (let i = 1; i < innerLists.length; i++) {
        if (innerLists[i].length !== refLength) throw MishapValue(args.get(0), 0, expected)
    }
    
    let transposed = []
    for (let j = 0; j < refLength; j++) {
        let newRow = []
        for (let i = 0; i < innerLists.length; i++) {
            newRow.push(innerLists[i][j])
        }
        transposed.push(ListIota(newRow))
    }
    
    stack.push(ListIota(transposed))
}

// 锚定之纯化
global.PatternOperateMap["entity_age"] = (stack, env) => {
    let args = new Args(stack, 1)
    let entity = args.entity(0)
    ActionJS.helpers.assertEntityInRange(env, entity)
    stack.push(DoubleIota(getEntityAgeTicks(entity)))
}

// 骑手之精思
global.PatternOperateMap["ride_bool"] = (stack, env) => {
    let args = new Args(stack, 1)
    let entity = args.entity(0)
    ActionJS.helpers.assertEntityInRange(env, entity)
    let isRiding = entity.isPassenger()
    let isRidden = entity.isVehicle()
    stack.push(BooleanIota(isRiding || isRidden))
}

// 符数之纯化
global.PatternOperateMap["str_to_num"] = (stack, env) => {
    let args = new Args(stack, 1)
    let jsString = String(args.string(0))
    let result = []
    for (let i = 0; i < jsString.length; i++) {
        let charCode = jsString.codePointAt(i)
        if (charCode < 97 || charCode > 122) throw MishapValue(args.get(0), 0, '一个只包含 a 至 z 的字符串')
        result.push(DoubleIota(charCode - 96))
    }
    stack.push(ListIota(result))
}

// 数符之纯化
global.PatternOperateMap["num_to_str"] = (stack, env) => {
    let args = new Args(stack, 1)
    let nums = args.get(0)
    if (!(nums instanceof ListIota) && !(nums instanceof DoubleIota)) {
        throw MishapInvalidIota.of(nums, 0, 'class.double_list')
    }
    let list = nums instanceof ListIota ? afListValues(nums.list) : [nums]
    let result = ''
    for (let iota of list) {
        if (!(iota instanceof DoubleIota)) throw MishapInvalidIota.of(nums, 0, 'class.double_list')
        let num = iota.double
        if (!Number.isInteger(num) || num < 1 || num > 26) {
            throw MishapValue(nums, 0, '一个 1 至 26 的整数或由这些整数组成的列表')
        }
        result += String.fromCodePoint(96 + num)
    }
    stack.push(StringIota.makeUnchecked(result))
}

// 临摹之纯化：[起始方向, 转角...]，方向按 HexDir 序号，转角左负右正
global.PatternOperateMap["pat_num"] = (stack, env) => {
    let args = new Args(stack, 1)
    let pattern = args.pattern(0)
    let result = [DoubleIota(pattern.getStartDir().ordinal())]
    pattern.getAngles().forEach(angle => {
        let turn = angle.ordinal()
        result.push(DoubleIota(turn > 3 ? turn - 6 : turn))
    })
    stack.push(ListIota(result))
}

// 描摹之纯化
global.PatternOperateMap["num_pat"] = (stack, env) => {
    let args = new Args(stack, 1)
    let nums = args.get(0)
    // 非数字元素记为 NaN，和其他值错误一起报
    let values = afListValues(args.list(0)).map(iota => iota instanceof DoubleIota ? iota.double : NaN)
    let invalid = () => MishapValue(nums, 0, '一个由起始方向（0 至 5）和若干转角（-2 至 2）组成、笔画不重叠的整数列表')
    if (values.length === 0 || values.some(num => !Number.isInteger(num))) throw invalid()
    if (values[0] < 0 || values[0] > 5 || values.slice(1).some(turn => turn < -2 || turn > 2)) throw invalid()
    let dir = values[0]
    let pattern = HexPattern.fromAngles('', HexDir.values()[dir])
    for (let i = 1; i < values.length; i++) {
        dir = (dir + values[i] + 6) % 6
        if (!pattern.tryAppendDir(HexDir.values()[dir])) throw invalid()
    }
    stack.push(PatternIota(pattern))
}

// 维度之精思
global.PatternOperateMap["world"] = (stack, env) => {
    let level = env.world
    stack.push(StringIota.makeUnchecked(level.dimension))
}

// 实体之纯化：非玩家
global.PatternOperateMap["get_entity/not_player"] = (stack, env) => {
    let args = new Args(stack, 1)
    let targetPos = args.vec3(0)
    let level = env.world
    ActionJS.helpers.assertVecInRange(env, targetPos)
    let aabb = new AABB(
        targetPos.x() - 0.5, targetPos.y() - 0.5, targetPos.z() - 0.5,
        targetPos.x() + 0.5, targetPos.y() + 0.5, targetPos.z() + 0.5
    )
    let entities = level.getEntities()
    let entitiesInRange = []
    for (let i = 0; i < entities.size(); i++) {
        let entity = entities.get(i)
        if (entity.isPlayer()) {
            continue
        }
        // 与同族一致：碰撞箱与坐标附近相交、且可选取的实体。
        if (!aabb.intersects(entity.boundingBox) || !$OpGetEntitiesBy.Companion.isReasonablySelectable(env, entity)) continue
        let distanceSqr = entity.distanceToSqr(targetPos)
        entitiesInRange.push({
            entity: entity,
            distanceSqr: distanceSqr
        })
    }
    if (entitiesInRange.length > 0) {
        for (let i = 0; i < entitiesInRange.length - 1; i++) {
            for (let j = 0; j < entitiesInRange.length - 1 - i; j++) {
                if (entitiesInRange[j].distanceSqr > entitiesInRange[j + 1].distanceSqr) {
                    let temp = entitiesInRange[j]
                    entitiesInRange[j] = entitiesInRange[j + 1]
                    entitiesInRange[j + 1] = temp
                }
            }
        }
        let targetEntity = entitiesInRange[0].entity
        stack.push(EntityIota(targetEntity))
    } else {
        stack.push(NullIota())
    }
}

// 天光之纯化
global.PatternOperateMap["sky"] = (stack, env) => {
    let args = new Args(stack, 1)
    let pos = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, pos)
    let level = env.world
    
    let blockPos = new BlockPos(
        Math.floor(pos.x()),
        Math.floor(pos.y()),
        Math.floor(pos.z())
    )
    
    let isOpenSky = level.canSeeSky(blockPos)
    stack.push(BooleanIota(isOpenSky))
}

// 地势之纯化
global.PatternOperateMap["block_id"] = (stack, env) => {
    let args = new Args(stack, 1)
    let vec = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let block = level.getBlock(vec)
    if (block.getBlockState().isAir()) {
        stack.push(NullIota())
        return
    }
    stack.push(StringIota.makeUnchecked(block.id))
}

// 地质之纯化
global.PatternOperateMap["block_data"] = (stack, env) => {
    let args = new Args(stack, 1)
    let vec = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let block = level.getBlock(vec)
    let data = block.getEntityData()
    if (!data) {
        stack.push(NullIota())
        return
    }
    stack.push(AutumnFloods.data.fromNbt(data))
}

// 地貌之纯化
global.PatternOperateMap["block_state"] = (stack, env) => {
    let args = new Args(stack, 1)
    let block = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, block)
    let state = env.world.getBlock(block).getBlockState()
    if (state.isAir()) {
        stack.push(NullIota())
        return
    }
    stack.push(AutumnFloods.data.blockState(state))
}

// 探知之纯化
global.PatternOperateMap["comparator_read"] = (stack, env) => {
    let args = new Args(stack, 1)
    let vec = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let pos = BlockPos.containing(vec)
    let state = level.getBlockState(pos)
    let signal = 0
    if (state.hasAnalogOutputSignal()) {
        signal = state.getAnalogOutputSignal(level, pos)
    } else if (state.getBlock().getId() == 'minecraft:redstone_wire') {
        signal = Number(level.getBlock(pos).getProperties().get('power'))
    } else {
        // 输入没有朝向，普通红石信号取比较器从四个水平方向直读的最大值。
        for (let direction of [Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST])
            signal = Math.max(signal, level.getSignal(pos, direction))
    }
    stack.push(DoubleIota(Math.max(0, Math.min(signal, 15))))
}

// 判空之纯化
global.PatternOperateMap["is_air"] = (stack, env) => {
    let args = new Args(stack, 1)
    let vec = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let block = level.getBlock(vec).getBlockState()
    let air = block.isAir()
    stack.push(BooleanIota(air))
}

// 占位之纯化
global.PatternOperateMap["replaceable"] = (stack, env) => {
    let args = new Args(stack, 1)
    let vec = args.vec3(0)
    ActionJS.helpers.assertVecInRange(env, vec)
    let level = env.world
    let block = level.getBlock(vec).getBlockState()
    let replaced = block.canBeReplaced()
    stack.push(BooleanIota(replaced))
}

// 推敲之纯化
global.PatternOperateMap["shape"] = (stack, env) => {
    let args = new Args(stack, 1)
    let shapes = args.get(0)
    if (shapes instanceof Vec3Iota) {
        let vec = shapes.vec3
        ActionJS.helpers.assertVecInRange(env, vec)
        let level = env.world
        let blockPos = new BlockPos(
            Math.floor(vec.x()),
            Math.floor(vec.y()),
            Math.floor(vec.z())
        )
        let block = level.getBlock(vec).getBlockState()
        let shape = block.getCollisionShape(level, blockPos)
        if (shape.isEmpty()) {
            stack.push(Vec3Iota(new Vec3d(0, 0, 0)))
            return
        }
        let aabb = shape.bounds()
        let shaped = new Vec3d(aabb.maxX - aabb.minX, aabb.maxY - aabb.minY, aabb.maxZ - aabb.minZ)
        stack.push(Vec3Iota(shaped))
    } else if (shapes instanceof EntityIota) {
        let entity = shapes.entity
        ActionJS.helpers.assertEntityInRange(env, entity)
        let bounding = entity.boundingBox
        if (entity.boundingBox) {
            let shaped = new Vec3d(bounding.maxX - bounding.minX, bounding.maxY - bounding.minY, bounding.maxZ - bounding.minZ)
            stack.push(Vec3Iota(shaped))
        } else {
            let zero = new Vec3d(0, 0, 0)
            stack.push(Vec3Iota(zero))
        }
    } else throw MishapInvalidIota.of(shapes, 0, 'class.vector_entity')
}

// 俯仰之纯化
global.PatternOperateMap["head"] = (stack, env) => {
    let args = new Args(stack, 1)
    let entity = args.entity(0)
    ActionJS.helpers.assertEntityInRange(env, entity)
    let upPitch = (-entity.pitch + 90) * (KMath.PI / 180)
    let yaw = -entity.yaw * (KMath.PI / 180)
    let j = Math.cos(upPitch)
    let head = new Vec3d(Math.sin(yaw) * j,Math.sin(upPitch),Math.cos(yaw) * j)
    stack.push(Vec3Iota(head))
}

// 标签两图案的目标：方块坐标、背包槽位、掉落物、物元、物品 ID。depth 是目标在栈上的下标。
function afTargetTags(env, args, depth) {
    let target = args.get(0)
    if (target instanceof Vec3Iota) {
        let vec = target.vec3
        ActionJS.helpers.assertVecInRange(env, vec)
        return env.world.getBlock(vec).getBlockState().getTags()
    }
    if (target instanceof DoubleIota) {
        let player = env.caster
        ActionJS.helpers.requirePlayer(player)
        let slot = target.double
        ActionJS.helpers.assertSlot(args.get(0), depth)
        return player.getInventory().getItem(slot).getTags()
    }
    if (target instanceof EntityIota && target.entity.getType() == "minecraft:item") {
        let entity = target.entity
        ActionJS.helpers.assertEntityInRange(env, entity)
        return entity.getItem().getTags()
    }
    if (target instanceof MoteIota) {
        requireMoteRecord(target, depth)
        return new ItemStack(target.getItem().getId(), 1).getTags()
    }
    if (target instanceof StringIota) {
        let item = Item.of(RL(target.string))
        if (!item.isEmpty()) return item.getTags()
        throw MishapValue(args.get(0), depth, '一个有效的物品 ID')
    }
    throw MishapInvalidIota.of(args.get(0), depth, 'class.double_vector_item_string_mote')
}

// 标签之纯化
global.PatternOperateMap["get_tag"] = (stack, env) => {
    let args = new Args(stack, 1)
    let tagsArray = []
    let iterator = afTargetTags(env, args, 0).iterator()
    while (iterator.hasNext()) {
        let tag = iterator.next()
        tagsArray.push(StringIota.makeUnchecked(tag.location().toString()))
    }
    stack.push(ListIota(tagsArray))
}

// 标签之馏化
global.PatternOperateMap["has_tag"] = (stack, env) => {
    let args = new Args(stack, 2)
    let tags = RL(args.string(1))
    let iterator = afTargetTags(env, args, 1).iterator()
    while (iterator.hasNext()) {
        let tag = iterator.next()
        if (tag.location().toString() == tags) {
            stack.push(BooleanIota(true))
            return
        }
    }
    stack.push(BooleanIota(false))
}

// 法相之纯化
global.PatternOperateMap["entity_nbt"] = (stack, env) => {
    let args = new Args(stack, 1)
    let entity = args.entity(0)
    ActionJS.helpers.assertEntityInRange(env, entity)
    if (!entity.nbt) {
        stack.push(NullIota())
        return
    }
    stack.push(AutumnFloods.data.fromNbt(entity.nbt))
}

// 名相之纯化
global.PatternOperateMap["entity_name"] = (stack, env) => {
    let args = new Args(stack, 1)
    let entity = args.entity(0)
    ActionJS.helpers.assertEntityInRange(env, entity)
    if (entity.type === "minecraft:item") {
        let itemStack = entity.getItem()
        if (itemStack) {
            stack.push(StringIota.makeUnchecked(itemStack.id))
            return
        }
    }
    stack.push(StringIota.makeUnchecked(entity.type))
}

// 分物之纯化
global.PatternOperateMap["slot_count"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 1)
    let num = args.double(0)
    ActionJS.helpers.assertSlot(args.get(0), 0)
    let item = player.getInventory().getItem(num)
    if (item.isEmpty()) {
        stack.push(NullIota())
        return
    }
    stack.push(DoubleIota(item.count))
}

// 观物之纯化
global.PatternOperateMap["slot_name"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 1)
    let target = args.get(0)
    let item
    if (target instanceof DoubleIota) {
        ActionJS.helpers.assertSlot(args.get(0), 0)
        item = player.getInventory().getItem(target.double)
    } else if (target instanceof MoteIota) {
        requireMoteRecord(target, 0)
        item = new ItemStack(target.getItem().getId(), 1)
    } else throw MishapInvalidIota.of(args.get(0), 0, 'class.double_mote')
    if (item.isEmpty()) {
        stack.push(NullIota())
        return
    }
    stack.push(StringIota.makeUnchecked(item.id))
}

// 格物之纯化
global.PatternOperateMap["slot_nbt"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    let args = new Args(stack, 1)
    let target = args.get(0)
    let item
    if (target instanceof DoubleIota) {
        ActionJS.helpers.assertSlot(args.get(0), 0)
        item = player.getInventory().getItem(target.double)
    } else if (target instanceof MoteIota) {
        requireMoteRecord(target, 0)
        stack.push(AutumnFloods.data.item(target.getItem(), target.getCount(), target.getTag()))
        return
    } else throw MishapInvalidIota.of(args.get(0), 0, 'class.double_mote')
    if (item.isEmpty()) {
        stack.push(NullIota())
        return
    }
    stack.push(AutumnFloods.data.item(item))
}

// 单引之精思
global.PatternOperateMap["mark_a"] = (stack, env) => {
    stack.push(StringIota.makeUnchecked("\'"));
}

// 双引之精思
global.PatternOperateMap["mark_b"] = (stack, env) => {
    stack.push(StringIota.makeUnchecked("\""));
}

// 侦察之精思
global.PatternOperateMap["raye"] = (stack, env) => {
    // 侦察沿用近似遮挡判定，不检查施法范围，也不排除实体类型。
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)

    let eyePos = player.eyePosition
    let startX = eyePos.x()
    let startY = eyePos.y()
    let startZ = eyePos.z()

    let look = player.getLookAngle()
    let D = look.scale(64)
    let dX = D.x()
    let dY = D.y()
    let dZ = D.z()

    let endX = startX + dX
    let endY = startY + dY
    let endZ = startZ + dZ

    let blockHit = player.rayTrace(64, false).block
    let t_block = 1.0
    if (blockHit != null) {
        let hitPos = blockHit.pos
        let hitX = hitPos.x
        let hitY = hitPos.y
        let hitZ = hitPos.z
        let abX = endX - startX
        let abY = endY - startY
        let abZ = endZ - startZ
        let abLenSqr = abX * abX + abY * abY + abZ * abZ
        if (abLenSqr > 0.0001) {
            let apX = hitX - startX
            let apY = hitY - startY
            let apZ = hitZ - startZ
            let dot = apX * abX + apY * abY + apZ * abZ
            t_block = dot / abLenSqr
        } else {
            t_block = 0.0
        }
    }

    let margin = 0.5
    let minX = Math.min(startX, endX) - margin
    let minY = Math.min(startY, endY) - margin
    let minZ = Math.min(startZ, endZ) - margin
    let maxX = Math.max(startX, endX) + margin
    let maxY = Math.max(startY, endY) + margin
    let maxZ = Math.max(startZ, endZ) + margin
    let searchAABB = new AABB(minX, minY, minZ, maxX, maxY, maxZ)

    let level = env.world
    let allEntities = level.getEntities()

    let bestEntity = null
    let bestT = Infinity

    for (let i = 0; i < allEntities.size(); i++) {
        let entity = allEntities.get(i)
        // 分身与本体重合，射线不该打到本体。
        if (entity === player || entity === AutumnFloods.soul.ownerOf(player) || AutumnFloods.stealth.deep(entity)) continue
        if (typeof entity.x !== 'number' || typeof entity.y !== 'number' || typeof entity.z !== 'number') continue
        if (!entity.boundingBox || !searchAABB.intersects(entity.boundingBox)) continue

        let bb = entity.boundingBox
        let bbMinX = bb.minX - 0.2
        let bbMinY = bb.minY - 0.2
        let bbMinZ = bb.minZ - 0.2
        let bbMaxX = bb.maxX + 0.2
        let bbMaxY = bb.maxY + 0.2
        let bbMaxZ = bb.maxZ + 0.2
        let t_enter = -Infinity
        let t_exit = Infinity

        if (dX > 1e-7 || dX < -1e-7) {
            let t1 = (bbMinX - startX) / dX
            let t2 = (bbMaxX - startX) / dX
            let t_near = Math.min(t1, t2)
            let t_far = Math.max(t1, t2)
            if (t_near > t_enter) t_enter = t_near
            if (t_far < t_exit) t_exit = t_far
        } else {
            if (startX < bbMinX || startX > bbMaxX) {
                t_enter = Infinity; t_exit = -Infinity
            }
        }

        if (dY > 1e-7 || dY < -1e-7) {
            let t1 = (bbMinY - startY) / dY
            let t2 = (bbMaxY - startY) / dY
            let t_near = Math.min(t1, t2)
            let t_far = Math.max(t1, t2)
            if (t_near > t_enter) t_enter = t_near
            if (t_far < t_exit) t_exit = t_far
        } else {
            if (startY < bbMinY || startY > bbMaxY) {
                t_enter = Infinity; t_exit = -Infinity
            }
        }

        if (dZ > 1e-7 || dZ < -1e-7) {
            let t1 = (bbMinZ - startZ) / dZ
            let t2 = (bbMaxZ - startZ) / dZ
            let t_near = Math.min(t1, t2)
            let t_far = Math.max(t1, t2)
            if (t_near > t_enter) t_enter = t_near
            if (t_far < t_exit) t_exit = t_far
        } else {
            if (startZ < bbMinZ || startZ > bbMaxZ) {
                t_enter = Infinity; t_exit = -Infinity
            }
        }

        if (t_enter <= t_exit && t_exit >= 0.0 && t_enter <= t_block) {
            let effectiveT = Math.max(t_enter, 0.0)
            if (effectiveT < bestT) {
                bestT = effectiveT
                bestEntity = entity
            }
        }
    }
    if (bestEntity != null) {
        stack.push(EntityIota(bestEntity))
    } else {
        stack.push(NullIota())
    }
}

// 建筑之精思
global.PatternOperateMap["rayb"] = (stack, env) => {
    let player = env.caster
    ActionJS.helpers.requirePlayer(player)
    // 只看方块，不被生物挡住。
    let hit = player.pick(64, 1, false)
    if (String(hit.type) === 'BLOCK') {
        stack.push(Vec3Iota(Vec3d.atCenterOf(hit.blockPos)))
    } else {
        stack.push(NullIota())
    }
}

// 波谱之纯化
global.PatternOperateMap["iota_str"] = (stack, env) => {
    let args = new Args(stack, 1)
    let iota = args.get(0)
    let nbt = global.saveExtensionIota(iota)
    stack.push(StringIota.makeUnchecked(nbt.getString("hexcasting:type")))
}

// 等差之纯化
global.PatternOperateMap["range_list"] = (stack, env) => {
    let args = new Args(stack, 1)
    let start = args.double(0)
    if (start <= 0) throw MishapValue(args.get(0), 0, '一个正数')
    let n = Math.floor(start)
    let resultList = []
    for (let i = 0; i <= n; i++) {
        resultList.push(DoubleIota(i))
    }
    stack.push(ListIota(resultList))
}

// 因数之纯化
global.PatternOperateMap["factorize"] = (stack, env) => {
    let args = new Args(stack, 1)
    let num = args.double(0)
    // 上限让试除最多四万多次。
    if (!Number.isInteger(num) || num < 1 || num > 2147483647) throw MishapValue(args.get(0), 0, '一个 1 至 2147483647 的整数')
    let rest = num
    let factors = []
    for (let divisor = 2; divisor * divisor <= rest; divisor++) {
        while (rest % divisor === 0) {
            factors.push(DoubleIota(divisor))
            rest /= divisor
        }
    }
    // 剩下的大于 1 时也是质因数；它仍等于原数说明原数是质数。
    if (rest > 1 && rest !== num) factors.push(DoubleIota(rest))
    stack.push(ListIota(factors))
}

// 等差之提整
global.PatternOperateMap["sequence_list"] = (stack, env) => {
    let args = new Args(stack, 3)
    let start = args.double(0)
    let end = args.double(1)
    let step = args.double(2)
    if (step === 0) throw MishapValue(args.get(2), 0, '一个非零步长')
    if ((step > 0 && start > end) || (step < 0 && start < end)) {
        stack.push(ListIota([]))
        return
    }
    let resultList = []
    if (step > 0) {
        for (let i = start; i <= end; i += step) {
            resultList.push(DoubleIota(i))
        }
    } else {
        for (let i = start; i >= end; i += step) {
            resultList.push(DoubleIota(i))
        }
    }
    stack.push(ListIota(resultList))
}

// 勘探之提整
global.PatternOperateMap["found"] = (stack, env) => {
    let args = new Args(stack, 3)
    let position = args.vec3(0)
    let radius = args.double(1)
    let BlockName = args.string(2)
    let targetBlockName = RL(BlockName)
    let level = env.world
    
    let centerX = Math.floor(position.x())
    let centerZ = Math.floor(position.z())
    
    let topY = Math.min(Math.floor(position.y()), level.getMaxBuildHeight() - 1)
    let bottomY = Math.max(-64, level.getMinBuildHeight())
    let minOffset = Math.ceil(-radius)
    let matches = []
    for (let y = topY; y >= bottomY; y--) {
        for (let dx = minOffset; dx <= radius; dx++) {
            for (let dz = minOffset; dz <= radius; dz++) {
                let x = centerX + dx
                let z = centerZ + dz
                let pos = new BlockPos(x, y, z)
                let block = level.getBlock(pos)
                if (block.id === targetBlockName) {
                    matches.push(Vec3Iota(Vec3d.atCenterOf(pos)))
                }
            }
        }
    }
    stack.push(ListIota(matches))
}

// 风蚀之提整
// 路径里的字符串取键、数取下标、键值筛选列表；筛选之后的步骤对每个结果分别执行。
global.PatternOperateMap["_nbt_"] = (stack, env) => {
    let args = new Args(stack, 2)
    let data = args.get(0)
    if (!(data instanceof $AutumnDictionaryIota || data instanceof ListIota)) {
        throw MishapInvalidIota.of(data, 1, 'class.dict_list')
    }
    let path = afListValues(args.list(1))
    for (let step of path) {
        if (!(step instanceof StringIota || step instanceof DoubleIota || step instanceof $AutumnDictionaryIota)) {
            throw MishapInvalidIota.of(args.get(1), 0, 'class.path')
        }
    }
    let current = [data]
    let filtered = false
    for (let step of path) {
        let next = []
        for (let value of current) {
            if (step instanceof $AutumnDictionaryIota) {
                if (!(value instanceof ListIota)) continue
                for (let element of afListValues(value.getList())) {
                    if (AutumnFloods.data.contains(element, step)) next.push(element)
                }
            } else if (step instanceof StringIota) {
                if (!(value instanceof $AutumnDictionaryIota)) continue
                let found = value.lookup(step)
                if (!(found instanceof NullIota)) next.push(found)
            } else {
                if (!(value instanceof ListIota)) continue
                let elements = afListValues(value.getList())
                let index = step.double
                if (Number.isInteger(index) && index >= 0 && index < elements.length) next.push(elements[index])
            }
        }
        current = next
        if (step instanceof $AutumnDictionaryIota) filtered = true
    }
    if (filtered) stack.push(ListIota(current))
    else stack.push(current.length ? current[0] : NullIota())
}

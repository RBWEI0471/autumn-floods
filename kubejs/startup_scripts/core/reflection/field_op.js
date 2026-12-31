// priority:114513

if (!global.getDeclaredField) {
    global.getDeclaredField = (obj, name, isStatic) => {
        let cls = isStatic ? global.toRawClass(obj) : obj.getClass()
        let field
        while (1) {
            try {
                field = cls.getDeclaredField(name)
                break
            } catch (e) {
                cls = cls.getSuperclass()
                if (!cls) throw e
            }
        }
        field.setAccessible(true)
        return field
    }
    global.getField = (obj, name, isStatic) => {
        return global.getDeclaredField(obj, name, isStatic).get(obj)
    }
    global.setField = (obj, name, value, isStatic) => {
        return global.getDeclaredField(obj, name, isStatic).set(obj, value)
    }
}

// 全视切换施法世界；CastingEnvironment.world 是 final 实例字段。
if (!global.setCastingWorld) {
    let unsafe = global.getField('sun.misc.Unsafe', 'theUnsafe', 1)
    global.setCastingWorld = (env, world) => {
        let field = global.getDeclaredField(env, 'world')
        unsafe.putObject(env, unsafe.objectFieldOffset(field), world)
    }
}

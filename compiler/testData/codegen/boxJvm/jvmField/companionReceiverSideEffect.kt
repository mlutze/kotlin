// TARGET_BACKEND: JVM
// WITH_STDLIB
// FILE: box.kt
val log = mutableListOf<String>()

class A {
    companion object {
        @JvmField
        val x = "x"

        @JvmField
        var y = "y0"

        @JvmField
        var count = 0

        private lateinit var z: String

        private val p = "p"
    }

    fun readPrivate(): String = getA("priv").p

    fun writeAndReadLateinit(): String {
        getA("lateSet").z = rhs("z", "z1")
        return getA("lateGet").z
    }
}

object O {
    @JvmField
    val v = "v"

    @JvmField
    var w = "w0"
}

fun getA(tag: String): A.Companion {
    log += "A:$tag"
    return A.Companion
}

fun getO(tag: String): O {
    log += "O:$tag"
    return O
}

fun rhs(tag: String, value: String): String {
    log += "rhs:$tag"
    return value
}

fun box(): String {
    val r1 = getA("get").x
    if (r1 != "x") return "fail r1: $r1"

    getA("set").y = rhs("y", "y1")
    if (A.y != "y1") return "fail y: ${A.y}"

    val r2 = A().writeAndReadLateinit()
    if (r2 != "z1") return "fail r2: $r2"

    getA("inc").count += 1
    if (A.count != 1) return "fail count: ${A.count}"

    val r3 = A().readPrivate()
    if (r3 != "p") return "fail r3: $r3"

    val r4 = getO("get").v
    if (r4 != "v") return "fail r4: $r4"

    getO("set").w = rhs("w", "w1")
    if (O.w != "w1") return "fail w: ${O.w}"

    val r5 = getA(getO("nested").v).x
    if (r5 != "x") return "fail r5: $r5"

    val r6 = getOther("get").x
    if (r6 != "ox") return "fail r6: $r6"

    getOther("set").y = rhs("oy", "oy1")
    if (Other.y != "oy1") return "fail oy: ${Other.y}"

    val r7 = getOtherObj("get").v
    if (r7 != "ov") return "fail r7: $r7"

    getOtherObj("set").w = rhs("ow", "ow1")
    if (OtherObj.w != "ow1") return "fail ow: ${OtherObj.w}"

    val expected = listOf(
        "A:get",
        "A:set", "rhs:y",
        "A:lateSet", "rhs:z",
        "A:lateGet",
        "A:inc",
        "A:priv",
        "O:get",
        "O:set", "rhs:w",
        "O:nested", "A:v",
        "Other:get",
        "Other:set", "rhs:oy",
        "OtherObj:get",
        "OtherObj:set", "rhs:ow",
    )
    if (log != expected) return "fail log: $log"
    return "OK"
}

// FILE: other.kt
class Other {
    companion object {
        @JvmField
        val x = "ox"

        @JvmField
        var y = "oy0"
    }
}

object OtherObj {
    @JvmField
    val v = "ov"

    @JvmField
    var w = "ow0"
}

fun getOther(tag: String): Other.Companion {
    log += "Other:$tag"
    return Other.Companion
}

fun getOtherObj(tag: String): OtherObj {
    log += "OtherObj:$tag"
    return OtherObj
}

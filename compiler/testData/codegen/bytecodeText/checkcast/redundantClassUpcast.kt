// WITH_STDLIB

open class CBase(val v: Int) {
    open fun id(): Int = v
}

class CSub1(v: Int) : CBase(v)

enum class Color { RED, BLUE }

class Holder {
    var baseField: CBase = CSub1(1)

    fun writeField(s: CSub1) {
        baseField = s
    }
}

fun takeBase(b: CBase): Int = b.id()
fun takeNumber(n: Number): Int = n.toInt()
fun takeEnums(a: Array<out Enum<*>>): Int = a.size

fun directCalls(s: CSub1, enums: Array<Color>): Int {
    return takeBase(s) +
        takeNumber(42) +
        takeEnums(enums)
}

fun nonInlineReturn(s: CSub1): CBase = s

fun storeInArray(arr: Array<CBase>, s: CSub1) {
    arr[0] = s
}

// 2 CHECKCAST
// 0 CHECKCAST CBase
// 0 CHECKCAST java/lang/Number
// 0 CHECKCAST \[Ljava/lang/Enum;

// WITH_STDLIB

open class CBase
class CSub1 : CBase()
class CSub2 : CBase()

fun take2D(a: Array<out Array<out CBase>>): Int = a.size

fun pass2D(a: Array<Array<CSub1>>): Int = take2D(a)

fun classMerge(c: Boolean, s1: CSub1, s2: CSub2): CBase = if (c) s1 else s2

fun classVal(s: CSub1): CBase {
    val b: CBase = s
    return b
}

// 1 CHECKCAST \[\[LCBase;
// 3 CHECKCAST CBase

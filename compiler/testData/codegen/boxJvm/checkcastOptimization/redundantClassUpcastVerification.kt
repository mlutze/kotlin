// TARGET_BACKEND: JVM
// WITH_STDLIB

open class CBase(val name: String) {
    fun baseMethod(): String = name
}

class CSub1 : CBase("sub1")
class CSub2 : CBase("sub2")

enum class Kind { A, B }

inline fun useBase(b: CBase, c: Boolean): String {
    val x: CBase = if (c) b else CSub2()
    return x.baseMethod()
}

inline fun makeBaseSingle(): CBase = CSub1()

inline fun makeBaseMulti(c: Boolean): CBase {
    if (c) return CSub1()
    return CSub2()
}

inline fun runBlock(block: () -> CBase): CBase = block()

inline fun withDefaultLambda(
    c: Boolean,
    block: () -> CBase = label@{
        if (c) return@label CSub1()
        CSub2()
    }
): CBase = block()

fun testClassMerges(c: Boolean): String {
    val fromIf: CBase = if (c) CSub1() else CSub2()
    val fromWhen: CBase = when (if (c) 1 else 2) {
        1 -> CSub1()
        else -> CSub2()
    }
    val fromTry: CBase = try {
        if (c) CSub1() else throw IllegalStateException()
    } catch (e: IllegalStateException) {
        CSub2()
    }
    var mutableBase: CBase = CSub1()
    if (!c) {
        mutableBase = CSub2()
    }
    val immVal: CBase = CSub1()
    val leakFromVal: CBase = if (c) immVal else CSub2()
    val leakFromInlineParam = useBase(CSub1(), c)
    val leakFromInlineSingle: CBase = if (c) makeBaseSingle() else CSub2()
    val leakFromInlineMulti: CBase = makeBaseMulti(c)
    val leakFromInlineLambda: CBase = if (c) runBlock {
        if (c) return@runBlock CSub1()
        CSub2()
    } else CSub2()
    val leakFromDefaultLambda: CBase = withDefaultLambda(c)

    return listOf(
        fromIf.baseMethod(),
        fromWhen.baseMethod(),
        fromTry.baseMethod(),
        mutableBase.baseMethod(),
        leakFromVal.baseMethod(),
        leakFromInlineParam,
        leakFromInlineSingle.baseMethod(),
        leakFromInlineMulti.baseMethod(),
        leakFromInlineLambda.baseMethod(),
        leakFromDefaultLambda.baseMethod(),
    ).joinToString(",")
}

fun takeBaseArray(a: Array<out CBase>): String = a[0].baseMethod()
fun takeEnumArray(a: Array<out Enum<*>>): String = a[0].name
fun take2DArray(a: Array<out Array<out CBase>>): String = a[0][0].baseMethod()

fun testArrays(c: Boolean): String {
    val s1 = arrayOf(CSub1())
    val s2 = arrayOf(CSub2())
    val merged: Array<out CBase> = if (c) s1 else s2
    val enums = arrayOf(Kind.A)
    val matrix = arrayOf(arrayOf(CSub1()))
    return "${takeBaseArray(s1)},${takeBaseArray(merged)},${takeEnumArray(enums)},${take2DArray(matrix)}"
}

fun takeNumber(n: Number): Int = n.toInt()

fun testBoxedNumber(c: Boolean): Int {
    val mergedNum: Number = if (c) 7 else 9.0
    return takeNumber(5) + mergedNum.toInt()
}

fun testNothing(c: Boolean): CBase {
    val n: Nothing? = null
    return if (c) CSub1() else (n ?: CSub2())
}

fun box(): String {
    val cTrue = testClassMerges(true)
    if (cTrue != "sub1,sub1,sub1,sub1,sub1,sub1,sub1,sub1,sub1,sub1") return "FAIL cTrue: $cTrue"
    val cFalse = testClassMerges(false)
    if (cFalse != "sub2,sub2,sub2,sub2,sub2,sub2,sub2,sub2,sub2,sub2") return "FAIL cFalse: $cFalse"

    val aTrue = testArrays(true)
    if (aTrue != "sub1,sub1,A,sub1") return "FAIL aTrue: $aTrue"
    val aFalse = testArrays(false)
    if (aFalse != "sub1,sub2,A,sub1") return "FAIL aFalse: $aFalse"

    if (testBoxedNumber(true) != 12) return "FAIL numTrue"
    if (testBoxedNumber(false) != 14) return "FAIL numFalse"

    if (testNothing(true).baseMethod() != "sub1") return "FAIL nothingTrue"
    if (testNothing(false).baseMethod() != "sub2") return "FAIL nothingFalse"

    return "OK"
}

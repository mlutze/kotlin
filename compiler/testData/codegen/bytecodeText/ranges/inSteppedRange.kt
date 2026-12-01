fun inIntPow2(x: Int, a: Int, b: Int) = x in a..b step 2

fun inIntNonNegConst(x: Int, b: Int) = x in 1..b step 3

fun inIntGeneral(x: Int, a: Int, b: Int) = x in a..b step 3

fun inIntRuntimeStep(x: Int, a: Int, b: Int, s: Int) = x in a..b step s

fun inLongPow2(x: Long, a: Long, b: Long) = x in a..b step 4L

fun inLongGeneral(x: Long, a: Long, b: Long) = x in a..b step 3L

fun inChar(x: Char, a: Char, b: Char) = x in a..b step 3

fun inUInt(x: UInt, a: UInt, b: UInt) = x in a..b step 3

fun inULong(x: ULong, a: ULong, b: ULong) = x in a..b step 3L

fun inDownTo(x: Int, a: Int, b: Int) = x in b downTo a step 2

fun inUntil(x: Int, a: Int, b: Int) = x in a until b step 3

fun inRangeUntil(x: Int, a: Int, b: Int) = x in a..<b step 3

// 0 contains
// 0 getProgressionLastElement
// 0 box-impl
// 0 CHECKCAST
// 0 IntProgression
// 0 LongProgression
// 0 CharProgression
// 0 UIntProgression
// 0 ULongProgression
// 2 IAND
// 1 LAND
// 2 IREM
// 7 remainderUnsigned

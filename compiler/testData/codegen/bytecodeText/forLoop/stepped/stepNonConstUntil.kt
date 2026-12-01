fun zeroUntilSizeStep2(size: Int): Int {
    var sum = 0
    for (i in 0 until size step 2) sum += i
    return sum
}

fun zeroRangeUntilSizeStep2(size: Int): Int {
    var sum = 0
    for (i in 0..<size step 2) sum += i
    return sum
}

fun nonConstBounds(a: Int, b: Int, k: Int, aL: Long, bL: Long, aC: Char, bC: Char): Long {
    var sum = 0L
    for (i in a until b step 3) sum += i
    for (i in a..<b step 3) sum += i
    for (i in a until b step k) sum += i
    for (i in a until b step 1) sum += i
    for (i in a until b step 2 step 3) sum += i
    for (i in (a until b).reversed()) sum += i
    for (i in (a until b).reversed().reversed()) sum += i
    for (i in (a until b).reversed() step 3) sum += i
    for (i in (a until b step 3).reversed()) sum += i
    for (i in aL until bL step 3L) sum += i
    for (i in (aL..<bL).reversed()) sum += i
    for (i in aC until bC step 3) sum += i.code
    for (i in (aC..<bC).reversed()) sum += i.code
    return sum
}

// 0 iterator
// 0 until
// 0 rangeUntil
// 0 reversed
// 0 getStart
// 0 getEnd
// 0 getFirst
// 0 getLast
// 0 getStep
// 11 INVOKESTATIC kotlin/internal/ProgressionUtilKt.getProgressionLastElement
// 1 NEW java/lang/IllegalArgumentException
// 1 ATHROW

// 31 IF
// 126 ILOAD
// 53 ISTORE
// 18 IADD
// 0 ISUB
// 10 IINC

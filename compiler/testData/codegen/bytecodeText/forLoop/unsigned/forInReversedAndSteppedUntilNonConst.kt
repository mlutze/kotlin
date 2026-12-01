fun testUInt(a: UInt, b: UInt): Int {
    var sum = 0
    for (i in 0u until b step 2) sum += i.toInt()
    for (i in (a until b).reversed()) sum += i.toInt()
    for (i in (a..<b).reversed()) sum += i.toInt()
    for (i in a until b step 3) sum += i.toInt()
    for (i in a..<b step 3) sum += i.toInt()
    for (i in (a until b).reversed() step 3) sum += i.toInt()
    for (i in (a until b step 3).reversed()) sum += i.toInt()
    return sum
}

fun testULong(a: ULong, b: ULong): Long {
    var sum = 0L
    for (i in a until b step 3L) sum += i.toLong()
    for (i in (a..<b).reversed()) sum += i.toLong()
    return sum
}

fun testUByteAndUShort(aB: UByte, bB: UByte, aS: UShort, bS: UShort): Int {
    var sum = 0
    for (i in (aB until bB).reversed()) sum += i.toInt()
    for (i in aB until bB step 3) sum += i.toInt()
    for (i in (aS until bS).reversed()) sum += i.toInt()
    for (i in aS until bS step 3) sum += i.toInt()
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
// 8 INVOKESTATIC kotlin/internal/UProgressionUtilKt.getProgressionLastElement
// 0 NEW java/lang/IllegalArgumentException
// 0 ATHROW
// 0 INVOKESTATIC kotlin/U(Int|Long).constructor-impl
// 0 INVOKE\w+ kotlin/U(Int|Long).(un)?box-impl

// 26 IF
// 128 ILOAD
// 69 ISTORE
// 22 IADD
// 0 ISUB
// 11 IINC

// KJS_WITH_FULL_RUNTIME
// WITH_STDLIB

import kotlin.test.*

var log = StringBuilder()

fun record(tag: String, value: Int): Int {
    log.append(tag)
    return value
}

fun expectOrder(expected: String, block: () -> Unit) {
    log = StringBuilder()
    block()
    assertEquals(expected, log.toString())
}

fun intStep(v: Int): Int = v
fun longStep(v: Long): Long = v
fun intVal(v: Int): Int = v
fun longVal(v: Long): Long = v
fun charVal(v: Char): Char = v
fun uintVal(v: UInt): UInt = v
fun ulongVal(v: ULong): ULong = v

fun assertThrowsIAE(block: () -> Unit) {
    try {
        block()
        fail("Expected IllegalArgumentException")
    } catch (_: IllegalArgumentException) {
    }
}

fun testInt() {
    for (x in -2..12) {
        val r2 = 0..10 step 2
        assertEquals(r2.contains(x), x in 0..10 step 2)
        assertEquals(!r2.contains(x), x !in 0..10 step 2)
        assertEquals(r2.contains(x), x in 0..10 step intStep(2))

        val r3 = 1..10 step 3
        assertEquals(r3.contains(x), x in 1..10 step 3)
        assertEquals(r3.contains(x), x in 1..10 step intStep(3))

        val r1 = 1..5 step 1
        assertEquals(r1.contains(x), x in 1..5 step 1)
    }

    for (x in -7..7) {
        val rNegPos2 = -1..3 step 2
        assertEquals(rNegPos2.contains(x), x in -1..3 step 2)
        assertEquals(rNegPos2.contains(x), x in intVal(-1)..intVal(3) step intStep(2))

        val rNegPos3 = -5..5 step 3
        assertEquals(rNegPos3.contains(x), x in -5..5 step 3)
        assertEquals(rNegPos3.contains(x), x in intVal(-5)..intVal(5) step intStep(3))

        val rNegPos4 = -4..4 step 4
        assertEquals(rNegPos4.contains(x), x in -4..4 step 4)
    }

    for (x in -12..1) {
        val rNeg = -10..-1 step 3
        assertEquals(rNeg.contains(x), x in -10..-1 step 3)
        assertEquals(rNeg.contains(x), x in -10..-1 step intStep(3))
    }

    assertTrue(Int.MIN_VALUE in Int.MIN_VALUE..Int.MAX_VALUE step 3)
    assertTrue(Int.MAX_VALUE in Int.MIN_VALUE..Int.MAX_VALUE step 3)
    assertFalse((Int.MAX_VALUE - 1) in Int.MIN_VALUE..Int.MAX_VALUE step 3)
    assertTrue(Int.MAX_VALUE in Int.MIN_VALUE..Int.MAX_VALUE step intStep(3))
    assertTrue(Int.MAX_VALUE in Int.MIN_VALUE..Int.MAX_VALUE step 5)
    assertFalse(Int.MAX_VALUE in Int.MIN_VALUE..Int.MAX_VALUE step 2)
    assertTrue((Int.MAX_VALUE - 1) in Int.MIN_VALUE..Int.MAX_VALUE step 2)
    assertTrue(Int.MIN_VALUE in Int.MIN_VALUE..Int.MAX_VALUE step Int.MAX_VALUE)
    assertTrue((-1) in Int.MIN_VALUE..Int.MAX_VALUE step Int.MAX_VALUE)
    assertTrue((Int.MAX_VALUE - 1) in Int.MIN_VALUE..Int.MAX_VALUE step Int.MAX_VALUE)
    assertFalse(Int.MAX_VALUE in Int.MIN_VALUE..Int.MAX_VALUE step Int.MAX_VALUE)
    assertFalse(0 in Int.MIN_VALUE..0 step 3)
    assertTrue((-2) in Int.MIN_VALUE..0 step 3)
    assertFalse(Int.MAX_VALUE in -1..Int.MAX_VALUE step 3)
    assertTrue((Int.MAX_VALUE - 2) in -1..Int.MAX_VALUE step 3)
    assertFalse((-1) in Int.MIN_VALUE..-1 step 3)
    assertTrue((-2) in Int.MIN_VALUE..-1 step 3)

    assertFalse(5 in 10..1 step 2)
    assertFalse(5 in 10..1 step 3)
    assertFalse(5 in intVal(10)..intVal(1) step intStep(3))

    assertTrue(4 in 1.toByte()..10.toByte() step 3)
    assertFalse(5 in 1.toByte()..10.toByte() step 3)
    assertTrue((-1) in (-10).toShort()..10.toShort() step 3)
    assertFalse(0 in (-10).toShort()..10.toShort() step 3)

    val w = when (intVal(7)) {
        in 1..10 step 3 -> "hit"
        else -> "miss"
    }
    assertEquals("hit", w)

    assertThrowsIAE { 5 in 1..10 step 0 }
    assertThrowsIAE { 5 in 1..10 step -2 }
    assertThrowsIAE { 5 in 1..10 step Int.MIN_VALUE }
    assertThrowsIAE { 100 in 1..10 step intStep(0) }
    assertThrowsIAE { 5 in 10..1 step intStep(0) }
    assertThrowsIAE { 5 in 1..10 step intStep(-3) }
    assertThrowsIAE { 5 in 1..10 step intStep(Int.MIN_VALUE) }
}

fun testLong() {
    for (x in -7L..7L) {
        val r2 = -4L..4L step 2L
        assertEquals(r2.contains(x), x in -4L..4L step 2L)
        val r3 = -5L..5L step 3L
        assertEquals(r3.contains(x), x in -5L..5L step 3L)
        assertEquals(r3.contains(x), x in longVal(-5L)..longVal(5L) step longStep(3L))
    }

    assertTrue(Long.MIN_VALUE in Long.MIN_VALUE..Long.MAX_VALUE step 3L)
    assertTrue(Long.MAX_VALUE in Long.MIN_VALUE..Long.MAX_VALUE step 3L)
    assertFalse((Long.MAX_VALUE - 1L) in Long.MIN_VALUE..Long.MAX_VALUE step 3L)
    assertTrue(Long.MAX_VALUE in Long.MIN_VALUE..Long.MAX_VALUE step longStep(3L))
    assertTrue(Long.MAX_VALUE in Long.MIN_VALUE..Long.MAX_VALUE step 5L)
    assertFalse(Long.MAX_VALUE in Long.MIN_VALUE..Long.MAX_VALUE step 2L)
    assertTrue((Long.MAX_VALUE - 1L) in Long.MIN_VALUE..Long.MAX_VALUE step 2L)
    assertTrue((-1L) in Long.MIN_VALUE..Long.MAX_VALUE step Long.MAX_VALUE)
    assertTrue((Long.MAX_VALUE - 1L) in Long.MIN_VALUE..Long.MAX_VALUE step Long.MAX_VALUE)
    assertFalse(Long.MAX_VALUE in Long.MIN_VALUE..Long.MAX_VALUE step Long.MAX_VALUE)

    assertTrue(4L in 1..10L step 3L)
    assertFalse(5L in 1..10L step 3L)

    assertThrowsIAE { 5L in 1L..10L step 0L }
    assertThrowsIAE { 5L in 1L..10L step -2L }
    assertThrowsIAE { 5L in 1L..10L step Long.MIN_VALUE }
    assertThrowsIAE { 100L in 1L..10L step longStep(0L) }
    assertThrowsIAE { 5L in 10L..1L step longStep(-3L) }
    assertThrowsIAE { 5L in 1L..10L step longStep(Long.MIN_VALUE) }
}

fun testChar() {
    for (c in 'a'..'k') {
        val r2 = 'a'..'j' step 2
        assertEquals(r2.contains(c), c in 'a'..'j' step 2)
        val r3 = 'a'..'j' step 3
        assertEquals(r3.contains(c), c in 'a'..'j' step 3)
        assertEquals(r3.contains(c), c in charVal('a')..charVal('j') step intStep(3))
        val rd = 'j' downTo 'a' step 3
        assertEquals(rd.contains(c), c in 'j' downTo 'a' step 3)
    }
    assertTrue('\uFFFF' in '\u0000'..'\uFFFF' step 3)
    assertFalse('\uFFFE' in '\u0000'..'\uFFFF' step 3)
    assertThrowsIAE { 'b' in 'a'..'z' step intStep(0) }
    assertThrowsIAE { 'b' in 'a'..'z' step -1 }
}

fun testUnsigned() {
    for (x in 0u..12u) {
        val r2 = 0u..10u step 2
        assertEquals(r2.contains(x), x in 0u..10u step 2)
        val r3 = 1u..10u step 3
        assertEquals(r3.contains(x), x in 1u..10u step 3)
        assertEquals(r3.contains(x), x in uintVal(1u)..uintVal(10u) step intStep(3))
    }
    assertTrue(UInt.MAX_VALUE in 0u..UInt.MAX_VALUE step 3)
    assertFalse((UInt.MAX_VALUE - 1u) in 0u..UInt.MAX_VALUE step 3)
    assertTrue(UInt.MAX_VALUE in 0u..UInt.MAX_VALUE step intStep(3))
    assertTrue((UInt.MAX_VALUE - 1u) in 0u..UInt.MAX_VALUE step Int.MAX_VALUE)
    assertFalse(UInt.MAX_VALUE in 0u..UInt.MAX_VALUE step Int.MAX_VALUE)
    assertTrue(4u in 1.toUByte()..10.toUByte() step 3)
    assertFalse(5u in 1.toUByte()..10.toUByte() step 3)
    assertTrue(4u in 1.toUShort()..10.toUShort() step 3)
    assertFalse(5u in 1.toUShort()..10.toUShort() step 3)
    assertThrowsIAE { 5u in 1u..10u step intStep(0) }
    assertThrowsIAE { 5u in 1u..10u step -2 }
    assertThrowsIAE { 5u in 1u..10u step Int.MIN_VALUE }

    for (x in 0uL..12uL) {
        val r2 = 0uL..10uL step 2L
        assertEquals(r2.contains(x), x in 0uL..10uL step 2L)
        val r3 = 1uL..10uL step 3L
        assertEquals(r3.contains(x), x in 1uL..10uL step 3L)
        assertEquals(r3.contains(x), x in ulongVal(1uL)..ulongVal(10uL) step longStep(3L))
    }
    assertTrue(ULong.MAX_VALUE in 0uL..ULong.MAX_VALUE step 3L)
    assertFalse((ULong.MAX_VALUE - 1uL) in 0uL..ULong.MAX_VALUE step 3L)
    assertTrue(ULong.MAX_VALUE in 0uL..ULong.MAX_VALUE step longStep(3L))
    assertTrue((ULong.MAX_VALUE - 1uL) in 0uL..ULong.MAX_VALUE step Long.MAX_VALUE)
    assertFalse(ULong.MAX_VALUE in 0uL..ULong.MAX_VALUE step Long.MAX_VALUE)
    assertThrowsIAE { 5uL in 1uL..10uL step longStep(0L) }
    assertThrowsIAE { 5uL in 1uL..10uL step -2L }
    assertThrowsIAE { 5uL in 1uL..10uL step Long.MIN_VALUE }
}

fun testUntilDownToChainedReversed() {
    for (x in -6..12) {
        val ru2 = 0 until 10 step 2
        assertEquals(ru2.contains(x), x in 0 until 10 step 2)
        val ru3 = -5..<5 step 3
        assertEquals(ru3.contains(x), x in -5..<5 step 3)

        val rd1 = 3 downTo 1
        assertEquals(rd1.contains(x), x in 3 downTo 1)
        val rd2 = 10 downTo 1 step 2
        assertEquals(rd2.contains(x), x in 10 downTo 1 step 2)
        val rd3 = 10 downTo 1 step 3
        assertEquals(rd3.contains(x), x in 10 downTo 1 step 3)
        assertEquals(rd3.contains(x), x in 10 downTo 1 step intStep(3))

        val rChained = 1..10 step 2 step 3
        assertEquals(rChained.contains(x), x in 1..10 step 2 step 3)
        val rChainedSame = 1..10 step 2 step 2
        assertEquals(rChainedSame.contains(x), x in 1..10 step 2 step 2)

        val rStepRev = (1..10 step 2).reversed()
        assertEquals(rStepRev.contains(x), x in (1..10 step 2).reversed())
        assertEquals(rStepRev.contains(x), x in (1..10 step intStep(2)).reversed())

        val rStepRevRev = (1..10 step 3).reversed().reversed()
        assertEquals(rStepRevRev.contains(x), x in (1..10 step 3).reversed().reversed())
        assertEquals(rStepRevRev.contains(x), x in (1..10 step intStep(3)).reversed().reversed())

        val rRevStep = (1..10).reversed() step 2
        assertEquals(rRevStep.contains(x), x in (1..10).reversed() step 2)
        assertEquals(rRevStep.contains(x), x in (1..10).reversed() step intStep(2))
    }

    assertFalse(0 in 0 until Int.MIN_VALUE step 2)
    assertFalse(Int.MIN_VALUE in 0 until Int.MIN_VALUE step 2)
    assertThrowsIAE { 0 in 0 until Int.MIN_VALUE step 0 }
    assertThrowsIAE { 0 in 0 until Int.MIN_VALUE step intStep(0) }

    assertTrue(Int.MIN_VALUE in Int.MAX_VALUE downTo Int.MIN_VALUE step 3)
    assertTrue(Int.MAX_VALUE in Int.MAX_VALUE downTo Int.MIN_VALUE step 3)
    assertFalse((Int.MIN_VALUE + 1) in Int.MAX_VALUE downTo Int.MIN_VALUE step 3)
    assertThrowsIAE { 5 in 10 downTo 1 step 0 }
    assertThrowsIAE { 5 in 10 downTo 1 step -2 }
    assertThrowsIAE { 5 in 10 downTo 1 step Int.MIN_VALUE }
    assertThrowsIAE { 5 in 10 downTo 1 step intStep(0) }
    assertThrowsIAE { 5 in 10 downTo 1 step intStep(Int.MIN_VALUE) }
}

fun testErasedAndNullable() {
    val erased: Iterable<Any> = 1..10 step 2
    assertFalse("hello" in erased)
    assertFalse(1L in erased)
    assertEquals((1 as Any) == (1.toByte() as Any), 1.toByte() in erased)
    assertTrue(1 in erased)
    assertFalse(2 in erased)

    val nullable: Int? = null
    assertFalse(nullable in 1..10 step 2)
    val nonNullNullable: Int? = 3
    assertTrue(nonNullNullable in 1..10 step 2)
}

fun testEvaluationOrderAndMutation() {
    expectOrder("ABSX") {
        assertTrue(record("X", 5) in record("A", 1)..record("B", 10) step record("S", 2))
    }
    expectOrder("ABSX") {
        assertFalse(record("X", 0) in record("A", 1)..record("B", 10) step record("S", 2))
    }
    expectOrder("ABS") {
        assertFalse(0 in record("A", 1)..record("B", 10) step record("S", 2))
    }
    expectOrder("ABS") {
        assertThrowsIAE {
            record("X", 5) in record("A", 1)..record("B", 10) step record("S", 0)
        }
    }
    expectOrder("AB") {
        assertThrowsIAE {
            record("X", 5) in record("A", 1)..record("B", 10) step 0
        }
    }
    expectOrder("B") {
        assertFalse(0 in 1..record("B", 3))
    }
    expectOrder("ABSX") {
        assertFalse(record("X", 10) in (record("A", 1)..record("B", 10) step record("S", 2)).reversed())
    }

    var a = 1
    fun mutateA(): Int {
        a = 100
        return 10
    }
    assertTrue(3 in a..mutateA() step 2)

    var s = 2
    fun mutateS(): Int {
        s = 3
        return 3
    }
    assertTrue(mutateS() in 1..10 step s)
}

fun box(): String {
    testInt()
    testLong()
    testChar()
    testUnsigned()
    testUntilDownToChainedReversed()
    testErasedAndNullable()
    testEvaluationOrderAndMutation()
    return "OK"
}

// WITH_STDLIB
import kotlin.test.*

fun <T> id(x: T): T = x

fun box(): String {
    val ints = mutableListOf<Int>()

    for (size in listOf(Int.MIN_VALUE, -5, 0, 1, 2, 5, 6)) {
        ints.clear()
        for (i in 0 until id(size) step 2) ints += i
        val expected = (0 until size).step(2).toList()
        assertEquals(expected, ints)

        ints.clear()
        for (i in 0..<id(size) step 2) ints += i
        assertEquals(expected, ints)
    }

    ints.clear()
    for (i in id(Int.MIN_VALUE) until id(Int.MIN_VALUE) step 2) ints += i
    assertEquals(emptyList(), ints)

    ints.clear()
    for (i in id(Int.MIN_VALUE) until id(Int.MIN_VALUE + 1) step 2) ints += i
    assertEquals(listOf(Int.MIN_VALUE), ints)

    ints.clear()
    for (i in id(Int.MAX_VALUE - 2) until id(Int.MAX_VALUE) step 2) ints += i
    assertEquals(listOf(Int.MAX_VALUE - 2), ints)

    ints.clear()
    for (i in (id(Int.MIN_VALUE) until id(Int.MIN_VALUE)).reversed()) ints += i
    assertEquals(emptyList(), ints)

    ints.clear()
    for (i in (id(Int.MIN_VALUE) until id(Int.MIN_VALUE + 1)).reversed()) ints += i
    assertEquals(listOf(Int.MIN_VALUE), ints)

    ints.clear()
    for (i in (id(1) until id(8)).reversed() step id(2)) ints += i
    assertEquals(listOf(7, 5, 3, 1), ints)

    ints.clear()
    for (i in (id(1) until id(8) step id(2)).reversed()) ints += i
    assertEquals(listOf(7, 5, 3, 1), ints)

    ints.clear()
    for (i in id(1) until id(10) step id(2) step id(3)) ints += i
    assertEquals(listOf(1, 4, 7), ints)

    ints.clear()
    for (i in (id(1) until id(10) step id(2)).reversed() step id(3)) ints += i
    assertEquals(listOf(9, 6, 3), ints)

    ints.clear()
    for (i in id(0) until id(Int.MIN_VALUE) step 1) ints += i
    assertEquals(emptyList(), ints)

    ints.clear()
    for (i in id(0) until id(4) step 1) ints += i
    assertEquals(listOf(0, 1, 2, 3), ints)

    val log = StringBuilder()
    fun logged(tag: String, value: Int): Int = value.also { log.append(tag) }

    assertFailsWith<IllegalArgumentException> {
        for (i in logged("a;", 5) until logged("b;", 3) step logged("s;", 0)) {
            fail("unreachable")
        }
    }
    assertEquals("a;b;s;", log.toString())

    log.clear()
    assertFailsWith<IllegalArgumentException> {
        for (i in logged("a;", 0) until logged("b;", Int.MIN_VALUE) step logged("s;", -1)) {
            fail("unreachable")
        }
    }
    assertEquals("a;b;s;", log.toString())

    log.clear()
    assertFailsWith<IllegalArgumentException> {
        for (i in logged("a;", 0) until logged("b;", Int.MIN_VALUE) step logged("s1;", 0) step logged("s2;", 2)) {
            fail("unreachable")
        }
    }
    assertEquals("a;b;s1;", log.toString())

    log.clear()
    assertFailsWith<IllegalArgumentException> {
        for (i in logged("a;", 5) until logged("b;", 3) step logged("s1;", 2) step logged("s2;", 0)) {
            fail("unreachable")
        }
    }
    assertEquals("a;b;s1;s2;", log.toString())

    var mutableStart = 1
    ints.clear()
    for (i in mutableStart until run { mutableStart = 10; 5 } step 2) ints += i
    assertEquals(listOf(1, 3), ints)

    ints.clear()
    for (i in (-130 until id(Byte.MIN_VALUE)).reversed()) ints += i
    assertEquals(listOf(-129, -130), ints)

    ints.clear()
    for (i in -130 until id(Byte.MIN_VALUE) step 2) ints += i
    assertEquals(listOf(-130), ints)

    ints.clear()
    for (i in (id(Byte.MIN_VALUE) until id(Byte.MIN_VALUE)).reversed()) ints += i
    assertEquals(emptyList(), ints)

    ints.clear()
    for (i in (-32770 until id(Short.MIN_VALUE)).reversed()) ints += i
    assertEquals(listOf(-32769, -32770), ints)

    val longs = mutableListOf<Long>()
    for (i in id(Long.MIN_VALUE) until id(Long.MIN_VALUE) step 2L) longs += i
    assertEquals(emptyList(), longs)
    for (i in (id(Long.MAX_VALUE - 2L) until id(Long.MAX_VALUE)).reversed() step 2L) longs += i
    assertEquals(listOf(Long.MAX_VALUE - 1L), longs)

    val chars = mutableListOf<Char>()
    for (i in id(Char.MIN_VALUE) until id(Char.MIN_VALUE) step 2) chars += i
    assertEquals(emptyList(), chars)
    for (i in (id(Char.MAX_VALUE - 2) until id(Char.MAX_VALUE)).reversed()) chars += i
    assertEquals(listOf(Char.MAX_VALUE - 1, Char.MAX_VALUE - 2), chars)

    val uints = mutableListOf<UInt>()
    for (i in 0u until id(0u) step 2) uints += i
    assertEquals(emptyList(), uints)
    for (i in id(0x7FFF_FFFEu) until id(0x8000_0001u) step 2) uints += i
    assertEquals(listOf(0x7FFF_FFFEu, 0x8000_0000u), uints)
    uints.clear()
    for (i in (id(UInt.MAX_VALUE - 2u) until id(UInt.MAX_VALUE)).reversed()) uints += i
    assertEquals(listOf(UInt.MAX_VALUE - 1u, UInt.MAX_VALUE - 2u), uints)
    uints.clear()
    for (i in (id(0u.toUByte()) until id(0u.toUByte())).reversed()) uints += i
    assertEquals(emptyList(), uints)
    for (i in id(252u.toUByte()) until id(UByte.MAX_VALUE) step 2) uints += i
    assertEquals(listOf(252u, 254u), uints)
    uints.clear()
    for (i in (id(65533u.toUShort()) until id(UShort.MAX_VALUE)).reversed()) uints += i
    assertEquals(listOf(65534u, 65533u), uints)

    val ulongs = mutableListOf<ULong>()
    for (i in 0uL until id(0uL) step 2L) ulongs += i
    assertEquals(emptyList(), ulongs)
    for (i in (id(0x7FFF_FFFF_FFFF_FFFEuL) until id(0x8000_0000_0000_0000uL)).reversed()) ulongs += i
    assertEquals(listOf(0x7FFF_FFFF_FFFF_FFFFuL, 0x7FFF_FFFF_FFFF_FFFEuL), ulongs)
    ulongs.clear()
    for (i in id(ULong.MAX_VALUE - 2uL) until id(ULong.MAX_VALUE) step 2L) ulongs += i
    assertEquals(listOf(ULong.MAX_VALUE - 2uL), ulongs)

    val indexed = mutableListOf<Pair<Int, Int>>()
    for ((idx, v) in (0 until id(5) step 2).withIndex()) indexed += idx to v
    assertEquals(listOf(0 to 0, 1 to 2, 2 to 4), indexed)

    indexed.clear()
    for ((idx, v) in (0 until id(Int.MIN_VALUE) step 2).withIndex()) indexed += idx to v
    assertEquals(emptyList(), indexed)

    indexed.clear()
    for ((idx, v) in (0 until id(4)).reversed().reversed().withIndex()) indexed += idx to v
    assertEquals(listOf(0 to 0, 1 to 1, 2 to 2, 3 to 3), indexed)

    assertFailsWith<IllegalStateException> {
        for (i in 'a' until (throw IllegalStateException("boom")) step 2) {
            fail("unreachable")
        }
    }

    return "OK"
}

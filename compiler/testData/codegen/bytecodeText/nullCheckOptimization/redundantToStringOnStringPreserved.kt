// WITH_STDLIB

fun makeString(): String = "msg"

private fun testPrivateUncheckedParam(s: String): Nothing = error(s)

fun testCallResult(): Nothing = error(makeString())

fun testUpcastToCharSequence(): Nothing {
    val c: CharSequence = "hello"
    error(c)
}

fun testMergedNullable(cond: Boolean): Nothing = error(if (cond) "a" else makeString())

fun testNonString(x: Any): Nothing = error(x)

private fun testPrivateStringToString(s: String): String = s.toString()

// 5 INVOKEVIRTUAL java/lang/Object\.toString
// 1 INVOKEVIRTUAL java/lang/String\.toString

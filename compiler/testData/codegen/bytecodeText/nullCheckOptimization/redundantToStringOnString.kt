// WITH_STDLIB

fun testErrorLiteral(): Nothing = error("error message")

fun testErrorTemplate(x: Int): Nothing = error("value: $x")

fun testCheckLiteral(cond: Boolean) {
    check(cond) { "failed" }
}

fun testRequireTemplate(cond: Boolean, x: Int) {
    require(cond) { "bad: $x" }
}

fun testErrorCheckedParam(s: String): Nothing = error(s)

fun testErrorAfterCast(x: Any): Nothing {
    val s = x as String
    error(s)
}

fun testExplicitStringToString(s: String): String = s.toString()

fun testChainedToString(s: String): Nothing = error(s.toString())

fun testSafeCallTemplate(x: String?): String = x?.let { "hello: $it" } ?: "none"

// 7 INVOKEVIRTUAL java/lang/Object\.toString
// 2 INVOKEVIRTUAL java/lang/String\.toString
// 3 INVOKEVIRTUAL java/lang/StringBuilder\.toString
// 1 IFNULL
// 1 IFNONNULL

// WITH_STDLIB
// STRING_CONCAT: indy
// JVM_TARGET: 11

fun testErrorTemplate(x: Int): Nothing = error("value: $x")

fun testRequireTemplate(cond: Boolean, x: Int) {
    require(cond) { "bad: $x" }
}

// 2 INVOKEDYNAMIC makeConcat
// 0 INVOKEVIRTUAL java/lang/Object\.toString

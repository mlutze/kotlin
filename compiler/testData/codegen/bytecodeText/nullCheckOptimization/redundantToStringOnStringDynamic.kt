// WITH_STDLIB
// JVM_TARGET: 11

fun testErrorTemplate(x: Int): Nothing = error("value: $x")

fun testRequireTemplate(cond: Boolean, x: Int) {
    require(cond) { "bad: $x" }
}

// 2 INVOKEDYNAMIC makeConcatWithConstants
// 2 INVOKEVIRTUAL java/lang/Object\.toString

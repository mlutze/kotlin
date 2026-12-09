enum class Foo {
    A, B, C { override fun result() = "OK" };
    open fun result() = "Fail"
}

// 2 CHECKCAST

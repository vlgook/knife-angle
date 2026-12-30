package io.github.vlgook.knifeangle

/** «1.10.0» новіша за «1.9.2»: порівнюємо числа, а не рядки. Незрозумілий номер новішим не вважаємо. */
fun isNewer(candidate: String, current: String): Boolean {
    val a = parts(candidate) ?: return false
    val b = parts(current) ?: return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
        if (d != 0) return d > 0
    }
    return false
}

private fun parts(v: String): List<Int>? {
    val p = v.trim().removePrefix("v").split(".").map { it.toIntOrNull() }
    return if (p.any { it == null }) null else p.filterNotNull()
}

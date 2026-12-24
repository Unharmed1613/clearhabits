package eu.clearhabits.app.core

/** [all] with the ids of [moved] in their new order; ids that are not in [moved] keep their places. */
fun reordered(all: List<Long>, moved: List<Long>): List<Long> {
    val movable = moved.toSet()
    val next = moved.filter(all.toSet()::contains).iterator()
    return all.map { if (it in movable) next.next() else it }
}

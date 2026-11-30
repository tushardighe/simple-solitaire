package app.simplesolitaire.engine.tools

import java.io.File

/** Writes the bundled deal list. Run with `gradlew :engine:generateDeals`. */
fun main(args: Array<String>) {
    val out = File(args[0])
    val started = System.currentTimeMillis()
    val deals = DealMaker.first(DealMaker.COUNT)
    out.parentFile.mkdirs()
    out.writeText(deals.joinToString("") { it.encode() + "\n" })

    val taps = deals.map { it.solution.size }.sorted()
    println("Wrote ${deals.size} deals to $out in ${(System.currentTimeMillis() - started) / 1000} s")
    println("Taps to win: least ${taps.first()}, middle ${taps[taps.size / 2]}, most ${taps.last()}")
}

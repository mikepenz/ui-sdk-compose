package com.mikepenz.uisdk.bench

import com.sun.management.ThreadMXBean
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.system.exitProcess

private val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean

private fun allocated(): Long = threads.getThreadAllocatedBytes(Thread.currentThread().threadId())

private fun load(): Double = ManagementFactory.getOperatingSystemMXBean().systemLoadAverage

private fun List<Long>.quantile(q: Double): Long = sorted()[((size - 1) * q).toInt()]

private class Sample(val time: Long, val bytes: Long, val layout: Long, val draw: Long, val frames: Int)

/** Runs [block] until both [atLeast] runs happened and [millis] passed, or [atMost] runs. */
private inline fun repeatFor(millis: Long, atLeast: Int, atMost: Int, block: () -> Unit) {
    val end = System.nanoTime() + millis * 1_000_000
    var i = 0
    while (i < atLeast || (i < atMost && System.nanoTime() < end)) {
        block()
        i++
    }
}

private fun measure(scene: Scene?, block: () -> Unit): Sample {
    val frames = scene?.frames ?: 0
    Phases.layout = 0
    Phases.draw = 0
    val bytes = allocated()
    val start = System.nanoTime()
    block()
    val time = System.nanoTime() - start
    return Sample(time, allocated() - bytes, Phases.layout, Phases.draw, (scene?.frames ?: 0) - frames)
}

private fun report(case: Case, op: String, samples: List<Sample>) {
    println(
        listOf(
            "R", case.scenario, case.variant, op,
            samples.map { it.time }.quantile(0.5), samples.map { it.time }.quantile(0.9),
            samples.map { it.bytes }.quantile(0.5), samples.map { it.layout }.quantile(0.5), samples.map { it.draw }.quantile(0.5),
            samples.map { it.frames.toLong() }.quantile(0.5), samples.size, load(),
        ).joinToString("|"),
    )
}

private fun counted(case: Case, op: String, runs: Int, nodes: Pair<Int, Int>?, block: () -> Unit) {
    Counter.calls.clear()
    Counter.on = true
    repeat(runs) { block() }
    Counter.on = false
    val calls = Counter.calls
    val total = calls.values.sum() / runs
    val sdk = calls.filterKeys { it.startsWith("com.mikepenz.uisdk") && !it.startsWith("com.mikepenz.uisdk.bench") }.values.sum() / runs
    val top = calls.entries.sortedByDescending { it.value }.take(25).joinToString(";") { "${it.key}=${it.value.toDouble() / runs}" }
    println(listOf("C", case.scenario, case.variant, op, total, sdk, nodes?.first ?: "", nodes?.second ?: "", top).joinToString("|"))
}

private fun fork(case: Case) {
    // First composition: a fresh scene each time, the same JVM.
    Counter.on = false
    var first: Scene
    val compose = {
        first = Scene()
        val s = measure(first) { first.setContent(case.content) }
        first.close()
        Sample(s.time, s.bytes, s.layout, s.draw, first.frames)
    }
    repeatFor(5_000, 20, 1500) { val _ = compose() }
    val samples = ArrayList<Sample>()
    repeatFor(2_500, 20, 300) { samples.add(compose()) }
    report(case, "first", samples)

    Scene().use { scene ->
        scene.setContent(case.content)
        val nodes = nodeCounts()
        first = Scene()
        counted(case, "first", 1, nodes) { first.setContent(case.content) }
        first.close()
    }

    for (op in case.ops) {
        Scene().use { scene ->
            scene.setContent(case.content)
            op.setup(scene)
            var i = 0
            fun once(): Sample {
                op.reset(scene, i)
                val s = measure(scene) { op.run(scene, i) }
                i++
                return s
            }
            // The op must really do something, or the numbers mean nothing.
            repeat(2) {
                op.reset(scene, i)
                val before = op.probe()
                op.run(scene, i++)
                check(op.probe() != before) { "${case.scenario}/${case.variant}/${op.name}: no effect (${op.probe()})" }
            }
            repeatFor(3_000, 30, 4000) { once() }
            val out = ArrayList<Sample>()
            repeatFor(2_000, 30, 600) { out.add(once()) }
            report(case, op.name, out)
            counted(case, op.name, 20, null) {
                op.reset(scene, i)
                op.run(scene, i++)
            }
        }
    }
}

fun main(args: Array<String>) {
    if (args.first() == "--fork") {
        fork(cases.single { it.scenario == args[1] && it.variant == args[2] })
        exitProcess(0)
    }
    val forks = args[0].toInt()
    val only = Regex(args[1])
    val out = File(args[2]).apply { mkdirs() }
    val jfr = args[3].toBoolean()
    val selected = cases.filter { only.containsMatchIn("${it.scenario}/${it.variant}") }
    val raw = File(out, "raw.txt")
    raw.writeText("")
    val java = ProcessHandle.current().info().command().get()
    val flags = listOf("-Xms1g", "-Xmx1g", "-XX:+UseParallelGC", "-Djava.awt.headless=true", "--enable-native-access=ALL-UNNAMED")
    for (n in 1..forks) {
        // Every case once per round, so that a change in machine load spreads over all of them.
        for (case in selected) {
            val name = "${case.scenario}-${case.variant}"
            val profile = if (jfr) listOf("-XX:StartFlightRecording=filename=${File(out, "$name-$n.jfr")},settings=profile") else emptyList()
            val command = listOf(java) + flags + profile +
                listOf("-cp", System.getProperty("java.class.path"), "com.mikepenz.uisdk.bench.MainKt", "--fork", case.scenario, case.variant)
            val log = File(out, "fork.log")
            val exit = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log).start().waitFor()
            val lines = log.readLines().filter { it.startsWith("R|") || it.startsWith("C|") }
            raw.appendText(lines.joinToString("") { "$it|fork$n\n" })
            println("fork $n $name exit=$exit load=${load()}")
            if (exit != 0) println(log.readText().take(3000))
        }
    }
    File(out, "tables.md").writeText(tables(raw.readLines()))
}

private fun tables(lines: List<String>): String = buildString {
    val rows = lines.map { it.split('|') }
    val times = rows.filter { it[0] == "R" }.groupBy { Triple(it[1], it[3], it[2]) }
    val counts = rows.filter { it[0] == "C" }.associateBy { Triple(it[1], it[3], it[2]) }
    fun List<List<String>>.med(i: Int): Long = map { it[i].toLong() }.quantile(0.5)
    times.keys.groupBy { it.first to it.second }.forEach { (key, variants) ->
        appendLine("\n### ${key.first} / ${key.second}")
        appendLine("| variant | median µs | p90 µs | fork spread | KB | layout µs | draw µs | frames | fns run (ui-sdk) | ×(b) time | ×(b) KB |")
        appendLine("|---|--:|--:|--:|--:|--:|--:|--:|--:|--:|--:|")
        val base = variants.firstOrNull { it.third.startsWith("b") }?.let { times.getValue(it) }
        for (v in variants) {
            val r = times.getValue(v)
            val c = counts[v]
            val medians = r.map { it[4].toLong() }
            appendLine(
                "| ${v.third} | ${r.med(4) / 1000} | ${r.med(5) / 1000} | ${medians.min() / 1000}–${medians.max() / 1000} | " +
                    "%.1f | ".format(r.med(6) / 1024.0) +
                    "${r.med(7) / 1000} | ${r.med(8) / 1000} | ${r.med(9)} | ${c?.get(4)} (${c?.get(5)}) | " +
                    (base?.let { "%.2f | %.2f |".format(r.med(4).toDouble() / it.med(4), r.med(6).toDouble() / it.med(6)) } ?: "| |"),
            )
        }
    }
    appendLine("\n### Nodes after first composition (main tree)\n| case | LayoutNodes | modifier nodes |\n|---|--:|--:|")
    counts.filterKeys { it.second == "first" }.forEach { (k, c) -> appendLine("| ${k.first}/${k.third} | ${c[6]} | ${c[7]} |") }
    val loads = rows.filter { it[0] == "R" }.map { it[11].toDouble() }
    if (loads.isNotEmpty()) appendLine("\nLoad average during measurement: ${loads.min()}–${loads.max()}")
}

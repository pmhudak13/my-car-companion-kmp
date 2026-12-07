package org.mycarcompanion.app.ui.mechanics

import org.mycarcompanion.app.data.models.CommonLine
import org.mycarcompanion.app.data.models.JobLineItem
import org.mycarcompanion.app.data.models.MechanicJob

/** A finished or imported job the mechanic can copy lines from. */
data class PastJob(val job: MechanicJob, val lines: List<JobLineItem>) {
    val date: String get() = (job.completedAt ?: job.createdAt).take(10)
    val total: Double get() = job.totalCost ?: lines.sumOf { it.lineTotal }
}

/** Jobs other than [currentJobId] that have lines, newest first. [history] is the mechanic's lines. */
fun pastJobs(jobs: List<MechanicJob>, history: List<JobLineItem>, currentJobId: String): List<PastJob> {
    val linesByJob = history.groupBy { it.mechanicJobId }
    return jobs.filter { it.id != currentJobId }
        .mapNotNull { job -> linesByJob[job.id]?.let { PastJob(job, it.sortedBy(JobLineItem::createdAt)) } }
        .sortedByDescending { it.date }
}

/**
 * What the mechanic charged last time for a line like the one being typed: same kind, exact name
 * first, then a name containing what's typed. [history] must be newest first.
 */
fun List<JobLineItem>.lastCharged(kind: String, description: String): JobLineItem? {
    val typed = description.trim().lowercase()
    if (typed.length < 3) return null
    val sameKind = filter { it.kind == kind }
    return sameKind.firstOrNull { it.description.trim().lowercase() == typed }
        ?: sameKind.firstOrNull { typed in it.description.lowercase() }
}

/**
 * Past lines of the same kind whose name shares a word with what's typed ("oil filter" finds
 * "Motorcraft Filter FL-910-S"), most shared words first, then newest; one per name. [history] must be newest first.
 */
fun List<JobLineItem>.lineSuggestions(kind: String, description: String, max: Int = 5): List<JobLineItem> =
    filter { it.kind == kind }.distinctBy { it.description.trim().lowercase() }
        .matchingWords(description) { it.description }.take(max)

/**
 * What other shops put on this make/model, most shops first. Before anything is typed it shows the
 * top names; after, only those sharing a word. Names already in [mine] are left out.
 */
fun List<CommonLine>.vehicleSuggestions(kind: String, description: String, mine: List<JobLineItem>, max: Int = 5): List<CommonLine> {
    val shown = mine.map { it.description.trim().lowercase() }.toSet()
    val sameKind = filter { it.kind == kind && it.description.trim().lowercase() !in shown }
    val picked = if (description.isBlank()) sameKind else sameKind.matchingWords(description) { it.description }
    return picked.take(max)
}

/** Items whose name shares a word (2+ letters) with [typed], most shared words first, keeping order among ties; exact matches dropped. */
private fun <T> List<T>.matchingWords(typed: String, name: (T) -> String): List<T> {
    val t = typed.trim().lowercase()
    val words = t.split(' ', '-', '/', ',').filter { it.length >= 2 }
    if (words.isEmpty()) return emptyList()
    return map { it to name(it).trim().lowercase() }
        .filter { it.second != t }
        .map { (item, n) -> item to words.count { it in n } }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .map { it.first }
}

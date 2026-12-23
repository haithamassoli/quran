package com.haithamassoli.aywabayan.core.study.quranpedia

/**
 * One of the [candidates] of every entry, none before that of the entry in front of it, or null. Of all ways to
 * choose them it is the one with the greatest weight, so a single wrong place does not push the others aside.
 */
internal fun inOrder(candidates: List<List<Candidate>>): List<Place?> {
    val best = best(candidates)
    // Of equally good places the first one is the opening: the edition prints the ayah, then explains its words.
    var before = Place(0, 0)
    return best.mapIndexed { index, chosen ->
        if (chosen == null) return@mapIndexed null
        candidates[index]
            .filter { it.weight >= chosen.weight && it.at >= before && it.at <= chosen.at }
            .minOf { it.at }
            .also { before = it }
    }
}

private class Run(
    val candidate: Candidate,
    val entry: Int,
    val weight: Int,
    val previous: Run?,
)

private fun best(candidates: List<List<Candidate>>): List<Candidate?> {
    val places = candidates.flatMap { own -> own.map { it.at } }.distinct().sorted()
    // A Fenwick tree: the best run that ends at a place or before it.
    val tree = arrayOfNulls<Run>(places.size + 1)
    var best: Run? = null
    candidates.forEachIndexed { entry, own ->
        val runs =
            own.map { candidate ->
                val rank = places.binarySearch(candidate.at) + 1
                val previous = generateSequence(rank) { it and (it - 1) }.takeWhile { it > 0 }.maxRun(tree)
                rank to Run(candidate, entry, candidate.weight + (previous?.weight ?: 0), previous)
            }
        for ((rank, run) in runs) {
            var at = rank
            while (at < tree.size) {
                if (run.weight > (tree[at]?.weight ?: 0)) tree[at] = run
                at += at and -at
            }
            if (run.weight > (best?.weight ?: 0)) best = run
        }
    }
    val chosen = MutableList<Candidate?>(candidates.size) { null }
    generateSequence(best) { it.previous }.forEach { chosen[it.entry] = it.candidate }
    return chosen
}

private fun Sequence<Int>.maxRun(tree: Array<Run?>): Run? = mapNotNull { tree[it] }.maxByOrNull { it.weight }

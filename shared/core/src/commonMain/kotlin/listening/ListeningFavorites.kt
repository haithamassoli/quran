package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.practice.Reciter
import kotlinx.serialization.Serializable

/** The starred voices, by their ids: a choice of a newer version stays saved though it has no row here. */
@Serializable
data class ListeningFavorites(
    val reciters: Set<String> = emptySet(),
    val excerpts: Set<String> = emptySet(),
) {
    operator fun contains(reciter: Reciter): Boolean = reciter.id in reciters

    operator fun contains(excerpt: Excerpt): Boolean = excerpt.id in excerpts

    fun with(
        reciter: Reciter,
        starred: Boolean,
    ) = copy(reciters = reciters.with(reciter.id, starred))

    fun with(
        excerpt: Excerpt,
        starred: Boolean,
    ) = copy(excerpts = excerpts.with(excerpt.id, starred))

    /** What is starred in either. */
    operator fun plus(other: ListeningFavorites) =
        ListeningFavorites(reciters + other.reciters, excerpts + other.excerpts)
}

private fun Set<String>.with(
    id: String,
    starred: Boolean,
) = if (starred) this + id else this - id

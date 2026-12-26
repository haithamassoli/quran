package com.haithamassoli.aywabayan.data.mushaf

import com.haithamassoli.aywabayan.core.AyahKey

/** Only says where an ayah is: every one on [page]. */
internal class OnePageMushaf(
    private val page: Int,
) : MushafRepository {
    override suspend fun pageOf(ayah: AyahKey): Int = page

    override suspend fun page(number: Int) = error("unused")

    override suspend fun surahs() = error("unused")

    override suspend fun juzs() = error("unused")

    override suspend fun quarters() = error("unused")
}

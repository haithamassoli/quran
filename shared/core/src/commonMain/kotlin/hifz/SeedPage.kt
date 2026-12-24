package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.practice.PageStanding

/** A page recited before the app kept a record («خريطة الحفظ»). */
data class SeedPage(
    val page: Int,
    val at: Long,
    val day: Int,
    val standing: PageStanding,
    val faults: Int,
)

/** The first record of a reader who used the app before it: what they recited whole, as it went. */
fun seedHifz(pages: List<SeedPage>): HifzRecord =
    pages.fold(HifzRecord()) { record, seed ->
        val grade =
            when (seed.standing) {
                PageStanding.CLEAN -> HifzStrength.STRONG
                PageStanding.FEW -> HifzStrength.FAIR
                PageStanding.MANY -> HifzStrength.WEAK
            }
        val units =
            MushafUnits.ofPage(seed.page).map { unit ->
                HifzUnit(unit.id, unit.firstAyah, unit.lastAyah).with(HifzResult(seed.at, seed.day, grade, seed.faults))
            }
        record.copy(
            units = (record.units + units).distinctBy { it.id }.sortedBy { it.id },
            active = (record.active + seed.day).distinct().sorted(),
        )
    }

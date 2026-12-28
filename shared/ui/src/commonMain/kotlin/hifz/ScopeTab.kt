package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_from_all
import com.haithamassoli.aywabayan.ui.resources.hifz_from_juzs
import com.haithamassoli.aywabayan.ui.resources.hifz_from_pages
import com.haithamassoli.aywabayan.ui.resources.hifz_from_surahs
import org.jetbrains.compose.resources.StringResource

/** What the parts of a test are picked by. */
internal enum class ScopeTab(
    val label: StringResource,
) {
    ALL(Res.string.hifz_from_all),
    JUZS(Res.string.hifz_from_juzs),
    SURAHS(Res.string.hifz_from_surahs),
    PAGES(Res.string.hifz_from_pages),
}

/** The tab where what was picked is seen. */
internal fun tabOf(scope: HifzScope): ScopeTab =
    when {
        scope.juzs.isNotEmpty() -> ScopeTab.JUZS
        scope.surahs.isNotEmpty() -> ScopeTab.SURAHS
        scope.pages.isNotEmpty() -> ScopeTab.PAGES
        else -> ScopeTab.ALL
    }

package com.haithamassoli.aywabayan.ui.tour

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tour_bookmark
import com.haithamassoli.aywabayan.ui.resources.tour_bookmark_body
import com.haithamassoli.aywabayan.ui.resources.tour_bookmark_result
import com.haithamassoli.aywabayan.ui.resources.tour_bookmark_try
import com.haithamassoli.aywabayan.ui.resources.tour_find
import com.haithamassoli.aywabayan.ui.resources.tour_find_body
import com.haithamassoli.aywabayan.ui.resources.tour_find_result
import com.haithamassoli.aywabayan.ui.resources.tour_find_try
import com.haithamassoli.aywabayan.ui.resources.tour_practice
import com.haithamassoli.aywabayan.ui.resources.tour_practice_body
import com.haithamassoli.aywabayan.ui.resources.tour_practice_result
import com.haithamassoli.aywabayan.ui.resources.tour_practice_try
import com.haithamassoli.aywabayan.ui.resources.tour_read
import com.haithamassoli.aywabayan.ui.resources.tour_read_body
import com.haithamassoli.aywabayan.ui.resources.tour_read_result
import com.haithamassoli.aywabayan.ui.resources.tour_read_try
import com.haithamassoli.aywabayan.ui.resources.tour_recite
import com.haithamassoli.aywabayan.ui.resources.tour_recite_body
import com.haithamassoli.aywabayan.ui.resources.tour_recite_result
import com.haithamassoli.aywabayan.ui.resources.tour_recite_try
import com.haithamassoli.aywabayan.ui.resources.tour_study
import com.haithamassoli.aywabayan.ui.resources.tour_study_body
import com.haithamassoli.aywabayan.ui.resources.tour_study_result
import com.haithamassoli.aywabayan.ui.resources.tour_study_try
import org.jetbrains.compose.resources.StringResource

internal enum class Lesson(
    val title: StringResource,
    val body: StringResource,
    val prompt: StringResource,
    val result: StringResource,
) {
    READ(Res.string.tour_read, Res.string.tour_read_body, Res.string.tour_read_try, Res.string.tour_read_result),
    FIND(Res.string.tour_find, Res.string.tour_find_body, Res.string.tour_find_try, Res.string.tour_find_result),
    BOOKMARK(
        Res.string.tour_bookmark,
        Res.string.tour_bookmark_body,
        Res.string.tour_bookmark_try,
        Res.string.tour_bookmark_result,
    ),
    STUDY(Res.string.tour_study, Res.string.tour_study_body, Res.string.tour_study_try, Res.string.tour_study_result),
    PRACTICE(
        Res.string.tour_practice,
        Res.string.tour_practice_body,
        Res.string.tour_practice_try,
        Res.string.tour_practice_result,
    ),
    RECITE(
        Res.string.tour_recite,
        Res.string.tour_recite_body,
        Res.string.tour_recite_try,
        Res.string.tour_recite_result,
    ),
}

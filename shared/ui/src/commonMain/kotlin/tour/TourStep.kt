package com.haithamassoli.aywabayan.ui.tour

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tour_listen
import com.haithamassoli.aywabayan.ui.resources.tour_listen_body
import com.haithamassoli.aywabayan.ui.resources.tour_memorize
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_body
import com.haithamassoli.aywabayan.ui.resources.tour_read
import com.haithamassoli.aywabayan.ui.resources.tour_read_body
import com.haithamassoli.aywabayan.ui.resources.tour_setup
import com.haithamassoli.aywabayan.ui.resources.tour_setup_body
import com.haithamassoli.aywabayan.ui.resources.tour_study
import com.haithamassoli.aywabayan.ui.resources.tour_study_body
import com.haithamassoli.aywabayan.ui.resources.tour_welcome
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_body
import com.haithamassoli.aywabayan.ui.resources.tour_wird
import com.haithamassoli.aywabayan.ui.resources.tour_wird_body
import org.jetbrains.compose.resources.StringResource

/*
 * The tour shows what the app does and then asks for the first display settings. The feature pages are pictures
 * with a title and two lines: nothing on them reacts to a touch, so a reader can swipe through without being asked
 * to practise anything. Only the last page has controls, and the welcome a way in for who has an account.
 */

/** One page of the tour, in order, with its title and the lines under it. */
internal enum class TourStep(
    val title: StringResource,
    val body: StringResource,
) {
    WELCOME(Res.string.tour_welcome, Res.string.tour_welcome_body),
    READ(Res.string.tour_read, Res.string.tour_read_body),
    STUDY(Res.string.tour_study, Res.string.tour_study_body),
    WIRD(Res.string.tour_wird, Res.string.tour_wird_body),
    MEMORIZE(Res.string.tour_memorize, Res.string.tour_memorize_body),
    LISTEN(Res.string.tour_listen, Res.string.tour_listen_body),
    SETUP(Res.string.tour_setup, Res.string.tour_setup_body),
}

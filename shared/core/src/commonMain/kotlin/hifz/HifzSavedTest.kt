package com.haithamassoli.aywabayan.core.hifz

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Who listens to an exam and stops the reader. */
@Serializable
enum class HifzExaminer {
    @SerialName("app")
    APP,

    @SerialName("person")
    PERSON,
}

/** A test the reader put together and kept, under a name of theirs («اختباراتي»). */
@Serializable
data class HifzSavedTest(
    /** Unix milliseconds of when it was first kept: it orders them, and stays when the test is changed. */
    val id: Long,
    val name: String,
    val request: HifzRequest,
    /** Makes it an exam. */
    val marking: HifzMarking? = null,
    val examiner: HifzExaminer? = null,
    /** Unix milliseconds of its last change: of two devices that changed it, the later one counts. */
    val at: Long = id,
    /** «تجربة لا تُسجَّل»: nothing is written of it, whenever it is taken. */
    val dry: Boolean = false,
)

/** [test] kept, or in the place of what it was. */
internal fun HifzRecord.keeping(test: HifzSavedTest): HifzRecord =
    copy(saved = (saved.filter { it.id != test.id } + test).repairedTests())

/**
 * Without those that ask for nothing. However many there are, none goes for being one too many: a device that dropped it
 * would delete it on the others.
 */
internal fun List<HifzSavedTest>.repairedTests(): List<HifzSavedTest> =
    filter { it.name.isNotBlank() && it.request.kinds.isNotEmpty() }
        .distinctBy { it.id }
        .sortedBy { it.id }
        .map { it.copy(request = it.request.repaired()) }

private fun HifzRequest.repaired() =
    copy(
        count = count.coerceIn(1, MOST_QUESTIONS),
        lines = lines.coerceIn(1, MOST_ASKED_LINES),
        minutes = minutes.coerceIn(0, MOST_TEST_MINUTES),
        scope = scope?.repaired(),
    )

const val MOST_QUESTIONS = 50
const val MOST_TEST_MINUTES = 60
private const val MOST_ASKED_LINES = 30

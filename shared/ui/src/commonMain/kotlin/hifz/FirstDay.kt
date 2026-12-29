package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.plans_first_days

/** A day to come of a plan that is not saved yet: its name, what it asks for and how much that is. */
internal class FirstDay(
    val day: String,
    val place: String,
    val amount: String,
)

/** «أيامك الأولى»: a plan shown by what it will ask for, for «وردي» and «حفظي» alike. */
@Composable
internal fun FirstDays(days: List<FirstDay>) {
    if (days.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(Res.string.plans_first_days)
        JoinedRows(days) { day, shape ->
            HifzRow(
                day.place,
                day.day,
                onClick = null,
                shape = shape,
                trailing = { Text(day.amount, style = MaterialTheme.typography.titleMediumEmphasized) },
            )
        }
    }
}

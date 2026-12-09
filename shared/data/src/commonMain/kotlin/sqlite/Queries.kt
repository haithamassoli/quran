package io.github.haithamassoli44.quran.data.sqlite

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement

/** Runs [sql] after [bind] and maps every result row with [row]. The statement is always closed. */
internal inline fun <T> SQLiteConnection.query(
    sql: String,
    bind: SQLiteStatement.() -> Unit = {},
    row: SQLiteStatement.() -> T,
): List<T> =
    prepare(sql).use { statement ->
        statement.bind()
        buildList {
            while (statement.step()) add(statement.row())
        }
    }

/** Like [query] for at most one row: the first row mapped with [row], or `null` when there is none. */
internal inline fun <T> SQLiteConnection.queryFirst(
    sql: String,
    bind: SQLiteStatement.() -> Unit = {},
    row: SQLiteStatement.() -> T,
): T? =
    prepare(sql).use { statement ->
        statement.bind()
        if (statement.step()) statement.row() else null
    }

/** Column [index] as text, or `null` for SQL `NULL`. */
internal fun SQLiteStatement.getTextOrNull(index: Int): String? = if (isNull(index)) null else getText(index)

/** Column [index] as an `Int`, or `null` for SQL `NULL`. */
internal fun SQLiteStatement.getIntOrNull(index: Int): Int? = if (isNull(index)) null else getInt(index)

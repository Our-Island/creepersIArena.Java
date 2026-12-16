package top.ourisland.creepersiarena.core.database

import java.sql.Connection

private val identifierPattern = Regex("[A-Za-z0-9_]+")

internal fun sqlIdentifier(raw: String): String {
    require(identifierPattern.matches(raw)) { "Unsafe database identifier: $raw" }
    return raw
}

internal fun Connection.createIndex(table: String, name: String, columns: String) {
    require(columns.isNotBlank()) { "Index columns must not be blank" }
    val keys = columns
            .split(',')
            .dropLastWhile(String::isEmpty)
            .joinToString(", ") { sqlIdentifier(it.trim()) }
    val sql = "CREATE INDEX ${sqlIdentifier(name)} ON ${sqlIdentifier(table)} ($keys)"
    prepareStatement(sql).use { it.executeUpdate() }
}

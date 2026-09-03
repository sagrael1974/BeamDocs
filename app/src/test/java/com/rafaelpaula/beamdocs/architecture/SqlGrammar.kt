package com.rafaelpaula.beamdocs.architecture

/**
 * The small part of SQL an architecture gate has to understand: which statement this is, and which
 * table it writes rows into.
 *
 * This deliberately does not parse SQL. It reads the head of each statement, which is where SQLite
 * puts the write target in every form that exists: `INSERT INTO t`, `INSERT OR REPLACE INTO t`,
 * `REPLACE INTO t`, `INSERT INTO t (...) SELECT ...`, `UPDATE t SET`, `UPDATE OR ROLLBACK t SET`,
 * `DELETE FROM t`. Everything after the head is irrelevant to the question being asked, and trying
 * to read it would only add ways to be wrong.
 *
 * The distinction that matters is between a table a statement *writes* and a table it merely
 * *mentions*. `UPDATE a SET x = (SELECT y FROM b)` writes `a` and reads `b`; a gate that treats
 * both as writes reports a leak that is not there, and one that scans for a bare table name
 * reports every read as a write.
 */
internal object SqlGrammar {

    fun statementsOf(sql: String): List<ParsedSqlStatement> =
        sql.split(';')
            .mapNotNull { fragment -> statementOf(fragment) }

    private fun statementOf(fragment: String): ParsedSqlStatement? {
        val tokens = tokenize(fragment)
        if (tokens.isEmpty()) return null
        val verb = verbOf(tokens.first()) ?: return null
        if (!hasShapeOf(verb, tokens)) return null
        return ParsedSqlStatement(verb = verb, writeTargets = writeTargetsOf(verb, tokens))
    }

    /**
     * A leading keyword is not enough. Plenty of user-facing strings start with `Delete`, `Select`
     * or `Update`, and reading "Update failed" as an `UPDATE` would invent `failed` as a written
     * table. Requiring the clause that must follow the verb costs one check and removes the whole
     * class of false positives.
     */
    private fun hasShapeOf(verb: SqlVerb, tokens: List<String>): Boolean = when (verb) {
        SqlVerb.INSERT, SqlVerb.REPLACE -> tokens.containsKeyword("INTO")
        SqlVerb.UPDATE -> tokens.containsKeyword("SET")
        SqlVerb.DELETE, SqlVerb.SELECT -> tokens.containsKeyword("FROM")
        SqlVerb.SCHEMA -> true
        SqlVerb.OTHER -> false
    }

    private fun List<String>.containsKeyword(keyword: String): Boolean =
        any { it.equals(keyword, ignoreCase = true) }

    private fun verbOf(head: String): SqlVerb? = when (head.uppercase()) {
        "INSERT" -> SqlVerb.INSERT
        "REPLACE" -> SqlVerb.REPLACE
        "UPDATE" -> SqlVerb.UPDATE
        "DELETE" -> SqlVerb.DELETE
        "SELECT", "WITH" -> SqlVerb.SELECT
        "CREATE", "DROP", "ALTER", "PRAGMA", "REINDEX", "VACUUM" -> SqlVerb.SCHEMA
        // Not a statement at all. Most string literals in this repo are not SQL.
        else -> null
    }

    /**
     * A set rather than a single name because a statement that writes an unknowable target -- an
     * interpolated table name -- must still be reported, and the caller decides what to do with it.
     */
    private fun writeTargetsOf(verb: SqlVerb, tokens: List<String>): Set<String> {
        val target = when (verb) {
            SqlVerb.INSERT, SqlVerb.REPLACE -> tokenAfter(tokens, keyword = "INTO")
            SqlVerb.UPDATE -> firstTableAfterHead(tokens)
            else -> null
        }
        return setOfNotNull(target?.let(::normalizeTableName))
    }

    private fun tokenAfter(tokens: List<String>, keyword: String): String? {
        val index = tokens.indexOfFirst { it.equals(keyword, ignoreCase = true) }
        if (index < 0) return null
        return tokens.getOrNull(index + 1)
    }

    /** `UPDATE t`, but also `UPDATE OR ROLLBACK t`: the conflict clause sits between the two. */
    private fun firstTableAfterHead(tokens: List<String>): String? {
        var index = 1
        if (tokens.getOrNull(index).equals("OR", ignoreCase = true)) index += 2
        return tokens.getOrNull(index)
    }

    /** `` `t` ``, `"t"`, `[t]` and `main.t` all name the same table. */
    private fun normalizeTableName(raw: String): String? = raw
        .trim('`', '"', '[', ']', '\'')
        .substringAfterLast('.')
        .lowercase()
        .takeIf { name -> name.isNotEmpty() && (name.first().isLetterOrDigit() || name.first() == '_') }

    /**
     * Identifiers, quoted identifiers and the punctuation that separates them. `(` is kept apart
     * from what follows it so `INSERT INTO t(a, b)` still yields `t` as its own token.
     */
    private fun tokenize(fragment: String): List<String> = TOKEN_PATTERN
        .findAll(fragment)
        .map { it.value }
        .filter { it != "(" && it != ")" && it != "," }
        .toList()

    private val TOKEN_PATTERN = Regex("""`[^`]*`|"[^"]*"|\[[^\]]*]|[A-Za-z_][A-Za-z0-9_.]*|[(),]""")

    /**
     * The table name of a statement whose target is only known at runtime. It is a real token on
     * purpose: a write to an interpolated table name must be reportable, not silently targetless.
     */
    const val INTERPOLATED_NAME = "__interpolated__"
}

internal data class ParsedSqlStatement(
    val verb: SqlVerb,
    val writeTargets: Set<String>,
)

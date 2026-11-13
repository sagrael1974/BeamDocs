package com.rafaelpaula.beamdocs.backup

/**
 * BK4: the content of a library as a flat, ordered map from a field name to its value, free of
 * row ids, artifact refs and paths, so a library read before an export can be compared with the
 * one a restore produced on another install or device.
 *
 * Field names are positional (`documents[2].nameSource`) and never carry a value, so a mismatch
 * can be reported by name alone. A `null` value is a value: `reminders[0].time` = `null` differs
 * from a missing field.
 *
 * Shared by the device proof, which reads and compares it, and its JVM test.
 */
class BdbakContentFingerprint private constructor(private val fields: Map<String, String?>) {

    val size: Int get() = fields.size

    val fieldNames: Set<String> get() = fields.keys

    operator fun contains(field: String): Boolean = field in fields

    /** The value of [field]; `null` both for a `null` value and a missing field. Never for a report. */
    operator fun get(field: String): String? = fields[field]

    /**
     * The names of every field whose value differs, or that only one side has, sorted. Never a
     * value: this is all a failing proof may print.
     */
    fun mismatchedFields(actual: BdbakContentFingerprint): List<String> =
        (fields.keys + actual.fields.keys)
            .filter { field -> field !in fields || field !in actual.fields || fields[field] != actual.fields[field] }
            .sorted()

    /** One line per field: `name`, then a tab and the escaped value unless the value is `null`. */
    fun encode(): String = buildString {
        fields.forEach { (field, value) ->
            append(field)
            if (value != null) append(TAB).append(escape(value))
            append('\n')
        }
    }

    override fun toString(): String = "BdbakContentFingerprint(${fields.size} fields)"

    class Builder {
        private val fields = linkedMapOf<String, String?>()

        fun field(name: String, value: Any?): Builder = apply {
            require(name.isNotEmpty() && name.none { it == TAB || it == '\n' || it == '\r' }) { "invalid field name" }
            require(name !in fields) { "duplicate field $name" }
            fields[name] = value?.toString()
        }

        fun build(): BdbakContentFingerprint = BdbakContentFingerprint(LinkedHashMap(fields))
    }

    companion object {
        private const val TAB = '\t'

        /** Reads [encode]'s output. A malformed line fails with its line number, never its content. */
        fun decode(text: String): BdbakContentFingerprint {
            val builder = Builder()
            text.split('\n').forEachIndexed { index, line ->
                if (line.isEmpty()) return@forEachIndexed
                val tab = line.indexOf(TAB)
                try {
                    if (tab < 0) builder.field(line, null) else builder.field(line.substring(0, tab), unescape(line.substring(tab + 1)))
                } catch (_: IllegalArgumentException) {
                    throw IllegalArgumentException("malformed fingerprint line ${index + 1}")
                }
            }
            return builder.build()
        }

        private fun escape(value: String): String = buildString {
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    TAB -> append("\\t")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    else -> append(char)
                }
            }
        }

        private fun unescape(value: String): String = buildString {
            var index = 0
            while (index < value.length) {
                val char = value[index]
                if (char != '\\') {
                    append(char)
                    index++
                    continue
                }
                require(index + 1 < value.length) { "dangling escape" }
                append(
                    when (value[index + 1]) {
                        '\\' -> '\\'
                        't' -> TAB
                        'n' -> '\n'
                        'r' -> '\r'
                        else -> throw IllegalArgumentException("unknown escape")
                    }
                )
                index += 2
            }
        }
    }
}

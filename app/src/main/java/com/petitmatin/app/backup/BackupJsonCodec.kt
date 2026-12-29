package com.petitmatin.app.backup

internal sealed interface JsonValue

internal data class JsonObj(val entries: Map<String, JsonValue>) : JsonValue
internal data class JsonArr(val items: List<JsonValue>) : JsonValue
internal data class JsonStr(val value: String) : JsonValue
internal data class JsonNum(val raw: String) : JsonValue {
    fun toLongOrNull(): Long? {
        if (raw.contains('.') || raw.contains('e') || raw.contains('E')) return null
        return raw.toLongOrNull()
    }

    fun toIntOrNull(): Int? {
        val longVal = toLongOrNull() ?: return null
        return if (longVal in Int.MIN_VALUE..Int.MAX_VALUE) longVal.toInt() else null
    }
}
internal data class JsonBool(val value: Boolean) : JsonValue
internal data object JsonNull : JsonValue

internal class JsonParseException(message: String) : Exception(message)

/**
 * Pure-Kotlin RFC 8259 JSON parser and pretty-printer with strict typing and depth protection.
 */
internal object BackupJsonCodec {
    private const val MAX_DEPTH = 32

    fun parse(input: String): JsonValue {
        val parser = Parser(input)
        val value = parser.parseValue(depth = 0)
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw JsonParseException("Unexpected trailing content at position ${parser.pos}")
        }
        return value
    }

    fun stringify(value: JsonValue, indent: Int = 2): String {
        val sb = StringBuilder(2048)
        writeValue(sb, value, indent = indent, currentIndent = 0)
        return sb.toString()
    }

    private fun writeValue(
        sb: StringBuilder,
        value: JsonValue,
        indent: Int,
        currentIndent: Int,
    ) {
        when (value) {
            is JsonNull -> sb.append("null")
            is JsonBool -> sb.append(if (value.value) "true" else "false")
            is JsonNum -> sb.append(value.raw)
            is JsonStr -> appendEscapedString(sb, value.value)
            is JsonArr -> {
                if (value.items.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append("[\n")
                val nextIndent = currentIndent + indent
                value.items.forEachIndexed { index, item ->
                    appendIndent(sb, nextIndent)
                    writeValue(sb, item, indent, nextIndent)
                    if (index < value.items.lastIndex) sb.append(',')
                    sb.append('\n')
                }
                appendIndent(sb, currentIndent)
                sb.append(']')
            }
            is JsonObj -> {
                if (value.entries.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append("{\n")
                val nextIndent = currentIndent + indent
                val size = value.entries.size
                var idx = 0
                for ((k, v) in value.entries) {
                    appendIndent(sb, nextIndent)
                    appendEscapedString(sb, k)
                    sb.append(": ")
                    writeValue(sb, v, indent, nextIndent)
                    if (idx < size - 1) sb.append(',')
                    sb.append('\n')
                    idx++
                }
                appendIndent(sb, currentIndent)
                sb.append('}')
            }
        }
    }

    private fun appendIndent(sb: StringBuilder, count: Int) {
        repeat(count) { sb.append(' ') }
    }

    private fun appendEscapedString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private class Parser(private val src: String) {
        var pos: Int = 0
            private set

        fun isAtEnd(): Boolean = pos >= src.length

        fun skipWhitespace() {
            while (pos < src.length) {
                when (src[pos]) {
                    ' ', '\t', '\r', '\n' -> pos++
                    else -> return
                }
            }
        }

        fun parseValue(depth: Int): JsonValue {
            if (depth > MAX_DEPTH) {
                throw JsonParseException("JSON nesting exceeds maximum depth ($MAX_DEPTH)")
            }
            skipWhitespace()
            if (isAtEnd()) throw JsonParseException("Unexpected end of JSON")
            return when (val ch = src[pos]) {
                '{' -> parseObject(depth + 1)
                '[' -> parseArray(depth + 1)
                '"' -> JsonStr(parseString())
                't' -> parseLiteral("true", JsonBool(true))
                'f' -> parseLiteral("false", JsonBool(false))
                'n' -> parseLiteral("null", JsonNull)
                '-', in '0'..'9' -> parseNumber()
                else -> throw JsonParseException("Unexpected character '$ch' at position $pos")
            }
        }

        private fun parseObject(depth: Int): JsonObj {
            pos++ // '{'
            skipWhitespace()
            val map = LinkedHashMap<String, JsonValue>()
            if (!isAtEnd() && src[pos] == '}') {
                pos++
                return JsonObj(map)
            }
            while (true) {
                skipWhitespace()
                if (isAtEnd() || src[pos] != '"') {
                    throw JsonParseException("Expected object key string at position $pos")
                }
                val key = parseString()
                skipWhitespace()
                if (isAtEnd() || src[pos] != ':') {
                    throw JsonParseException("Expected ':' after key at position $pos")
                }
                pos++
                val value = parseValue(depth)
                map[key] = value
                skipWhitespace()
                if (isAtEnd()) throw JsonParseException("Unterminated JSON object")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonObj(map)
                    }
                    else -> throw JsonParseException("Expected ',' or '}' at position $pos")
                }
            }
        }

        private fun parseArray(depth: Int): JsonArr {
            pos++ // '['
            skipWhitespace()
            val list = ArrayList<JsonValue>()
            if (!isAtEnd() && src[pos] == ']') {
                pos++
                return JsonArr(list)
            }
            while (true) {
                list.add(parseValue(depth))
                skipWhitespace()
                if (isAtEnd()) throw JsonParseException("Unterminated JSON array")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return JsonArr(list)
                    }
                    else -> throw JsonParseException("Expected ',' or ']' at position $pos")
                }
            }
        }

        private fun parseString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> {
                        if (isAtEnd()) throw JsonParseException("Unterminated escape sequence")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) {
                                    throw JsonParseException("Incomplete unicode escape at position $pos")
                                }
                                val hex = src.substring(pos, pos + 4)
                                val codeUnit = hex.toIntOrNull(16)
                                    ?: throw JsonParseException("Invalid unicode escape '\\u$hex'")
                                pos += 4
                                sb.append(codeUnit.toChar())
                            }
                            else -> throw JsonParseException("Invalid escape character '\\$esc'")
                        }
                    }
                    ch.code < 0x20 -> throw JsonParseException("Unescaped control character in string")
                    else -> sb.append(ch)
                }
            }
            throw JsonParseException("Unterminated JSON string")
        }

        private fun parseLiteral(expected: String, result: JsonValue): JsonValue {
            if (!src.startsWith(expected, pos)) {
                throw JsonParseException("Invalid token at position $pos")
            }
            pos += expected.length
            return result
        }

        private fun parseNumber(): JsonNum {
            val start = pos
            if (src[pos] == '-') pos++
            if (isAtEnd() || src[pos] !in '0'..'9') {
                throw JsonParseException("Invalid number at position $start")
            }
            if (src[pos] == '0') {
                pos++
            } else {
                while (!isAtEnd() && src[pos] in '0'..'9') pos++
            }
            if (!isAtEnd() && src[pos] == '.') {
                pos++
                if (isAtEnd() || src[pos] !in '0'..'9') {
                    throw JsonParseException("Invalid fractional number at position $start")
                }
                while (!isAtEnd() && src[pos] in '0'..'9') pos++
            }
            if (!isAtEnd() && (src[pos] == 'e' || src[pos] == 'E')) {
                pos++
                if (!isAtEnd() && (src[pos] == '+' || src[pos] == '-')) pos++
                if (isAtEnd() || src[pos] !in '0'..'9') {
                    throw JsonParseException("Invalid exponent at position $start")
                }
                while (!isAtEnd() && src[pos] in '0'..'9') pos++
            }
            return JsonNum(src.substring(start, pos))
        }
    }
}

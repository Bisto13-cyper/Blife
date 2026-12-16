package com.blife_os.bisto.core

/**
 * A small JSON reader and writer, enough for Blife's own backup files and nothing more.
 * It exists so the app has no serialization dependency and the format stays inspectable.
 */
sealed interface JsonValue {
    data class Obj(val values: Map<String, JsonValue>) : JsonValue
    data class Arr(val values: List<JsonValue>) : JsonValue
    data class Str(val value: String) : JsonValue
    data class Num(val value: Double) : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    data object Null : JsonValue
}

object MiniJson {

    fun write(value: JsonValue): String = StringBuilder().also { append(it, value) }.toString()

    fun parse(text: String): JsonValue {
        val reader = Reader(text)
        val value = reader.readValue()
        reader.skipWhitespace()
        require(reader.atEnd()) { "trailing content at position ${reader.position}" }
        return value
    }

    fun obj(vararg pairs: Pair<String, JsonValue>): JsonValue.Obj = JsonValue.Obj(linkedMapOf(*pairs))
    fun arr(values: List<JsonValue>): JsonValue.Arr = JsonValue.Arr(values)
    fun str(value: String?): JsonValue = if (value == null) JsonValue.Null else JsonValue.Str(value)
    fun num(value: Number?): JsonValue = if (value == null) JsonValue.Null else JsonValue.Num(value.toDouble())
    fun bool(value: Boolean): JsonValue = JsonValue.Bool(value)

    private fun append(out: StringBuilder, value: JsonValue) {
        when (value) {
            is JsonValue.Obj -> {
                out.append('{')
                var first = true
                value.values.forEach { (key, item) ->
                    if (!first) out.append(',')
                    first = false
                    appendString(out, key)
                    out.append(':')
                    append(out, item)
                }
                out.append('}')
            }

            is JsonValue.Arr -> {
                out.append('[')
                value.values.forEachIndexed { index, item ->
                    if (index > 0) out.append(',')
                    append(out, item)
                }
                out.append(']')
            }

            is JsonValue.Str -> appendString(out, value.value)
            is JsonValue.Num -> {
                val asLong = value.value.toLong()
                if (asLong.toDouble() == value.value) out.append(asLong) else out.append(value.value)
            }

            is JsonValue.Bool -> out.append(if (value.value) "true" else "false")
            JsonValue.Null -> out.append("null")
        }
    }

    private fun appendString(out: StringBuilder, value: String) {
        out.append('"')
        value.forEach { ch ->
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (ch < ' ') out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                else out.append(ch)
            }
        }
        out.append('"')
    }

    private class Reader(private val text: String) {
        var position = 0
            private set

        fun atEnd(): Boolean = position >= text.length

        fun skipWhitespace() {
            while (position < text.length && text[position].isWhitespace()) position++
        }

        fun readValue(): JsonValue {
            skipWhitespace()
            require(!atEnd()) { "unexpected end of input" }
            return when (val ch = text[position]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> JsonValue.Str(readString())
                't', 'f' -> readBoolean()
                'n' -> { expect("null"); JsonValue.Null }
                else -> if (ch == '-' || ch.isDigit()) readNumber() else error("unexpected '$ch' at $position")
            }
        }

        private fun readObject(): JsonValue.Obj {
            expect("{")
            val values = linkedMapOf<String, JsonValue>()
            skipWhitespace()
            if (peek() == '}') { position++; return JsonValue.Obj(values) }
            while (true) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                expect(":")
                values[key] = readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> position++
                    '}' -> { position++; return JsonValue.Obj(values) }
                    else -> error("expected , or } at $position")
                }
            }
        }

        private fun readArray(): JsonValue.Arr {
            expect("[")
            val values = mutableListOf<JsonValue>()
            skipWhitespace()
            if (peek() == ']') { position++; return JsonValue.Arr(values) }
            while (true) {
                values += readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> position++
                    ']' -> { position++; return JsonValue.Arr(values) }
                    else -> error("expected , or ] at $position")
                }
            }
        }

        private fun readString(): String {
            expect("\"")
            val out = StringBuilder()
            while (true) {
                require(!atEnd()) { "unterminated string" }
                when (val ch = text[position++]) {
                    '"' -> return out.toString()
                    '\\' -> {
                        require(!atEnd()) { "unterminated escape" }
                        when (val escape = text[position++]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'u' -> {
                                val hex = text.substring(position, position + 4)
                                out.append(hex.toInt(16).toChar())
                                position += 4
                            }
                            else -> error("bad escape \\$escape")
                        }
                    }
                    else -> out.append(ch)
                }
            }
        }

        private fun readNumber(): JsonValue.Num {
            val start = position
            if (peek() == '-') position++
            while (!atEnd() && (text[position].isDigit() || text[position] in ".eE+-")) position++
            return JsonValue.Num(text.substring(start, position).toDouble())
        }

        private fun readBoolean(): JsonValue.Bool {
            return if (text.startsWith("true", position)) {
                position += 4
                JsonValue.Bool(true)
            } else {
                expect("false")
                JsonValue.Bool(false)
            }
        }

        private fun peek(): Char = if (atEnd()) '\u0000' else text[position]

        private fun expect(token: String) {
            require(text.startsWith(token, position)) { "expected $token at $position" }
            position += token.length
        }
    }
}

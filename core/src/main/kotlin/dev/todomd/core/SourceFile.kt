package dev.todomd.core

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Half-open character range `[start, end)` inside a single line's text. */
data class TextRange(val start: Int, val end: Int) {
    init {
        require(start >= 0) { "start must be >= 0" }
        require(end >= start) { "end must be >= start" }
    }

    val length: Int get() = end - start
    val isEmpty: Boolean get() = start == end

    fun substring(text: String): String = text.substring(start, end)

    companion object {
        val EMPTY = TextRange(0, 0)
    }
}

/**
 * One source line, split into its content and its exact terminator.
 *
 * [eol] is `"\n"`, `"\r\n"`, or `""` for a final line without any terminator. A lone `\r`
 * is part of [text], never a terminator.
 */
data class RawLine(val text: String, val eol: String) {
    init {
        require(eol == "\n" || eol == "\r\n" || eol == "") { "invalid eol: ${eol.ifEmpty { "<empty>" }}" }
    }
}

/** Thrown when the bytes of a document are not valid UTF-8. */
class InvalidUtf8Exception(message: String) : IllegalArgumentException(message)

/**
 * Lossless line model of a Markdown document.
 *
 * [render] is byte-identical to the input for unmodified documents: line endings, a leading
 * BOM, odd spacing and trailing-newline state are all preserved.
 */
class SourceFile(
    val bom: Boolean,
    val lines: List<RawLine>,
) {
    /** Exact reconstruction of the document. */
    fun render(): String {
        val sb = StringBuilder()
        if (bom) sb.append('\uFEFF')
        for (line in lines) {
            sb.append(line.text)
            sb.append(line.eol)
        }
        return sb.toString()
    }

    fun toBytes(): ByteArray = render().toByteArray(StandardCharsets.UTF_8)

    /**
     * Terminator to use for newly inserted lines: the most frequent terminator in the
     * document, or `"\n"` when the document has no terminators (or a tie).
     */
    val dominantEol: String
        get() {
            var crlf = 0
            var lf = 0
            for (line in lines) {
                when (line.eol) {
                    "\r\n" -> crlf++
                    "\n" -> lf++
                }
            }
            return if (crlf > lf) "\r\n" else "\n"
        }

    companion object {
        val EMPTY: SourceFile = SourceFile(false, emptyList())

        /**
         * Decode [bytes] as strict UTF-8. Invalid UTF-8 throws [InvalidUtf8Exception]
         * instead of being silently replaced.
         */
        fun fromBytes(bytes: ByteArray): SourceFile {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val text = try {
                decoder.decode(ByteBuffer.wrap(bytes)).toString()
            } catch (e: CharacterCodingException) {
                throw InvalidUtf8Exception("Document is not valid UTF-8: ${e.message ?: "malformed input"}")
            }
            return fromText(text)
        }

        /** Split [text] into lossless lines. A leading U+FEFF is treated as a BOM. */
        fun fromText(text: String): SourceFile {
            val bom = text.startsWith('\uFEFF')
            val body = if (bom) text.substring(1) else text
            return SourceFile(bom, splitLines(body))
        }

        private fun splitLines(body: String): List<RawLine> {
            if (body.isEmpty()) return emptyList()
            val lines = ArrayList<RawLine>()
            val sb = StringBuilder()
            var i = 0
            while (i < body.length) {
                val c = body[i]
                when {
                    c == '\n' -> {
                        lines.add(RawLine(sb.toString(), "\n"))
                        sb.setLength(0)
                        i++
                    }
                    c == '\r' && i + 1 < body.length && body[i + 1] == '\n' -> {
                        lines.add(RawLine(sb.toString(), "\r\n"))
                        sb.setLength(0)
                        i += 2
                    }
                    else -> {
                        sb.append(c)
                        i++
                    }
                }
            }
            if (sb.isNotEmpty()) lines.add(RawLine(sb.toString(), ""))
            return lines
        }
    }
}

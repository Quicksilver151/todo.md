package dev.todomd.core

enum class InlineStyle { BOLD, ITALIC, STRIKETHROUGH, CODE, LINK }

/**
 * A styled range of [InlineText.text] (visible-text offsets, half-open). [url] is set on
 * spans coming from `[label](url)` links.
 */
data class InlineSpan(
    val start: Int,
    val end: Int,
    val styles: Set<InlineStyle>,
    val url: String? = null,
)

/**
 * Result of inline parsing: [text] is the visible text (markup markers removed) and
 * [spans] describe styling over [text].
 */
data class InlineText(
    val raw: String,
    val text: String,
    val spans: List<InlineSpan>,
) {
    /** Union of all styles covering the visible character at [offset]. */
    fun stylesAt(offset: Int): Set<InlineStyle> {
        val out = HashSet<InlineStyle>()
        for (span in spans) if (offset in span.start until span.end) out.addAll(span.styles)
        return out
    }

    /** URL of the link covering [offset], if any. */
    fun urlAt(offset: Int): String? = spans.firstOrNull { offset in it.start until it.end && it.url != null }?.url
}

/**
 * Tiny inline parser for headings and task/bullet text.
 *
 * Supports `**bold**`/`__bold__`, `*italic*`/`_italic_`, `~~strike~~`, `` `code` ``,
 * `[label](url)` and backslash escapes. Unmatched markers stay literal.
 */
object InlineParser {
    fun parse(raw: String): InlineText {
        val out = StringBuilder(raw.length)
        val spans = ArrayList<InlineSpan>()
        parseSegment(raw, 0, raw.length, emptySet(), null, out, spans)
        return InlineText(raw, out.toString(), mergeSpans(spans))
    }

    /** Parse the substring selected by [range] of [source]. */
    fun parse(source: String, range: TextRange): InlineText = parse(range.substring(source))

    private val PUNCTUATION = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"

    private fun isAsciiPunctuation(c: Char): Boolean = PUNCTUATION.indexOf(c) >= 0

    private fun parseSegment(
        src: String,
        from: Int,
        to: Int,
        styles: Set<InlineStyle>,
        url: String?,
        out: StringBuilder,
        spans: MutableList<InlineSpan>,
    ) {
        var i = from
        while (i < to) {
            val c = src[i]
            when {
                c == '\\' && i + 1 < to && isAsciiPunctuation(src[i + 1]) -> {
                    append(src.substring(i + 1, i + 2), styles, url, out, spans)
                    i += 2
                }

                c == '<' -> {
                    val end = src.indexOf('>', i + 1)
                    if (end > i + 1) {
                        val candidate = src.substring(i + 1, end).trim()
                        val lower = candidate.lowercase()
                        if (lower.startsWith("http://") || lower.startsWith("https://") ||
                            lower.startsWith("mailto:")
                        ) {
                            append(candidate, styles + InlineStyle.LINK, candidate, out, spans)
                            i = end + 1
                        } else {
                            append("<", styles, url, out, spans)
                            i++
                        }
                    } else {
                        append("<", styles, url, out, spans)
                        i++
                    }
                }

                c == '`' -> {
                    val n = runLength(src, i, to, '`')
                    val close = findBacktickClose(src, i + n, to, n)
                    if (close >= 0) {
                        append(src.substring(i + n, close), styles + InlineStyle.CODE, url, out, spans)
                        i = close + n
                    } else {
                        append(src.substring(i, i + n), styles, url, out, spans)
                        i += n
                    }
                }

                c == '[' -> {
                    val link = matchLink(src, i, to)
                    if (link != null) {
                        parseSegment(src, link.labelStart, link.labelEnd, styles + InlineStyle.LINK, link.url, out, spans)
                        i = link.next
                    } else {
                        append("[", styles, url, out, spans)
                        i++
                    }
                }

                c == '~' && i + 1 < to && src[i + 1] == '~' -> {
                    val close = findDoubleClose(src, i + 2, to, '~', wordBoundary = false)
                    if (close >= 0) {
                        parseSegment(src, i + 2, close, styles + InlineStyle.STRIKETHROUGH, url, out, spans)
                        i = close + 2
                    } else {
                        append("~", styles, url, out, spans)
                        i++
                    }
                }

                c == '*' || c == '_' -> {
                    val double = i + 1 < to && src[i + 1] == c
                    if (double) {
                        val wordBoundary = c == '_'
                        val prevOk = !wordBoundary || i == from || !src[i - 1].isLetterOrDigit()
                        val nextOk = i + 2 < to && !src[i + 2].isWhitespace()
                        if (prevOk && nextOk) {
                            val close = findDoubleClose(src, i + 2, to, c, wordBoundary)
                            if (close >= 0) {
                                parseSegment(src, i + 2, close, styles + InlineStyle.BOLD, url, out, spans)
                                i = close + 2
                            } else {
                                append(c.toString(), styles, url, out, spans)
                                i++
                            }
                        } else {
                            append(c.toString(), styles, url, out, spans)
                            i++
                        }
                    } else {
                        val wordBoundary = c == '_'
                        val prevOk = !wordBoundary || i == from || !src[i - 1].isLetterOrDigit()
                        val nextOk = i + 1 < to && !src[i + 1].isWhitespace() && !(wordBoundary && src[i + 1] == c)
                        if (prevOk && nextOk) {
                            val close = findSingleClose(src, i + 1, to, c, wordBoundary)
                            if (close >= 0) {
                                parseSegment(src, i + 1, close, styles + InlineStyle.ITALIC, url, out, spans)
                                i = close + 1
                            } else {
                                append(c.toString(), styles, url, out, spans)
                                i++
                            }
                        } else {
                            append(c.toString(), styles, url, out, spans)
                            i++
                        }
                    }
                }

                else -> {
                    append(c.toString(), styles, url, out, spans)
                    i++
                }
            }
        }
    }

    private fun append(
        text: String,
        styles: Set<InlineStyle>,
        url: String?,
        out: StringBuilder,
        spans: MutableList<InlineSpan>,
    ) {
        if (text.isEmpty()) return
        val start = out.length
        out.append(text)
        if (styles.isNotEmpty()) spans.add(InlineSpan(start, out.length, styles, url))
    }

    private fun mergeSpans(spans: List<InlineSpan>): List<InlineSpan> {
        val merged = ArrayList<InlineSpan>(spans.size)
        for (span in spans) {
            if (span.start == span.end) continue
            val last = merged.lastOrNull()
            if (last != null && last.end == span.start && last.styles == span.styles && last.url == span.url) {
                merged[merged.size - 1] = last.copy(end = span.end)
            } else {
                merged.add(span)
            }
        }
        return merged
    }

    private fun runLength(src: String, from: Int, to: Int, c: Char): Int {
        var i = from
        while (i < to && src[i] == c) i++
        return i - from
    }

    private fun findBacktickClose(src: String, from: Int, to: Int, n: Int): Int {
        var j = from
        while (j < to) {
            if (src[j] == '`') {
                var k = j
                while (k < to && src[k] == '`') k++
                if (k - j == n) return j
                j = k
            } else {
                j++
            }
        }
        return -1
    }

    private data class LinkMatch(val labelStart: Int, val labelEnd: Int, val url: String, val next: Int)

    private fun matchLink(src: String, start: Int, to: Int): LinkMatch? {
        if (src[start] != '[') return null
        var depth = 1
        var j = start + 1
        while (j < to) {
            val c = src[j]
            if (c == '\\') {
                j += 2
                continue
            }
            if (c == '[') depth++
            else if (c == ']') {
                depth--
                if (depth == 0) break
            }
            j++
        }
        if (j >= to || depth != 0) return null
        val labelEnd = j
        if (j + 1 >= to || src[j + 1] != '(') return null
        var parenDepth = 1
        var k = j + 2
        while (k < to) {
            val c = src[k]
            if (c == '\\') {
                k += 2
                continue
            }
            if (c == '(') parenDepth++
            else if (c == ')') {
                parenDepth--
                if (parenDepth == 0) break
            }
            k++
        }
        if (k >= to || parenDepth != 0) return null
        val url = src.substring(j + 2, k).trim()
        return LinkMatch(start + 1, labelEnd, url, k + 1)
    }

    private fun findDoubleClose(
        src: String,
        from: Int,
        to: Int,
        delim: Char,
        wordBoundary: Boolean,
    ): Int {
        var j = from
        while (j + 1 < to) {
            if (src[j] == '\\') {
                j += 2
                continue
            }
            if (src[j] == delim && src[j + 1] == delim) {
                val prevOk = j > from && !src[j - 1].isWhitespace()
                val nextOk = !wordBoundary || j + 2 >= to || !src[j + 2].isLetterOrDigit()
                if (prevOk && nextOk) return j
                j += 2
                continue
            }
            j++
        }
        return -1
    }

    private fun findSingleClose(
        src: String,
        from: Int,
        to: Int,
        delim: Char,
        wordBoundary: Boolean,
    ): Int {
        var j = from
        while (j < to) {
            val c = src[j]
            if (c == '\\') {
                j += 2
                continue
            }
            if (c == delim) {
                if (j + 1 < to && src[j + 1] == delim) {
                    var k = j
                    while (k < to && src[k] == delim) k++
                    j = k
                    continue
                }
                val prevOk = j > from && !src[j - 1].isWhitespace()
                val nextOk = !wordBoundary || j + 1 >= to || !src[j + 1].isLetterOrDigit()
                if (prevOk && nextOk) return j
            }
            j++
        }
        return -1
    }
}

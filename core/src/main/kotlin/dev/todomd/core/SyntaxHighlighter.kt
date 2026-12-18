package dev.todomd.core

enum class HighlightKind { KEYWORD, STRING, COMMENT, NUMBER, LITERAL }

data class HighlightSpan(val start: Int, val end: Int, val kind: HighlightKind)

/**
 * Tiny dependency-free fenced-code highlighter (PLAN.md §4.6). Tokenizes keywords, strings,
 * comments, numbers and literals for common languages; unknown languages yield no spans.
 */
object SyntaxHighlighter {
    private val kotlinKeywords = setOf(
        "fun", "val", "var", "if", "else", "when", "for", "while", "do", "return", "class",
        "object", "interface", "data", "sealed", "enum", "package", "import", "private",
        "public", "internal", "protected", "override", "suspend", "const", "true", "false",
        "null", "is", "in", "as", "try", "catch", "finally", "throw", "break", "continue",
    )
    private val javaKeywords = setOf(
        "class", "interface", "enum", "public", "private", "protected", "static", "final",
        "void", "int", "long", "double", "float", "boolean", "char", "if", "else", "for",
        "while", "do", "return", "new", "try", "catch", "finally", "throw", "import",
        "package", "extends", "implements", "true", "false", "null", "this", "super",
    )
    private val pythonKeywords = setOf(
        "def", "class", "if", "elif", "else", "for", "while", "return", "import", "from",
        "as", "with", "try", "except", "finally", "raise", "lambda", "yield", "in", "is",
        "not", "and", "or", "True", "False", "None", "pass", "break", "continue",
    )
    private val jsKeywords = setOf(
        "function", "const", "let", "var", "if", "else", "for", "while", "return", "class",
        "import", "export", "from", "new", "try", "catch", "finally", "throw", "typeof",
        "instanceof", "true", "false", "null", "undefined", "async", "await", "switch",
        "case", "break", "continue", "interface", "type",
    )
    private val cKeywords = setOf(
        "int", "long", "short", "char", "float", "double", "void", "bool", "if", "else",
        "for", "while", "do", "return", "struct", "class", "public", "private", "static",
        "const", "namespace", "using", "include", "define", "true", "false", "nullptr",
        "auto", "switch", "case", "break", "continue", "new", "delete",
    )
    private val shellKeywords = setOf(
        "if", "then", "else", "elif", "fi", "for", "in", "do", "done", "while", "case",
        "esac", "function", "return", "export", "local", "echo", "true", "false",
    )
    private val jsonKeywords = setOf("true", "false", "null")
    private val sqlKeywords = setOf(
        "select", "from", "where", "insert", "into", "values", "update", "set", "delete",
        "create", "table", "drop", "alter", "join", "on", "as", "and", "or", "not", "null",
        "true", "false", "order", "by", "group", "having", "limit", "distinct",
    )

    private data class Lang(
        val keywords: Set<String>,
        val caseInsensitive: Boolean = false,
        val hashComment: Boolean = false,
        val slashComment: Boolean = true,
        val blockComment: Boolean = true,
    )

    fun languageFor(info: String): String? {
        val token = info.trim().lowercase().substringBefore(' ')
        return when (token) {
            "kt", "kotlin", "kts" -> "kotlin"
            "java" -> "java"
            "py", "python" -> "python"
            "js", "javascript", "jsx", "ts", "typescript", "tsx" -> "javascript"
            "c", "h", "cpp", "c++", "cc", "hpp", "objc" -> "c"
            "sh", "bash", "zsh", "shell", "console" -> "shell"
            "json", "jsonc" -> "json"
            "sql" -> "sql"
            "html", "xml", "css", "scss", "md", "markdown" -> token
            else -> null
        }
    }

    private fun config(lang: String?): Lang? = when (lang) {
        "kotlin" -> Lang(kotlinKeywords)
        "java" -> Lang(javaKeywords)
        "python" -> Lang(pythonKeywords, hashComment = true, slashComment = false, blockComment = false)
        "javascript" -> Lang(jsKeywords)
        "c" -> Lang(cKeywords)
        "shell" -> Lang(shellKeywords, hashComment = true, slashComment = false, blockComment = false)
        "json" -> Lang(jsonKeywords, slashComment = false, blockComment = false)
        "sql" -> Lang(sqlKeywords, caseInsensitive = true, slashComment = false, blockComment = true)
        "html", "xml", "css", "scss", "md", "markdown" ->
            Lang(emptySet(), slashComment = false, blockComment = false)
        else -> null
    }

    fun highlight(text: String, info: String): List<HighlightSpan> {
        val lang = languageFor(info) ?: return emptyList()
        val cfg = config(lang) ?: return emptyList()
        val out = ArrayList<HighlightSpan>()
        val n = text.length
        var i = 0
        while (i < n) {
            val c = text[i]
            if (c == '\n') { i++; continue }
            if (cfg.hashComment && c == '#' && (i == 0 || text[i - 1] == '\n' || text[i - 1] == ' ')) {
                val end = text.indexOf('\n', i).let { if (it < 0) n else it }
                out.add(HighlightSpan(i, end, HighlightKind.COMMENT)); i = end; continue
            }
            if (cfg.slashComment && c == '/' && i + 1 < n && text[i + 1] == '/') {
                val end = text.indexOf('\n', i).let { if (it < 0) n else it }
                out.add(HighlightSpan(i, end, HighlightKind.COMMENT)); i = end; continue
            }
            if (cfg.blockComment && c == '/' && i + 1 < n && text[i + 1] == '*') {
                val end = text.indexOf("*/", i + 2).let { if (it < 0) n else it + 2 }
                out.add(HighlightSpan(i, end, HighlightKind.COMMENT)); i = end; continue
            }
            if (c == '"' || c == '\'' || c == '`') {
                val quote = c
                var j = i + 1
                while (j < n && text[j] != quote && text[j] != '\n') {
                    if (text[j] == '\\') j++
                    j++
                }
                if (j < n && text[j] == quote) j++
                out.add(HighlightSpan(i, j, HighlightKind.STRING)); i = j; continue
            }
            if (c.isDigit() && (i == 0 || !text[i - 1].isLetterOrDigit() && text[i - 1] != '_')) {
                var j = i + 1
                while (j < n && (text[j].isLetterOrDigit() || text[j] == '.' || text[j] == '_')) j++
                out.add(HighlightSpan(i, j, HighlightKind.NUMBER)); i = j; continue
            }
            if (c.isLetter() || c == '_') {
                var j = i + 1
                while (j < n && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                val word = text.substring(i, j)
                val key = if (cfg.caseInsensitive) word.lowercase() else word
                if (key in cfg.keywords) {
                    val kind = if (key == "true" || key == "false" || key == "null" || key == "None" || key == "True" || key == "False" || key == "undefined" || key == "nullptr") {
                        HighlightKind.LITERAL
                    } else HighlightKind.KEYWORD
                    out.add(HighlightSpan(i, j, kind))
                }
                i = j; continue
            }
            if (c in "+-*/%=<>!&|?:.") {
                var j = i + 1
                while (j < n && text[j] in "+-*/%=<>!&|?:.") j++
                out.add(HighlightSpan(i, j, HighlightKind.NUMBER))
                i = j; continue
            }
            i++
        }
        return out
    }
}

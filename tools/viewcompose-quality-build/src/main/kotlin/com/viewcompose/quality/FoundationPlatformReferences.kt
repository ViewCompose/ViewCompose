package com.viewcompose.quality

import org.jetbrains.kotlin.lexer.KotlinLexer
import org.jetbrains.kotlin.lexer.KtTokens

private val forbiddenTypes = setOf(
    "android.content.Context",
    "android.os.LocaleList",
    "android.os.Trace",
    "android.util.Log",
    "android.view.View",
    "android.view.ViewGroup",
)

internal data class PlatformReference(val line: Int, val type: String, val isImport: Boolean)

// Match identifier tokens, including expressions inside string templates. Comments, literal
// text and names such as ViewConfiguration must never become execution references.
internal fun platformReferences(source: String): List<PlatformReference> {
    val references = mutableListOf<PlatformReference>()
    val lexer = KotlinLexer()
    lexer.start(source)
    val tokens = ArrayDeque<String>()
    var line = 1
    var start = 1
    while (lexer.tokenType != null) {
        val type = lexer.tokenType
        val text = lexer.tokenText
        if (type != KtTokens.WHITE_SPACE && !KtTokens.COMMENTS.contains(type)) {
            val token = when (type) {
                KtTokens.IDENTIFIER -> text.removeSurrounding("`")
                KtTokens.DOT -> text
                else -> ""
            }
            if (type == KtTokens.IDENTIFIER && token == "android") start = line
            tokens.addLast(token)
            if (tokens.size > 7) tokens.removeFirst()
            if (type == KtTokens.IDENTIFIER && tokens.size >= 5) {
                val path = tokens.takeLast(5)
                if (path[0] == "android" && path[1] == "." && path[3] == ".") {
                    val name = path.joinToString("")
                    val prefix = tokens.dropLast(5)
                    val imported = prefix.lastOrNull() == "import" || prefix == listOf("import", "static")
                    if (name in forbiddenTypes && (imported || prefix.lastOrNull() != ".")) {
                        references += PlatformReference(start, name, imported)
                    }
                }
            }
        }
        line += text.count { it == '\n' }
        lexer.advance()
    }
    return references
}

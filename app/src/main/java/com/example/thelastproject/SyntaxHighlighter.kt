package com.example.thelastproject

import android.content.Context
import android.graphics.Color
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.InputStreamReader
import java.util.regex.Pattern

// Data classes for configuration
data class HighlightRule(
    val name: String,
    val pattern: String,
    val color: String
)

data class LanguageConfig(
    val name: String,
    val fileExtensions: List<String>,
    val rules: List<HighlightRule>
)

class SyntaxHighlighter {

    fun highlightKotlin(text: String): SpannableStringBuilder {
        val spannable = SpannableStringBuilder(text)

        // Kotlin keywords
        val keywords = listOf(
            "class", "fun", "val", "var", "if", "else", "when", "for", "while",
            "return", "import", "package", "private", "public", "internal",
            "abstract", "final", "open", "override", "data", "object", "companion",
            "interface", "enum", "sealed", "inline", "suspend", "lateinit",
            "null", "true", "false", "this", "super", "is", "in", "as"
        )

        // Highlight keywords (orange color)
        highlightKeywords(spannable, keywords, Color.parseColor("#CF8E6D"))

        // Highlight strings (green color)
        highlightPattern(spannable, "\"[^\"]*\"", Color.parseColor("#6AAB73"))

        // Highlight comments (gray color)
        highlightPattern(spannable, "//.*$", Color.parseColor("#7A7E85"))
        highlightPattern(spannable, "/\\*[\\s\\S]*?\\*/", Color.parseColor("#7A7E85"))

        // Highlight numbers (cyan color)
        highlightPattern(spannable, "\\b\\d+\\b", Color.parseColor("#2AACB8"))

        return spannable
    }

    fun highlightWithConfig(text: String, config: LanguageConfig): SpannableStringBuilder {
        val spannable = SpannableStringBuilder(text)

        config.rules.forEach { rule ->
            try {
                val color = Color.parseColor(rule.color)
                highlightPattern(spannable, rule.pattern, color)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return spannable
    }

    private fun highlightKeywords(spannable: SpannableStringBuilder, keywords: List<String>, color: Int) {
        keywords.forEach { keyword ->
            highlightPattern(spannable, "\\b$keyword\\b", color)
        }
    }

    private fun highlightPattern(spannable: SpannableStringBuilder, patternStr: String, color: Int) {
        try {
            val pattern = Pattern.compile(patternStr, Pattern.MULTILINE)
            val matcher = pattern.matcher(spannable.toString())

            while (matcher.find()) {
                spannable.setSpan(
                    ForegroundColorSpan(color),
                    matcher.start(),
                    matcher.end(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

class ConfigManager(private val context: Context) {
    private val gson = Gson()

    fun loadLanguageConfigs(): List<LanguageConfig> {
        return try {
            val inputStream = context.assets.open("syntax_configs.json")
            val reader = InputStreamReader(inputStream)
            val type = object : TypeToken<List<LanguageConfig>>() {}.type
            gson.fromJson(reader, type) ?: getDefaultConfigs()
        } catch (e: Exception) {
            e.printStackTrace()
            getDefaultConfigs()
        }
    }

    fun getConfigForFile(fileName: String, configs: List<LanguageConfig>): LanguageConfig? {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return configs.find { config ->
            config.fileExtensions.any { it.lowercase() == extension }
        }
    }

    private fun getDefaultConfigs(): List<LanguageConfig> {
        return listOf(
            // Python configuration
            LanguageConfig(
                name = "Python",
                fileExtensions = listOf("py"),
                rules = listOf(
                    HighlightRule("keywords", "\\b(def|class|if|else|elif|for|while|import|from|return|try|except|finally|with|as|pass|break|continue|and|or|not|in|is|None|True|False)\\b", "#CF8E6D"),
                    HighlightRule("strings", "\"[^\"]*\"|'[^']*'", "#6AAB73"),
                    HighlightRule("comments", "#.*$", "#7A7E85"),
                    HighlightRule("numbers", "\\b\\d+\\b", "#2AACB8")
                )
            ),
            // Java configuration
            LanguageConfig(
                name = "Java",
                fileExtensions = listOf("java"),
                rules = listOf(
                    HighlightRule("keywords", "\\b(public|private|protected|class|interface|extends|implements|static|final|abstract|if|else|for|while|do|switch|case|default|return|import|package|try|catch|finally|throw|throws|new|this|super|void|int|String|boolean|double|float|long|char)\\b", "#CF8E6D"),
                    HighlightRule("strings", "\"[^\"]*\"", "#6AAB73"),
                    HighlightRule("comments", "//.*$|/\\*[\\s\\S]*?\\*/", "#7A7E85"),
                    HighlightRule("numbers", "\\b\\d+\\b", "#2AACB8")
                )
            ),
            // C/C++ configuration
            LanguageConfig(
                name = "C/C++",
                fileExtensions = listOf("c", "cpp", "cc", "cxx"),
                rules = listOf(
                    HighlightRule("keywords", "\\b(int|float|double|char|void|if|else|for|while|do|switch|case|default|return|include|define|ifdef|ifndef|endif|struct|class|public|private|protected|namespace|using|std|cout|cin|endl)\\b", "#CF8E6D"),
                    HighlightRule("strings", "\"[^\"]*\"", "#6AAB73"),
                    HighlightRule("comments", "//.*$|/\\*[\\s\\S]*?\\*/", "#7A7E85"),
                    HighlightRule("numbers", "\\b\\d+\\b", "#2AACB8"),
                    HighlightRule("preprocessor", "#[a-zA-Z]+", "#9876AA")
                )
            ),
            // HTML configuration
            LanguageConfig(
                name = "HTML",
                fileExtensions = listOf("html", "htm"),
                rules = listOf(
                    HighlightRule("tags", "<[^>]+>", "#CF8E6D"),
                    HighlightRule("strings", "\"[^\"]*\"|'[^']*'", "#6AAB73"),
                    HighlightRule("comments", "<!--[\\s\\S]*?-->", "#7A7E85")
                )
            ),
            // JavaScript configuration
            LanguageConfig(
                name = "JavaScript",
                fileExtensions = listOf("js"),
                rules = listOf(
                    HighlightRule("keywords", "\\b(function|var|let|const|if|else|for|while|do|switch|case|default|return|import|export|class|extends|constructor|this|super|new|typeof|instanceof|null|undefined|true|false)\\b", "#CF8E6D"),
                    HighlightRule("strings", "\"[^\"]*\"|'[^']*'|`[^`]*`", "#6AAB73"),
                    HighlightRule("comments", "//.*$|/\\*[\\s\\S]*?\\*/", "#7A7E85"),
                    HighlightRule("numbers", "\\b\\d+\\b", "#2AACB8")
                )
            )
        )
    }
}
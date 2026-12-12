package dev.chantree.data

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import dev.chantree.text.Line
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/** Languages offered as translation targets: ML Kit code to display name. */
val targetLanguages = listOf(
    TranslateLanguage.VIETNAMESE to "Tiếng Việt",
    TranslateLanguage.ENGLISH to "English",
    TranslateLanguage.JAPANESE to "日本語",
    TranslateLanguage.KOREAN to "한국어",
    TranslateLanguage.CHINESE to "中文",
    TranslateLanguage.FRENCH to "Français",
    TranslateLanguage.GERMAN to "Deutsch",
    TranslateLanguage.SPANISH to "Español",
    TranslateLanguage.RUSSIAN to "Русский",
)

class LanguageNotDetectedException : Exception("language not detected")

/** On-device translation with ML Kit. Source language is detected per post. */
class PostTranslator {
    private val identifier by lazy { LanguageIdentification.getClient() }
    private val translators = HashMap<Pair<String, String>, Translator>()
    private val lock = Mutex()

    /** Returns the lines with translatable ones translated into [target]. */
    suspend fun translate(lines: List<Line>, target: String): List<Line> {
        val sample = lines.filter { it.translate }.joinToString("\n") { it.text.removePrefix(">") }
        if (sample.isBlank()) return lines
        val detected = identifier.identifyLanguage(sample).await()
        val source = TranslateLanguage.fromLanguageTag(detected)
            ?: throw LanguageNotDetectedException()
        if (source == target) return lines
        val translator = lock.withLock {
            translators.getOrPut(source to target) {
                Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build())
            }
        }
        translator.downloadModelIfNeeded().await()
        return coroutineScope {
            lines.map { line ->
                async {
                    if (!line.translate) line
                    else {
                        val prefix = if (line.greentext && line.text.startsWith(">")) ">" else ""
                        val body = line.text.removePrefix(prefix)
                        line.copy(text = prefix + translator.translate(body).await())
                    }
                }
            }.awaitAll()
        }
    }
}

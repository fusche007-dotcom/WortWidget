package app.wortwidget

import android.content.Context
import android.graphics.Color

/** Одна словарная статья. [id] — номер строки в words.tsv (стабилен, пока файл только дополняется). */
data class Word(
    val id: Int,
    val level: String,
    val word: String,
    val article: String,
    val plural: String,
    val translation: String,
    val exampleDe: String,
    val exampleRu: String,
) {
    val isNoun: Boolean get() = article.isNotEmpty()

    /** "der Hund" или просто "gehen". */
    val fullWord: String get() = if (isNoun) "$article $word" else word

    /** Слово для озвучки: существительное произносится с артиклем. */
    val spoken: String get() = fullWord

    val pluralText: String get() = if (plural.isEmpty()) "" else "die $plural"
}

object Articles {
    const val DER = 0xFF2F80ED.toInt()  // синий — мужской род
    const val DIE = 0xFFE5484D.toInt()  // красный — женский род
    const val DAS = 0xFF2BA84A.toInt()  // зелёный — средний род

    fun color(article: String, fallback: Int = Color.GRAY): Int = when (article) {
        "der" -> DER
        "die" -> DIE
        "das" -> DAS
        else -> fallback
    }
}

object WordRepository {
    val LEVELS = listOf("A1", "A2", "B1", "B2")

    @Volatile private var cache: List<Word>? = null

    fun all(context: Context): List<Word> {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val list = ArrayList<Word>(400)
            context.applicationContext.assets.open("words.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                var id = 0
                for (line in lines) {
                    if (line.isBlank() || line.startsWith("#")) continue
                    val c = line.split('\t')
                    if (c.size < 7) continue
                    list += Word(id++, c[0].trim(), c[1].trim(), c[2].trim(), c[3].trim(), c[4].trim(), c[5].trim(), c[6].trim())
                }
            }
            cache = list
            return list
        }
    }

    fun byId(context: Context, id: Int): Word? = all(context).getOrNull(id)
}

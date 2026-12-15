package app.wortwidget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Состояние приложения поверх [Prefs]. Любое изменение увеличивает [version],
 * что заставляет Compose перечитать данные, и сразу обновляет виджеты.
 */
class Store(private val context: Context) {
    val prefs = Prefs(context)
    val words: List<Word> = WordRepository.all(context)
    var version by mutableIntStateOf(0)
        private set

    fun current(): Word = WidgetController.current(context)

    fun change(block: Prefs.() -> Unit) {
        prefs.block()
        bump()
    }

    fun nextWord() {
        WidgetController.next(context)
        bump()
    }

    fun showOnWidget(word: Word) {
        prefs.currentWordId = word.id
        prefs.revealed = false
        bump()
    }

    fun bump() {
        version++
        WidgetController.updateAll(context)
    }
}

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private lateinit var store: Store
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = Store(this)
        tts = TextToSpeech(this, this)
        openWordFromIntent(intent)
        WidgetController.schedule(this)

        setContent {
            WortTheme {
                App(store = store, speak = ::speak, pinWidget = ::pinWidget)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openWordFromIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        store.bump() // виджет мог сменить слово, пока приложение было свёрнуто
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val r = tts?.setLanguage(Locale.GERMANY)
            ttsReady = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    private fun openWordFromIntent(intent: Intent?) {
        val id = intent?.getIntExtra(WidgetController.EXTRA_WORD_ID, -1) ?: -1
        if (id >= 0) {
            store.prefs.currentWordId = id
            store.prefs.revealed = true
        }
    }

    private fun speak(text: String) {
        if (!ttsReady) {
            Toast.makeText(
                this,
                "Немецкий голос не установлен. Включите его: Настройки → Синтез речи.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word")
    }

    private fun pinWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(ComponentName(this, WordWidgetProvider::class.java), null, null)
        } else {
            Toast.makeText(
                this,
                "Удерживайте палец на пустом месте главного экрана → «Виджеты» → Wort Widget.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

// ---------------------------------------------------------------- тема

@Composable
fun WortTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme: ColorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = Color(0xFFFFC83D), secondary = Color(0xFFE5484D))
        else -> lightColorScheme(primary = Color(0xFF8A5A00), secondary = Color(0xFFC62828))
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

private enum class Tab(val title: String) { TODAY("Слово"), DICT("Словарь"), QUIZ("Тренировка"), SETTINGS("Настройки") }

@Composable
fun App(store: Store, speak: (String) -> Unit, pinWidget: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = {
                            Icon(
                                when (t) {
                                    Tab.TODAY -> Icons.Filled.Home
                                    Tab.DICT -> Icons.AutoMirrored.Filled.List
                                    Tab.QUIZ -> Icons.Filled.CheckCircle
                                    Tab.SETTINGS -> Icons.Filled.Settings
                                },
                                contentDescription = t.title
                            )
                        },
                        label = { Text(t.title) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                Tab.TODAY -> TodayScreen(store, speak, pinWidget)
                Tab.DICT -> DictionaryScreen(store, speak)
                Tab.QUIZ -> QuizScreen(store, speak)
                Tab.SETTINGS -> SettingsScreen(store, pinWidget)
            }
        }
    }
}

// ---------------------------------------------------------------- общие элементы

@Composable
fun WordTitle(word: Word, size: Int) {
    Text(
        buildAnnotatedString {
            if (word.isNoun) {
                withStyle(SpanStyle(color = Color(Articles.color(word.article)))) { append(word.article) }
                append(" ")
            }
            append(word.word)
        },
        fontSize = size.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = (size * 1.15).sp
    )
}

@Composable
fun LevelChip(level: String) {
    Text(
        level,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------- «Слово»

@Composable
fun TodayScreen(store: Store, speak: (String) -> Unit, pinWidget: () -> Unit) {
    store.version // подписка на изменения
    val word = store.current()
    val prefs = store.prefs
    val fav = word.id in prefs.favorites
    val learned = word.id in prefs.learned

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Wort Widget", "Немецкий язык · бесплатно и без рекламы")

        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LevelChip(word.level)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (word.isNoun) "существительное" else "слово",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(16.dp))
                WordTitle(word, 38)
                if (word.plural.isNotEmpty()) {
                    Text("мн. ч.: ${word.pluralText}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    word.translation,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (word.exampleDe.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    Text(word.exampleDe, fontStyle = FontStyle.Italic, fontSize = 17.sp,
                        modifier = Modifier.clickable { speak(word.exampleDe) })
                    Text(word.exampleRu, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { speak(word.spoken) }) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Слушать")
                    }
                    IconButton(onClick = { store.change { toggleFavorite(word.id) } }) {
                        Icon(
                            if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "В избранное",
                            tint = if (fav) Color(Articles.DIE) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { store.change { toggleLearned(word.id) } }) {
                        Icon(
                            if (learned) Icons.Filled.CheckCircle else Icons.Filled.Check,
                            contentDescription = "Выучено",
                            tint = if (learned) Color(Articles.DAS) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    FilledIconButton(onClick = { store.nextWord() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Следующее слово")
                    }
                }
            }
        }

        // Статистика
        val total = store.words.size
        val learnedCount = prefs.learned.size
        val quizPct = if (prefs.quizTotal == 0) "—" else "${prefs.quizCorrect * 100 / prefs.quizTotal}%"
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Выучено", "$learnedCount / $total", Modifier.weight(1f))
            StatTile("Просмотрено", prefs.wordsSeen.toString(), Modifier.weight(1f))
            StatTile("Тренировка", quizPct, Modifier.weight(1f))
        }

        // Подсказка по артиклям
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Цвет артикля", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("der — м. р.", color = Color(Articles.DER), fontWeight = FontWeight.SemiBold)
                    Text("die — ж. р.", color = Color(Articles.DIE), fontWeight = FontWeight.SemiBold)
                    Text("das — ср. р.", color = Color(Articles.DAS), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Card(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Слово на главном экране", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Добавьте виджет — и новое немецкое слово будет появляться само. " +
                        "Кнопка ↻ меняет слово, ✓ отмечает его выученным.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = pinWidget) { Text("Добавить виджет") }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(14.dp)) {
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------- «Словарь»

@Composable
fun DictionaryScreen(store: Store, speak: (String) -> Unit) {
    store.version
    var query by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf<String?>(null) }
    var onlyFav by rememberSaveable { mutableStateOf(false) }
    var hideLearned by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableIntStateOf(-1) }

    val favorites = store.prefs.favorites
    val learned = store.prefs.learned
    val q = query.trim().lowercase()
    val list = store.words.filter { w ->
        (level == null || w.level == level) &&
            (!onlyFav || w.id in favorites) &&
            (!hideLearned || w.id !in learned) &&
            (q.isEmpty() || w.fullWord.lowercase().contains(q) || w.translation.lowercase().contains(q))
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Словарь", "${store.words.size} слов · A1–B2")
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Поиск: Hund или собака") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Очистить") }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = level == null, onClick = { level = null }, label = { Text("Все") })
            WordRepository.LEVELS.forEach { l ->
                FilterChip(selected = level == l, onClick = { level = if (level == l) null else l }, label = { Text(l) })
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = onlyFav, onClick = { onlyFav = !onlyFav }, label = { Text("♥ Избранное") })
            FilterChip(selected = hideLearned, onClick = { hideLearned = !hideLearned }, label = { Text("Скрыть выученные") })
        }
        if (list.isEmpty()) {
            Text(
                "Ничего не найдено",
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            items(list, key = { it.id }) { w ->
                WordRow(
                    word = w,
                    isFav = w.id in favorites,
                    isLearned = w.id in learned,
                    expanded = expanded == w.id,
                    onClick = { expanded = if (expanded == w.id) -1 else w.id },
                    store = store,
                    speak = speak
                )
            }
        }
    }
}

@Composable
fun WordRow(
    word: Word,
    isFav: Boolean,
    isLearned: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    store: Store,
    speak: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                WordTitle(word, 19)
                Text(word.translation, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (expanded) 3 else 1)
            }
            if (isLearned) Icon(Icons.Filled.CheckCircle, "Выучено", tint = Color(Articles.DAS), modifier = Modifier.size(18.dp))
            if (isFav) Icon(Icons.Filled.Favorite, "Избранное", tint = Color(Articles.DIE), modifier = Modifier.padding(start = 4.dp).size(18.dp))
            Spacer(Modifier.width(8.dp))
            LevelChip(word.level)
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            if (word.plural.isNotEmpty()) Text("мн. ч.: ${word.pluralText}", fontSize = 14.sp)
            if (word.exampleDe.isNotEmpty()) {
                Text(word.exampleDe, fontStyle = FontStyle.Italic, modifier = Modifier.padding(top = 4.dp))
                Text(word.exampleRu, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { speak(word.spoken) }) { Icon(Icons.Filled.PlayArrow, "Слушать") }
                IconButton(onClick = { store.change { toggleFavorite(word.id) } }) {
                    Icon(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Избранное",
                        tint = if (isFav) Color(Articles.DIE) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { store.change { toggleLearned(word.id) } }) {
                    Icon(if (isLearned) Icons.Filled.CheckCircle else Icons.Filled.Check, "Выучено",
                        tint = if (isLearned) Color(Articles.DAS) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { store.showOnWidget(word) }) { Text("На виджет") }
            }
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

// ---------------------------------------------------------------- «Тренировка»

private enum class QuizMode(val title: String) { DE_RU("DE → RU"), RU_DE("RU → DE"), ARTICLE("Артикли") }

private data class Question(val word: Word, val options: List<String>, val answer: String)

private fun makeQuestion(store: Store, mode: QuizMode): Question? {
    val levels = store.prefs.levels.ifEmpty { WordRepository.LEVELS.toSet() }
    val pool = store.words.filter { it.level in levels }.ifEmpty { store.words }
    return when (mode) {
        QuizMode.ARTICLE -> {
            val nouns = pool.filter { it.isNoun }
            if (nouns.isEmpty()) return null
            val w = nouns.random()
            Question(w, listOf("der", "die", "das"), w.article)
        }
        QuizMode.DE_RU, QuizMode.RU_DE -> {
            if (pool.size < 4) return null
            val w = pool.random()
            fun label(x: Word) = if (mode == QuizMode.DE_RU) x.translation else x.fullWord
            val wrong = pool.asSequence()
                .filter { it.id != w.id && label(it) != label(w) }
                .shuffled()
                // похожие варианты: та же часть речи
                .sortedByDescending { it.isNoun == w.isNoun }
                .map { label(it) }
                .distinct()
                .take(3)
                .toList()
            Question(w, (wrong + label(w)).shuffled(), label(w))
        }
    }
}

@Composable
fun QuizScreen(store: Store, speak: (String) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(QuizMode.DE_RU) }
    var question by remember(mode) { mutableStateOf(makeQuestion(store, mode)) }
    var picked by remember(question) { mutableStateOf<String?>(null) }
    var streak by rememberSaveable { mutableIntStateOf(0) }
    store.version
    val prefs = store.prefs

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Тренировка", "Серия: $streak · рекорд: ${prefs.bestStreak}")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            QuizMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { mode = m },
                    shape = SegmentedButtonDefaults.itemShape(i, QuizMode.entries.size)
                ) { Text(m.title) }
            }
        }
        val q = question
        if (q == null) {
            Text("Недостаточно слов — включите больше уровней в настройках.", Modifier.padding(24.dp))
            return@Column
        }

        Card(
            Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                LevelChip(q.word.level)
                Spacer(Modifier.height(12.dp))
                when (mode) {
                    QuizMode.DE_RU -> {
                        Text("Как переводится?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        WordTitle(q.word, 32)
                    }
                    QuizMode.RU_DE -> {
                        Text("Как сказать по-немецки?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text(q.word.translation, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    QuizMode.ARTICLE -> {
                        Text("Какой артикль?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text("___ ${q.word.word}", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        Text(q.word.translation, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (mode != QuizMode.RU_DE || picked != null) {
                    TextButton(onClick = { speak(q.word.spoken) }) {
                        Icon(Icons.Filled.PlayArrow, null); Text("Слушать")
                    }
                }
            }
        }

        q.options.forEach { opt ->
            val isAnswer = opt == q.answer
            val colors = when {
                picked == null -> ButtonDefaults.outlinedButtonColors()
                isAnswer -> ButtonDefaults.outlinedButtonColors(containerColor = Color(Articles.DAS).copy(alpha = 0.18f))
                opt == picked -> ButtonDefaults.outlinedButtonColors(containerColor = Color(Articles.DIE).copy(alpha = 0.18f))
                else -> ButtonDefaults.outlinedButtonColors()
            }
            OutlinedButton(
                onClick = {
                    if (picked != null) return@OutlinedButton
                    picked = opt
                    val ok = isAnswer
                    streak = if (ok) streak + 1 else 0
                    store.change {
                        quizTotal += 1
                        if (ok) quizCorrect += 1
                        if (streak > bestStreak) bestStreak = streak
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = colors
            ) {
                val color = if (mode == QuizMode.ARTICLE) Color(Articles.color(opt)) else MaterialTheme.colorScheme.onSurface
                Text(opt, fontSize = 17.sp, color = color, fontWeight = if (mode == QuizMode.ARTICLE) FontWeight.Bold else FontWeight.Normal)
            }
        }

        if (picked != null) {
            val ok = picked == q.answer
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    if (ok) "Richtig! Верно 🎉" else "Неверно. Правильно: ${q.answer}",
                    fontWeight = FontWeight.Bold,
                    color = if (ok) Color(Articles.DAS) else Color(Articles.DIE)
                )
                if (q.word.exampleDe.isNotEmpty()) {
                    Text(q.word.exampleDe, fontStyle = FontStyle.Italic, modifier = Modifier.padding(top = 4.dp))
                    Text(q.word.exampleRu, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { question = makeQuestion(store, mode) }) { Text("Дальше") }
                    if (!ok && q.word.id !in prefs.favorites) {
                        OutlinedButton(onClick = { store.change { toggleFavorite(q.word.id) } }) { Text("♥ Повторить позже") }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ---------------------------------------------------------------- «Настройки»

private val INTERVALS = listOf(
    0 to "Только вручную",
    15 to "Каждые 15 минут",
    30 to "Каждые 30 минут",
    60 to "Каждый час",
    180 to "Каждые 3 часа",
    360 to "Каждые 6 часов",
    720 to "Каждые 12 часов",
    1440 to "Раз в день",
)

@Composable
fun SettingsScreen(store: Store, pinWidget: () -> Unit) {
    store.version
    val prefs = store.prefs
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Настройки")

        SectionTitle("Уровни слов")
        val levels = prefs.levels
        WordRepository.LEVELS.forEach { l ->
            val count = store.words.count { it.level == l }
            Row(
                Modifier.fillMaxWidth().clickable {
                    store.change { this.levels = if (l in levels) levels - l else levels + l }
                }.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = l in levels, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                Text("$l — ${levelName(l)}", Modifier.weight(1f))
                Text("$count", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 16.dp))
            }
        }

        SectionTitle("Виджет")
        SwitchRow("Только избранные слова", "Виджет показывает слова, отмеченные ♥", prefs.favoritesOnly) {
            store.change { favoritesOnly = it }
        }
        SwitchRow("Скрывать перевод", "Перевод появится после нажатия — проверьте себя", prefs.hideTranslation) {
            store.change { hideTranslation = it }
        }
        SwitchRow("Показывать пример", "Предложение с переводом под словом", prefs.showExample) {
            store.change { showExample = it }
        }

        SectionTitle("Смена слова на виджете")
        INTERVALS.forEach { (minutes, label) ->
            Row(
                Modifier.fillMaxWidth().clickable {
                    store.change { intervalMinutes = minutes }
                    WidgetController.schedule(context)
                }.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = prefs.intervalMinutes == minutes, onClick = null, modifier = Modifier.padding(12.dp))
                Text(label)
            }
        }
        OutlinedButton(onClick = pinWidget, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("Добавить виджет на экран")
        }

        SectionTitle("Прогресс")
        Text(
            "Выучено: ${prefs.learned.size} · в избранном: ${prefs.favorites.size} · ответов в тренировке: ${prefs.quizTotal}",
            Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { confirmReset = true }, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text("Сбросить прогресс", color = MaterialTheme.colorScheme.error)
        }

        SectionTitle("О приложении")
        Text(
            "Wort Widget — бесплатное приложение для изучения немецких слов. " +
                "Без рекламы, без подписок и без интернета: все данные хранятся только на вашем телефоне.\n\n" +
                "Для озвучки используется встроенный синтезатор речи Android (нужен немецкий голос).",
            Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Сбросить прогресс?") },
            text = { Text("Отметки «выучено», избранное и статистика будут удалены.") },
            confirmButton = {
                TextButton(onClick = { store.change { resetProgress() }; confirmReset = false }) { Text("Сбросить") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Отмена") } }
        )
    }
}

private fun levelName(level: String) = when (level) {
    "A1" -> "начальный"
    "A2" -> "элементарный"
    "B1" -> "средний"
    "B2" -> "выше среднего"
    else -> ""
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp
    )
}

@Composable
fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

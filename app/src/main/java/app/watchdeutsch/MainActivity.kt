package app.watchdeutsch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val translator = PhraseTranslator()

    override fun onDestroy() {
        translator.close()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent {
            MaterialTheme {
                AppScaffold {
                    val nav = rememberSwipeDismissableNavController()
                    SwipeDismissableNavHost(navController = nav, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                onWords = { nav.navigate("words") },
                                onSearch = { nav.navigate("search") },
                                onExam = { nav.navigate("exams") },
                                onSituations = { nav.navigate("situations") },
                            )
                        }
                        composable("words") {
                            SectionsScreen(store, "Palabras", showKnown = false) { nav.navigate("words/$it") }
                        }
                        composable("words/{section}") { entry ->
                            WordsScreen(store, sectionArg(entry.arguments!!.getString("section")!!))
                        }
                        composable("exams") {
                            SectionsScreen(store, "Examen", showKnown = true, includeAll = true) { nav.navigate("exam/$it") }
                        }
                        composable("exam/{section}") { entry ->
                            ExamScreen(store, sectionArg(entry.arguments!!.getString("section")!!))
                        }
                        composable("search") { SearchScreen(store, translator) }
                        composable("situations") {
                            SituationsScreen(store) { index -> nav.navigate("situation/$index") }
                        }
                        composable("situation/{index}") { entry ->
                            PhrasesScreen(store.situations[entry.arguments!!.getString("index")!!.toInt()])
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onWords: () -> Unit, onSearch: () -> Unit, onExam: () -> Unit, onSituations: () -> Unit) {
    val list = rememberScalingLazyListState()
    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            item {
                Button(onClick = onWords, modifier = Modifier.fillMaxWidth(), label = { Text("Palabras") })
            }
            item {
                Button(
                    onClick = onExam,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text("Examen") },
                )
            }
            item {
                Button(
                    onClick = onSearch,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text("¿Cómo se dice?") },
                )
            }
            item {
                Button(
                    onClick = onSituations,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text("Situaciones") },
                )
            }
        }
    }
}

@Composable
private fun SituationsScreen(store: Store, onOpen: (Int) -> Unit) {
    val list = rememberScalingLazyListState()
    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            item { Text("Situaciones", fontWeight = FontWeight.Bold) }
            items(store.situations.size) { index ->
                val situation = store.situations[index]
                Button(
                    onClick = { onOpen(index) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text(situation.title) },
                    secondaryLabel = { Text("${situation.phrases.size} frases") },
                )
            }
        }
    }
}

@Composable
private fun PhrasesScreen(situation: Situation) {
    val list = rememberScalingLazyListState()
    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            item { Text(situation.title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
            items(situation.phrases) { phrase ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                ) {
                    Text(
                        phrase.spanish,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(phrase.german, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Nav argument for a section: its enum name, or "all" for every card. */
private fun sectionArg(arg: String): Section? = if (arg == "all") null else Section.valueOf(arg)

@Composable
private fun SectionsScreen(
    store: Store,
    title: String,
    showKnown: Boolean,
    includeAll: Boolean = false,
    onOpen: (String) -> Unit,
) {
    val list = rememberScalingLazyListState()
    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            item { Text(title, fontWeight = FontWeight.Bold) }
            val entries = (if (includeAll) listOf<Section?>(null) else emptyList()) + Section.entries
            items(entries) { section ->
                val cards = store.cardsIn(section)
                Button(
                    onClick = { onOpen(section?.name ?: "all") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text(section?.title ?: "Todo") },
                    secondaryLabel = {
                        Text(
                            if (showKnown) "${cards.count { store.isKnown(it) }}/${cards.size} sabidas"
                            else "${cards.size} tarjetas",
                        )
                    },
                )
            }
        }
    }
}

/** One card per page: scroll down for the next card, up for the previous one. */
@Composable
private fun WordsScreen(store: Store, section: Section?) {
    val cards = remember { store.cardsIn(section) }
    val pager = rememberPagerState { cards.size }
    VerticalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
        val card = cards[page]
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
        ) {
            Text(
                "${page + 1}/${cards.size}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(card.german, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(card.translation, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
            Text(card.example, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            Text(
                card.exampleTranslation,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun withoutArticle(text: String): String =
    text.replace(Regex("^(el|la|los|las|un|una)\\s+", RegexOption.IGNORE_CASE), "")

private const val EXAM_SIZE = 10

private class Question(val card: Card, val options: List<String>)

@Composable
private fun ExamScreen(store: Store, section: Section?) {
    var round by remember { mutableIntStateOf(0) }
    val pool = remember { store.cardsIn(section) }
    val questions = remember(round) {
        // Cards not yet answered correctly come first.
        pool.shuffled().sortedBy { store.isKnown(it) }.take(EXAM_SIZE).map { card ->
            val wrong = pool
                .filter { it.translation != card.translation }
                .shuffled()
                .take(3)
                .map { it.translation }
            Question(card, (wrong + card.translation).shuffled())
        }
    }
    var index by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var missed by remember(round) { mutableStateOf(emptyList<Card>()) }
    val list = rememberScalingLazyListState()
    LaunchedEffect(index) { list.scrollToItem(0) }

    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            if (index >= questions.size) {
                item { Text("Resultado", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                item {
                    Text(
                        "${questions.size - missed.size} / ${questions.size}",
                        fontSize = 28.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (missed.isNotEmpty()) {
                    item { Text("Repasar:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(missed) { card ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(card.german, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text(card.translation, fontSize = 13.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
                item {
                    Button(
                        onClick = { round++; index = 0 },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Repetir") },
                    )
                }
                return@ScalingLazyColumn
            }
            val question = questions[index]
            item {
                Text(
                    "${index + 1}/${questions.size}  ${question.card.german}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
            items(question.options) { option ->
                val correct = option == question.card.translation
                Button(
                    onClick = {
                        if (chosen == null) {
                            chosen = option
                            store.markKnown(question.card, correct)
                            if (!correct) missed = missed + question.card
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = when {
                        chosen == null -> ButtonDefaults.filledTonalButtonColors()
                        correct -> ButtonDefaults.buttonColors()
                        option == chosen -> ButtonDefaults.filledVariantButtonColors()
                        else -> ButtonDefaults.filledTonalButtonColors()
                    },
                    label = { Text(option) },
                )
            }
            if (chosen != null) {
                item {
                    Button(
                        onClick = { chosen = null; index++ },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (index == questions.size - 1) "Ver resultado" else "Siguiente") },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(
    store: Store,
    translator: PhraseTranslator,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var fromGerman by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Card?>(null) }
    var translation by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf(emptyList<Card>()) }
    val list = rememberScalingLazyListState()

    LaunchedEffect(Unit) { translator.warmUp() }
    DisposableEffect(Unit) { onDispose { translator.close() } }
    LaunchedEffect(query, fromGerman) {
        translation = null
        results = emptyList()
        if (query.isBlank()) return@LaunchedEffect
        val asked = query
        val german = fromGerman
        val (found, reviewed) = withContext(Dispatchers.Default) {
            store.search(withoutArticle(asked)) to store.reviewedTranslation(asked, german)
        }
        results = found
        reviewed?.let {
            translation = it
            return@LaunchedEffect
        }
        translator.translate(asked, fromGerman) { result ->
            if (asked == query) {
                translation = result ?: "No se pudo traducir. Conecta el reloj a internet."
            }
        }
    }

    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { fromGerman = false },
                        modifier = Modifier.weight(1f),
                        colors = if (fromGerman) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                        label = { Text("ES→DE") },
                    )
                    Button(
                        onClick = { fromGerman = true },
                        modifier = Modifier.weight(1f),
                        colors = if (fromGerman) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                        label = { Text("DE→ES") },
                    )
                }
            }
            item {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it; selected = null },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            if (query.isEmpty()) {
                                Text("Escribe…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            inner()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotBlank()) {
                item {
                    Text(
                        "“$query”",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                item {
                    Text(
                        translation ?: "Traduciendo…",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            items(results) { card ->
                Button(
                    onClick = { selected = if (selected == card) null else card },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text(card.german) },
                    secondaryLabel = {
                        Text(if (selected == card) "${card.translation}\n${card.example}" else card.translation)
                    },
                )
            }
        }
    }
}

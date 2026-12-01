package app.watchdeutsch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.abs
import kotlin.math.roundToInt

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
                                store = store,
                                onCards = { nav.navigate("cards") },
                                onSearch = { nav.navigate("search") },
                                onExam = { nav.navigate("exam") },
                                onSituations = { nav.navigate("situations") },
                            )
                        }
                        composable("cards") { CardsScreen(store) }
                        composable("exam") { ExamScreen(store) }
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
private fun HomeScreen(store: Store, onCards: () -> Unit, onSearch: () -> Unit, onExam: () -> Unit, onSituations: () -> Unit) {
    var pending by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { pending = withContext(Dispatchers.Default) { store.queue().size } }
    val list = rememberScalingLazyListState()
    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            item {
                Button(
                    onClick = onCards,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Tarjetas") },
                    secondaryLabel = {
                        Text(
                            when (val count = pending) {
                                null -> " "
                                0 -> "Al día"
                                else -> "$count hoy"
                            },
                        )
                    },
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
                    onClick = onExam,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text("Examen") },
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

@Composable
private fun CardsScreen(store: Store) {
    val queue = remember { store.queue().toMutableStateList() }
    var flipped by remember { mutableStateOf(false) }
    val card = queue.firstOrNull()
    val list = rememberScalingLazyListState()
    var drag by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(card, flipped) { list.scrollToItem(0) }

    fun answer(knewIt: Boolean) {
        val current = card ?: return
        store.review(current, knewIt)
        queue.removeAt(0)
        if (!knewIt) queue.add(current)
        flipped = false
    }

    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(
            state = list,
            contentPadding = padding,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(drag.roundToInt(), 0) }
                // Swipe right = knew it, left = again. Consuming the drag keeps swipe-to-dismiss out.
                .pointerInput(card) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (abs(drag) > size.width / 5) answer(knewIt = drag > 0)
                            drag = 0f
                        },
                        onDragCancel = { drag = 0f },
                    ) { change, amount ->
                        change.consume()
                        drag += amount
                    }
                },
        ) {
            if (card == null) {
                item { Text("¡Listo por hoy!", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                return@ScalingLazyColumn
            }
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !flipped) { flipped = true }
                        .padding(vertical = 12.dp),
                ) {
                    Text(card.german, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    if (!flipped) {
                        Text("Toca para ver", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (flipped) {
                item {
                    Text(
                        card.translation,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                }
                item { Text(card.example, fontSize = 14.sp, textAlign = TextAlign.Center) }
                item {
                    Text(
                        card.exampleTranslation,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item {
                Text(
                    "← Otra · Bien →",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun withoutArticle(text: String): String =
    text.replace(Regex("^(el|la|los|las|un|una)\\s+", RegexOption.IGNORE_CASE), "")

private const val EXAM_SIZE = 10

private class Question(val card: Card, val options: List<String>)

@Composable
private fun ExamScreen(store: Store) {
    var round by remember { mutableIntStateOf(0) }
    val questions = remember(round) {
        val learned = store.learned().shuffled().take(EXAM_SIZE)
        learned.map { card ->
            val wrong = store.cards
                .filter { it.translation != card.translation }
                .shuffled()
                .take(3)
                .map { it.translation }
            Question(card, (wrong + card.translation).shuffled())
        }
    }
    var index by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<String?>(null) }
    val list = rememberScalingLazyListState()
    LaunchedEffect(index) { list.scrollToItem(0) }

    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            if (questions.isEmpty()) {
                item {
                    Text(
                        "Aprende tarjetas primero",
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
                return@ScalingLazyColumn
            }
            if (index >= questions.size) {
                item { Text("Resultado", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                item { Text("$score / ${questions.size}", fontSize = 28.sp, color = MaterialTheme.colorScheme.primary) }
                item {
                    Button(
                        onClick = { round++; index = 0; score = 0 },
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
                            if (correct) score++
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

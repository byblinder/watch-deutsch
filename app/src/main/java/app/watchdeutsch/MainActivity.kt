package app.watchdeutsch

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
    private val spanish by lazy { OfflineSpanish(applicationContext) }
    private val spanishReady = mutableStateOf(false)

    override fun onDestroy() {
        translator.close()
        spanish.close()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        // Loading takes ~5 s on the watch, so start now and keep it while the app is open.
        spanish.load { spanishReady.value = true }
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
                                onSituations = { nav.navigate("situations") },
                            )
                        }
                        composable("cards") { CardsScreen(store) }
                        composable("search") { SearchScreen(store, translator, spanish, spanishReady.value) }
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
private fun HomeScreen(store: Store, onCards: () -> Unit, onSearch: () -> Unit, onSituations: () -> Unit) {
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

/** Reduces a spoken question like "¿cómo se dice la casa en alemán?" to "la casa". */
private fun cleanSpoken(text: String): String =
    text.trim()
        .trimEnd('?', '.', '!')
        .replace(Regex("^¿?c[oó]mo se dice\\s+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+en alem[aá]n$", RegexOption.IGNORE_CASE), "")

private fun withoutArticle(text: String): String =
    text.replace(Regex("^(el|la|los|las|un|una)\\s+", RegexOption.IGNORE_CASE), "")

@Composable
private fun SearchScreen(
    store: Store,
    translator: PhraseTranslator,
    spanish: OfflineSpanish,
    spanishReady: Boolean,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var fromGerman by rememberSaveable { mutableStateOf(false) }
    var listeningGerman by rememberSaveable { mutableStateOf(false) }
    var autoStarted by rememberSaveable { mutableStateOf(false) }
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

    val recognizer = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrEmpty()) {
            fromGerman = listeningGerman
            query = cleanSpoken(heard.first())
            selected = null
        }
    }
    val listen = { german: Boolean ->
        listeningGerman = german
        recognizer.launch(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (german) "de-DE" else "es-ES"),
        )
    }
    // Spanish runs offline with Vosk; German still goes through the system recognizer.
    val context = LocalContext.current
    var hearing by remember { mutableStateOf<String?>(null) }
    var waitingForModel by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { spanish.stop() } }
    val listenSpanish = {
        hearing = ""
        spanish.listen(onPartial = { hearing = it }) { heard ->
            hearing = null
            if (heard != null) {
                fromGerman = false
                query = cleanSpoken(heard)
                selected = null
            }
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listenSpanish() else listen(false)
    }
    val tapSpanish = {
        when {
            hearing != null -> spanish.stop().also { hearing = null }
            !spanishReady -> waitingForModel = true
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                listenSpanish()
            else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    LaunchedEffect(spanishReady) {
        if (spanishReady && (!autoStarted || waitingForModel)) {
            autoStarted = true
            waitingForModel = false
            tapSpanish()
        }
    }

    ScreenScaffold(scrollState = list) { padding ->
        ScalingLazyColumn(state = list, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { tapSpanish() },
                        modifier = Modifier.weight(1f),
                        label = {
                            Text(
                                when {
                                    hearing != null -> "■ Parar"
                                    !spanishReady -> "⏳ ES"
                                    else -> "🎤 ES"
                                },
                            )
                        },
                    )
                    Button(
                        onClick = { listen(true) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        label = { Text("🎤 DE") },
                    )
                }
            }
            hearing?.let { heard ->
                item {
                    Text(
                        heard.ifEmpty { "Habla…" },
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (hearing == null && query.isNotBlank()) {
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

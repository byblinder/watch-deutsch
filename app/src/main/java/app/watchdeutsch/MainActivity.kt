package app.watchdeutsch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

private const val ALL = "all"
private const val EXAM_SIZE = 15

class MainActivity : ComponentActivity() {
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
                                onExam = { nav.navigate("exams") },
                            )
                        }
                        composable("words") {
                            GroupsScreen(store, "Palabras", showKnown = false) { nav.navigate("words/$it") }
                        }
                        composable("words/{group}") { entry ->
                            WordsScreen(store, groupArg(store, entry.arguments!!.getString("group")!!))
                        }
                        composable("exams") {
                            GroupsScreen(store, "Examen", showKnown = true, includeAll = true) {
                                nav.navigate("exam/$it")
                            }
                        }
                        composable("exam/{group}") { entry ->
                            ExamScreen(store, groupArg(store, entry.arguments!!.getString("group")!!))
                        }
                    }
                }
            }
        }
    }
}

/** Nav argument for a group: its index in [Store.groups], or "all" for every card. */
private fun groupArg(store: Store, arg: String): Group? = if (arg == ALL) null else store.groups[arg.toInt()]

@Composable
private fun HomeScreen(onWords: () -> Unit, onExam: () -> Unit) {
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
        }
    }
}

@Composable
private fun GroupsScreen(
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
            val entries = (if (includeAll) listOf<Group?>(null) else emptyList()) + store.groups
            items(entries) { group ->
                val cards = store.cardsIn(group)
                Button(
                    onClick = { onOpen(group?.let { store.groups.indexOf(it).toString() } ?: ALL) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    label = { Text(group?.title ?: "Todo") },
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
private fun WordsScreen(store: Store, group: Group?) {
    val cards = remember { store.cardsIn(group) }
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

private class Question(val card: Card, val options: List<String>)

@Composable
private fun ExamScreen(store: Store, group: Group?) {
    var round by remember { mutableIntStateOf(0) }
    // Cards to retry after a round with mistakes; null draws a fresh set.
    var retry by remember { mutableStateOf<List<Card>?>(null) }
    val pool = remember { store.cardsIn(group) }
    val questions = remember(round) {
        // Cards not yet answered correctly come first.
        val asked = retry ?: pool.shuffled().sortedBy { store.isKnown(it) }.take(EXAM_SIZE)
        asked.map { card ->
            val wrong = pool
                .filter { it.translation != card.translation }
                .shuffled()
                .take(3)
                .map { it.translation }
            Question(card, (wrong + card.translation).shuffled())
        }
    }
    var index by remember(round) { mutableIntStateOf(0) }
    var chosen by remember(round) { mutableStateOf<String?>(null) }
    var missed by remember(round) { mutableStateOf(emptyList<Card>()) }
    val list = rememberScalingLazyListState()
    LaunchedEffect(index, round) { list.scrollToItem(0) }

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
                    item {
                        Button(
                            onClick = { retry = missed; round++ },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Reintentar fallos") },
                            secondaryLabel = { Text("${missed.size}") },
                        )
                    }
                }
                item {
                    Button(
                        onClick = { retry = null; round++ },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        label = { Text("Nuevo examen") },
                    )
                }
                if (missed.isNotEmpty()) {
                    item { Text("Repasar:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(missed) { card ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            Text(card.german, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text(card.translation, fontSize = 13.sp, textAlign = TextAlign.Center)
                        }
                    }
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

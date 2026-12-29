package us.ci.kasb.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbScaffold
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.Panel

// The memory board. Six pairs, and a board only counts when it is finished inside the move limit and
// the time limit, so the award depends on playing well rather than on how long somebody is willing
// to sit there. The limits, the award and the daily cap are the site's, from the config, and the
// round is the server's, so a finished board is reported rather than believed.
private const val PAIRS = 6
private const val COLUMNS = 4
private const val ROWS = 3

// A board dealt on the phone, used only when the site deals none: twelve cards of six pairs, shuffled.
// A pure function, so the same board can be built for a capture as for a round.
internal fun localBoard(
    marks: List<String>,
    random: kotlin.random.Random = kotlin.random.Random,
): List<String> = marks.take(PAIRS).flatMap { listOf(it, it) }.shuffled(random)

// The site's deck, exactly as it arrived: twelve cards of six pairs. Null when it is not that, and the
// app then deals its own board, which is how every build before the site dealt them behaved.
internal fun validDeck(deck: List<String>): List<String>? {
    if (deck.size != PAIRS * 2) return null
    if (deck.distinct().size != PAIRS) return null
    return deck
}

// Test-only: a board in a given state, so a capture can show what a cleared or a failed board looks
// like without twelve taps through the harness. Nothing in the app passes one.
data class GamePreview(
    val outcome: String = "won",
    val moves: Int = 8,
    val secondsLeft: Int = 34,
    val matchedPairs: Int = PAIRS,
    val credit: Long? = 10L,
)

@Composable
fun GameScreen(vm: AppViewModel, preview: GamePreview? = null) {
    val s = LocalStr.current
    val game = vm.config.game
    val pointsPerBoard = game?.pointsPerBoard ?: 0L
    val moveLimit = game?.moveLimit ?: 0
    val secondsLimit = game?.secondsLimit ?: 0

    // The site's board when it sends one, so the phone plays the board the site dealt and the day's
    // allowance is the same on both. Its letters are drawn as they arrive, never reshuffled.
    var board by remember {
        mutableStateOf(validDeck(vm.gameDeck) ?: localBoard(s.game.cardMarks))
    }
    var first by remember { mutableStateOf<Int?>(null) }
    var second by remember { mutableStateOf<Int?>(null) }
    var matched by remember {
        mutableStateOf(
            if (preview != null) board.distinct().take(preview.matchedPairs).toSet() else emptySet<String>(),
        )
    }
    var moves by remember { mutableIntStateOf(preview?.moves ?: 0) }
    var secondsLeft by remember { mutableIntStateOf(preview?.secondsLeft ?: secondsLimit) }
    var started by remember { mutableStateOf(preview != null) }
    var outcome by remember {
        mutableStateOf(
            when (preview?.outcome) {
                "won" -> GameOutcome.Won
                "lost_moves" -> GameOutcome.OutOfMoves
                "lost_time" -> GameOutcome.OutOfTime
                else -> GameOutcome.Playing
            },
        )
    }

    // A board that arrives from the site replaces whatever is on the screen, and starts it clean:
    // that is a new deal, either the first one or the next after a claim.
    LaunchedEffect(vm.gameBoardId, vm.gameDeck) {
        val dealt = validDeck(vm.gameDeck) ?: return@LaunchedEffect
        if (vm.gameBoardId.isBlank()) return@LaunchedEffect
        board = dealt
        first = null
        second = null
        matched = emptySet()
        moves = 0
        secondsLeft = secondsLimit
        started = false
        outcome = GameOutcome.Playing
    }

    val won = matched.size == PAIRS
    val outOfMoves = moveLimit > 0 && moves >= moveLimit && !won
    val outOfTime = secondsLimit > 0 && secondsLeft <= 0 && !won

    // The clock starts on the first card and stops the moment the board is decided.
    LaunchedEffect(started, outcome) {
        if (preview != null) return@LaunchedEffect
        if (!started || outcome != GameOutcome.Playing) return@LaunchedEffect
        while (secondsLeft > 0 && outcome == GameOutcome.Playing) {
            delay(1000)
            secondsLeft -= 1
        }
    }
    // A pair that does not match stays visible for a moment, then turns back over.
    LaunchedEffect(second) {
        val shown = second ?: return@LaunchedEffect
        delay(650)
        if (!matched.contains(board[shown])) {
            first = null
            second = null
        }
    }
    LaunchedEffect(won, outOfMoves, outOfTime) {
        if (preview != null) return@LaunchedEffect
        if (outcome != GameOutcome.Playing) return@LaunchedEffect
        when {
            won -> {
                outcome = GameOutcome.Won
                vm.claimGame(moves, secondsLimit - secondsLeft)
            }
            outOfMoves -> outcome = GameOutcome.OutOfMoves
            outOfTime -> outcome = GameOutcome.OutOfTime
        }
    }

    KasbScaffold(title = s.game.title, onBack = { vm.back() }) {
        // A gated account cannot count a board, so the board is not dealt: the screen says why, in
        // the site's words, and offers the details step instead of a minute that would not pay.
        if (vm.gateLine() != null) {
            GateNotice(vm)
            return@KasbScaffold
        }
        Text(s.game.intro, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        Spacer(Modifier.height(12.dp))
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    s.game.moves + " " + moves + if (moveLimit > 0) " / " + moveLimit else "",
                    color = Kasb.Text,
                )
                Text(s.game.time + " " + secondsLeft + "s", color = Kasb.Text)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                (if (pointsPerBoard > 0) pointsPerBoard.toString() + " " + s.points + " · " else "") +
                    s.game.capLine + " " + vm.gamePlayedToday + " / " + vm.gameCap,
                style = MaterialTheme.typography.bodySmall,
                color = Kasb.Muted,
            )
        }
        Spacer(Modifier.height(12.dp))
        for (row in 0 until ROWS) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until COLUMNS) {
                    val index = row * COLUMNS + col
                    val card = board[index]
                    val open = first == index || second == index || matched.contains(card)
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (open) Kasb.Card2 else Kasb.Card)
                            .clickable(enabled = outcome == GameOutcome.Playing && !open) {
                                started = true
                                when {
                                    first == null -> first = index
                                    second == null -> {
                                        second = index
                                        moves += 1
                                        if (board[first!!] == card) {
                                            matched = matched + card
                                            first = null
                                            second = null
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (open) card else "",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Kasb.Text,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(4.dp))
        when (outcome) {
            GameOutcome.Won -> {
                val credited = if (preview != null) preview.credit else vm.gameLastCredit
                Text(
                    when {
                        credited == null -> s.game.sending
                        credited > 0L -> s.game.won + " +" + credited + " " + s.points
                        // The site's own sentence when it refused, and only the app's wording when
                        // the server sent none.
                        else -> vm.gameRefusal ?: s.game.wonNoCredit
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Kasb.Text,
                    fontWeight = FontWeight.Bold,
                )
            }
            GameOutcome.OutOfMoves -> Text(s.game.outOfMoves, color = Kasb.Text)
            GameOutcome.OutOfTime -> Text(s.game.outOfTime, color = Kasb.Text)
            GameOutcome.Playing -> Text(
                s.game.howTo,
                style = MaterialTheme.typography.bodySmall,
                color = Kasb.Muted,
            )
        }
        Spacer(Modifier.height(12.dp))
        GhostButton(s.game.newBoard, {
            // A site that deals boards answers with the board it already has open rather than a new
            // one, and that answer rebuilds the screen through the effect above.
            if (vm.gameDeck.isEmpty()) board = localBoard(s.game.cardMarks)
            first = null
            second = null
            matched = emptySet()
            moves = 0
            secondsLeft = secondsLimit
            started = false
            outcome = GameOutcome.Playing
            vm.loadGameToday()
        })
    }
}

private enum class GameOutcome { Playing, Won, OutOfMoves, OutOfTime }

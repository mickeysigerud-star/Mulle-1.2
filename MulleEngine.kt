package se.mulle.kortspel.engine

import se.mulle.kortspel.model.*

sealed class MoveAction {
    data class Capture(val handCard: Card, val selectedPileIds: List<String>) : MoveAction()
    data class Build(val handCard: Card, val selectedPileIds: List<String>, val targetValue: Int, val lockBuild: Boolean) : MoveAction()
    data class Discard(val handCard: Card) : MoveAction()
}

data class MoveResult(
    val success: Boolean,
    val error: String? = null,
    val newState: GameState? = null
)

object MulleEngine {

    fun createDoubleDeck(): List<Card> {
        val deck = mutableListOf<Card>()
        for (d in 0..1) {
            for (suit in Suit.entries) {
                for (rank in Rank.entries) {
                    deck.add(Card(suit = suit, rank = rank, deckIndex = d))
                }
            }
        }
        return deck.shuffled()
    }

    fun startNewMatch(
        playerNames: List<String>,
        botFlags: List<Boolean>,
        roomCode: String = "",
        isOnline: Boolean = false
    ): Pair<GameState, List<Card>> {
        val players = playerNames.mapIndexed { idx, name ->
            PlayerState(
                index = idx,
                name = name,
                isBot = botFlags.getOrElse(idx) { false },
                teamIndex = idx % 2
            )
        }
        val baseState = GameState(
            roomCode = roomCode,
            isOnline = isOnline,
            playerCount = players.size,
            players = players,
            dealerIndex = 0
        )
        return startNewRound(baseState)
    }

    fun startNewRound(state: GameState): Pair<GameState, List<Card>> {
        val deck = createDoubleDeck().toMutableList()
        val updatedPlayers = state.players.map {
            it.copy(
                hand = emptyList(),
                capturedCards = emptyList(),
                mulleCards = emptyList(),
                tabbar = 0
            )
        }.toMutableList()

        val tableCards = mutableListOf<Card>()
        repeat(2) {
            for (i in updatedPlayers.indices) {
                val dealt = deck.take(4)
                repeat(4) { deck.removeAt(0) }
                updatedPlayers[i] = updatedPlayers[i].copy(hand = updatedPlayers[i].hand + dealt)
            }
            val tableDealt = deck.take(4)
            repeat(4) { deck.removeAt(0) }
            tableCards.addAll(tableDealt)
        }

        val initialPiles = tableCards.map { TablePile(cards = listOf(it)) }
        val firstTurn = (state.dealerIndex + 1) % updatedPlayers.size

        val newState = state.copy(
            players = updatedPlayers,
            tablePiles = initialPiles,
            drawPileCount = deck.size,
            currentTurnIndex = firstTurn,
            lastCapturerIndex = null,
            statusMessage = "${updatedPlayers[firstTurn].name} börjar!",
            isBoatAnnounced = false,
            isRoundOver = false,
            lastRoundSummary = null
        )
        return Pair(newState, deck)
    }

    fun executeMove(
        state: GameState,
        remainingDeck: MutableList<Card>,
        playerIndex: Int,
        action: MoveAction
    ): MoveResult {
        if (state.isRoundOver || state.isMatchOver) {
            return MoveResult(false, "Omgången är redan slut.")
        }
        if (playerIndex != state.currentTurnIndex) {
            return MoveResult(false, "Det är inte din tur.")
        }

        val player = state.players[playerIndex]

        return when (action) {
            is MoveAction.Capture -> handleCapture(state, remainingDeck, player, action)
            is MoveAction.Build -> handleBuild(state, remainingDeck, player, action)
            is MoveAction.Discard -> handleDiscard(state, remainingDeck, player, action)
        }
    }

    private fun handleCapture(
        state: GameState,
        remainingDeck: MutableList<Card>,
        player: PlayerState,
        action: MoveAction.Capture
    ): MoveResult {
        val selectedPiles = state.tablePiles.filter { it.id in action.selectedPileIds }
        if (selectedPiles.isEmpty()) {
            return MoveResult(false, "Välj minst ett kort eller bygge på bordet att ta in.")
        }

        val handCard = action.handCard
        val targetVal = handCard.handValue

        // Mulle får ENDAST tas på vanliga kort (ej Ess 14/1, Spader 2 15/2 eller Ruter 10 16/10)
        val isMulle = selectedPiles.size == 1 &&
                selectedPiles.first().isSingleCard &&
                handCard.canMulleDirectly(selectedPiles.first().cards.first())

        if (!isMulle) {
            if (!canPartitionIntoTarget(selectedPiles.map { it.effectiveValue }, targetVal)) {
                return MoveResult(false, "Valda kort på bordet stämmer inte med ${handCard.rank.label} (värde $targetVal).")
            }
        }

        val capturedFromTable = selectedPiles.flatMap { it.cards }
        val newTablePiles = state.tablePiles.filterNot { it.id in action.selectedPileIds }
        val isTabbe = newTablePiles.isEmpty() && (remainingDeck.isNotEmpty() || state.players.any { it.hand.size > 1 })

        val updatedPlayer = player.copy(
            hand = player.hand.filterNot { it.id == handCard.id },
            capturedCards = player.capturedCards + handCard + capturedFromTable,
            mulleCards = if (isMulle) player.mulleCards + handCard else player.mulleCards,
            tabbar = player.tabbar + if (isTabbe) 1 else 0
        )

        val msg = buildString {
            append("${player.name} tog in med $handCard")
            if (isMulle) append(" — MULLE (+${handCard.rank.baseValue}p)!")
            if (isTabbe) append(" — TABBE (+1p)!")
        }

        return advanceTurn(
            state = state.copy(
                players = state.players.map { if (it.index == player.index) updatedPlayer else it },
                tablePiles = newTablePiles,
                lastCapturerIndex = player.index,
                statusMessage = msg
            ),
            remainingDeck = remainingDeck
        )
    }

    private fun handleBuild(
        state: GameState,
        remainingDeck: MutableList<Card>,
        player: PlayerState,
        action: MoveAction.Build
    ): MoveResult {
        val selectedPiles = state.tablePiles.filter { it.id in action.selectedPileIds }
        if (selectedPiles.isEmpty()) {
            return MoveResult(false, "Välj kort eller bygge på bordet att bygga med.")
        }

        val handCard = action.handCard
        val targetVal = action.targetValue
        val remainingHand = player.hand.filterNot { it.id == handCard.id }

        // REGEL: Har man byggt till 14 får man inte låsa/paketera det med ett ess från handen (ess räknas som 1 på bordet, ej 14)
        if (targetVal == 14 && handCard.rank == Rank.ACE && (action.lockBuild || selectedPiles.any { it.buildValue == 14 })) {
            return MoveResult(false, "Du får inte låsa ett 14-bygge med ett ess från handen (ess räknas som 1 på bordet).")
        }

        // Man måste alltid ha ett kort på handen med handValue == targetVal för att få bygga till targetVal
        if (remainingHand.none { it.handValue == targetVal }) {
            return MoveResult(false, "Du måste ha ett kort på handen med värde $targetVal för att bygga till $targetVal.")
        }

        val lockedPiles = selectedPiles.filter { it.isLocked }
        val unlockedBuilds = selectedPiles.filter { it.buildValue != null && !it.isLocked }
        val singlePiles = selectedPiles.filter { it.isSingleCard }

        // Fall 1: Låsa / paketera in i ett redan låst bygge (t.ex. Ligger 14 + nya kort som bildar 14)
        if (lockedPiles.isNotEmpty()) {
            if (lockedPiles.any { it.buildValue != targetVal }) {
                return MoveResult(false, "Ett låst bygge kan inte ändra värde.")
            }
            val otherItems = unlockedBuilds + singlePiles
            val addedValues = otherItems.map { it.effectiveValue } + handCard.tableValue
            // De tillagda korten + handkortet måste tillsammans bilda en eller flera delmängder av targetVal
            if (!canPartitionIntoTarget(addedValues, targetVal)) {
                return MoveResult(false, "För att bygga in i Ligger $targetVal måste dina valda kort + handkort bilda $targetVal.")
            }
            val combinedCards = selectedPiles.flatMap { it.cards } + handCard
            val mergedLockedPile = TablePile(
                cards = combinedCards,
                buildValue = targetVal,
                ownerIndex = lockedPiles.first().ownerIndex ?: player.index,
                isLocked = true
            )
            val newTablePiles = state.tablePiles.filterNot { it.id in action.selectedPileIds } + mergedLockedPile
            return advanceTurn(
                state = state.copy(
                    players = state.players.map { if (it.index == player.index) player.copy(hand = remainingHand) else it },
                    tablePiles = newTablePiles,
                    statusMessage = "${player.name} paketerade in i Ligger $targetVal med $handCard"
                ),
                remainingDeck = remainingDeck
            )
        }

        // Fall 2: Paketera / låsa ihop flera delar till targetVal (t.ex. ditt bygge 10+4=14 + K+A på bordet = Ligger 14,
        // ELLER bygga om ett olåst 9-bygge med en 4:a till 13 och slå ihop/låsa med ett befintligt 13-bygge!)
        val isComplexLockOrMerge = action.lockBuild ||
                (unlockedBuilds.size >= 2) ||
                (unlockedBuilds.size == 1 && singlePiles.size >= 1 && (unlockedBuilds.first().effectiveValue + handCard.tableValue == targetVal))

        if (isComplexLockOrMerge) {
            // Dela upp valda högar + handkortet i delmängder där varje delmängd summerar till targetVal
            val allValues = selectedPiles.map { it.effectiveValue } + handCard.tableValue
            if (canPartitionIntoTarget(allValues, targetVal) && allValues.sum() >= targetVal * 2) {
                val combinedCards = selectedPiles.flatMap { it.cards } + handCard
                val lockedPile = TablePile(
                    cards = combinedCards,
                    buildValue = targetVal,
                    ownerIndex = player.index,
                    isLocked = true
                )
                val newTablePiles = state.tablePiles.filterNot { it.id in action.selectedPileIds } + lockedPile
                return advanceTurn(
                    state = state.copy(
                        players = state.players.map { if (it.index == player.index) player.copy(hand = remainingHand) else it },
                        tablePiles = newTablePiles,
                        statusMessage = "${player.name} låste bygget (Ligger $targetVal) med $handCard!"
                    ),
                    remainingDeck = remainingDeck
                )
            }
        }

        // Fall 3: Nytt enkelt bygge (FÅR BARA VARA 2 KORT: 1 handkort + 1 löst bordskort)
        if (unlockedBuilds.isEmpty()) {
            if (singlePiles.size != 1) {
                return MoveResult(false, "Ett nytt bygge får bara bestå av två kort (1 från handen och 1 från bordet).")
            }
            val tableCard = singlePiles.first().cards.first()
            if (handCard.tableValue + tableCard.tableValue != targetVal) {
                return MoveResult(false, "${handCard.rank.label} + ${tableCard.rank.label} blir ${handCard.tableValue + tableCard.tableValue}, inte $targetVal.")
            }
            val newBuild = TablePile(
                cards = listOf(tableCard, handCard),
                buildValue = targetVal,
                ownerIndex = player.index,
                isLocked = false
            )
            val newTablePiles = state.tablePiles.filterNot { it.id in action.selectedPileIds } + newBuild
            return advanceTurn(
                state = state.copy(
                    players = state.players.map { if (it.index == player.index) player.copy(hand = remainingHand) else it },
                    tablePiles = newTablePiles,
                    statusMessage = "${player.name} byggde $targetVal (${tableCard} + ${handCard})"
                ),
                remainingDeck = remainingDeck
            )
        }

        // Fall 4: Bygga om ett befintligt OLÅST bygge (uppåt eller nedåt med 1 kort från handen)
        if (unlockedBuilds.size == 1 && singlePiles.isEmpty()) {
            val existingBuild = unlockedBuilds.first()
            val newSum = existingBuild.effectiveValue + handCard.tableValue
            if (newSum != targetVal) {
                return MoveResult(false, "Bygget (${existingBuild.effectiveValue}) + ${handCard.rank.label} blir $newSum, inte $targetVal.")
            }
            val shouldLock = (existingBuild.effectiveValue == targetVal && handCard.tableValue == targetVal) || action.lockBuild
            val modifiedBuild = TablePile(
                cards = existingBuild.cards + handCard,
                buildValue = targetVal,
                ownerIndex = player.index,
                isLocked = shouldLock
            )
            val newTablePiles = state.tablePiles.filterNot { it.id == existingBuild.id } + modifiedBuild
            val label = if (shouldLock) "Ligger $targetVal" else "$targetVal"
            return advanceTurn(
                state = state.copy(
                    players = state.players.map { if (it.index == player.index) player.copy(hand = remainingHand) else it },
                    tablePiles = newTablePiles,
                    statusMessage = "${player.name} byggde om till $label med $handCard"
                ),
                remainingDeck = remainingDeck
            )
        }

        return MoveResult(false, "Ogiltig byggkombination för värde $targetVal.")
    }

    private fun handleDiscard(
        state: GameState,
        remainingDeck: MutableList<Card>,
        player: PlayerState,
        action: MoveAction.Discard
    ): MoveResult {
        val handCard = action.handCard
        val targetVal = handCard.handValue

        // REGEL: Man kan inte lägga ut ett kort om det redan finns ett löst kort eller bygge på bordet
        // som kan tas upp med det kortet (t.ex. lägga ut en 5:a när det ligger en 5:a på bordet -> måste tas upp!)
        val matchingSingleCard = state.tablePiles.find { it.isSingleCard && it.cards.first().tableValue == targetVal }
        if (matchingSingleCard != null) {
            return MoveResult(
                false,
                "Det ligger redan ${matchingSingleCard.cards.first()} på bordet — du måste ta upp den istället för att lägga ut ${handCard}!"
            )
        }

        val matchingBuild = state.tablePiles.find { it.buildValue == targetVal }
        if (matchingBuild != null) {
            return MoveResult(
                false,
                "Det finns ett bygge på $targetVal på bordet — du måste ta upp det med ${handCard}!"
            )
        }

        // Om spelaren har ett eget pågående bygge på bordet får den inte saka ett kort utan att antingen ta in eller bygga vidare
        val ownBuild = state.tablePiles.find { it.ownerIndex == player.index }
        if (ownBuild != null) {
            return MoveResult(
                false,
                "Du har ett aktivt bygge (${ownBuild.buildValue}) på bordet och kan inte lägga ut kort löst."
            )
        }

        val updatedPlayer = player.copy(hand = player.hand.filterNot { it.id == handCard.id })
        val newTablePiles = state.tablePiles + TablePile(cards = listOf(handCard))

        return advanceTurn(
            state = state.copy(
                players = state.players.map { if (it.index == player.index) updatedPlayer else it },
                tablePiles = newTablePiles,
                statusMessage = "${player.name} lade ut $handCard"
            ),
            remainingDeck = remainingDeck
        )
    }

    private fun advanceTurn(
        state: GameState,
        remainingDeck: MutableList<Card>
    ): MoveResult {
        val allHandsEmpty = state.players.all { it.hand.isEmpty() }

        if (allHandsEmpty) {
            if (remainingDeck.isNotEmpty()) {
                val updatedPlayers = state.players.toMutableList()
                val cardsPerDeal = updatedPlayers.size * 8
                val isBoat = remainingDeck.size <= cardsPerDeal * 2 && remainingDeck.size > cardsPerDeal

                repeat(2) {
                    for (i in updatedPlayers.indices) {
                        if (remainingDeck.size >= 4) {
                            val dealt = remainingDeck.take(4)
                            repeat(4) { remainingDeck.removeAt(0) }
                            updatedPlayers[i] = updatedPlayers[i].copy(hand = updatedPlayers[i].hand + dealt)
                        }
                    }
                }

                val nextTurn = (state.currentTurnIndex + 1) % updatedPlayers.size
                val boatMsg = if (isBoat) " — BÅT! (Näst sista given)" else ""
                return MoveResult(
                    success = true,
                    newState = state.copy(
                        players = updatedPlayers,
                        drawPileCount = remainingDeck.size,
                        currentTurnIndex = nextTurn,
                        isBoatAnnounced = state.isBoatAnnounced || isBoat,
                        statusMessage = "${state.statusMessage}$boatMsg"
                    )
                )
            } else {
                return finishRound(state)
            }
        }

        val nextTurn = (state.currentTurnIndex + 1) % state.players.size
        return MoveResult(
            success = true,
            newState = state.copy(currentTurnIndex = nextTurn)
        )
    }

    private fun finishRound(state: GameState): MoveResult {
        val leftoverCards = state.tablePiles.flatMap { it.cards }
        val capturerIdx = state.lastCapturerIndex ?: 0

        val finalPlayers = state.players.map { p ->
            if (p.index == capturerIdx) {
                p.copy(capturedCards = p.capturedCards + leftoverCards)
            } else p
        }

        val team0Players = finalPlayers.filter { it.teamIndex == 0 }
        val team1Players = finalPlayers.filter { it.teamIndex == 1 }

        val (t0RoundScore, t0Desc) = calculateTeamRoundScore(team0Players)
        val (t1RoundScore, t1Desc) = calculateTeamRoundScore(team1Players)

        val scoredPlayers = finalPlayers.map { p ->
            val add = if (p.teamIndex == 0) t0RoundScore else t1RoundScore
            p.copy(totalScore = p.totalScore + add)
        }

        val t0Total = scoredPlayers.first { it.teamIndex == 0 }.totalScore
        val t1Total = scoredPlayers.first { it.teamIndex == 1 }.totalScore

        val isMatchOver = t0Total >= state.targetScore || t1Total >= state.targetScore
        val winnerText = when {
            !isMatchOver -> ""
            t0Total > t1Total -> "${team0Players.joinToString(" & ") { it.name }} vann och gick in i Hundraklubben ($t0Total - $t1Total)!"
            t1Total > t0Total -> "${team1Players.joinToString(" & ") { it.name }} vann och gick in i Hundraklubben ($t1Total - $t0Total)!"
            else -> "Oavgjort på mållinjen ($t0Total - $t1Total)! Spela en avgörande runda!"
        }

        return MoveResult(
            success = true,
            newState = state.copy(
                players = scoredPlayers,
                tablePiles = emptyList(),
                isRoundOver = true,
                isMatchOver = isMatchOver && t0Total != t1Total,
                winnerText = winnerText,
                lastRoundSummary = RoundSummary(
                    team0Score = t0RoundScore,
                    team1Score = t1RoundScore,
                    team0Details = t0Desc,
                    team1Details = t1Desc
                ),
                statusMessage = "Omgången är slut!"
            )
        )
    }

    private fun calculateTeamRoundScore(teamPlayers: List<PlayerState>): Pair<Int, String> {
        val allCards = teamPlayers.flatMap { it.capturedCards }
        val allMulles = teamPlayers.flatMap { it.mulleCards }
        val totalTabbar = teamPlayers.sumOf { it.tabbar }

        val spadesCount = allCards.count { it.suit == Suit.SPADES }
        val acesCount = allCards.count { it.rank == Rank.ACE }
        val lillanCount = allCards.count { it.suit == Suit.SPADES && it.rank == Rank.TWO }
        val storanCount = allCards.count { it.suit == Suit.DIAMONDS && it.rank == Rank.TEN }
        val mullePoints = allMulles.sumOf { it.rank.baseValue }

        val total = spadesCount + acesCount + lillanCount + (storanCount * 2) + totalTabbar + mullePoints
        val details = "Spader: $spadesCount | Ess: $acesCount | Lillan: ${lillanCount}x | Storan: ${storanCount * 2}p | Tabbar: $totalTabbar | Mullar: ${mullePoints}p"
        return Pair(total, details)
    }

    fun canPartitionIntoTarget(values: List<Int>, target: Int): Boolean {
        if (values.isEmpty()) return false
        val totalSum = values.sum()
        if (totalSum % target != 0) return false
        val subsetsNeeded = totalSum / target
        val sorted = values.sortedDescending()
        if (sorted.first() > target) return false

        val buckets = IntArray(subsetsNeeded)
        fun backtrack(index: Int): Boolean {
            if (index == sorted.size) return true
            val v = sorted[index]
            for (i in 0 until subsetsNeeded) {
                if (buckets[i] + v <= target) {
                    buckets[i] += v
                    if (backtrack(index + 1)) return true
                    buckets[i] -= v
                }
                if (buckets[i] == 0) break
            }
            return false
        }
        return backtrack(0)
    }
}

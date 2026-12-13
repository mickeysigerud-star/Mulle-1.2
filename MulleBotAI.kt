package se.mulle.kortspel.engine

import se.mulle.kortspel.model.GameState
import se.mulle.kortspel.model.Rank
import se.mulle.kortspel.model.Suit
import se.mulle.kortspel.model.TablePile

object MulleBotAI {

    fun chooseMove(state: GameState, botIndex: Int): MoveAction {
        val bot = state.players[botIndex]
        val hand = bot.hand
        val piles = state.tablePiles

        // 1. Kolla efter laglig Mulle (ej specialkort)
        for (card in hand.sortedByDescending { it.rank.baseValue }) {
            val mullePile = piles.find { it.isSingleCard && card.canMulleDirectly(it.cards.first()) }
            if (mullePile != null) {
                return MoveAction.Capture(card, listOf(mullePile.id))
            }
        }

        // 2. Kolla efter bästa intag (inkl. att ta motståndarens bygge eller egna byggen)
        var bestCapture: Pair<MoveAction.Capture, Int>? = null
        for (card in hand) {
            val target = card.handValue
            val validSubsets = findAllValidCaptureSubsets(piles, target)
            for (subset in validSubsets) {
                val score = evaluateCaptureSubset(subset, piles.size, botIndex)
                if (bestCapture == null || score > bestCapture.second) {
                    bestCapture = Pair(MoveAction.Capture(card, subset.map { it.id }), score)
                }
            }
        }
        if (bestCapture != null) {
            return bestCapture.first
        }

        // 3. Bygg om motståndarens olåsta bygge om boten kan
        for (handCard in hand) {
            for (pile in piles.filter { it.buildValue != null && !it.isLocked && it.ownerIndex != botIndex }) {
                val newSum = pile.effectiveValue + handCard.tableValue
                val hasFollowUp = hand.any { it.id != handCard.id && it.handValue == newSum }
                if (hasFollowUp) {
                    return MoveAction.Build(
                        handCard = handCard,
                        selectedPileIds = listOf(pile.id),
                        targetValue = newSum,
                        lockBuild = false
                    )
                }
            }
        }

        // 4. Skapa ett nytt 2-kortsbygge (1 kort från handen + 1 löst kort på bordet)
        for (handCard in hand) {
            for (pile in piles.filter { it.isSingleCard }) {
                val sum = handCard.tableValue + pile.effectiveValue
                val hasFollowUp = hand.any { it.id != handCard.id && it.handValue == sum }
                if (hasFollowUp) {
                    return MoveAction.Build(
                        handCard = handCard,
                        selectedPileIds = listOf(pile.id),
                        targetValue = sum,
                        lockBuild = false
                    )
                }
            }
        }

        // 5. Lägg ut ett kort som inte har en tvingande matchning på bordet
        val legalDiscards = hand.filter { card ->
            piles.none { (it.isSingleCard && it.cards.first().tableValue == card.handValue) || it.buildValue == card.handValue }
        }
        val discardPool = legalDiscards.ifEmpty { hand }

        val discardCard = discardPool.minByOrNull { card ->
            var weight = card.rank.baseValue
            if (card.isSpecialHandCard) weight += 50
            if (card.suit == Suit.SPADES) weight += 10
            weight
        } ?: hand.first()

        return MoveAction.Discard(discardCard)
    }

    private fun findAllValidCaptureSubsets(piles: List<TablePile>, target: Int): List<List<TablePile>> {
        val results = mutableListOf<List<TablePile>>()
        val cappedPiles = piles.take(12)
        val limit = 1 shl cappedPiles.size
        for (mask in 1 until limit) {
            val subset = mutableListOf<TablePile>()
            for (i in cappedPiles.indices) {
                if ((mask and (1 shl i)) != 0) {
                    subset.add(cappedPiles[i])
                }
            }
            if (MulleEngine.canPartitionIntoTarget(subset.map { it.effectiveValue }, target)) {
                results.add(subset)
            }
        }
        return results
    }

    private fun evaluateCaptureSubset(subset: List<TablePile>, totalTablePiles: Int, botIndex: Int): Int {
        var score = subset.size * 5
        if (subset.size == totalTablePiles) score += 25
        if (subset.any { it.buildValue != null }) score += 20
        for (pile in subset) {
            for (c in pile.cards) {
                if (c.suit == Suit.SPADES && c.rank == Rank.TWO) score += 30
                if (c.suit == Suit.DIAMONDS && c.rank == Rank.TEN) score += 30
                if (c.rank == Rank.ACE) score += 15
                if (c.suit == Suit.SPADES) score += 8
            }
        }
        return score
    }
}

package se.mulle.kortspel.model

import java.util.UUID

enum class Suit(val symbol: String, val isRed: Boolean, val swedishName: String) {
    SPADES("♠", false, "Spader"),
    HEARTS("♥", true, "Hjärter"),
    DIAMONDS("♦", true, "Ruter"),
    CLUBS("♣", false, "Klöver")
}

enum class Rank(val baseValue: Int, val label: String) {
    ACE(1, "A"),
    TWO(2, "2"),
    THREE(3, "3"),
    FOUR(4, "4"),
    FIVE(5, "5"),
    SIX(6, "6"),
    SEVEN(7, "7"),
    EIGHT(8, "8"),
    NINE(9, "9"),
    TEN(10, "10"),
    JACK(11, "Kn"),
    QUEEN(12, "D"),
    KING(13, "K")
}

data class Card(
    val id: String = UUID.randomUUID().toString(),
    val suit: Suit = Suit.SPADES,
    val rank: Rank = Rank.ACE,
    val deckIndex: Int = 0
) {
    val handValue: Int
        get() = when {
            suit == Suit.SPADES && rank == Rank.TWO -> 15 // Lillan
            suit == Suit.DIAMONDS && rank == Rank.TEN -> 16 // Storan
            rank == Rank.ACE -> 14
            else -> rank.baseValue
        }

    val tableValue: Int
        get() = rank.baseValue

    val isSpecialHandCard: Boolean
        get() = (suit == Suit.SPADES && rank == Rank.TWO) ||
                (suit == Suit.DIAMONDS && rank == Rank.TEN) ||
                rank == Rank.ACE

    // Specialkort (Ess, Spader 2, Ruter 10) kan aldrig tas direkt som Mulle från bordet
    fun canMulleDirectly(other: Card): Boolean =
        !isSpecialHandCard && suit == other.suit && rank == other.rank

    override fun toString(): String = "${suit.symbol}${rank.label}"
}

data class TablePile(
    val id: String = UUID.randomUUID().toString(),
    val cards: List<Card> = emptyList(),
    val buildValue: Int? = null,
    val ownerIndex: Int? = null,
    val isLocked: Boolean = false // "Ligger" / paketerat bygge
) {
    val isSingleCard: Boolean get() = cards.size == 1 && buildValue == null
    val effectiveValue: Int
        get() = buildValue ?: if (cards.size == 1) cards.first().tableValue else cards.sumOf { it.tableValue }
}

data class PlayerState(
    val index: Int = 0,
    val name: String = "",
    val isBot: Boolean = false,
    val teamIndex: Int = 0,
    val hand: List<Card> = emptyList(),
    val capturedCards: List<Card> = emptyList(),
    val mulleCards: List<Card> = emptyList(),
    val tabbar: Int = 0,
    val totalScore: Int = 0
)

data class RoundSummary(
    val team0Score: Int,
    val team1Score: Int,
    val team0Details: String,
    val team1Details: String
)

data class GameState(
    val roomCode: String = "",
    val isOnline: Boolean = false,
    val playerCount: Int = 2,
    val players: List<PlayerState> = emptyList(),
    val tablePiles: List<TablePile> = emptyList(),
    val drawPileCount: Int = 0,
    val currentTurnIndex: Int = 0,
    val dealerIndex: Int = 0,
    val lastCapturerIndex: Int? = null,
    val statusMessage: String = "Välkommen till Mulle!",
    val isBoatAnnounced: Boolean = false,
    val isRoundOver: Boolean = false,
    val isMatchOver: Boolean = false,
    val winnerText: String = "",
    val lastRoundSummary: RoundSummary? = null,
    val targetScore: Int = 100
)

package se.mulle.kortspel.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import se.mulle.kortspel.data.PlayerStats
import se.mulle.kortspel.data.StatsRepository
import se.mulle.kortspel.engine.MoveAction
import se.mulle.kortspel.engine.MulleBotAI
import se.mulle.kortspel.engine.MulleEngine
import se.mulle.kortspel.model.Card
import se.mulle.kortspel.model.GameState
import se.mulle.kortspel.network.FirebaseRoomManager

enum class ScreenRoute {
    MENU,
    GAME,
    STATS,
    RULES
}

class MulleViewModel(application: Application) : AndroidViewModel(application) {

    private val statsRepo = StatsRepository(application)
    private val roomManager = FirebaseRoomManager()

    private val _screen = MutableStateFlow(ScreenRoute.MENU)
    val screen: StateFlow<ScreenRoute> = _screen.asStateFlow()

    private val _playerName = MutableStateFlow(statsRepo.getPlayerName())
    val playerName: StateFlow<String> = _playerName.asStateFlow()

    private val _stats = MutableStateFlow(statsRepo.loadStats())
    val stats: StateFlow<PlayerStats> = _stats.asStateFlow()

    private val _gameState = MutableStateFlow<GameState?>(null)
    val gameState: StateFlow<GameState?> = _gameState.asStateFlow()

    private var remainingDeck = mutableListOf<Card>()
    private var localPlayerIndex = 0
    private var matchRecorded = false

    private val _selectedHandCardId = MutableStateFlow<String?>(null)
    val selectedHandCardId: StateFlow<String?> = _selectedHandCardId.asStateFlow()

    private val _selectedTablePileIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedTablePileIds: StateFlow<Set<String>> = _selectedTablePileIds.asStateFlow()

    private val _bannerError = MutableStateFlow<String?>(null)
    val bannerError: StateFlow<String?> = _bannerError.asStateFlow()

    fun getLocalPlayerIndex(): Int = localPlayerIndex

    fun updatePlayerName(name: String) {
        statsRepo.setPlayerName(name)
        _playerName.value = statsRepo.getPlayerName()
    }

    fun navigateTo(route: ScreenRoute) {
        if (route == ScreenRoute.MENU) {
            roomManager.detachListener()
        }
        _bannerError.value = null
        _screen.value = route
    }

    fun clearError() {
        _bannerError.value = null
    }

    fun startOfflineGame(playerCount: Int) {
        localPlayerIndex = 0
        matchRecorded = false
        val names = when (playerCount) {
            4 -> listOf(_playerName.value, "Bot Bosse", "Bot Kenta (Lag)", "Bot Conny")
            else -> listOf(_playerName.value, "Bot Bosse")
        }
        val bots = List(playerCount) { it != 0 }
        val (state, deck) = MulleEngine.startNewMatch(names, bots)
        remainingDeck = deck.toMutableList()
        _gameState.value = state
        clearSelections()
        _screen.value = ScreenRoute.GAME
        triggerBotTurnIfNeeded()
    }

    fun createOnlineRoom(playerCount: Int) {
        roomManager.createOnlineRoom(
            hostName = _playerName.value,
            playerCount = playerCount,
            onRoomCreated = { code, state, deck ->
                localPlayerIndex = 0
                matchRecorded = false
                remainingDeck = deck.toMutableList()
                _gameState.value = state
                clearSelections()
                _screen.value = ScreenRoute.GAME
                roomManager.observeRoom(code) { remoteState, remoteDeck ->
                    remainingDeck = remoteDeck.toMutableList()
                    _gameState.value = remoteState
                    checkMatchEndAndRecord(remoteState)
                    triggerBotTurnIfNeeded()
                }
            },
            onError = { _bannerError.value = it }
        )
    }

    fun joinOnlineRoom(code: String) {
        if (code.length != 4) {
            _bannerError.value = "Ange en 4-siffrig rumskod."
            return
        }
        roomManager.joinOnlineRoom(
            roomCode = code,
            playerName = _playerName.value,
            onJoined = { assignedSlot, state, deck ->
                localPlayerIndex = assignedSlot
                matchRecorded = false
                remainingDeck = deck.toMutableList()
                _gameState.value = state
                clearSelections()
                _screen.value = ScreenRoute.GAME
                roomManager.observeRoom(code) { remoteState, remoteDeck ->
                    remainingDeck = remoteDeck.toMutableList()
                    _gameState.value = remoteState
                    checkMatchEndAndRecord(remoteState)
                }
            },
            onError = { _bannerError.value = it }
        )
    }

    fun toggleHandCard(cardId: String) {
        _selectedHandCardId.value = if (_selectedHandCardId.value == cardId) null else cardId
        _bannerError.value = null
    }

    fun toggleTablePile(pileId: String) {
        val current = _selectedTablePileIds.value
        _selectedTablePileIds.value = if (pileId in current) current - pileId else current + pileId
        _bannerError.value = null
    }

    private fun clearSelections() {
        _selectedHandCardId.value = null
        _selectedTablePileIds.value = emptySet()
    }

    fun performCapture() {
        val state = _gameState.value ?: return
        val me = state.players.getOrNull(localPlayerIndex) ?: return
        val card = me.hand.find { it.id == _selectedHandCardId.value }
        if (card == null) {
            _bannerError.value = "Välj ett kort på handen först."
            return
        }
        applyPlayerAction(MoveAction.Capture(card, _selectedTablePileIds.value.toList()))
    }

    fun performBuild(targetValue: Int, lockBuild: Boolean) {
        val state = _gameState.value ?: return
        val me = state.players.getOrNull(localPlayerIndex) ?: return
        val card = me.hand.find { it.id == _selectedHandCardId.value }
        if (card == null) {
            _bannerError.value = "Välj ett kort på handen först."
            return
        }
        applyPlayerAction(MoveAction.Build(card, _selectedTablePileIds.value.toList(), targetValue, lockBuild))
    }

    fun performDiscard() {
        val state = _gameState.value ?: return
        val me = state.players.getOrNull(localPlayerIndex) ?: return
        val card = me.hand.find { it.id == _selectedHandCardId.value }
        if (card == null) {
            _bannerError.value = "Välj ett kort på handen att lägga ut."
            return
        }
        applyPlayerAction(MoveAction.Discard(card))
    }

    fun startNextRound() {
        val state = _gameState.value ?: return
        val nextDealer = (state.dealerIndex + 1) % state.playerCount
        val (newState, deck) = MulleEngine.startNewRound(state.copy(dealerIndex = nextDealer))
        remainingDeck = deck.toMutableList()
        _gameState.value = newState
        clearSelections()
        if (newState.isOnline) {
            roomManager.pushState(newState.roomCode, newState, remainingDeck)
        }
        triggerBotTurnIfNeeded()
    }

    private fun applyPlayerAction(action: MoveAction) {
        val state = _gameState.value ?: return
        val result = MulleEngine.executeMove(state, remainingDeck, localPlayerIndex, action)
        if (!result.success || result.newState == null) {
            _bannerError.value = result.error ?: "Ogiltigt drag."
            return
        }
        clearSelections()
        _bannerError.value = null
        _gameState.value = result.newState
        checkMatchEndAndRecord(result.newState)

        if (result.newState.isOnline) {
            roomManager.pushState(result.newState.roomCode, result.newState, remainingDeck)
        }
        triggerBotTurnIfNeeded()
    }

    private fun triggerBotTurnIfNeeded() {
        viewModelScope.launch {
            while (true) {
                val state = _gameState.value ?: break
                if (state.isRoundOver || state.isMatchOver) break
                if (state.isOnline && localPlayerIndex != 0) break

                val currentPlayer = state.players.getOrNull(state.currentTurnIndex) ?: break
                if (!currentPlayer.isBot) break

                delay(900)
                val latest = _gameState.value ?: break
                if (latest.isRoundOver || latest.isMatchOver) break
                val botPlayer = latest.players[latest.currentTurnIndex]
                if (!botPlayer.isBot) break

                val botAction = MulleBotAI.chooseMove(latest, botPlayer.index)
                val result = MulleEngine.executeMove(latest, remainingDeck, botPlayer.index, botAction)
                if (result.success && result.newState != null) {
                    _gameState.value = result.newState
                    checkMatchEndAndRecord(result.newState)
                    if (result.newState.isOnline) {
                        roomManager.pushState(result.newState.roomCode, result.newState, remainingDeck)
                    }
                } else {
                    break
                }
            }
        }
    }

    private fun checkMatchEndAndRecord(state: GameState) {
        if (state.isMatchOver && !matchRecorded) {
            matchRecorded = true
            val me = state.players.getOrNull(localPlayerIndex) ?: return
            val myTeam = me.teamIndex
            val myScore = state.players.first { it.teamIndex == myTeam }.totalScore
            val oppScore = state.players.first { it.teamIndex != myTeam }.totalScore
            val oppNames = state.players.filter { it.teamIndex != myTeam }.joinToString(" & ") { it.name }

            statsRepo.recordMatchResult(
                opponentText = oppNames,
                myScore = myScore,
                opponentScore = oppScore,
                won = myScore > oppScore,
                mullesInMatch = me.mulleCards.size,
                tabbarInMatch = me.tabbar,
                mode = if (state.isOnline) "Online" else "Bottar"
            )
            _stats.value = statsRepo.loadStats()
        }
    }
}

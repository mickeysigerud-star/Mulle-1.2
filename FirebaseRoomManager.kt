package se.mulle.kortspel.network

import com.google.firebase.FirebaseApp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import se.mulle.kortspel.engine.MulleEngine
import se.mulle.kortspel.model.Card
import se.mulle.kortspel.model.GameState
import kotlin.random.Random

class FirebaseRoomManager {

    private var listener: ValueEventListener? = null
    private var currentRoomCode: String? = null

    fun isFirebaseConfigured(): Boolean {
        return try {
            FirebaseApp.getApps(FirebaseApp.getInstance().applicationContext).isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    fun createOnlineRoom(
        hostName: String,
        playerCount: Int,
        onRoomCreated: (String, GameState, List<Card>) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!isFirebaseConfigured()) {
            onError("Firebase är inte inkopplat ännu (saknar google-services.json). Följ guiden i README.md för att aktivera onlinespel!")
            return
        }

        val code = Random.nextInt(1000, 9999).toString()
        val names = MutableList(playerCount) { idx -> if (idx == 0) hostName else "Väntar..." }
        val bots = MutableList(playerCount) { idx -> idx != 0 }

        val (initialState, deck) = MulleEngine.startNewMatch(
            playerNames = names,
            botFlags = bots,
            roomCode = code,
            isOnline = true
        )

        val dbRef = FirebaseDatabase.getInstance().getReference("mulle_rooms").child(code)
        val payload = mapOf(
            "state" to initialState,
            "deck" to deck
        )
        dbRef.setValue(payload)
            .addOnSuccessListener {
                onRoomCreated(code, initialState, deck)
            }
            .addOnFailureListener {
                onError("Kunde inte skapa rum: ${it.localizedMessage}")
            }
    }

    fun joinOnlineRoom(
        roomCode: String,
        playerName: String,
        onJoined: (Int, GameState, List<Card>) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!isFirebaseConfigured()) {
            onError("Firebase är inte inkopplat ännu (saknar google-services.json).")
            return
        }

        val dbRef = FirebaseDatabase.getInstance().getReference("mulle_rooms").child(roomCode)
        dbRef.get().addOnSuccessListener { snapshot ->
            if (!snapshot.exists()) {
                onError("Rum $roomCode hittades inte.")
                return@addOnSuccessListener
            }
            val state = snapshot.child("state").getValue(GameState::class.java)
            val deck = snapshot.child("deck").children.mapNotNull { it.getValue(Card::class.java) }

            if (state == null) {
                onError("Ogiltig rumdata.")
                return@addOnSuccessListener
            }

            val freeSlot = state.players.indexOfFirst { it.index > 0 && it.isBot }
            if (freeSlot == -1) {
                onError("Rummet är redan fullt!")
                return@addOnSuccessListener
            }

            val updatedPlayers = state.players.map {
                if (it.index == freeSlot) it.copy(name = playerName, isBot = false) else it
            }
            val updatedState = state.copy(
                players = updatedPlayers,
                statusMessage = "$playerName anslöt till bordet!"
            )

            dbRef.child("state").setValue(updatedState).addOnSuccessListener {
                onJoined(freeSlot, updatedState, deck)
            }
        }.addOnFailureListener {
            onError("Anslutningsfel: ${it.localizedMessage}")
        }
    }

    fun pushState(roomCode: String, state: GameState, deck: List<Card>) {
        if (!isFirebaseConfigured() || roomCode.isBlank()) return
        val dbRef = FirebaseDatabase.getInstance().getReference("mulle_rooms").child(roomCode)
        dbRef.setValue(mapOf("state" to state, "deck" to deck))
    }

    fun observeRoom(roomCode: String, onUpdate: (GameState, List<Card>) -> Unit) {
        if (!isFirebaseConfigured() || roomCode.isBlank()) return
        detachListener()
        currentRoomCode = roomCode
        val dbRef = FirebaseDatabase.getInstance().getReference("mulle_rooms").child(roomCode)
        val valueListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val state = snapshot.child("state").getValue(GameState::class.java) ?: return
                val deck = snapshot.child("deck").children.mapNotNull { it.getValue(Card::class.java) }
                onUpdate(state, deck)
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        listener = valueListener
        dbRef.addValueEventListener(valueListener)
    }

    fun detachListener() {
        val code = currentRoomCode
        val l = listener
        if (code != null && l != null && isFirebaseConfigured()) {
            FirebaseDatabase.getInstance().getReference("mulle_rooms").child(code).removeEventListener(l)
        }
        listener = null
        currentRoomCode = null
    }
}

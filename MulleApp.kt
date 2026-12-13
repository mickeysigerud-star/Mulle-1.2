package se.mulle.kortspel.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun MulleApp(vm: MulleViewModel = viewModel()) {
    val screen by vm.screen.collectAsState()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = FeltDark
    ) {
        when (screen) {
            ScreenRoute.MENU -> MainMenuScreen(vm)
            ScreenRoute.GAME -> GameBoardScreen(vm)
            ScreenRoute.STATS -> StatsScreen(vm)
            ScreenRoute.RULES -> RulesScreen(vm)
        }
    }
}

@Composable
fun MainMenuScreen(vm: MulleViewModel) {
    val playerName by vm.playerName.collectAsState()
    val stats by vm.stats.collectAsState()
    val error by vm.bannerError.collectAsState()
    var nameInput by remember(playerName) { mutableStateOf(playerName) }
    var roomCodeInput by remember { mutableStateOf("") }
    var showOnlineDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(FeltCenter, FeltDark)))
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 24.dp)) {
                Text(
                    text = "♠ ♥ MULLE ♦ ♣",
                    color = GoldAccent,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Svensk Fängelse-Kasino • Först till 100p",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = PanelDark),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it
                            vm.updatePlayerName(it)
                        },
                        label = { Text("Ditt spelarnamn", color = GoldAccent) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = GoldAccent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { vm.startOfflineGame(2) },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Spela 1 mot 1 (Bottar)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    Button(
                        onClick = { vm.startOfflineGame(4) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Lagspel 2 mot 2 (Bottar)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    OutlinedButton(
                        onClick = { showOnlineDialog = true },
                        border = BorderStroke(1.5.dp, GoldAccent),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Multiplayer Online (Rumskod)", color = GoldAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.navigateTo(ScreenRoute.STATS) },
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("🏆 Statistik (${stats.hundraklubbenCount})", color = Color.White, fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = { vm.navigateTo(ScreenRoute.RULES) },
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("📜 Regler & Poäng", color = Color.White, fontSize = 13.sp)
                }
            }
        }

        if (error != null) {
            AlertDialog(
                onDismissRequest = { vm.clearError() },
                title = { Text("Meddelande") },
                text = { Text(error ?: "") },
                confirmButton = {
                    TextButton(onClick = { vm.clearError() }) { Text("OK") }
                }
            )
        }

        if (showOnlineDialog) {
            AlertDialog(
                onDismissRequest = { showOnlineDialog = false },
                title = { Text("Online Multiplayer") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Skapa ett bord med 4-siffrig kod eller gå med i ett befintligt rum:")
                        Button(
                            onClick = {
                                showOnlineDialog = false
                                vm.createOnlineRoom(2)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Skapa 2-spelar-rum")
                        }
                        Button(
                            onClick = {
                                showOnlineDialog = false
                                vm.createOnlineRoom(4)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Skapa 4-spelar-rum (2v2)")
                        }
                        HorizontalDivider()
                        OutlinedTextField(
                            value = roomCodeInput,
                            onValueChange = { if (it.length <= 4) roomCodeInput = it.filter { c -> c.isDigit() } },
                            label = { Text("4-siffrig rumskod") },
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                showOnlineDialog = false
                                vm.joinOnlineRoom(roomCodeInput)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Gå med i rum")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showOnlineDialog = false }) { Text("Avbryt") }
                }
            )
        }
    }
}

@Composable
fun GameBoardScreen(vm: MulleViewModel) {
    val state by vm.gameState.collectAsState()
    val selectedHandId by vm.selectedHandCardId.collectAsState()
    val selectedPileIds by vm.selectedTablePileIds.collectAsState()
    val error by vm.bannerError.collectAsState()
    var showBuildDialog by remember { mutableStateOf(false) }

    val game = state ?: return
    val myIdx = vm.getLocalPlayerIndex()
    val me = game.players.getOrNull(myIdx) ?: return
    val isMyTurn = game.currentTurnIndex == myIdx && !game.isRoundOver && !game.isMatchOver

    val team0Score = game.players.firstOrNull { it.teamIndex == 0 }?.totalScore ?: 0
    val team1Score = game.players.firstOrNull { it.teamIndex == 1 }?.totalScore ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FeltDark, FeltCenter, FeltDark)))
            .border(4.dp, FeltBorder)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelDark, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Lag 1: ${team0Score}p  |  Lag 2: ${team1Score}p",
                    color = GoldAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                val roomTag = if (game.isOnline) " • Rum: ${game.roomCode}" else ""
                val boatTag = if (game.isBoatAnnounced) " • 🚢 BÅT!" else ""
                Text(
                    text = "Kort kvar i lek: ${game.drawPileCount}$roomTag$boatTag",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
            }
            TextButton(onClick = { vm.navigateTo(ScreenRoute.MENU) }) {
                Text("Meny", color = Color.White)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            game.players.filter { it.index != myIdx }.forEach { opp ->
                val active = game.currentTurnIndex == opp.index
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(
                            if (active) GoldAccent.copy(alpha = 0.25f) else PanelDark,
                            RoundedCornerShape(8.dp)
                        )
                        .border(
                            1.dp,
                            if (active) GoldAccent else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = opp.name,
                        color = if (active) GoldAccent else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Kort: ${opp.hand.size} • Mullar: ${opp.mulleCards.size} • Tabbar: ${opp.tabbar}",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 10.sp
                    )
                }
            }
        }

        Text(
            text = game.statusMessage,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                .padding(vertical = 5.dp, horizontal = 8.dp)
        )

        if (error != null) {
            Text(
                text = error ?: "",
                color = Color(0xFFFFCDD2),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFB71C1C), RoundedCornerShape(6.dp))
                    .padding(6.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (game.tablePiles.isEmpty()) {
                Text("Tomt bord", color = Color.White.copy(alpha = 0.4f), fontSize = 14.sp)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 86.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    items(game.tablePiles, key = { it.id }) { pile ->
                        val ownerName = pile.ownerIndex?.let { idx -> game.players.getOrNull(idx)?.name }
                        TablePileView(
                            pile = pile,
                            isSelected = pile.id in selectedPileIds,
                            ownerName = ownerName,
                            onClick = { if (isMyTurn) vm.toggleTablePile(pile.id) }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { vm.performCapture() },
                enabled = isMyTurn && selectedHandId != null && selectedPileIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Ta in", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { showBuildDialog = true },
                enabled = isMyTurn && selectedHandId != null && selectedPileIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0), contentColor = Color.White),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Bygg / Lås", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { vm.performDiscard() },
                enabled = isMyTurn && selectedHandId != null && selectedPileIds.isEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4E342E), contentColor = Color.White),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Lägg ut", fontWeight = FontWeight.Bold)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelDark, RoundedCornerShape(12.dp))
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isMyTurn) "DIN TUR (${me.name})" else "${me.name}",
                    color = if (isMyTurn) GoldAccent else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    text = "Mullar: ${me.mulleCards.size} (${me.mulleCards.sumOf { it.rank.baseValue }}p) • Tabbar: ${me.tabbar}",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(me.hand, key = { it.id }) { card ->
                    PlayingCardView(
                        card = card,
                        isSelected = card.id == selectedHandId,
                        onClick = { if (isMyTurn) vm.toggleHandCard(card.id) }
                    )
                }
            }
        }
    }

    if (showBuildDialog) {
        val selectedHandCard = me.hand.find { it.id == selectedHandId }
        val possibleTargets = me.hand.filter { it.id != selectedHandId }.map { it.handValue }.distinct().sorted()
        var chosenTarget by remember { mutableStateOf(possibleTargets.firstOrNull() ?: 8) }
        var lockBuild by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showBuildDialog = false },
            title = { Text("Bygg / Lås / Slå ihop") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Valt handkort: ${selectedHandCard ?: "-"}")
                    Text("Välj målvärde (måste matcha ett kort du har kvar på handen):", fontSize = 13.sp)
                    if (possibleTargets.isEmpty()) {
                        Text("Du saknar ett andra kort på handen för att få bygga.", color = Color.Red)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(possibleTargets) { valOption ->
                                FilterChip(
                                    selected = chosenTarget == valOption,
                                    onClick = { chosenTarget = valOption },
                                    label = { Text("$valOption") }
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = lockBuild, onCheckedChange = { lockBuild = it })
                        Text("Lås / paketera bygget ('Ligger $chosenTarget')", fontSize = 13.sp)
                    }
                    Text(
                        text = "Tips: För att låsa (t.ex. 14), markera både korten som bildar 14 (t.ex. 10 + din 4:a) och ett redan liggande 14-bygge eller K+A på bordet.",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = possibleTargets.isNotEmpty(),
                    onClick = {
                        showBuildDialog = false
                        vm.performBuild(chosenTarget, lockBuild)
                    }
                ) {
                    Text("Bekräfta")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBuildDialog = false }) { Text("Avbryt") }
            }
        )
    }

    if (game.isRoundOver) {
        val summary = game.lastRoundSummary
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text(
                    text = if (game.isMatchOver) "🏆 HUNDRAKLUBBEN!" else "Omgången är slut",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (game.isMatchOver) {
                        Text(game.winnerText, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
                    }
                    if (summary != null) {
                        Text("Lag 1: +${summary.team0Score}p (Totalt: ${team0Score}p)", fontWeight = FontWeight.Bold)
                        Text(summary.team0Details, fontSize = 12.sp)
                        HorizontalDivider()
                        Text("Lag 2: +${summary.team1Score}p (Totalt: ${team1Score}p)", fontWeight = FontWeight.Bold)
                        Text(summary.team1Details, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (game.isMatchOver) {
                            vm.navigateTo(ScreenRoute.MENU)
                        } else {
                            vm.startNextRound()
                        }
                    }
                ) {
                    Text(if (game.isMatchOver) "Tillbaka till menyn" else "Nästa giv")
                }
            }
        )
    }
}

@Composable
fun StatsScreen(vm: MulleViewModel) {
    val stats by vm.stats.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FeltDark)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🏆 Statistik & Hundraklubben", color = GoldAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { vm.navigateTo(ScreenRoute.MENU) }) {
                Text("Tillbaka", color = Color.White)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = PanelDark),
            border = BorderStroke(1.dp, GoldAccent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Hundraklubben (Vinster ≥ 100p): ${stats.hundraklubbenCount}", color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Spelade matcher: ${stats.gamesPlayed} (${stats.wins} V / ${stats.losses} F)", color = Color.White)
                Text("Högsta matchpoäng: ${stats.highestScore}p", color = Color.White)
                Text("Totala Mullar: ${stats.totalMulles}  •  Totala Tabbar: ${stats.totalTabbar}", color = Color.White)
            }
        }

        Text("Matchhistorik", color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp)

        if (stats.history.isEmpty()) {
            Text("Inga avslutade matcher ännu. Spela till 100 poäng!", color = Color.White.copy(alpha = 0.7f))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stats.history) { entry ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PanelDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${if (entry.won) "VINST" else "FÖRLUST"} mot ${entry.opponentText}",
                                    color = if (entry.won) Color(0xFF81C784) else Color(0xFFE57373),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text("${entry.date} • ${entry.mode}", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                            }
                            Text(
                                text = "${entry.myScore} - ${entry.opponentScore}",
                                color = GoldAccent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RulesScreen(vm: MulleViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FeltDark)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📜 Regler & Poäng i Mulle", color = GoldAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { vm.navigateTo(ScreenRoute.MENU) }) {
                Text("Tillbaka", color = Color.White)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = PanelDark),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kortvärden (Hand / Bord)", color = GoldAccent, fontWeight = FontWeight.Bold)
                Text("• Ess: 14 på handen / 1 på bordet (kan ej tas direkt som Mulle)", color = Color.White, fontSize = 13.sp)
                Text("• Spader 2 (Lillan): 15 på handen / 2 på bordet (kan ej tas direkt som Mulle)", color = Color.White, fontSize = 13.sp)
                Text("• Ruter 10 (Storan): 16 på handen / 10 på bordet (kan ej tas direkt som Mulle)", color = Color.White, fontSize = 13.sp)
                Text("• Övriga kort: Samma värde på hand och bord (Kn=11, D=12, K=13)", color = Color.White, fontSize = 13.sp)

                HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                Text("Intag, Mulle & Tabbe", color = GoldAccent, fontWeight = FontWeight.Bold)
                Text("• Intagstvång: Ligger det t.ex. en 5:a på bordet får du inte lägga ut en 5:a — du måste ta upp den.", color = Color.White, fontSize = 13.sp)
                Text("• Mulle: Tar du ett exakt likadant kort (t.ex. ♠8 med ♠8) får du kortets valör i poäng (8p).", color = Color.White, fontSize = 13.sp)
                Text("• Tabbe: Rensar du hela bordet får du 1 poäng.", color = Color.White, fontSize = 13.sp)

                HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                Text("Byggen, Ombyggnad & Låsning", color = GoldAccent, fontWeight = FontWeight.Bold)
                Text("• Nytt bygge: Består av exakt 2 kort (1 från handen + 1 från bordet).", color = Color.White, fontSize = 13.sp)
                Text("• Ombyggnad: Ett olåst 2-kortsbygge kan byggas om både uppåt och nedåt av nästa spelare.", color = Color.White, fontSize = 13.sp)
                Text("• Låsning ('Ligger'): När du kombinerar ett bygge med kort/byggen av samma målvärde låses bygget. Ingen kan bygga om det, men fler kombinationer av samma målvärde kan byggas in tills det tas upp. Obs: Ett 14-bygge får inte låsas med ett enskilt ess från handen.", color = Color.White, fontSize = 13.sp)
                Text("• Flera byggen: Du kan ha flera byggen igång samtidigt och slå ihop/låsa dem.", color = Color.White, fontSize = 13.sp)

                HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                Text("Poängräkning (Först till 100p)", color = GoldAccent, fontWeight = FontWeight.Bold)
                Text("• Varje Spader: 1p  |  Varje Ess: 1p", color = Color.White, fontSize = 13.sp)
                Text("• Spader 2 (Lillan): 2p totalt  |  Ruter 10 (Storan): 2p", color = Color.White, fontSize = 13.sp)
                Text("• Tabbe: 1p  |  Mulle: Kortets valör (2–13p)", color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

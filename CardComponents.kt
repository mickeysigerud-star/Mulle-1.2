package se.mulle.kortspel.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.mulle.kortspel.model.Card
import se.mulle.kortspel.model.TablePile

@Composable
fun PlayingCardView(
    card: Card,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val textColor = if (card.suit.isRed) CardRed else CardBlack
    val borderColor = if (isSelected) GoldAccent else Color(0xFFBDBDBD)
    val borderWidth = if (isSelected) 3.dp else 1.dp
    val width = if (compact) 56.dp else 66.dp
    val height = if (compact) 82.dp else 98.dp

    Surface(
        modifier = modifier
            .width(width)
            .height(height)
            .offset(y = if (isSelected) (-8).dp else 0.dp)
            .shadow(if (isSelected) 8.dp else 3.dp, RoundedCornerShape(8.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(8.dp),
        color = CreamCard,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.rank.label,
                    color = textColor,
                    fontSize = if (compact) 13.sp else 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = card.suit.symbol,
                    color = textColor,
                    fontSize = if (compact) 12.sp else 14.sp
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = card.suit.symbol,
                    color = textColor,
                    fontSize = if (compact) 22.sp else 28.sp
                )
            }

            if (card.isSpecialHandCard && !compact) {
                Text(
                    text = "Hand:${card.handValue}",
                    color = GoldAccent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color(0xFF212121), RoundedCornerShape(3.dp))
                        .padding(horizontal = 3.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@Composable
fun TablePileView(
    pile: TablePile,
    isSelected: Boolean,
    ownerName: String?,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(4.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            val visibleCards = pile.cards.takeLast(4)
            visibleCards.forEachIndexed { idx, card ->
                PlayingCardView(
                    card = card,
                    isSelected = isSelected && idx == visibleCards.lastIndex,
                    onClick = onClick,
                    compact = true,
                    modifier = Modifier.padding(start = (idx * 8).dp, top = (idx * 3).dp)
                )
            }
        }

        if (pile.buildValue != null) {
            val badgeBg = if (pile.isLocked) Color(0xFFB71C1C) else GoldAccent
            val badgeText = if (pile.isLocked) "LIGGER ${pile.buildValue} (${pile.cards.size} kort)" else "BYGGE ${pile.buildValue}"
            Text(
                text = badgeText,
                color = if (pile.isLocked) Color.White else Color.Black,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .background(badgeBg, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            if (ownerName != null) {
                Text(
                    text = ownerName,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 9.sp
                )
            }
        }
    }
}

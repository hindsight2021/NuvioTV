@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.retrotv.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroPpvConfig
import kotlinx.coroutines.delay

/**
 * Authentic 1995 Fundy Cable Box Pay-Per-View Order & 18+ Adult Content Disclaimer overlay.
 *
 * Floats over the scrambled channel preview until the user confirms the parody PPV order
 * for the current RetroTV session (zero real charge).
 */
@Composable
fun RetroFakePpvGateOverlay(
    channel: RetroChannel,
    ppv: RetroPpvConfig,
    onOrderAndDescramble: () -> Unit,
    onCancelNextChannel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backdropColor = Color(0xCC04091B)
    val cardBackground = Color(0xF2081331)
    val gold = Color(0xFFFFD54F)
    val phosphorGreen = Color(0xFF39FF14)
    val crimson = Color(0xFFD50000)
    val dimText = Color(0xFFC5D4F0)

    val primaryFocusRequester = remember { FocusRequester() }
    var orderFocused by remember { mutableStateOf(true) }
    var cancelFocused by remember { mutableStateOf(false) }

    LaunchedEffect(channel.id) {
        delay(80L)
        runCatching { primaryFocusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropColor),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(650.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(cardBackground)
                .border(2.5.dp, gold, RoundedCornerShape(6.dp))
        ) {
            // Classic 1995 Fundy Cable gold top header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(gold)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FUNDY CABLE DIGITAL PPV • CH ${channel.formattedNumber} (${channel.callSign})",
                    color = Color.Black,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
                Box(
                    modifier = Modifier
                        .background(crimson, RoundedCornerShape(3.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = ppv.ratingLabel,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = ppv.eventTitle.uppercase(),
                    color = phosphorGreen,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Parody 1995 cable billing box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0E214F), RoundedCornerShape(4.dp))
                        .border(1.5.dp, gold.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${ppv.priceLabel}  •  PARODY 1995 CABLE BILL (\$0.00 REAL CHARGE)",
                        color = gold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "IMPULSE PAY-PER-VIEW • ACCT #95-FREDERICTON-NB • NO REAL BILLING",
                        color = dimText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Adult content disclaimer
                Text(
                    text = ppv.disclaimerLine,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Session unlock only — resets when you exit RetroTV. Press UP/DOWN anytime to flip channels.",
                    color = dimText.copy(alpha = 0.85f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(18.dp))

                // D-pad focusable Order / Cancel buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Card(
                        onClick = onOrderAndDescramble,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(primaryFocusRequester)
                            .onFocusChanged { orderFocused = it.isFocused },
                        shape = CardDefaults.shape(RoundedCornerShape(4.dp)),
                        colors = CardDefaults.colors(
                            containerColor = Color(0xFF103018),
                            focusedContainerColor = Color(0xFF1B5E20)
                        ),
                        border = CardDefaults.border(
                            border = Border(
                                border = BorderStroke(1.5.dp, phosphorGreen.copy(alpha = 0.75f)),
                                shape = RoundedCornerShape(4.dp)
                            ),
                            focusedBorder = Border(
                                border = BorderStroke(2.5.dp, gold),
                                shape = RoundedCornerShape(4.dp)
                            )
                        )
                    ) {
                        Text(
                            text = "ORDER NOW & DESCRAMBLE",
                            color = if (orderFocused) Color.White else phosphorGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 13.dp, horizontal = 8.dp)
                        )
                    }

                    Card(
                        onClick = onCancelNextChannel,
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { cancelFocused = it.isFocused },
                        shape = CardDefaults.shape(RoundedCornerShape(4.dp)),
                        colors = CardDefaults.colors(
                            containerColor = Color(0xFF1A2238),
                            focusedContainerColor = Color(0xFF334155)
                        ),
                        border = CardDefaults.border(
                            border = Border(
                                border = BorderStroke(1.5.dp, dimText.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(4.dp)
                            ),
                            focusedBorder = Border(
                                border = BorderStroke(2.5.dp, gold),
                                shape = RoundedCornerShape(4.dp)
                            )
                        )
                    ) {
                        Text(
                            text = "CANCEL / NEXT CH",
                            color = if (cancelFocused) Color.White else dimText,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 13.dp, horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

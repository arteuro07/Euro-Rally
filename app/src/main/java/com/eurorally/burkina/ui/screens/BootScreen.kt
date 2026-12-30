package com.eurorally.burkina.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.eurorally.burkina.R
import com.eurorally.burkina.ui.AppUiState
import com.eurorally.burkina.ui.theme.BarlowCondensed
import com.eurorally.burkina.ui.theme.RallyColors

@Composable
fun BootScreen(
    state: AppUiState,
    onEnterGarage: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_sahel_hero) else null
    val ready = state.bootProgress >= 100

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RallyColors.Void)
    ) {
        // Atmospheric Sahel Rally sunset hero artwork
        AsyncImage(
            model = R.drawable.img_sahel_hero,
            contentDescription = "Scène Sahel Rally Burkina",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Moody gradient scrim for legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xE80B0E14),
                            Color(0xB80B0E14),
                            Color(0x500B0E14)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 430.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xD8101622))
                    .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(18.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "EURO RALLY",
                        fontFamily = BarlowCondensed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = 2.sp,
                        color = RallyColors.TextMain
                    )
                    Text(
                        text = "PRO",
                        fontFamily = BarlowCondensed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = 2.sp,
                        color = RallyColors.Gold
                    )
                }

                // Burkina flag stripe accent
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(22.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(RallyColors.FlagGreen))
                    Box(Modifier.size(22.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(RallyColors.FlagGold))
                    Box(Modifier.size(22.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(RallyColors.FlagRed))
                }

                Text(
                    text = "${stringResource(R.string.boot_title_line1)}\n${stringResource(R.string.boot_title_line2)}",
                    fontFamily = BarlowCondensed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 42.sp,
                    lineHeight = 38.sp,
                    color = RallyColors.TextMain
                )

                Text(
                    text = state.bootLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = RallyColors.TextMuted
                )

                LinearProgressIndicator(
                    progress = { state.bootProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = RallyColors.Gold,
                    trackColor = Color(0x28FFFFFF)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SAHEL · BURKINA FASO",
                        style = MaterialTheme.typography.labelSmall,
                        color = RallyColors.TextMuted
                    )
                    Text(
                        text = "${state.bootProgress}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = RallyColors.Gold
                    )
                }

                Button(
                    onClick = onEnterGarage,
                    enabled = ready,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RallyColors.Gold,
                        contentColor = Color(0xFF15130B),
                        disabledContainerColor = Color(0x55E8B94E),
                        disabledContentColor = Color(0xAAFFFFFF)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("boot_enter_button")
                ) {
                    Text(
                        text = if (ready) stringResource(R.string.boot_enter_garage) else stringResource(R.string.boot_preparing),
                        fontFamily = BarlowCondensed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
        }
    }
}

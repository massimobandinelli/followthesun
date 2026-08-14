package app.followthesun.permission

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.followthesun.ui.theme.Archivo
import app.followthesun.ui.theme.FtsColors

/**
 * Screen 1 of the spec — blocking launch screen. States what the three
 * permissions are for, then requests them on a tap. No skip path; the caller
 * (AppRoot) only shows this until camera permission is granted and a real
 * location fix arrives — closing the system dialog alone doesn't clear it.
 */
@Composable
fun PermissionGateScreen(
    isDenied: Boolean,
    onAllowAndContinue: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxSize()
            .background(FtsColors.Ink)
            .padding(horizontal = 22.dp)
    ) {
        Text(
            text = "FOLLOW\nTHE SUN",
            color = FtsColors.Ground,
            fontFamily = Archivo,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 40.sp,
            lineHeight = 40.8.sp,
            letterSpacing = (-0.8).sp,
            modifier = Modifier.padding(top = 56.dp)
        )
        Box(
            Modifier
                .padding(top = 18.dp)
                .fillMaxWidth()
                .height(2.dp)
                .background(FtsColors.Accent)
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 26.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Text(
                text = "To draw the sun where it will actually be, the app needs to know " +
                    "where you are and which way you are pointing.",
                color = FtsColors.Ground.copy(alpha = 0.8f),
                fontFamily = Archivo,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                lineHeight = 22.5.sp
            )

            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                PermissionRow("A", "CAMERA", "The live view the sun path is drawn over.")
                PermissionRow("B", "LOCATION", "Where you are decides where the sun rises, passes and sets.")
                PermissionRow("C", "MOTION & COMPASS", "Which way the phone points, so the path lines up with the view.")
            }

            Text(
                text = "No account, no tracking, no photo is stored unless you share it yourself. " +
                    "Play Services may use the network to speed up your GPS fix.",
                color = FtsColors.Ground.copy(alpha = 0.45f),
                fontFamily = Archivo,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
                lineHeight = 16.5.sp
            )

            if (isDenied) {
                DeniedBlock()
            }
        }

        Box(Modifier.padding(bottom = 26.dp)) {
            if (isDenied) {
                // Once Android has silently auto-denied a permission (which happens
                // after a couple of refusals), re-requesting shows no dialog at all —
                // Settings is the only path back, so it's the only button left here.
                PrimaryButton(
                    text = "OPEN SETTINGS",
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                PrimaryButton(
                    text = "ALLOW AND CONTINUE",
                    onClick = onAllowAndContinue,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(mark: String, title: String, note: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier
                .size(34.dp)
                .border(2.dp, FtsColors.Accent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = mark,
                color = FtsColors.Accent,
                fontFamily = Archivo,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
        }
        Column {
            Text(
                text = title,
                color = FtsColors.Ground,
                fontFamily = Archivo,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                letterSpacing = 1.04.sp
            )
            Text(
                text = note,
                color = FtsColors.Ground.copy(alpha = 0.65f),
                fontFamily = Archivo,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 17.4.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun DeniedBlock() {
    Column(
        Modifier
            .background(FtsColors.Accent.copy(alpha = 0.14f))
            .drawBehind {
                drawRect(color = FtsColors.Accent, size = Size(4.dp.toPx(), size.height))
            }
            .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Text(
            text = "PERMISSION DENIED",
            color = FtsColors.Accent,
            fontFamily = Archivo,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp,
            letterSpacing = 0.96.sp
        )
        Text(
            text = "Without location the app cannot know where the sun is. Turn it on in " +
                "Settings › Apps › Follow the Sun › Permissions, then come back.",
            color = FtsColors.Ground.copy(alpha = 0.75f),
            fontFamily = Archivo,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.8.sp,
            modifier = Modifier.padding(top = 5.dp)
        )
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(FtsColors.Accent)
            .clickable(onClick = onClick)
            .padding(18.dp)
    ) {
        Text(
            text = text,
            color = FtsColors.Ground,
            fontFamily = Archivo,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            letterSpacing = 1.3.sp
        )
    }
}

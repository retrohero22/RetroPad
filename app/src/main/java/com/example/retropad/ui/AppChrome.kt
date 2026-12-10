package com.example.retropad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retropad.R
import com.example.retropad.ui.theme.ButtonLabel
import com.example.retropad.ui.theme.Coral
import com.example.retropad.ui.theme.Ink
import com.example.retropad.ui.theme.Page
import com.example.retropad.ui.theme.PageDeep
import com.example.retropad.ui.theme.PageMid
import com.example.retropad.ui.theme.Sage
import com.example.retropad.ui.theme.Tile
import com.example.retropad.ui.theme.TileBorder

private val TileShape = RoundedCornerShape(22.dp)

@Composable
fun AppScaffold(
    title: String,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Page,
                    0.55f to PageMid,
                    1f to PageDeep,
                ),
            ),
    ) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = title,
                showBack = showBack,
                onBack = onBack,
                onOpenSettings = onOpenSettings,
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                content = content,
            )
        }
    }
}

@Composable
fun Modifier.screenBottomInset(): Modifier {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return padding(bottom = 24.dp + nav)
}

@Composable
fun GlassTile(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val click = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .clip(TileShape)
            .background(Tile)
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.45f),
                    0.7f to Color.Transparent,
                ),
            )
            .border(1.dp, TileBorder, TileShape)
            .then(click)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
}

@Composable
fun GlassButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Coral)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = ButtonLabel, fontSize = 16.sp)
    }
}

@Composable
fun glassSliderColors() = SliderDefaults.colors(
    thumbColor = Coral,
    activeTrackColor = Coral,
    inactiveTrackColor = Ink.copy(alpha = 0.16f),
)

@Composable
fun glassSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = ButtonLabel,
    checkedTrackColor = Coral,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Sage,
    uncheckedTrackColor = Ink.copy(alpha = 0.14f),
    uncheckedBorderColor = Color.Transparent,
)

@Composable
private fun AppHeader(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    onOpenSettings: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            HeaderButton(
                icon = R.drawable.ic_arrow_back,
                description = stringResource(R.string.back),
                onClick = onBack,
            )
            Box(Modifier.size(12.dp))
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = Ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
        )
        if (onOpenSettings != null) {
            HeaderButton(
                icon = R.drawable.ic_settings,
                description = stringResource(R.string.settings),
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun HeaderButton(icon: Int, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(PageDeep)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = Ink,
            modifier = Modifier.size(20.dp),
        )
    }
}

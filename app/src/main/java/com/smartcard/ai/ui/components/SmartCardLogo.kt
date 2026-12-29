package com.smartcard.ai.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.smartcard.ai.R

@Composable
fun SmartCardLogo(modifier: Modifier = Modifier) {
    // Follow the active in-app palette even when it differs from the device theme.
    val logo = if (MaterialTheme.colorScheme.background.luminance() < 0.5f)
        R.drawable.smartcard_reversed else R.drawable.smartcard_colour
    Image(
        painter = painterResource(logo),
        contentDescription = stringResource(R.string.app_name),
        modifier = modifier.aspectRatio(1104f / 256f)
    )
}

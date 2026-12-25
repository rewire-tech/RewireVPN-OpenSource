package com.tahmidx.vpn.ui.branding

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.tahmidx.vpn.R
import com.tahmidx.vpn.ui.theme.BrandPalette

/**
 * Home header mark: the official RewireVPN symbol on its Carbon Black field.
 *
 * The mark always keeps the Carbon Black field, including in the light theme,
 * because the Porcelain White Return Stop would otherwise disappear on a light
 * surface. That is the supplied platform composition, not a recolour.
 */
@Composable
fun BrandLogo(
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Surface(
        shape = CircleShape,
        color = BrandPalette.CarbonBlack,
        modifier = modifier.size(size),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(size * 0.06f),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_home_brand),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

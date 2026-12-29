package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.data.catalog.FinancialProvider
import com.example.data.catalog.FinancialProviderCatalog
import com.example.data.local.AccountType
import com.example.ui.theme.*

/**
 * Tactile 3D milky-white porcelain squircle badge displaying:
 * - Pakistan Bank / Mobile Wallet brand monogram emblem
 * - Auto-fetched HTTPS logo for International Banks (with offline 3D monogram fallback)
 * - Raised 3D icon orb for Cash, People, Savings, Credit Card, and other account types
 */
@Composable
fun AccountProviderBadge(
    accountType: String,
    name: String,
    providerCode: String = "",
    logoUrl: String = "",
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val provider = providerCode.takeIf { it.isNotBlank() }?.let { FinancialProviderCatalog.findByCode(it) }
    val safeUrl = logoUrl.takeIf { FinancialProviderCatalog.isSafeHttpsLogoUrl(it) }

    when {
        provider != null -> {
            ProviderEmblemBadge(provider = provider, size = size, modifier = modifier)
        }
        accountType == AccountType.INTERNATIONAL_BANK && safeUrl != null -> {
            val shape = RoundedCornerShape(size * 0.30f)
            Box(
                modifier = modifier
                    .size(size)
                    .shadow(7.dp, shape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF1F4FA))))
                    .border(1.2.dp, Color.White, shape)
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = safeUrl,
                    contentDescription = "$name logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)),
                    loading = {
                        MonogramFallback(
                            text = FinancialProviderCatalog.initialsForName(name),
                            tint = GlassPurpleCore,
                            size = size
                        )
                    },
                    error = {
                        MonogramFallback(
                            text = FinancialProviderCatalog.initialsForName(name),
                            tint = OrbBlueCore,
                            size = size
                        )
                    }
                )
            }
        }
        accountType == AccountType.INTERNATIONAL_BANK -> {
            MonogramSquircleBadge(
                initials = FinancialProviderCatalog.initialsForName(name),
                accentColor = OrbBlueCore,
                size = size,
                modifier = modifier
            )
        }
        else -> {
            val (orbLight, orbCore, orbDeep) = when (accountType) {
                AccountType.CASH -> Triple(OrbPurpleLight, OrbPurpleCore, OrbPurpleDeep)
                AccountType.BANK -> Triple(OrbBlueLight, OrbBlueCore, OrbBlueDeep)
                AccountType.MOBILE_WALLET -> Triple(OrbGreenLight, IncomeGreen, OrbGreenDeep)
                AccountType.CREDIT_CARD -> Triple(OrbOrangeLight, OrbOrangeCore, OrbOrangeDeep)
                AccountType.PERSONAL_LENDING -> Triple(OrbPurpleLight, GlassPurpleDeep, OrbPurpleDeep)
                else -> Triple(OrbPearlLight, OrbBlueCore, OrbBlueDeep)
            }
            LiquidOrbIcon(
                icon = CategoryIcons.accountIcon(accountType),
                lightColor = orbLight,
                coreColor = orbCore,
                deepColor = orbDeep,
                size = size,
                iconSize = size * 0.48f,
                isCircle = false,
                contentDescription = accountType,
                modifier = modifier
            )
        }
    }
}

@Composable
fun ProviderEmblemBadge(
    provider: FinancialProvider,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val accent = runCatching {
        Color(android.graphics.Color.parseColor(provider.brandColorHex))
    }.getOrDefault(GlassPurpleCore)
    val logoResId = provider.logoResId
    if (logoResId != null) {
        val shape = RoundedCornerShape(size * 0.30f)
        Box(
            modifier = modifier
                .size(size)
                .shadow(7.dp, shape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
                .clip(shape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.White, Color(0xFFFAFBFD), Color(0xFFEEF2F7))
                    )
                )
                .border(1.2.dp, accent.copy(alpha = 0.28f), shape)
                .padding((size * 0.14f).coerceAtLeast(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = logoResId),
                contentDescription = "${provider.name} logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(size * 0.14f))
            )
        }
    } else {
        MonogramSquircleBadge(
            initials = provider.badgeText,
            accentColor = accent,
            size = size,
            modifier = modifier
        )
    }
}

@Composable
private fun MonogramSquircleBadge(
    initials: String,
    accentColor: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.30f)
    Box(
        modifier = modifier
            .size(size)
            .shadow(7.dp, shape, ambientColor = ShadowAmbient, spotColor = ShadowKey)
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFF6F8FC), Color(0xFFE9EEF5))
                )
            )
            .border(1.3.dp, accentColor.copy(alpha = 0.42f), shape),
        contentAlignment = Alignment.Center
    ) {
        MonogramFallback(text = initials, tint = accentColor, size = size)
    }
}

@Composable
private fun MonogramFallback(
    text: String,
    tint: Color,
    size: Dp
) {
    val fontSize = when {
        text.length >= 4 -> (size.value * 0.23f).sp
        text.length == 3 -> (size.value * 0.27f).sp
        else -> (size.value * 0.33f).sp
    }
    Text(
        text = text,
        color = tint,
        fontSize = fontSize,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        style = androidx.compose.ui.text.TextStyle(shadow = raisedTextShadow(2.2f))
    )
}

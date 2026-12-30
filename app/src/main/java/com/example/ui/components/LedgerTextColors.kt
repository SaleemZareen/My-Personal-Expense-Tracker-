package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.data.catalog.FinancialProviderCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.CategoryEntity
import com.example.ui.theme.InkSecondary
import java.util.Locale
import kotlin.math.abs

/**
 * Assigns crisp, high-contrast text colors to accounts and categories in ledger entries
 * so users can immediately distinguish every account and category involved in a transaction
 * (for example, "ABL" in dark green and "Cash" in blue on a transfer row).
 */
object LedgerTextColors {
    private val distinctAccountPalette = listOf(
        Color(0xFF1B5E20), // Dark Green
        Color(0xFF1565C0), // Rich Blue
        Color(0xFF6A1B9A), // Deep Purple
        Color(0xFFB71C1C), // Crimson Red
        Color(0xFF00695C), // Deep Teal
        Color(0xFFBF360C), // Burnt Orange
        Color(0xFF283593), // Indigo
        Color(0xFF880E4F), // Burgundy / Magenta-Dark
        Color(0xFF4E342E), // Rich Brown
        Color(0xFF006064)  // Dark Cyan
    )

    private val cashBlue = Color(0xFF1565C0)
    private val ablDarkGreen = Color(0xFF1B5E20)

    fun accountColor(account: AccountEntity?, fallbackName: String = ""): Color {
        val normalizedName = (account?.name?.ifBlank { fallbackName } ?: fallbackName)
            .trim()
            .lowercase(Locale.US)
        val providerCode = account?.providerCode.orEmpty()

        // Ensure Cash is clearly Blue and ABL is clearly Dark Green as requested.
        if (account?.type == AccountType.CASH || normalizedName == "cash") {
            return cashBlue
        }
        if (providerCode == "PK_ABL" || normalizedName == "abl" || normalizedName.startsWith("abl ") || normalizedName.contains("allied bank")) {
            return ablDarkGreen
        }

        if (providerCode.isNotBlank()) {
            val provider = FinancialProviderCatalog.findByCode(providerCode)
            if (provider != null) {
                val parsed = runCatching { Color(android.graphics.Color.parseColor(provider.brandColorHex)) }.getOrNull()
                if (parsed != null) return ensureReadableOnLight(parsed)
            }
        }

        val key = normalizedName.ifBlank { account?.id?.toString().orEmpty() }
        if (key.isEmpty()) return distinctAccountPalette.first()
        val idx = (key.hashCode() and 0x7FFFFFFF) % distinctAccountPalette.size
        return distinctAccountPalette[idx]
    }

    /**
     * Guarantees two accounts shown side-by-side in a transfer entry (A → B)
     * never share the same or nearly-identical hue.
     */
    fun transferAccountColors(
        fromAccount: AccountEntity?,
        fromName: String,
        toAccount: AccountEntity?,
        toName: String
    ): Pair<Color, Color> {
        val fromColor = accountColor(fromAccount, fromName)
        var toColor = accountColor(toAccount, toName)
        if (areColorsTooClose(fromColor, toColor)) {
            toColor = distinctAccountPalette.firstOrNull { !areColorsTooClose(fromColor, it) }
                ?: Color(0xFF1565C0)
        }
        return fromColor to toColor
    }

    fun categoryColor(category: CategoryEntity?, fallback: Color = InkSecondary): Color {
        val hex = category?.colorHex?.takeIf { it.isNotBlank() } ?: return ensureReadableOnLight(fallback)
        val parsed = CategoryIcons.colorFromHex(hex, fallback)
        return ensureReadableOnLight(parsed)
    }

    private fun ensureReadableOnLight(color: Color): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        // Darken overly bright colors so text remains crisp on milky-white cards.
        if (hsv[2] > 0.62f) {
            hsv[2] = 0.56f
        }
        if (hsv[1] > 0.2f && hsv[1] < 0.55f) {
            hsv[1] = 0.62f
        }
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun areColorsTooClose(a: Color, b: Color): Boolean {
        val hsvA = FloatArray(3)
        val hsvB = FloatArray(3)
        android.graphics.Color.colorToHSV(a.toArgb(), hsvA)
        android.graphics.Color.colorToHSV(b.toArgb(), hsvB)
        val rawDiff = abs(hsvA[0] - hsvB[0])
        val hueDiff = minOf(rawDiff, 360f - rawDiff)
        return hueDiff < 38f && abs(hsvA[2] - hsvB[2]) < 0.25f
    }
}

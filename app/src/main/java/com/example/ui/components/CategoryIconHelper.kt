package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.local.AccountType

object CategoryIcons {
    val options: List<Pair<String, ImageVector>> = listOf(
        "payments" to Icons.Rounded.Payments,
        "work" to Icons.Rounded.Work,
        "store" to Icons.Rounded.Store,
        "trending_up" to Icons.Rounded.TrendingUp,
        "add_card" to Icons.Rounded.AddCard,
        "shopping_basket" to Icons.Rounded.ShoppingBasket,
        "restaurant" to Icons.Rounded.Restaurant,
        "bolt" to Icons.Rounded.Bolt,
        "home" to Icons.Rounded.Home,
        "directions_car" to Icons.Rounded.DirectionsCar,
        "local_hospital" to Icons.Rounded.LocalHospital,
        "school" to Icons.Rounded.School,
        "shopping_bag" to Icons.Rounded.ShoppingBag,
        "volunteer_activism" to Icons.Rounded.VolunteerActivism,
        "subscriptions" to Icons.Rounded.Subscriptions,
        "flight" to Icons.Rounded.Flight,
        "receipt_long" to Icons.Rounded.ReceiptLong,
        "savings" to Icons.Rounded.Diamond,
        "category" to Icons.Rounded.Category,
        "phone_android" to Icons.Rounded.PhoneAndroid
    )

    fun iconFor(key: String): ImageVector =
        options.firstOrNull { it.first == key }?.second ?: Icons.Rounded.Category

    fun colorFromHex(hex: String, fallback: Color = Color(0xFF5E569E)): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }

    val colorPalette = listOf(
        "#5E569E", "#4F5D8C", "#1E7850", "#2C7A7B", "#B43A44",
        "#8A6A3A", "#39446B", "#525668", "#8F2A33", "#6B6380",
        "#486581", "#64748B"
    )

    fun accountIcon(type: String): ImageVector = when (type) {
        AccountType.CASH -> Icons.Rounded.Wallet
        AccountType.BANK -> Icons.Rounded.AccountBalance
        AccountType.MOBILE_WALLET -> Icons.Rounded.PhoneAndroid
        AccountType.SAVINGS -> Icons.Rounded.Diamond
        AccountType.CREDIT_CARD -> Icons.Rounded.CreditCard
        AccountType.PERSONAL_LENDING -> Icons.Rounded.Handshake
        else -> Icons.Rounded.AccountBalanceWallet
    }
}

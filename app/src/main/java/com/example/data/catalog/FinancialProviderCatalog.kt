package com.example.data.catalog

import java.util.Locale

data class FinancialProvider(
    val code: String,
    val name: String,
    val shortName: String,
    val badgeText: String,
    val brandColorHex: String,
    val domain: String,
    val isWallet: Boolean = false
)

/**
 * Complete directory of Pakistani banks and mobile wallets with distinctive brand colors,
 * short emblems/monograms, and official domains.
 */
object FinancialProviderCatalog {

    val pakistanBanks: List<FinancialProvider> = listOf(
        FinancialProvider("PK_HBL", "Habib Bank Limited (HBL)", "HBL", "HBL", "#008751", "hbl.com"),
        FinancialProvider("PK_MEEZAN", "Meezan Bank", "Meezan", "MZ", "#5B2C82", "meezanbank.com"),
        FinancialProvider("PK_UBL", "United Bank Limited (UBL)", "UBL", "UBL", "#005AA7", "ubldigital.com"),
        FinancialProvider("PK_MCB", "MCB Bank Limited", "MCB", "MCB", "#006A4E", "mcb.com.pk"),
        FinancialProvider("PK_ABL", "Allied Bank Limited (ABL)", "Allied", "ABL", "#003B71", "abl.com"),
        FinancialProvider("PK_ALFALAH", "Bank Alfalah", "Alfalah", "BAFL", "#C8102E", "bankalfalah.com"),
        FinancialProvider("PK_NBP", "National Bank of Pakistan (NBP)", "NBP", "NBP", "#0B6E4F", "nbp.com.pk"),
        FinancialProvider("PK_BOP", "The Bank of Punjab (BOP)", "BOP", "BOP", "#E65100", "bop.com.pk"),
        FinancialProvider("PK_SCB", "Standard Chartered Pakistan", "SCB", "SC", "#0072AA", "sc.com"),
        FinancialProvider("PK_ASKARI", "Askari Bank", "Askari", "AKBL", "#1565C0", "askaribank.com"),
        FinancialProvider("PK_FAISAL", "Faysal Bank", "Faysal", "FBL", "#1B5E20", "faysalbank.com"),
        FinancialProvider("PK_HABIBMETRO", "HabibMetro Bank", "HabibMetro", "HM", "#004B87", "habibmetro.com"),
        FinancialProvider("PK_JS", "JS Bank", "JS Bank", "JS", "#0D47A1", "jsbl.com"),
        FinancialProvider("PK_SONERI", "Soneri Bank", "Soneri", "SNB", "#B8860B", "soneribank.com"),
        FinancialProvider("PK_BANKISLAMI", "BankIslami Pakistan", "BankIslami", "BIPL", "#00695C", "bankislami.com.pk"),
        FinancialProvider("PK_DIB", "Dubai Islamic Bank Pakistan", "DIB", "DIB", "#007A3D", "dibpak.com"),
        FinancialProvider("PK_MCB_ISLAMIC", "MCB Islamic Bank", "MCB Islamic", "MIB", "#2E7D32", "mcbislamicbank.com"),
        FinancialProvider("PK_SILK", "Silkbank Limited", "Silkbank", "SB", "#8E24AA", "silkbank.com.pk"),
        FinancialProvider("PK_MAKRAMAH", "Bank Makramah (Summit Bank)", "Makramah", "BML", "#AD1457", "bankmakramah.com"),
        FinancialProvider("PK_SINDH", "Sindh Bank", "Sindh Bank", "SBL", "#00838F", "sindhbank.com.pk"),
        FinancialProvider("PK_ALBARAKA", "Al Baraka Bank Pakistan", "Al Baraka", "ABPL", "#EF6C00", "albaraka.com.pk"),
        FinancialProvider("PK_SAMBA", "Samba Bank Pakistan", "Samba", "Samba", "#6A1B9A", "samba.com.pk"),
        FinancialProvider("PK_BOK", "Bank of Khyber (BOK)", "BOK", "BOK", "#283593", "bok.com.pk"),
        FinancialProvider("PK_FWBL", "First Women Bank Limited", "FWBL", "FWBL", "#C2185B", "fwbl.com.pk"),
        FinancialProvider("PK_ZTBL", "Zarai Taraqiati Bank (ZTBL)", "ZTBL", "ZTBL", "#33691E", "ztbl.com.pk"),
        FinancialProvider("PK_MASHREQ", "Mashreq Bank Pakistan", "Mashreq", "MSQ", "#D84315", "mashreqbank.com"),
        FinancialProvider("PK_CITI", "Citibank Pakistan", "Citibank", "CITI", "#1976D2", "citibank.com.pk"),
        FinancialProvider("PK_ICBC", "ICBC Pakistan", "ICBC", "ICBC", "#B71C1C", "icbc.com.cn"),
        FinancialProvider("PK_BAML", "Bank of China Pakistan", "BOC", "BOC", "#C62828", "bankofchina.com"),
        FinancialProvider("PK_SME", "SME Bank Limited", "SME Bank", "SME", "#455A64", "smebank.org")
    )

    val pakistanWallets: List<FinancialProvider> = listOf(
        FinancialProvider("PK_W_JAZZCASH", "JazzCash", "JazzCash", "JC", "#D32F2F", "jazzcash.com.pk", isWallet = true),
        FinancialProvider("PK_W_EASYPAISA", "Easypaisa", "Easypaisa", "EP", "#00A651", "easypaisa.com.pk", isWallet = true),
        FinancialProvider("PK_W_SADAPAY", "SadaPay", "SadaPay", "SP", "#00B8A9", "sadapay.pk", isWallet = true),
        FinancialProvider("PK_W_NAYAPAY", "NayaPay", "NayaPay", "NP", "#FF6B35", "nayapay.com", isWallet = true),
        FinancialProvider("PK_W_ZINDIGI", "Zindigi by JS Bank", "Zindigi", "ZN", "#6C3BFF", "zindigi.pk", isWallet = true),
        FinancialProvider("PK_W_UPAISA", "UPaisa", "UPaisa", "UP", "#F57C00", "upaisa.com", isWallet = true),
        FinancialProvider("PK_W_KONNECT", "Konnect by HBL", "Konnect", "KH", "#008751", "hbl.com", isWallet = true),
        FinancialProvider("PK_W_HBLPAY", "HBL Pay", "HBL Pay", "HP", "#006B3E", "hbl.com", isWallet = true),
        FinancialProvider("PK_W_OMNI", "UBL Omni", "Omni", "OM", "#005AA7", "ubldigital.com", isWallet = true),
        FinancialProvider("PK_W_ALFA", "Alfa by Bank Alfalah", "Alfa", "ALF", "#C8102E", "bankalfalah.com", isWallet = true),
        FinancialProvider("PK_W_KEENU", "Keenu Wallet", "Keenu", "KN", "#3F51B5", "keenu.pk", isWallet = true),
        FinancialProvider("PK_W_PAYMAX", "PayMax", "PayMax", "PM", "#0277BD", "paymax.pk", isWallet = true),
        FinancialProvider("PK_W_SIMSIM", "Finja / SimSim", "Finja", "FJ", "#43A047", "finja.pk", isWallet = true),
        FinancialProvider("PK_W_RAAST", "Raast Digital ID", "Raast", "RS", "#1E88E5", "sbp.org.pk", isWallet = true),
        FinancialProvider("PK_W_TMB", "Easypaisa / Telenor Microfinance", "Telenor MF", "TM", "#0097A7", "telenorbank.pk", isWallet = true),
        FinancialProvider("PK_W_FIRSTPAY", "FirstPay", "FirstPay", "FP", "#5D4037", "firstmicrofinancebank.com", isWallet = true)
    )

    private val allByCode: Map<String, FinancialProvider> = (pakistanBanks + pakistanWallets).associateBy { it.code }

    fun findByCode(code: String): FinancialProvider? = allByCode[code]

    fun searchBanks(query: String): List<FinancialProvider> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return pakistanBanks
        return pakistanBanks.filter {
            it.name.lowercase(Locale.US).contains(q) ||
                it.shortName.lowercase(Locale.US).contains(q) ||
                it.badgeText.lowercase(Locale.US).contains(q)
        }
    }

    fun searchWallets(query: String): List<FinancialProvider> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return pakistanWallets
        return pakistanWallets.filter {
            it.name.lowercase(Locale.US).contains(q) ||
                it.shortName.lowercase(Locale.US).contains(q) ||
                it.badgeText.lowercase(Locale.US).contains(q)
        }
    }

    /**
     * Resolves a safe, strictly-HTTPS logo URL for an international bank or vault entered by the user.
     * Rejects non-HTTPS schemes, IP literals, localhost, private networks, and invalid hostnames.
     */
    fun resolveInternationalBankLogoUrl(bankName: String, customDomain: String = ""): String {
        val domain = sanitizeDomain(customDomain).ifEmpty { inferDomainFromBankName(bankName) }
        if (domain.isEmpty()) return ""
        return "https://www.google.com/s2/favicons?sz=128&domain=$domain"
    }

    fun isSafeHttpsLogoUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://")) return false
        val afterScheme = trimmed.removePrefix("https://")
        val hostPart = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#").substringBefore(":")
        if (hostPart.isBlank() || !isValidPublicDomain(hostPart)) return false
        // Explicitly allow only trusted HTTPS favicon/logo hosts
        return hostPart.equals("www.google.com", ignoreCase = true) ||
            hostPart.equals("logo.clearbit.com", ignoreCase = true) ||
            hostPart.equals("icons.duckduckgo.com", ignoreCase = true)
    }

    fun initialsForName(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return "BK"
        return if (words.size == 1) {
            words[0].take(3).uppercase(Locale.US)
        } else {
            words.take(2).joinToString("") { it.first().uppercaseChar().toString() }
        }
    }

    private fun inferDomainFromBankName(rawName: String): String {
        val cleaned = rawName.trim().lowercase(Locale.US)
        if (cleaned.isEmpty()) return ""
        val known = mapOf(
            "wise" to "wise.com",
            "revolut" to "revolut.com",
            "paypal" to "paypal.com",
            "payoneer" to "payoneer.com",
            "stripe" to "stripe.com",
            "chase" to "chase.com",
            "jpmorgan" to "jpmorgan.com",
            "hsbc" to "hsbc.com",
            "barclays" to "barclays.co.uk",
            "lloyds" to "lloydsbank.com",
            "natwest" to "natwest.com",
            "monzo" to "monzo.com",
            "starling" to "starlingbank.com",
            "citibank" to "citi.com",
            "citi" to "citi.com",
            "bank of america" to "bankofamerica.com",
            "wells fargo" to "wellsfargo.com",
            "mercury" to "mercury.com",
            "relay" to "relayfi.com",
            "airwallex" to "airwallex.com",
            "n26" to "n26.com",
            "emirates nbd" to "emiratesnbd.com",
            "adcb" to "adcb.com",
            "fab" to "bankfab.com",
            "al rajhi" to "alrajhibank.com.sa",
            "snb" to "alahli.com",
            "riyad bank" to "riyadbank.com",
            "dbs" to "dbs.com",
            "uob" to "uob.com.sg",
            "deutsche bank" to "db.com",
            "ubs" to "ubs.com",
            "credit suisse" to "credit-suisse.com",
            "td bank" to "td.com",
            "rbc" to "rbc.com",
            "scotiabank" to "scotiabank.com",
            "binance" to "binance.com",
            "skrill" to "skrill.com",
            "neteller" to "neteller.com",
            "elevate" to "elevatepay.co"
        )
        known.entries.firstOrNull { cleaned.contains(it.key) }?.let { return it.value }

        val slug = cleaned.replace(Regex("[^a-z0-9]"), "")
        if (slug.length < 2) return ""
        val candidate = "$slug.com"
        return if (isValidPublicDomain(candidate)) candidate else ""
    }

    private fun sanitizeDomain(raw: String): String {
        val stripped = raw.trim().lowercase(Locale.US)
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .substringBefore(":")
            .removePrefix("www.")
        return if (isValidPublicDomain(stripped)) stripped else ""
    }

    private fun isValidPublicDomain(host: String): Boolean {
        if (host.length < 4 || host.length > 120) return false
        if (!host.contains(".")) return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
        // Reject IPv4 literals
        if (host.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) return false
        // Strict hostname character check
        if (!host.matches(Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$"))) {
            return false
        }
        return true
    }
}

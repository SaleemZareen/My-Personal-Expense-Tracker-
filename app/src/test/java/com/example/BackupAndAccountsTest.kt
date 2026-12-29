package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupEnvelopeCodec
import com.example.data.backup.BackupHistoryEntry
import com.example.data.backup.DriveBackupCoordinator
import com.example.data.backup.DriveError
import com.example.data.backup.DriveHttpRequest
import com.example.data.backup.DriveHttpResponse
import com.example.data.backup.DriveTransport
import com.example.data.backup.GoogleDriveClient
import com.example.data.backup.InMemoryAesGcmCipher
import com.example.data.catalog.FinancialProviderCatalog
import com.example.data.local.*
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupAndAccountsTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var safetyDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        safetyDir = File(context.cacheDir, "test_safety_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        db.close()
        safetyDir.deleteRecursively()
    }

    // ---- 1. AES-256-GCM Encryption, Decryption, Integrity & Account Isolation ----

    @Test
    fun encryptionRoundTrip_preservesPayloadAndMetadata() {
        val cipher = InMemoryAesGcmCipher()
        val payload = """{"app":"My Finance Manager","secret":"PKR 500,000"}"""
        val sealed = BackupEnvelopeCodec.seal(
            payloadJson = payload,
            appVersion = "1.2.0",
            ownerAccountId = "user-a@gmail.com",
            recordSummary = "3 acc • 12 tx",
            cipher = cipher,
            createdAtMillis = 1_765_000_000_000L
        )
        // Ciphertext envelope must NOT leak plaintext financial values
        val envelopeText = String(sealed, Charsets.UTF_8)
        assertFalse(envelopeText.contains("PKR 500,000"))
        assertTrue(envelopeText.contains(BackupEnvelopeCodec.LEGACY_MAGIC_HEADER))

        val meta = BackupEnvelopeCodec.inspectMetadata(sealed)
        assertEquals(BackupEnvelopeCodec.LEGACY_BACKUP_VERSION, meta.backupVersion)
        assertEquals("1.2.0", meta.appVersion)
        assertEquals("3 acc • 12 tx", meta.recordSummary)
        assertEquals(1_765_000_000_000L, meta.createdAtMillis)

        val unsealed = BackupEnvelopeCodec.unseal(sealed, "user-a@gmail.com", cipher)
        assertEquals(payload, unsealed.payloadJson)
    }

    @Test
    fun decryption_withWrongKey_throwsSecurityException() {
        val cipherA = InMemoryAesGcmCipher()
        val cipherB = InMemoryAesGcmCipher()
        val sealed = BackupEnvelopeCodec.seal(
            payloadJson = """{"payload":{}}""",
            appVersion = "1.0",
            ownerAccountId = "owner@gmail.com",
            recordSummary = "1 acc",
            cipher = cipherA
        )
        try {
            BackupEnvelopeCodec.unseal(sealed, "owner@gmail.com", cipherB)
            fail("Expected SecurityException for mismatched key")
        } catch (expected: SecurityException) {
            assertTrue(expected.message.orEmpty().contains("decrypt", ignoreCase = true))
        }
    }

    @Test
    fun decryption_withTamperedChecksum_throwsSecurityException() {
        val cipher = InMemoryAesGcmCipher()
        val sealed = BackupEnvelopeCodec.seal(
            payloadJson = """{"payload":{"balance":100}}""",
            appVersion = "1.0",
            ownerAccountId = "owner@gmail.com",
            recordSummary = "1 acc",
            cipher = cipher
        )
        val json = JSONObject(String(sealed, Charsets.UTF_8))
        json.put("payloadSha256", "0".repeat(64))
        try {
            BackupEnvelopeCodec.unseal(json.toString().toByteArray(Charsets.UTF_8), "owner@gmail.com", cipher)
            fail("Expected SecurityException for SHA-256 mismatch")
        } catch (expected: SecurityException) {
            assertTrue(expected.message.orEmpty().contains("integrity", ignoreCase = true))
        }
    }

    @Test
    fun decryption_withDifferentGoogleAccount_blocksCrossAccountRestore() {
        val cipher = InMemoryAesGcmCipher()
        val sealed = BackupEnvelopeCodec.seal(
            payloadJson = """{"payload":{"balance":100}}""",
            appVersion = "1.0",
            ownerAccountId = "alice@gmail.com",
            recordSummary = "1 acc",
            cipher = cipher
        )
        try {
            BackupEnvelopeCodec.unseal(sealed, "bob@gmail.com", cipher)
            fail("Expected SecurityException for cross-account restore")
        } catch (expected: SecurityException) {
            assertTrue(expected.message.orEmpty().contains("different Google account", ignoreCase = true))
        }
    }

    // ---- 2. GoogleDriveClient (Mocked Official Drive v3 REST Transport) ----

    private class FakeDriveTransport : DriveTransport {
        var folderExists = false
        var folderCreatedCount = 0
        var storedFiles = mutableListOf<StoredDriveFile>()
        var nextStatusCode: Int? = null
        var nextErrorBody: String = ""
        var throwIoExceptionOnUpload = false
        var throwIoExceptionAlways = false

        data class StoredDriveFile(
            val id: String,
            val name: String,
            val ownerHash: String,
            val createdAt: Long,
            val backupVersion: Int,
            val appVersion: String,
            val summary: String,
            val bytes: ByteArray
        )

        override fun execute(request: DriveHttpRequest): DriveHttpResponse {
            if (throwIoExceptionAlways) throw IOException("No network")
            if (nextStatusCode != null) {
                val code = nextStatusCode!!
                nextStatusCode = null
                return DriveHttpResponse(code, nextErrorBody.toByteArray(Charsets.UTF_8))
            }
            return when {
                request.method == "GET" && request.url.contains("mimeType") && request.url.contains("folder") -> {
                    val arr = JSONArray()
                    if (folderExists) {
                        arr.put(JSONObject().put("id", "folder_mfm_1").put("name", GoogleDriveClient.APP_FOLDER_NAME))
                    }
                    DriveHttpResponse(200, JSONObject().put("files", arr).toString().toByteArray(Charsets.UTF_8))
                }
                request.method == "POST" && request.url.contains("/drive/v3/files?fields=id") -> {
                    folderExists = true
                    folderCreatedCount++
                    DriveHttpResponse(200, JSONObject().put("id", "folder_mfm_1").toString().toByteArray(Charsets.UTF_8))
                }
                request.method == "POST" && request.url.contains("uploadType=multipart") -> {
                    if (throwIoExceptionOnUpload) throw IOException("Connection reset mid-upload")
                    val bodyText = String(request.body ?: ByteArray(0), Charsets.UTF_8)
                    val id = "file_${storedFiles.size + 1}"
                    val jsonStart = bodyText.indexOf("{")
                    val jsonEnd = bodyText.indexOf("\r\n--mfm_drive_boundary_")
                    val metaText = if (jsonStart >= 0 && jsonEnd > jsonStart) bodyText.substring(jsonStart, jsonEnd) else "{}"
                    val meta = JSONObject(metaText)
                    val props = meta.optJSONObject("appProperties") ?: JSONObject()
                    // Extract raw binary payload using UTF-8 byte offsets (metadata may contain multibyte chars like •)
                    val marker = "Content-Type: application/octet-stream\r\n\r\n"
                    val markerIdx = bodyText.indexOf(marker)
                    val payloadStart = bodyText.substring(0, markerIdx + marker.length).toByteArray(Charsets.UTF_8).size
                    val endIdx = bodyText.lastIndexOf("\r\n--mfm_drive_boundary_")
                    val payloadEnd = bodyText.substring(0, endIdx).toByteArray(Charsets.UTF_8).size
                    val payloadBytes = request.body!!.copyOfRange(payloadStart, payloadEnd)

                    storedFiles.add(
                        StoredDriveFile(
                            id = id,
                            name = meta.optString("name", "$id.mfm"),
                            ownerHash = props.optString("mfmOwnerHash", ""),
                            createdAt = props.optString("mfmCreatedAt").toLongOrNull() ?: 0L,
                            backupVersion = props.optString("mfmVersion").toIntOrNull() ?: 3,
                            appVersion = props.optString("mfmAppVersion", "1.0"),
                            summary = props.optString("mfmSummary", ""),
                            bytes = payloadBytes
                        )
                    )
                    val resp = JSONObject()
                        .put("id", id)
                        .put("name", meta.optString("name"))
                        .put("size", payloadBytes.size.toString())
                    DriveHttpResponse(200, resp.toString().toByteArray(Charsets.UTF_8))
                }
                request.method == "GET" && request.url.contains("mfmBackup") -> {
                    val arr = JSONArray()
                    storedFiles.forEach { f ->
                        arr.put(
                            JSONObject()
                                .put("id", f.id)
                                .put("name", f.name)
                                .put("size", f.bytes.size.toString())
                                .put(
                                    "appProperties",
                                    JSONObject()
                                        .put("mfmBackup", "true")
                                        .put("mfmOwnerHash", f.ownerHash)
                                        .put("mfmCreatedAt", f.createdAt.toString())
                                        .put("mfmVersion", f.backupVersion.toString())
                                        .put("mfmAppVersion", f.appVersion)
                                        .put("mfmSummary", f.summary)
                                )
                        )
                    }
                    DriveHttpResponse(200, JSONObject().put("files", arr).toString().toByteArray(Charsets.UTF_8))
                }
                request.method == "GET" && request.url.contains("alt=media") -> {
                    val id = request.url.substringAfter("/files/").substringBefore("?")
                    val found = storedFiles.firstOrNull { it.id == id }
                        ?: return DriveHttpResponse(404, ByteArray(0))
                    DriveHttpResponse(200, found.bytes)
                }
                else -> DriveHttpResponse(404, ByteArray(0))
            }
        }
    }

    @Test
    fun driveClient_createsFolderOnceAndPreservesExistingBackupsOnUploadFailure() {
        val transport = FakeDriveTransport()
        val client = GoogleDriveClient(transport)
        val cipher = InMemoryAesGcmCipher()

        val folder1 = client.ensureAppFolder("tok")
        val folder2 = client.ensureAppFolder("tok")
        assertEquals(folder1, folder2)
        assertEquals(1, transport.folderCreatedCount)

        val sealed1 = BackupEnvelopeCodec.seal("""{"v":1}""", "1.0", "alice@gmail.com", "1 acc", cipher, 1000L)
        val meta1 = BackupEnvelopeCodec.inspectMetadata(sealed1)
        val uploaded = client.uploadEncryptedBackup("tok", folder1, "backup1.mfm", sealed1, meta1)
        assertEquals("file_1", uploaded.fileId)
        assertEquals(1, transport.storedFiles.size)

        // Simulate interrupted second upload — first backup must remain untouched!
        transport.throwIoExceptionOnUpload = true
        val sealed2 = BackupEnvelopeCodec.seal("""{"v":2}""", "1.0", "alice@gmail.com", "2 acc", cipher, 2000L)
        val meta2 = BackupEnvelopeCodec.inspectMetadata(sealed2)
        try {
            client.uploadEncryptedBackup("tok", folder1, "backup2.mfm", sealed2, meta2)
            fail("Expected InterruptedUpload")
        } catch (_: DriveError.InterruptedUpload) {
            // Expected
        }
        assertEquals(1, transport.storedFiles.size)
        assertEquals("file_1", transport.storedFiles.first().id)
    }

    @Test
    fun driveClient_isolatesBackupsAcrossDifferentGoogleAccounts() {
        val transport = FakeDriveTransport()
        val client = GoogleDriveClient(transport)
        val cipher = InMemoryAesGcmCipher()
        val folder = client.ensureAppFolder("tok")

        val aliceBytes = BackupEnvelopeCodec.seal("""{"owner":"alice"}""", "1.0", "alice@gmail.com", "Alice", cipher, 100L)
        val bobBytes = BackupEnvelopeCodec.seal("""{"owner":"bob"}""", "1.0", "bob@gmail.com", "Bob", cipher, 200L)
        client.uploadEncryptedBackup("tok", folder, "alice.mfm", aliceBytes, BackupEnvelopeCodec.inspectMetadata(aliceBytes))
        client.uploadEncryptedBackup("tok", folder, "bob.mfm", bobBytes, BackupEnvelopeCodec.inspectMetadata(bobBytes))

        val aliceList = client.listBackupsForAccount("tok", folder, "alice@gmail.com")
        val bobList = client.listBackupsForAccount("tok", folder, "bob@gmail.com")

        assertEquals(1, aliceList.size)
        assertEquals("alice.mfm", aliceList.first().name)
        assertEquals(1, bobList.size)
        assertEquals("bob.mfm", bobList.first().name)
    }

    @Test
    fun driveClient_mapsHttpErrorsCorrectly() {
        val transport = FakeDriveTransport()
        val client = GoogleDriveClient(transport)

        transport.nextStatusCode = 401
        try {
            client.ensureAppFolder("expired")
            fail("Expected AuthExpired")
        } catch (_: DriveError.AuthExpired) { }

        transport.nextStatusCode = 403
        transport.nextErrorBody = """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}"""
        try {
            client.ensureAppFolder("tok")
            fail("Expected InsufficientStorage on 403 quota")
        } catch (_: DriveError.InsufficientStorage) { }

        transport.nextStatusCode = 507
        try {
            client.ensureAppFolder("tok")
            fail("Expected InsufficientStorage on 507")
        } catch (_: DriveError.InsufficientStorage) { }
    }

    // ---- 3. Full DB Snapshot, Restore, Safety Backup & Rollback Integration ----

    @Test
    fun coordinator_fullBackupAndRestore_preservesAllTablesAndNewAccountFields() = runBlocking {
        val transport = FakeDriveTransport()
        val client = GoogleDriveClient(transport)
        val cipher = InMemoryAesGcmCipher()
        val coordinator = DriveBackupCoordinator(db, client, cipher, safetyDir, appVersion = "2.0.0")

        // Seed rich v3 data across accounts, categories, transactions, reminders, events, investments, contacts, debts
        val hblId = db.accountDao().insert(
            AccountEntity(
                name = "HBL Salary",
                type = AccountType.BANK,
                openingBalance = 120_000.0,
                currentBalance = 115_000.0,
                providerCode = "PK_HBL"
            )
        )
        db.accountDao().insert(
            AccountEntity(
                name = "Wise USD",
                type = AccountType.INTERNATIONAL_BANK,
                openingBalance = 500.0,
                currentBalance = 500.0,
                currency = "USD",
                logoUrl = "https://www.google.com/s2/favicons?sz=128&domain=wise.com"
            )
        )
        db.accountDao().insert(
            AccountEntity(
                name = "Ali Khan",
                type = AccountType.PERSONAL_LENDING,
                openingBalance = 15_000.0,
                currentBalance = 15_000.0,
                personPhone = "0300-1234567"
            )
        )
        val catId = db.categoryDao().insert(CategoryEntity(name = "Groceries", type = CategoryType.EXPENSE))
        db.transactionDao().insert(
            TransactionEntity(type = TransactionType.EXPENSE, amount = 5_000.0, dateMillis = 1_765_000_000_000L, accountId = hblId, categoryId = catId, description = "Supermarket")
        )
        db.reminderDao().insert(ReminderEntity(title = "Pay internet", amount = 3_500.0, dateMillis = 1_765_100_000_000L))
        db.eventDao().insert(EventEntity(name = "Family Trip", budgetAmount = 80_000.0))
        db.investmentDao().insert(InvestmentEntity(name = "Gold Coin", assetType = "Gold", investedAmount = 250_000.0, currentValue = 280_000.0))
        val cId = db.contactDao().insert(ContactEntity(name = "Ali Khan", phone = "0300-1234567"))
        db.debtDao().insertDebt(DebtRecordEntity(contactId = cId, personName = "Ali Khan", direction = DebtDirection.OWED_TO_ME, principalAmount = 15_000.0))

        val backupOutcome = coordinator.performBackupToDrive("tok", "alice@gmail.com", "alice@gmail.com")
        assertTrue(backupOutcome.message, backupOutcome.success)
        assertNotNull(backupOutcome.item)

        // Wipe local database to simulate fresh install / device change
        db.clearAllTables()
        assertTrue(db.accountDao().getAll().isEmpty())

        val restoreOutcome = coordinator.restoreFromDrive("tok", backupOutcome.item!!.fileId, "alice@gmail.com")
        assertTrue(restoreOutcome.message, restoreOutcome.success)

        // Safety snapshot must have been created before restore
        assertTrue(File(safetyDir, "last_pre_restore_safety.mfm").exists())

        val accounts = db.accountDao().getAll()
        assertEquals(3, accounts.size)
        assertEquals("PK_HBL", accounts.first { it.name == "HBL Salary" }.providerCode)
        assertEquals("https://www.google.com/s2/favicons?sz=128&domain=wise.com", accounts.first { it.name == "Wise USD" }.logoUrl)
        assertEquals("0300-1234567", accounts.first { it.name == "Ali Khan" }.personPhone)
        assertEquals(1, db.transactionDao().getAll().size)
        assertEquals(1, db.reminderDao().getAll().size)
        assertEquals(1, db.eventDao().getAll().size)
        assertEquals(1, db.investmentDao().getAll().size)
        assertEquals(1, db.contactDao().getAll().size)
        assertEquals(1, db.debtDao().getAllDebts().size)
    }

    @Test
    fun coordinator_restoreFailureAfterDecrypt_leavesOriginalLocalDataSafe() = runBlocking {
        val cipher = InMemoryAesGcmCipher()
        val coordinator = DriveBackupCoordinator(db, GoogleDriveClient(FakeDriveTransport()), cipher, safetyDir)

        db.accountDao().insert(AccountEntity(name = "Safe Cash", type = AccountType.CASH, openingBalance = 42_000.0, currentBalance = 42_000.0))

        // Validly encrypted envelope, but corrupt inner payload missing required tables
        val badSealed = BackupEnvelopeCodec.seal(
            payloadJson = """{"app":"My Finance Manager","version":3,"payload":{"broken":true}}""",
            appVersion = "1.0",
            ownerAccountId = "alice@gmail.com",
            recordSummary = "bad",
            cipher = cipher
        )

        val outcome = coordinator.restoreFromEncryptedBytes(badSealed, "alice@gmail.com")
        assertFalse(outcome.success)

        // Existing local data must be completely preserved!
        val accounts = db.accountDao().getAll()
        assertEquals(1, accounts.size)
        assertEquals("Safe Cash", accounts.first().name)
        assertEquals(42_000.0, accounts.first().currentBalance, 0.001)
    }

    @Test
    fun coordinator_offlineBackup_failsGracefullyWithoutDeletingData() = runBlocking {
        val transport = FakeDriveTransport().apply { throwIoExceptionAlways = true }
        val coordinator = DriveBackupCoordinator(db, GoogleDriveClient(transport), InMemoryAesGcmCipher(), safetyDir)
        db.accountDao().insert(AccountEntity(name = "Offline Wallet", type = AccountType.CASH, openingBalance = 1_000.0, currentBalance = 1_000.0))

        val outcome = coordinator.performBackupToDrive("tok", "alice@gmail.com", "alice@gmail.com")
        assertFalse(outcome.success)
        assertEquals(1, db.accountDao().getAll().size)
    }

    @Test
    fun historyHelper_capsAtMaxEntriesAndParsesCleanly() {
        var json = "[]"
        for (i in 1..20) {
            json = DriveBackupCoordinator.appendHistory(
                json,
                BackupHistoryEntry(i * 1000L, "SUCCESS", 1024L, "f$i", "a@b.com", "msg $i")
            )
        }
        val parsed = DriveBackupCoordinator.parseHistory(json)
        assertEquals(15, parsed.size)
        assertEquals("f20", parsed.first().fileId)
    }

    // ---- 4. Pakistan Bank / Mobile Wallet Catalog & Safe International HTTPS Logo URLs ----

    @Test
    fun providerCatalog_containsMajorPakistanBanksAndWallets() {
        assertTrue(FinancialProviderCatalog.pakistanBanks.size >= 30)
        assertTrue(FinancialProviderCatalog.pakistanWallets.size >= 12)
        val requiredBanksWithLogos = listOf(
            "PK_HBL", "PK_MEEZAN", "PK_UBL", "PK_MCB", "PK_ABL",
            "PK_ALFALAH", "PK_ALHABIB", "PK_NBP", "PK_BOP", "PK_SCB",
            "PK_ASKARI", "PK_FAISAL", "PK_HABIBMETRO", "PK_JS", "PK_SONERI",
            "PK_BANKISLAMI", "PK_SILK", "PK_MAKRAMAH", "PK_SINDH", "PK_ALBARAKA",
            "PK_SAMBA", "PK_BOK", "PK_FWBL", "PK_ZTBL", "PK_FINCA",
            "PK_DEUTSCHE", "PK_EMAAN", "PK_SBP", "PK_CITI"
        )
        requiredBanksWithLogos.forEach { code ->
            val bank = FinancialProviderCatalog.findByCode(code)
            assertNotNull("Expected bank $code", bank)
            assertNotNull("Expected logo drawable for bank $code", bank!!.logoResId)
        }
        val requiredWalletsWithLogos = listOf(
            "PK_W_JAZZCASH", "PK_W_EASYPAISA", "PK_W_SADAPAY", "PK_W_NAYAPAY",
            "PK_W_UPAISA", "PK_W_KONNECT", "PK_W_OMNI", "PK_W_PAYMAX", "PK_W_TMB"
        )
        requiredWalletsWithLogos.forEach { code ->
            val wallet = FinancialProviderCatalog.findByCode(code)
            assertNotNull("Expected wallet $code", wallet)
            assertNotNull("Expected logo drawable for wallet $code", wallet!!.logoResId)
        }
        assertTrue(FinancialProviderCatalog.searchBanks("meezan").any { it.code == "PK_MEEZAN" })
        assertTrue(FinancialProviderCatalog.searchBanks("al habib").any { it.code == "PK_ALHABIB" })
        assertTrue(FinancialProviderCatalog.searchWallets("jazz").any { it.code == "PK_W_JAZZCASH" })
        assertTrue(FinancialProviderCatalog.searchWallets("easy").any { it.code == "PK_W_EASYPAISA" })
        assertTrue(FinancialProviderCatalog.searchWallets("sada").any { it.code == "PK_W_SADAPAY" })
        assertTrue(FinancialProviderCatalog.searchWallets("naya").any { it.code == "PK_W_NAYAPAY" })
    }

    @Test
    fun internationalBankLogoResolver_generatesAndValidatesSafeHttpsUrlsOnly() {
        val wise = FinancialProviderCatalog.resolveInternationalBankLogoUrl("Wise")
        assertEquals("https://www.google.com/s2/favicons?sz=128&domain=wise.com", wise)
        assertTrue(FinancialProviderCatalog.isSafeHttpsLogoUrl(wise))

        val custom = FinancialProviderCatalog.resolveInternationalBankLogoUrl("My Offshore Bank", "https://www.hsbc.co.uk/personal")
        assertEquals("https://www.google.com/s2/favicons?sz=128&domain=hsbc.co.uk", custom)
        assertTrue(FinancialProviderCatalog.isSafeHttpsLogoUrl(custom))

        // Block unsafe schemes, localhost, IPs, and untrusted hosts
        assertFalse(FinancialProviderCatalog.isSafeHttpsLogoUrl("http://www.google.com/s2/favicons?domain=wise.com"))
        assertFalse(FinancialProviderCatalog.isSafeHttpsLogoUrl("javascript:alert(1)"))
        assertFalse(FinancialProviderCatalog.isSafeHttpsLogoUrl("https://localhost/logo.png"))
        assertFalse(FinancialProviderCatalog.isSafeHttpsLogoUrl("https://127.0.0.1/logo.png"))
        assertFalse(FinancialProviderCatalog.isSafeHttpsLogoUrl("https://192.168.1.1/logo.png"))
        assertFalse(FinancialProviderCatalog.isSafeHttpsLogoUrl("https://evil.example.com/tracker.png"))
    }

    @Test
    fun genericPlaceholderAccount_hidesOnlyWhenEmptyStarter() {
        val emptyBankStarter = AccountEntity(
            name = "Bank Account",
            type = AccountType.BANK,
            openingBalance = 0.0,
            currentBalance = 0.0
        )
        val realAblAccount = AccountEntity(
            name = "ABL",
            type = AccountType.BANK,
            providerCode = "PK_ABL",
            openingBalance = 25_000.0,
            currentBalance = 25_000.0
        )
        val starterWithTx = emptyBankStarter.copy(id = 2L)
        val starterWithBalance = emptyBankStarter.copy(id = 3L, currentBalance = 500.0)

        assertTrue(com.example.ui.screens.isGenericPlaceholderAccount(emptyBankStarter, txCount = 0))
        assertFalse(com.example.ui.screens.isGenericPlaceholderAccount(realAblAccount, txCount = 0))
        assertFalse(com.example.ui.screens.isGenericPlaceholderAccount(starterWithTx, txCount = 1))
        assertFalse(com.example.ui.screens.isGenericPlaceholderAccount(starterWithBalance, txCount = 0))
    }
}

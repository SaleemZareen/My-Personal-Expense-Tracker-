package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupEncryptionMode
import com.example.data.backup.BackupEnvelopeCodec
import com.example.data.backup.DriveBackupCoordinator
import com.example.data.backup.DriveHttpRequest
import com.example.data.backup.DriveHttpResponse
import com.example.data.backup.DriveTransport
import com.example.data.backup.GoogleDriveClient
import com.example.data.backup.InMemoryAesGcmCipher
import com.example.data.backup.LocalKeystoreSecretVault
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CrossDeviceBackupTest {

    private lateinit var context: Context
    private lateinit var dbDeviceA: AppDatabase
    private lateinit var dbDeviceB: AppDatabase
    private lateinit var safetyDirA: File
    private lateinit var safetyDirB: File

    // Completely separate keystores simulating two distinct physical Android phones
    private lateinit var deviceAKeystore: InMemoryAesGcmCipher
    private lateinit var deviceBKeystore: InMemoryAesGcmCipher

    // Use 100,000 iterations in JVM unit tests for crisp execution while still enforcing strong PBKDF2 bounds
    private val testIterations = BackupEnvelopeCodec.MIN_PBKDF2_ITERATIONS

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbDeviceA = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries().build()
        dbDeviceB = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries().build()
        safetyDirA = File(context.cacheDir, "safety_a_${System.nanoTime()}").apply { mkdirs() }
        safetyDirB = File(context.cacheDir, "safety_b_${System.nanoTime()}").apply { mkdirs() }
        deviceAKeystore = InMemoryAesGcmCipher()
        deviceBKeystore = InMemoryAesGcmCipher()
    }

    @After
    fun tearDown() {
        dbDeviceA.close()
        dbDeviceB.close()
        safetyDirA.deleteRecursively()
        safetyDirB.deleteRecursively()
    }

    private class FakeDriveStorage : DriveTransport {
        var files = mutableListOf<StoredFile>()
        data class StoredFile(
            val id: String,
            val name: String,
            val ownerHash: String,
            val createdAt: Long,
            val version: Int,
            val appVersion: String,
            val summary: String,
            val encMode: String,
            var bytes: ByteArray
        )

        override fun execute(request: DriveHttpRequest): DriveHttpResponse {
            return when {
                request.method == "GET" && request.url.contains("mimeType") && request.url.contains("folder") -> {
                    val arr = JSONArray().put(JSONObject().put("id", "mfm_folder").put("name", GoogleDriveClient.APP_FOLDER_NAME))
                    DriveHttpResponse(200, JSONObject().put("files", arr).toString().toByteArray(Charsets.UTF_8))
                }
                request.method == "POST" && request.url.contains("uploadType=multipart") -> {
                    val parsed = parseMultipart(request.body!!)
                    val id = "f_${files.size + 1}"
                    val props = parsed.first.optJSONObject("appProperties") ?: JSONObject()
                    files.add(
                        StoredFile(
                            id = id,
                            name = parsed.first.optString("name", "$id.mfm"),
                            ownerHash = props.optString("mfmOwnerHash"),
                            createdAt = props.optString("mfmCreatedAt").toLongOrNull() ?: 0L,
                            version = props.optString("mfmVersion").toIntOrNull() ?: 4,
                            appVersion = props.optString("mfmAppVersion", "1.0"),
                            summary = props.optString("mfmSummary"),
                            encMode = props.optString("mfmEncMode"),
                            bytes = parsed.second
                        )
                    )
                    DriveHttpResponse(
                        200,
                        JSONObject().put("id", id).put("name", parsed.first.optString("name")).put("size", parsed.second.size.toString()).toString().toByteArray(Charsets.UTF_8)
                    )
                }
                request.method == "PATCH" && request.url.contains("uploadType=multipart") -> {
                    val id = request.url.substringAfter("/files/").substringBefore("?")
                    val parsed = parseMultipart(request.body!!)
                    val idx = files.indexOfFirst { it.id == id }
                    if (idx < 0) return DriveHttpResponse(404, ByteArray(0))
                    val props = parsed.first.optJSONObject("appProperties") ?: JSONObject()
                    files[idx] = files[idx].copy(
                        encMode = props.optString("mfmEncMode", files[idx].encMode),
                        version = props.optString("mfmVersion").toIntOrNull() ?: files[idx].version,
                        bytes = parsed.second
                    )
                    DriveHttpResponse(
                        200,
                        JSONObject().put("id", id).put("name", files[idx].name).put("size", parsed.second.size.toString()).toString().toByteArray(Charsets.UTF_8)
                    )
                }
                request.method == "GET" && request.url.contains("mfmBackup") -> {
                    val arr = JSONArray()
                    files.forEach { f ->
                        arr.put(
                            JSONObject()
                                .put("id", f.id).put("name", f.name).put("size", f.bytes.size.toString())
                                .put(
                                    "appProperties",
                                    JSONObject()
                                        .put("mfmBackup", "true")
                                        .put("mfmOwnerHash", f.ownerHash)
                                        .put("mfmCreatedAt", f.createdAt.toString())
                                        .put("mfmVersion", f.version.toString())
                                        .put("mfmAppVersion", f.appVersion)
                                        .put("mfmSummary", f.summary)
                                        .put("mfmEncMode", f.encMode)
                                )
                        )
                    }
                    DriveHttpResponse(200, JSONObject().put("files", arr).toString().toByteArray(Charsets.UTF_8))
                }
                request.method == "GET" && request.url.contains("alt=media") -> {
                    val id = request.url.substringAfter("/files/").substringBefore("?")
                    val found = files.firstOrNull { it.id == id } ?: return DriveHttpResponse(404, ByteArray(0))
                    DriveHttpResponse(200, found.bytes)
                }
                else -> DriveHttpResponse(404, ByteArray(0))
            }
        }

        private fun parseMultipart(body: ByteArray): Pair<JSONObject, ByteArray> {
            val text = String(body, Charsets.UTF_8)
            val jsonStart = text.indexOf("{")
            val jsonEnd = text.indexOf("\r\n--mfm_drive_boundary_")
            val meta = JSONObject(text.substring(jsonStart, jsonEnd))
            val marker = "Content-Type: application/octet-stream\r\n\r\n"
            val markerIdx = text.indexOf(marker)
            val start = text.substring(0, markerIdx + marker.length).toByteArray(Charsets.UTF_8).size
            val end = text.substring(0, text.lastIndexOf("\r\n--mfm_drive_boundary_")).toByteArray(Charsets.UTF_8).size
            return meta to body.copyOfRange(start, end)
        }
    }

    @Test
    fun crossDeviceBackupAndRestore_deviceBWithDifferentKeystoreRestoresExactRecordsAndBalances() = runBlocking {
        val drive = FakeDriveStorage()
        val client = GoogleDriveClient(drive)
        val coordA = DriveBackupCoordinator(dbDeviceA, client, deviceAKeystore, safetyDirA, "2.1.0", testIterations)
        val coordB = DriveBackupCoordinator(dbDeviceB, client, deviceBKeystore, safetyDirB, "2.1.0", testIterations)

        // Seed comprehensive financial records on Device A
        val hbl = dbDeviceA.accountDao().insert(
            AccountEntity(name = "HBL Main", type = AccountType.BANK, openingBalance = 150_000.25, currentBalance = 142_500.75, providerCode = "PK_HBL")
        )
        val wise = dbDeviceA.accountDao().insert(
            AccountEntity(name = "Wise USD", type = AccountType.INTERNATIONAL_BANK, openingBalance = 1_200.50, currentBalance = 1_200.50, currency = "USD", logoUrl = "https://www.google.com/s2/favicons?sz=128&domain=wise.com")
        )
        val cash = dbDeviceA.accountDao().insert(
            AccountEntity(name = "Wallet Cash", type = AccountType.CASH, openingBalance = 8_000.0, currentBalance = 8_000.0)
        )
        val cat = dbDeviceA.categoryDao().insert(CategoryEntity(name = "Utilities", type = CategoryType.EXPENSE))
        dbDeviceA.transactionDao().insert(
            TransactionEntity(type = TransactionType.EXPENSE, amount = 7_499.50, dateMillis = 1_765_000_000_000L, accountId = hbl, categoryId = cat, description = "Electricity")
        )
        dbDeviceA.budgetDao().insert(BudgetEntity(name = "Monthly Bills", categoryId = cat, limitAmount = 20_000.0, startDateMillis = 1_764_000_000_000L, endDateMillis = 1_767_000_000_000L))
        dbDeviceA.goalDao().insertGoal(SavingsGoalEntity(name = "Laptop", targetAmount = 250_000.0, currentAmount = 60_000.0, targetDateMillis = 1_790_000_000_000L))
        val contact = dbDeviceA.contactDao().insert(ContactEntity(name = "Bilal", phone = "0300-5551234"))
        dbDeviceA.debtDao().insertDebt(DebtRecordEntity(contactId = contact, personName = "Bilal", direction = DebtDirection.OWED_TO_ME, principalAmount = 12_000.0))
        dbDeviceA.reminderDao().insert(ReminderEntity(title = "Rent", amount = 45_000.0, dateMillis = 1_765_500_000_000L))
        dbDeviceA.eventDao().insert(EventEntity(name = "Wedding", budgetAmount = 500_000.0))
        dbDeviceA.investmentDao().insert(InvestmentEntity(name = "Mutual Fund", assetType = "Mutual Fund", investedAmount = 100_000.0, currentValue = 112_500.0))

        // Device A encrypts with portable recovery password & uploads to Drive
        val recoveryPassword = "MyStrong#Recovery2026!"
        val backupRes = coordA.performPortableBackupToDrive(
            accessToken = "tok",
            ownerAccountId = "user@gmail.com",
            ownerEmail = "user@gmail.com",
            recoveryPassword = recoveryPassword.toCharArray()
        )
        assertTrue(backupRes.message, backupRes.success)
        assertEquals(BackupEncryptionMode.PORTABLE_V2.id, backupRes.item!!.encryptionMode)

        // Verify plaintext password & balances are NOT present in the uploaded blob
        val rawUploadedText = String(drive.files.first().bytes, Charsets.UTF_8)
        assertFalse(rawUploadedText.contains(recoveryPassword))
        assertFalse(rawUploadedText.contains("142500.75"))
        assertFalse(rawUploadedText.contains("Electricity"))

        // Device B (fresh DB, COMPLETELY different Keystore) lists & restores with ONLY recovery password + same Google account
        val listed = coordB.listAvailableBackups("tok", "user@gmail.com").getOrThrow()
        assertEquals(1, listed.size)
        assertEquals(BackupEncryptionMode.PORTABLE_V2.id, listed.first().encryptionMode)

        val restoreRes = coordB.restoreFromDrive(
            accessToken = "tok",
            fileId = listed.first().fileId,
            expectedOwnerAccountId = "user@gmail.com",
            recoveryPassword = recoveryPassword.toCharArray()
        )
        assertTrue(restoreRes.message, restoreRes.success)

        // Verify exact balances and records on Device B
        val accsB = dbDeviceB.accountDao().getAll().associateBy { it.name }
        assertEquals(3, accsB.size)
        assertEquals(142_500.75, accsB["HBL Main"]!!.currentBalance, 0.0001)
        assertEquals("PK_HBL", accsB["HBL Main"]!!.providerCode)
        assertEquals(1_200.50, accsB["Wise USD"]!!.currentBalance, 0.0001)
        assertEquals(8_000.0, accsB["Wallet Cash"]!!.currentBalance, 0.0001)
        assertEquals(1, dbDeviceB.transactionDao().getAll().size)
        assertEquals(7_499.50, dbDeviceB.transactionDao().getAll().first().amount, 0.0001)
        assertEquals(1, dbDeviceB.budgetDao().getAll().size)
        assertEquals(1, dbDeviceB.goalDao().getAllGoals().size)
        assertEquals(1, dbDeviceB.contactDao().getAll().size)
        assertEquals(1, dbDeviceB.debtDao().getAllDebts().size)
        assertEquals(1, dbDeviceB.reminderDao().getAll().size)
        assertEquals(1, dbDeviceB.eventDao().getAll().size)
        assertEquals(1, dbDeviceB.investmentDao().getAll().size)
        assertTrue(wise > 0 && cash > 0)
    }

    @Test
    fun portableBackup_wrongPasswordAndMissingPassword_rejectedAndLeaveDeviceBDbUntouched() = runBlocking {
        dbDeviceB.accountDao().insert(AccountEntity(name = "Existing Safe", type = AccountType.CASH, openingBalance = 999.0, currentBalance = 999.0))
        val sealed = BackupEnvelopeCodec.sealPortable(
            payloadJson = """{"app":"My Finance Manager","version":3,"payload":{"accounts":[],"transactions":[]}}""",
            appVersion = "2.1.0",
            ownerAccountId = "user@gmail.com",
            recordSummary = "0 acc",
            recoveryPassword = "CorrectPassword#1".toCharArray(),
            kdfIterations = testIterations
        )

        val coordB = DriveBackupCoordinator(dbDeviceB, GoogleDriveClient(FakeDriveStorage()), deviceBKeystore, safetyDirB, "2.1.0", testIterations)

        // Google auth alone is NOT enough without the recovery password
        val missingRes = coordB.restoreFromEncryptedBytes(sealed, "user@gmail.com", recoveryPassword = null)
        assertFalse(missingRes.success)

        // Wrong password rejected
        val wrongRes = coordB.restoreFromEncryptedBytes(sealed, "user@gmail.com", recoveryPassword = "WrongPassword#9".toCharArray())
        assertFalse(wrongRes.success)
        assertTrue(wrongRes.message.contains("Wrong recovery password", ignoreCase = true))

        // Device B local DB completely untouched
        assertEquals(1, dbDeviceB.accountDao().getAll().size)
        assertEquals("Existing Safe", dbDeviceB.accountDao().getAll().first().name)
    }

    @Test
    fun portableBackup_tamperedCiphertextAndMetadata_areRejectedByAead() {
        val sealed = BackupEnvelopeCodec.sealPortable(
            payloadJson = """{"app":"My Finance Manager","version":3,"payload":{"accounts":[],"transactions":[]}}""",
            appVersion = "2.1.0",
            ownerAccountId = "user@gmail.com",
            recordSummary = "0 acc • 0 tx",
            recoveryPassword = "ValidPassword#42".toCharArray(),
            createdAtMillis = 1_765_000_000_000L,
            kdfIterations = testIterations
        )

        fun assertTamperRejected(label: String, mutate: (JSONObject) -> Unit) {
            val obj = JSONObject(String(sealed, Charsets.UTF_8))
            mutate(obj)
            try {
                BackupEnvelopeCodec.unsealPortable(
                    obj.toString().toByteArray(Charsets.UTF_8),
                    "user@gmail.com",
                    "ValidPassword#42".toCharArray()
                )
                fail("Expected SecurityException for tampered field: $label")
            } catch (_: SecurityException) {
                // Expected
            }
        }

        assertTamperRejected("createdAtMillis") { it.put("createdAtMillis", 1_765_000_000_999L) }
        assertTamperRejected("kdfIterations") { it.put("kdfIterations", testIterations + 1) }
        assertTamperRejected("recordSummary") { it.put("recordSummary", "999 acc • hacked") }
        assertTamperRejected("payloadSha256") { it.put("payloadSha256", "a".repeat(64)) }
        assertTamperRejected("ownerAccountHash") { it.put("ownerAccountHash", BackupEnvelopeCodec.hashAccountId("other@gmail.com")) }
        assertTamperRejected("ciphertext") {
            val orig = it.getString("ciphertext")
            val flipped = (if (orig.first() == 'A') 'B' else 'A') + orig.drop(1)
            it.put("ciphertext", flipped)
        }
        assertTamperRejected("salt") {
            val orig = it.getString("salt")
            val flipped = (if (orig.first() == 'A') 'B' else 'A') + orig.drop(1)
            it.put("salt", flipped)
        }
    }

    @Test
    fun portableBackup_generatesUniqueSaltsNoncesAndWrappedKeysPerBackup() {
        val payload = """{"app":"My Finance Manager","version":3,"payload":{"accounts":[],"transactions":[]}}"""
        val s1 = JSONObject(String(BackupEnvelopeCodec.sealPortable(payload, "1.0", "u@gmail.com", "0", "SamePwd#123".toCharArray(), 100L, testIterations), Charsets.UTF_8))
        val s2 = JSONObject(String(BackupEnvelopeCodec.sealPortable(payload, "1.0", "u@gmail.com", "0", "SamePwd#123".toCharArray(), 100L, testIterations), Charsets.UTF_8))

        assertNotEquals(s1.getString("salt"), s2.getString("salt"))
        assertNotEquals(s1.getString("wrapIv"), s2.getString("wrapIv"))
        assertNotEquals(s1.getString("iv"), s2.getString("iv"))
        assertNotEquals(s1.getString("wrappedKey"), s2.getString("wrappedKey"))
        assertNotEquals(s1.getString("ciphertext"), s2.getString("ciphertext"))
    }

    @Test
    fun portableBackup_accountIsolationBlocksDifferentGoogleAccountEvenWithRightPassword() {
        val sealed = BackupEnvelopeCodec.sealPortable(
            payloadJson = """{"app":"My Finance Manager","version":3,"payload":{}}""",
            appVersion = "1.0",
            ownerAccountId = "alice@gmail.com",
            recordSummary = "Alice",
            recoveryPassword = "SharedPassword#9".toCharArray(),
            kdfIterations = testIterations
        )
        try {
            BackupEnvelopeCodec.unsealPortable(sealed, "bob@gmail.com", "SharedPassword#9".toCharArray())
            fail("Expected cross-account isolation failure")
        } catch (expected: SecurityException) {
            assertTrue(expected.message.orEmpty().contains("different Google account", ignoreCase = true))
        }
    }

    @Test
    fun passwordChange_reencryptsExistingPortableDriveBackupsAndSkipsLegacy() = runBlocking {
        val drive = FakeDriveStorage()
        val client = GoogleDriveClient(drive)
        val coordA = DriveBackupCoordinator(dbDeviceA, client, deviceAKeystore, safetyDirA, "2.1.0", testIterations)
        dbDeviceA.accountDao().insert(AccountEntity(name = "Main Bank", type = AccountType.BANK, openingBalance = 5_000.0, currentBalance = 5_000.0))

        // Upload 1 portable v2 backup + 1 legacy v1 backup
        val v2 = coordA.performPortableBackupToDrive("tok", "u@gmail.com", "u@gmail.com", "OldPassword#1".toCharArray())
        val v1 = coordA.performBackupToDrive("tok", "u@gmail.com", "u@gmail.com")
        assertTrue(v2.success && v1.success)

        // Re-encrypt portable backups to NewPassword#2
        val reenc = coordA.reencryptPortableBackupsOnDrive("tok", "u@gmail.com", "OldPassword#1".toCharArray(), "NewPassword#2".toCharArray())
        assertEquals(1, reenc.updatedCount)
        assertEquals(1, reenc.skippedLegacyCount)
        assertEquals(0, reenc.failedCount)

        // Verify Device B cannot decrypt with old password, succeeds with new password
        val coordB = DriveBackupCoordinator(dbDeviceB, client, deviceBKeystore, safetyDirB, "2.1.0", testIterations)
        assertFalse(coordB.restoreFromDrive("tok", v2.item!!.fileId, "u@gmail.com", "OldPassword#1".toCharArray()).success)
        assertTrue(coordB.restoreFromDrive("tok", v2.item!!.fileId, "u@gmail.com", "NewPassword#2".toCharArray()).success)
    }

    @Test
    fun legacyDeviceBoundBackup_restoresOnOriginalDeviceButExplainsFailureOnNewDevice() = runBlocking {
        val drive = FakeDriveStorage()
        val client = GoogleDriveClient(drive)
        val coordA = DriveBackupCoordinator(dbDeviceA, client, deviceAKeystore, safetyDirA, "1.0", testIterations)
        val coordB = DriveBackupCoordinator(dbDeviceB, client, deviceBKeystore, safetyDirB, "1.0", testIterations)

        dbDeviceA.accountDao().insert(AccountEntity(name = "Legacy Cash", type = AccountType.CASH, openingBalance = 2_500.0, currentBalance = 2_500.0))
        val legacyUpload = coordA.performBackupToDrive("tok", "u@gmail.com", "u@gmail.com")
        assertTrue(legacyUpload.success)

        // Device B (different Keystore) gets a clear migration message and does NOT crash or erase local data
        dbDeviceB.accountDao().insert(AccountEntity(name = "Keep Me", type = AccountType.CASH, openingBalance = 777.0, currentBalance = 777.0))
        val failOnB = coordB.restoreFromDrive("tok", legacyUpload.item!!.fileId, "u@gmail.com")
        assertFalse(failOnB.success)
        assertTrue(failOnB.legacyDeviceBoundFailure)
        assertTrue(failOnB.message.contains("device-bound", ignoreCase = true))
        assertEquals("Keep Me", dbDeviceB.accountDao().getAll().first().name)

        // Original Device A still restores its own legacy MFM_ENC_V1 backup cleanly
        dbDeviceA.clearAllTables()
        val okOnA = coordA.restoreFromDrive("tok", legacyUpload.item!!.fileId, "u@gmail.com")
        assertTrue(okOnA.message, okOnA.success)
        assertEquals("Legacy Cash", dbDeviceA.accountDao().getAll().first().name)
    }

    @Test
    fun localKeystoreSecretVault_roundTripsLocallyAndRejectsDifferentKeystore() {
        val file = File(safetyDirA, "wrapped_secret.enc")
        val vaultA = LocalKeystoreSecretVault(file, deviceAKeystore)
        vaultA.saveSecret("SecretPass#88".toCharArray())
        assertTrue(vaultA.hasSecret())
        assertFalse(String(file.readBytes(), Charsets.UTF_8).contains("SecretPass#88"))
        assertEquals("SecretPass#88", String(vaultA.readSecret()!!))

        val vaultB = LocalKeystoreSecretVault(file, deviceBKeystore)
        assertNull(vaultB.readSecret())
    }
}

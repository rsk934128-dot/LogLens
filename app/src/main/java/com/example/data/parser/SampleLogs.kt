package com.example.data.parser

import com.example.data.model.SampleLogPreset

object SampleLogs {
    val presets: List<SampleLogPreset> = listOf(
        SampleLogPreset(
            id = "http_crash",
            title = "Network Crash",
            badge = "FATAL",
            description = "SocketTimeout + NullPointer crash on API callback",
            rawLog = """
[ro.product.manufacturer]: [Google]
[ro.product.model]: [Pixel 9 Pro]
[ro.build.version.release]: [15]
[ro.build.version.sdk]: [35]
[ro.product.cpu.abi]: [arm64-v8a]
MemTotal: 12582912 kB
12-20 08:04:01.012  3210  3210 I ActivityManager: Start proc com.shopfast.android for activity
12-20 08:04:03.442  3210  3310 W HttpClient: Retrying GET /v2/cart/summary after slow TLS handshake
12-20 08:04:05.118  3210  3310 E HttpClient: java.net.SocketTimeoutException: failed to connect to api.shopfast.example/104.21.44.12 (port 443) from /10.0.2.15 after 10000ms
	at java.net.PlainSocketImpl.socketConnect(Native Method)
	at okhttp3.internal.connection.RealConnection.connectSocket(RealConnection.kt:297)
	at com.shopfast.android.data.CartRepository.fetchCartSummary(CartRepository.kt:84)
12-20 08:04:05.190  3210  3210 E AndroidRuntime: FATAL EXCEPTION: main
	Process: com.shopfast.android, PID: 3210
	java.lang.NullPointerException: Cannot invoke "com.shopfast.android.model.CartSummary.getTotalAmount()" because "summary" is null
	at com.shopfast.android.ui.CartViewModel.renderTotals(CartViewModel.kt:129)
	at com.shopfast.android.ui.CartFragment.onResume(CartFragment.kt:67)
	at android.app.Instrumentation.callActivityOnResume(Instrumentation.java:1522)
	at android.os.Looper.loop(Looper.java:247)
            """.trimIndent()
        ),
        SampleLogPreset(
            id = "anr_deadlock",
            title = "Main Thread ANR",
            badge = "ANR",
            description = "Input dispatching timed out from synchronized DB lock",
            rawLog = """
[ro.product.manufacturer]: [Samsung]
[ro.product.model]: [SM-S928B]
[ro.build.version.release]: [14]
[ro.build.version.sdk]: [34]
MemTotal: 11842000 kB
12-20 09:12:40.220  4892  4892 W Looper: Slow dispatch took 6420ms main h=android.app.ActivityThread${'$'}H c=null m=159
12-20 09:12:45.804  1204  1289 E ActivityManager: ANR in com.notesflow.app (com.notesflow.app/.MainActivity)
	Reason: Input dispatching timed out (Waiting to send non-key event because the touched window has not finished processing certain input events that were delivered to it over 5000.0ms ago).
	at com.notesflow.app.db.NoteSyncManager.flushPending(NoteSyncManager.kt:142)
	at com.notesflow.app.ui.EditorScreenKt.saveDraft(EditorScreen.kt:91)
	at android.database.sqlite.SQLiteDatabase.acquireReference(SQLiteDatabase.java:530)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:59)
12-20 09:12:46.011  4892  4905 W SQLiteConnectionPool: The connection pool for /data/user/0/com.notesflow.app/databases/notes.db has been unable to grant a connection to thread 2 (main) for 5.2 seconds
            """.trimIndent()
        ),
        SampleLogPreset(
            id = "strictmode_violation",
            title = "StrictMode Alert",
            badge = "STRICT",
            description = "Disk read violation & unclosed cursor on main thread",
            rawLog = """
[ro.product.manufacturer]: [OnePlus]
[ro.product.model]: [CPH2581]
[ro.build.version.release]: [15]
[ro.build.version.sdk]: [35]
MemTotal: 16200000 kB
12-20 11:22:08.504  6112  6112 D StrictMode: StrictMode policy violation; ~duration=142 ms: android.os.strictmode.DiskReadViolation
	at android.os.StrictMode${'$'}AndroidBlockGuardPolicy.onReadFromDisk(StrictMode.java:1680)
	at android.app.ContextImpl.getSharedPreferences(ContextImpl.java:618)
	at com.fitpulse.tracker.SettingsStore.loadProfile(SettingsStore.kt:41)
	at com.fitpulse.tracker.MainActivity.onCreate(MainActivity.kt:33)
12-20 11:22:09.004  6112  6120 E StrictMode: A resource was acquired at attached stack trace but never released. See java.io.Closeable for information on avoiding resource leaks.
	at com.fitpulse.tracker.export.CsvExporter.exportWorkouts(CsvExporter.kt:77)
12-20 11:22:09.110  6112  6112 W Choreographer: Skipped 42 frames! The application may be doing too much work on its main thread.
            """.trimIndent()
        ),
        SampleLogPreset(
            id = "room_migration",
            title = "Room Migration",
            badge = "FATAL",
            description = "IllegalStateException missing migration path 2 -> 3",
            rawLog = """
[ro.product.manufacturer]: [Xiaomi]
[ro.product.model]: [23113RKC6C]
[ro.build.version.release]: [14]
[ro.build.version.sdk]: [34]
MemTotal: 8388608 kB
12-20 14:55:19.302  7721  7721 I RoomInit: Opening database expense_tracker.db (target version 3)
12-20 14:55:19.389  7721  7721 E AndroidRuntime: FATAL EXCEPTION: main
	Process: com.ledgerly.expense, PID: 7721
	java.lang.IllegalStateException: A migration from 2 to 3 was required but not found. Please provide the necessary Migration path via RoomDatabase.Builder.addMigration(Migration ...)
	at androidx.room.RoomOpenHelper.onUpgrade(RoomOpenHelper.kt:99)
	at com.ledgerly.expense.data.LedgerDatabase_Impl.createOpenDelegate(LedgerDatabase_Impl.kt:112)
	at com.ledgerly.expense.di.AppModule.provideDatabase(AppModule.kt:48)
	at com.ledgerly.expense.ui.DashboardViewModel.<init>(DashboardViewModel.kt:27)
            """.trimIndent()
        )
    )
}

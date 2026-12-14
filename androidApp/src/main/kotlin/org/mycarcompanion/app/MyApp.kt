package org.mycarcompanion.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.google.firebase.FirebaseApp
import io.sentry.android.core.SentryAndroid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module
import org.mycarcompanion.androidapp.BuildConfig
import org.mycarcompanion.app.data.supabase.SupabaseConfig
import org.mycarcompanion.app.data.supabase.prewarmSupabaseClient
import org.mycarcompanion.app.di.appModule
import org.mycarcompanion.app.platform.PlatformBillingHandler

class MyApp : Application() {

    companion object {
        /** Set by MainActivity; false means this process was started straight into another activity. */
        @Volatile var mainActivityCreated = false
    }

    override fun onCreate() {
        super.onCreate()

        // FirebaseInitProvider is disabled in the manifest (OEM devices like OnePlus
        // OxygenOS can leave it in a broken partial state where getApps() is non-empty
        // but getInstance() still throws). Force-delete any corrupt default app before
        // re-initializing so we always start from a clean state.
        try {
            FirebaseApp.getApps(this)
                .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                ?.delete()
        } catch (_: Exception) {}
        FirebaseApp.initializeApp(this)

        // Play pre-launch robots run on Firebase Test Lab and launch ProxyBillingActivity cold
        // (no PendingIntent), crashing inside the billing library. Official Test Lab flag.
        val isTestLab = android.provider.Settings.System.getString(
            contentResolver, "firebase.test.lab"
        ) == "true"

        if (BuildConfig.SENTRY_DSN.isNotEmpty()) {
            SentryAndroid.init(this) { options ->
                options.dsn = BuildConfig.SENTRY_DSN
                options.isEnableAutoSessionTracking = !BuildConfig.DEBUG
                options.isAttachScreenshot = true
                options.tracesSampleRate = if (BuildConfig.DEBUG) 1.0 else 0.2
                // Drop ANRs from sideloaded installs — these come from PairIP's license check,
                // not our code. Background ANRs have no viewNames so we check both signals.
                options.beforeSend = io.sentry.SentryOptions.BeforeSendCallback { event, _ ->
                    if (isTestLab) return@BeforeSendCallback null
                    val isSideloaded = event.tags?.get("isSideLoaded") == "true"
                    val isAnr = event.exceptions?.any {
                        it.type == "ApplicationNotResponding"
                    } == true
                    if (isSideloaded && isAnr) return@BeforeSendCallback null
                    val viewNames = event.contexts?.app?.viewNames ?: return@BeforeSendCallback event
                    // Pre-launch robots not flagged as Test Lab still open these library activities
                    // cold, without the extras they need (ANDROID-D, ANDROID-G). A real user always
                    // passes through MainActivity first in the same process.
                    val robotLaunched = !mainActivityCreated && viewNames.any {
                        it.endsWith(".ProxyBillingActivity") || it.endsWith(".GmsBarcodeScanningDelegateActivity")
                    }
                    if (robotLaunched || viewNames.any { it.contains("com.pairip.licensecheck") }) null else event
                }
            }
        }

        // Init Supabase config here so the client can be pre-warmed before Compose renders.
        SupabaseConfig.init(
            url = BuildConfig.SUPABASE_URL,
            anonKey = BuildConfig.SUPABASE_ANON_KEY,
        )

        val androidModule = module {
            single<PlatformBillingHandler> { PlayBillingManager(androidContext()) }
        }
        startKoin {
            androidContext(this@MyApp)
            modules(appModule, androidModule)
        }

        // Pre-warm supabaseClient on a background thread. Ktor's HttpClient static
        // initializers (ServiceLoader, reflection) are slow and would ANR the main thread
        // if triggered lazily during the first Compose frame (ANDROID-8).
        CoroutineScope(Dispatchers.IO).launch {
            prewarmSupabaseClient()
        }

        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            MyFirebaseMessagingService.CHANNEL_ID,
            "My Car Companion",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Vehicle reminders and mechanic updates"
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }
}

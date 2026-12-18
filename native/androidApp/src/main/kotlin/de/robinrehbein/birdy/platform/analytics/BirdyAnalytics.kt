package de.robinrehbein.birdy.platform.analytics

import android.content.Context
import android.os.Bundle
import android.util.Log
import de.robinrehbein.birdy.platform.Analytics

/**
 * Android [Analytics] bridge: activates Firebase Analytics & Crashlytics via reflection when
 * Firebase SDK + `google-services.json` are present in the build, and cleanly falls back to
 * structured Logcat logging when absent so debug/CI builds always succeed without secrets.
 */
class BirdyAnalytics(
    context: Context?,
    private val logSink: (level: String, tag: String, msg: String, err: Throwable?) -> Unit = defaultLogSink,
) : Analytics {
    private val firebaseAnalytics: Any? = resolveFirebaseAnalytics(context)
    private val firebaseCrashlytics: Any? = resolveFirebaseCrashlytics()
    private val logEventMethod = firebaseAnalytics?.let { runCatching { it.javaClass.getMethod("logEvent", String::class.java, Bundle::class.java) }.getOrNull() }
    private val setUserPropMethod = firebaseAnalytics?.let { runCatching { it.javaClass.getMethod("setUserProperty", String::class.java, String::class.java) }.getOrNull() }
    private val crashLogMethod = firebaseCrashlytics?.let { runCatching { it.javaClass.getMethod("log", String::class.java) }.getOrNull() }
    private val crashRecordMethod = firebaseCrashlytics?.let { runCatching { it.javaClass.getMethod("recordException", Throwable::class.java) }.getOrNull() }

    val isFirebaseActive: Boolean get() = firebaseAnalytics != null

    override fun logEvent(name: String, params: Map<String, Any?>) {
        val fa = firebaseAnalytics
        if (fa != null) {
            runCatching {
                val bundle = Bundle().apply {
                    for ((k, v) in params) {
                        when (v) {
                            null -> Unit
                            is Int -> putLong(k, v.toLong())
                            is Long -> putLong(k, v)
                            is Double -> putDouble(k, v)
                            is Float -> putDouble(k, v.toDouble())
                            is Boolean -> putString(k, v.toString())
                            else -> putString(k, v.toString())
                        }
                    }
                }
                logEventMethod?.invoke(fa, name, bundle)
            }.onFailure { err ->
                logSink("W", TAG, "Firebase logEvent failed for $name, falling back to log", err)
            }
        }
        val formatted = if (params.isEmpty()) name else "$name ${params.entries.joinToString(", ") { "${it.key}=${it.value}" }}"
        logSink("D", TAG, formatted, null)
    }

    override fun setUserProperty(name: String, value: String?) {
        val fa = firebaseAnalytics
        if (fa != null) {
            runCatching {
                setUserPropMethod?.invoke(fa, name, value)
            }
        }
        logSink("D", TAG, "user_property $name=$value", null)
    }

    override fun recordNonFatal(message: String, throwable: Throwable?) {
        val fc = firebaseCrashlytics
        if (fc != null) {
            runCatching {
                crashLogMethod?.invoke(fc, message)
                if (throwable != null) {
                    crashRecordMethod?.invoke(fc, throwable)
                }
            }
        }
        logSink("W", TAG, "non_fatal: $message", throwable)
    }

    companion object {
        private const val TAG = "BirdyAnalytics"

        private val defaultLogSink: (String, String, String, Throwable?) -> Unit = { level, tag, msg, err ->
            when (level) {
                "W" -> if (err != null) Log.w(tag, msg, err) else Log.w(tag, msg)
                else -> Log.d(tag, msg)
            }
        }

        private fun resolveFirebaseAnalytics(context: Context?): Any? {
            if (context == null) return null
            return runCatching {
                val appClass = Class.forName("com.google.firebase.FirebaseApp")
                val getApps = appClass.getMethod("getApps", Context::class.java)
                val apps = getApps.invoke(null, context) as? List<*>
                if (apps.isNullOrEmpty()) return null
                val faClass = Class.forName("com.google.firebase.analytics.FirebaseAnalytics")
                val getInstance = faClass.getMethod("getInstance", Context::class.java)
                getInstance.invoke(null, context)
            }.getOrNull()
        }

        private fun resolveFirebaseCrashlytics(): Any? = runCatching {
            val fcClass = Class.forName("com.google.firebase.crashlytics.FirebaseCrashlytics")
            val getInstance = fcClass.getMethod("getInstance")
            getInstance.invoke(null)
        }.getOrNull()
    }
}

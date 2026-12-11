package com.example.fivecardsrummy.data

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.fivecardsrummy.BuildConfig
import com.google.firebase.installations.FirebaseInstallations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class DeviceMetadata(
    val phoneName: String,
    val brand: String,
    val manufacturer: String,
    val model: String,
    val deviceType: String,
    val osVersion: String,
    val sdkInt: Int,
    val appVersion: String,
    val appBuildNumber: Int
)

object DeviceIdProvider {
    private const val TAG = "DeviceIdProvider"
    private const val FIREBASE_FID_TIMEOUT_MS = 2500L
    private const val PREFS_NAME = "five_card_rummy_prefs"
    private const val KEY_DEVICE_ID = "app_device_id"
    private const val KEY_IS_FIREBASE_FID = "is_firebase_fid"
    private const val KEY_IS_CANONICAL_RECOVERED = "is_canonical_recovered"

    suspend fun resolveFirebaseDeviceId(context: Context): String {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_DEVICE_ID, null)?.trim()
        val isFid = prefs.getBoolean(KEY_IS_FIREBASE_FID, false)
        val isCanonical = prefs.getBoolean(KEY_IS_CANONICAL_RECOVERED, false)
        if (!cached.isNullOrEmpty() && (isCanonical || isFid)) {
            return cached
        }

        val firebaseId = try {
            withTimeoutOrNull(FIREBASE_FID_TIMEOUT_MS) {
                FirebaseInstallations.getInstance().id.await()?.trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseInstallations unavailable, using persistent device UUID", e)
            null
        }

        if (!firebaseId.isNullOrEmpty() && firebaseId.length <= 128) {
            prefs.edit()
                .putString(KEY_DEVICE_ID, firebaseId)
                .putBoolean(KEY_IS_FIREBASE_FID, true)
                .apply()
            return firebaseId
        }

        return getCachedOrLocalDeviceId(appContext)
    }

    fun persistCanonicalDeviceId(context: Context, canonicalId: String) {
        val cleaned = canonicalId.trim().take(128)
        if (cleaned.isEmpty()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_DEVICE_ID, cleaned)
            .putBoolean(KEY_IS_CANONICAL_RECOVERED, true)
            .apply()
    }

    fun getCachedOrLocalDeviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim()
        if (!existing.isNullOrEmpty() && existing.length <= 128) {
            return existing
        }
        val generated = UUID.randomUUID().toString()
        prefs.edit()
            .putString(KEY_DEVICE_ID, generated)
            .putBoolean(KEY_IS_FIREBASE_FID, false)
            .apply()
        return generated
    }

    fun collectDeviceMetadata(context: Context): DeviceMetadata {
        val appContext = context.applicationContext
        val config = appContext.resources.configuration
        val deviceType = if (config.smallestScreenWidthDp >= 600) "tablet" else "phone"
        val brand = Build.BRAND.orEmpty().trim().take(64).ifEmpty { "unknown" }
        val manufacturer = Build.MANUFACTURER.orEmpty().trim().take(64).ifEmpty { "unknown" }
        val model = Build.MODEL.orEmpty().trim().take(64).ifEmpty { "unknown" }
        val phoneName = resolvePhoneName(appContext, brand, model)

        return DeviceMetadata(
            phoneName = phoneName,
            brand = brand,
            manufacturer = manufacturer,
            model = model,
            deviceType = deviceType,
            osVersion = Build.VERSION.RELEASE.orEmpty().trim().take(32).ifEmpty { "unknown" },
            sdkInt = Build.VERSION.SDK_INT,
            appVersion = BuildConfig.VERSION_NAME.trim().take(32),
            appBuildNumber = BuildConfig.VERSION_CODE
        )
    }

    private fun resolvePhoneName(context: Context, brand: String, model: String): String {
        val globalDeviceName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            runCatching {
                Settings.Global.getString(
                    context.contentResolver,
                    Settings.Global.DEVICE_NAME
                )
            }.getOrNull()?.trim().orEmpty()
        } else {
            ""
        }

        if (globalDeviceName.isNotEmpty() && !globalDeviceName.equals("unknown", ignoreCase = true)) {
            return globalDeviceName.take(64)
        }

        val combined = when {
            model.equals("unknown", ignoreCase = true) -> brand
            brand.equals("unknown", ignoreCase = true) -> model
            model.startsWith(brand, ignoreCase = true) -> model
            else -> "$brand $model"
        }
        return combined.trim().take(64).ifEmpty { "unknown" }
    }
}

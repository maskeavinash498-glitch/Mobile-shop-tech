package com.example

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import androidx.core.location.LocationManagerCompat
import java.security.MessageDigest
import java.security.SecureRandom

private const val PREFS_NAME = "gourinandan_prefs"
private const val KEY_LANG = "lang"
private const val KEY_OWNER_PIN_SALT = "owner_pin_salt"
private const val KEY_OWNER_PIN_HASH = "owner_pin_hash"

fun loadSavedLanguage(context: Context): AppLanguage {
  val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  val saved = prefs.getString(KEY_LANG, null)
  return AppLanguage.entries.firstOrNull { it.code == saved } ?: AppLanguage.MARATHI
}

fun saveSelectedLanguage(context: Context, lang: AppLanguage) {
  context.applicationContext
    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .edit()
    .putString(KEY_LANG, lang.code)
    .apply()
}

class DeviceOfferBridge(appContext: Context) {
  private val context = appContext.applicationContext
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val locationManager =
    context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

  private var activeListener: LocationListener? = null

  fun getSavedLanguage(): AppLanguage = loadSavedLanguage(context)

  fun saveLanguage(lang: AppLanguage) = saveSelectedLanguage(context, lang)

  fun hasStandaloneOwnerPin(): Boolean =
    !prefs.getString(KEY_OWNER_PIN_HASH, null).isNullOrBlank() &&
      !prefs.getString(KEY_OWNER_PIN_SALT, null).isNullOrBlank()

  fun setStandaloneOwnerPin(pin: String) {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
    val hash = hashPin(pin.trim(), salt)
    prefs.edit().putString(KEY_OWNER_PIN_SALT, saltB64).putString(KEY_OWNER_PIN_HASH, hash).apply()
  }

  fun verifyStandaloneOwnerPin(pin: String): Boolean {
    val saltB64 = prefs.getString(KEY_OWNER_PIN_SALT, null) ?: return false
    val expectedHash = prefs.getString(KEY_OWNER_PIN_HASH, null) ?: return false
    val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
    return hashPin(pin.trim(), salt) == expectedHash
  }

  private fun hashPin(pin: String, salt: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(salt)
    val hashed = digest.digest(pin.toByteArray(Charsets.UTF_8))
    return Base64.encodeToString(hashed, Base64.NO_WRAP)
  }

  fun isLocationEnabled(): Boolean {
    val lm = locationManager ?: return false
    return LocationManagerCompat.isLocationEnabled(lm)
  }

  @SuppressLint("MissingPermission")
  fun startLocationUpdates(
    onLocation: (Location) -> Unit,
    onPermissionDenied: () -> Unit,
    onGpsDisabled: () -> Unit,
  ) {
    val lm = locationManager
    if (lm == null || !isLocationEnabled()) {
      onGpsDisabled()
      return
    }

    val providers =
      listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { provider ->
        try {
          lm.isProviderEnabled(provider)
        } catch (_: Exception) {
          false
        }
      }

    var bestLastKnown: Location? = null
    for (provider in providers) {
      val loc =
        try {
          lm.getLastKnownLocation(provider)
        } catch (_: SecurityException) {
          onPermissionDenied()
          return
        }
      if (loc != null && (bestLastKnown == null || loc.time > bestLastKnown.time)) {
        bestLastKnown = loc
      }
    }
    if (bestLastKnown != null) {
      onLocation(bestLastKnown)
    }

    stopLocationUpdates()
    if (providers.isEmpty()) {
      onGpsDisabled()
      return
    }

    val listener = LocationListener { location -> onLocation(location) }
    activeListener = listener
    try {
      for (provider in providers) {
        lm.requestLocationUpdates(provider, 4_000L, 5f, listener, Looper.getMainLooper())
      }
    } catch (_: SecurityException) {
      activeListener = null
      onPermissionDenied()
    }
  }

  fun stopLocationUpdates() {
    val listener = activeListener ?: return
    try {
      locationManager?.removeUpdates(listener)
    } catch (_: Exception) {}
    activeListener = null
  }

  fun notifyOfferUnlocked(offerText: String) {
    NotificationHelper.showOfferNotification(context, "Gourinandan Mobile Shop", offerText)
    vibrateOnce()
  }

  private fun vibrateOnce() {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator?.vibrate(
          VibrationEffect.createOneShot(200L, VibrationEffect.DEFAULT_AMPLITUDE)
        )
      } else {
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vibrator?.vibrate(VibrationEffect.createOneShot(200L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          @Suppress("DEPRECATION") vibrator?.vibrate(200L)
        }
      }
    } catch (_: Exception) {}
  }
}

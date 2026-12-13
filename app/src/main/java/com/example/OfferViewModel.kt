package com.example

import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppLanguage(val code: String, val label: String) {
  MARATHI("mr", "मराठी"),
  HINDI("hi", "हिंदी"),
  ENGLISH("en", "English"),
}

enum class LocationCheckState {
  IDLE,
  FINDING,
  DENIED,
  GPS_OFF,
  POSITION,
}

sealed interface OffersStreamState {
  data object Loading : OffersStreamState

  data class Success(val offers: List<ShopOffer>) : OffersStreamState

  data class Error(val message: String) : OffersStreamState
}

data class LocalizedCopy(
  val subtitle: String,
  val idle: String,
  val btnCheck: String,
  val btnChecking: String,
  val finding: String,
  val nearShop: String,
  val noOffer: String,
  val farPrefix: String,
  val denied: String,
  val gpsOff: String,
  val note: String,
  val address: String,
  val directionsBtn: String,
  val igTitle: String,
  val igBtn: String,
  val waTitle: String,
  val waBtn: String,
  val waMessage: String,
)

data class LocationUiState(
  val language: AppLanguage = AppLanguage.MARATHI,
  val checkState: LocationCheckState = LocationCheckState.IDLE,
  val started: Boolean = false,
  val distanceMeters: Double? = null,
)

private const val SHOP_LAT = 19.1383
private const val SHOP_LNG = 77.3210
const val SHOP_RADIUS_METERS = 1000.0
const val SHOP_MAPS_QUERY = "N-D1 Matoshree Nagar Main Road CIDCO New Nanded 431603"
const val SHOP_INSTAGRAM_URL = "https://www.instagram.com/gaurinandan_mobile_shop"
const val SHOP_WHATSAPP_NUMBER = "917387196063"

fun copyFor(lang: AppLanguage): LocalizedCopy =
  when (lang) {
    AppLanguage.MARATHI ->
      LocalizedCopy(
        subtitle = "दुकानाजवळ आल्यावर खास ऑफर!",
        idle = "लोकेशन चालू करून ऑफर पहा.",
        btnCheck = "माझ्याजवळ ऑफर आहे का?",
        btnChecking = "लोकेशन तपासत आहे ✅",
        finding = "लोकेशन शोधत आहे...",
        nearShop = "🎉 तुम्ही दुकानाजवळ आहात",
        noOffer = "आज कोणतीही ऑफर नाही.",
        farPrefix = "दुकान तुमच्यापासून इतके दूर आहे. १००० मी. मध्ये आल्यावर ऑफर दिसेल.",
        denied = "लोकेशन मिळाले नाही. कृपया अ‍ॅपला लोकेशन परवानगी द्या.",
        gpsOff = "कृपया फोनचे Location (GPS) चालू करा.",
        note = "हे अ‍ॅप उघडे असतानाच लोकेशन तपासले जाते.",
        address = "📍 दुकानाचा पत्ता: N-D1, मातोश्री नगर, मेन रोड, सिडको, नवीन नांदेड – ४३१६०३",
        directionsBtn = "दिशा पहा (Google Maps)",
        igTitle = "आम्हाला Instagram वर फॉलो करा",
        igBtn = "📸 Instagram उघडा",
        waTitle = "WhatsApp वर संपर्क करा: +91 73871 96063",
        waBtn = "💬 WhatsApp वर मेसेज करा",
        waMessage = "नमस्कार, मला Gourinandan Mobile Shop बद्दल माहिती हवी आहे.",
      )
    AppLanguage.HINDI ->
      LocalizedCopy(
        subtitle = "दुकान के पास आने पर खास ऑफर!",
        idle = "लोकेशन चालू करके ऑफर देखें।",
        btnCheck = "क्या मेरे पास ऑफर है?",
        btnChecking = "लोकेशन जांच रहे हैं ✅",
        finding = "लोकेशन ढूंढ रहे हैं...",
        nearShop = "🎉 आप दुकान के पास हैं",
        noOffer = "आज कोई ऑफर नहीं है।",
        farPrefix = "दुकान आपसे इतनी दूर है। 1000 मीटर के अंदर आने पर ऑफर दिखेगा।",
        denied = "लोकेशन नहीं मिली। कृपया ऐप को लोकेशन की अनुमति दें।",
        gpsOff = "कृपया फोन का Location (GPS) चालू करें।",
        note = "यह ऐप खुला होने पर ही लोकेशन जांची जाती है।",
        address = "📍 दुकान का पता: N-D1, मातोश्री नगर, मेन रोड, सिडको, नया नांदेड – 431603",
        directionsBtn = "रास्ता देखें (Google Maps)",
        igTitle = "हमें Instagram पर फॉलो करें",
        igBtn = "📸 Instagram खोलें",
        waTitle = "WhatsApp पर संपर्क करें: +91 73871 96063",
        waBtn = "💬 WhatsApp पर मैसेज करें",
        waMessage = "नमस्कार, मुझे Gourinandan Mobile Shop के बारे में जानकारी चाहिए।",
      )
    AppLanguage.ENGLISH ->
      LocalizedCopy(
        subtitle = "Special offers when you are near the shop!",
        idle = "Turn on location to see the offer.",
        btnCheck = "Is there an offer near me?",
        btnChecking = "Checking location ✅",
        finding = "Finding your location...",
        nearShop = "🎉 You are near the shop",
        noOffer = "No offer today.",
        farPrefix = "The shop is this far from you. The offer shows within 1000 m.",
        denied = "Could not get location. Please allow location permission for this app.",
        gpsOff = "Please turn on device Location (GPS).",
        note = "Location is checked only while this app is open.",
        address = "📍 Shop address: N-D1, Matoshree Nagar, Main Road, CIDCO, New Nanded – 431603",
        directionsBtn = "Get directions (Google Maps)",
        igTitle = "Follow us on Instagram",
        igBtn = "📸 Open Instagram",
        waTitle = "Contact us on WhatsApp: +91 73871 96063",
        waBtn = "💬 Message on WhatsApp",
        waMessage = "Hello, I would like some information about Gourinandan Mobile Shop.",
      )
  }

fun formatDistance(meters: Double): String =
  if (meters < 1000.0) {
    "${meters.roundToInt()} m"
  } else {
    String.format(Locale.US, "%.1f km", meters / 1000.0)
  }

fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
  val earthRadius = 6_371_000.0
  val rad = Math.PI / 180.0
  val dLat = (lat2 - lat1) * rad
  val dLng = (lng2 - lng1) * rad
  val a =
    sin(dLat / 2) * sin(dLat / 2) +
      cos(lat1 * rad) * cos(lat2 * rad) * sin(dLng / 2) * sin(dLng / 2)
  return 2 * earthRadius * asin(sqrt(a))
}

@OptIn(ExperimentalCoroutinesApi::class)
class OfferViewModel(
  private val repository: OfferDataSource?,
  private val deviceBridge: DeviceOfferBridge,
  val currentUserId: String,
  val isOwner: Boolean,
) : ViewModel() {

  private val _standaloneOwnerUnlocked = MutableStateFlow(false)
  val isOwnerActive: StateFlow<Boolean> =
    if (isOwner) {
      MutableStateFlow(true).asStateFlow()
    } else {
      _standaloneOwnerUnlocked.asStateFlow()
    }

  private val _locationState =
    MutableStateFlow(LocationUiState(language = deviceBridge.getSavedLanguage()))
  val locationState: StateFlow<LocationUiState> = _locationState.asStateFlow()

  val offersStream: StateFlow<OffersStreamState> =
    (if (repository == null) {
        flowOf(OffersStreamState.Success(emptyList()))
      } else {
        isOwnerActive
          .flatMapLatest { ownerMode ->
            if (ownerMode) repository.observeAllOffers() else repository.observeActiveOffers()
          }
          .map<List<ShopOffer>, OffersStreamState> { OffersStreamState.Success(it) }
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing offers", rootError)
            emit(OffersStreamState.Error(rootError.localizedMessage ?: "Failed to load offers"))
          }
      })
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = OffersStreamState.Loading,
      )

  private val _isMutating = MutableStateFlow(false)
  val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

  private var notifiedOnce = false

  fun hasStandaloneOwnerPin(): Boolean = deviceBridge.hasStandaloneOwnerPin()

  fun setupStandaloneOwnerPin(pin: String): Boolean {
    val clean = pin.trim()
    if (clean.length < 4) return false
    deviceBridge.setStandaloneOwnerPin(clean)
    _standaloneOwnerUnlocked.value = true
    return true
  }

  fun unlockStandaloneOwner(pin: String): Boolean {
    val ok = deviceBridge.verifyStandaloneOwnerPin(pin)
    if (ok) _standaloneOwnerUnlocked.value = true
    return ok
  }

  fun lockStandaloneOwner() {
    _standaloneOwnerUnlocked.value = false
  }

  fun selectLanguage(lang: AppLanguage) {
    deviceBridge.saveLanguage(lang)
    _locationState.update { it.copy(language = lang) }
  }

  fun isLocationEnabled(): Boolean = deviceBridge.isLocationEnabled()

  fun onPermissionDenied() {
    deviceBridge.stopLocationUpdates()
    _locationState.update { it.copy(checkState = LocationCheckState.DENIED, started = false) }
  }

  fun startLocationTracking() {
    _locationState.update { it.copy(started = true, checkState = LocationCheckState.FINDING) }
    deviceBridge.startLocationUpdates(
      onLocation = ::onLocationReceived,
      onPermissionDenied = ::onPermissionDenied,
      onGpsDisabled = {
        _locationState.update { it.copy(checkState = LocationCheckState.GPS_OFF, started = false) }
      },
    )
  }

  fun stopLocationUpdates() {
    deviceBridge.stopLocationUpdates()
  }

  private fun onLocationReceived(location: Location) {
    val meters = haversineMeters(location.latitude, location.longitude, SHOP_LAT, SHOP_LNG)
    _locationState.update {
      it.copy(checkState = LocationCheckState.POSITION, distanceMeters = meters)
    }

    val activeOffers =
      (offersStream.value as? OffersStreamState.Success)?.offers?.filter { it.active }.orEmpty()
    if (meters <= SHOP_RADIUS_METERS && activeOffers.isNotEmpty() && !notifiedOnce) {
      notifiedOnce = true
      val firstOffer = activeOffers.first().textFor(_locationState.value.language)
      deviceBridge.notifyOfferUnlocked(firstOffer)
    }
  }

  private fun canMutate(): Boolean = isOwner || _standaloneOwnerUnlocked.value

  fun addOffer(mr: String, hi: String, en: String, onResult: (Result<Unit>) -> Unit) {
    val repo = repository
    if (!canMutate() || repo == null) {
      onResult(Result.failure(SecurityException("Only the shop owner can add offers.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res = repo.addOffer(mr, hi, en)
      _isMutating.value = false
      onResult(res)
    }
  }

  fun updateOffer(
    offerId: String,
    mr: String,
    hi: String,
    en: String,
    active: Boolean,
    onResult: (Result<Unit>) -> Unit,
  ) {
    val repo = repository
    if (!canMutate() || repo == null) {
      onResult(Result.failure(SecurityException("Only the shop owner can edit offers.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res = repo.updateOffer(offerId, mr, hi, en, active)
      _isMutating.value = false
      onResult(res)
    }
  }

  fun toggleOfferActive(offerId: String, active: Boolean, onResult: (Result<Unit>) -> Unit) {
    val repo = repository
    if (!canMutate() || repo == null) {
      onResult(Result.failure(SecurityException("Only the shop owner can update offers.")))
      return
    }
    viewModelScope.launch {
      val res = repo.toggleOfferActive(offerId, active)
      onResult(res)
    }
  }

  fun deleteOffer(offerId: String, onResult: (Result<Unit>) -> Unit) {
    val repo = repository
    if (!canMutate() || repo == null) {
      onResult(Result.failure(SecurityException("Only the shop owner can delete offers.")))
      return
    }
    viewModelScope.launch {
      val res = repo.deleteOffer(offerId)
      onResult(res)
    }
  }

  override fun onCleared() {
    deviceBridge.stopLocationUpdates()
    super.onCleared()
  }

  private companion object {
    const val TAG = "OfferViewModel"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}

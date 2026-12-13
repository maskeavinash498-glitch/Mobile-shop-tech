package com.example

import android.content.Context
import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

const val OWNER_EMAIL = "maskeavinash498@gmail.com"
const val MAX_OFFER_LENGTH = 200

@Keep
@IgnoreExtraProperties
data class ShopOffer(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val mr: String = "",
  val hi: String = "",
  val en: String = "",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun textFor(lang: AppLanguage): String {
    val preferred =
      when (lang) {
        AppLanguage.MARATHI -> mr
        AppLanguage.HINDI -> hi
        AppLanguage.ENGLISH -> en
      }
    return preferred.ifBlank { mr.ifBlank { hi.ifBlank { en } } }
  }
}

interface OfferDataSource {
  fun observeActiveOffers(): Flow<List<ShopOffer>>

  fun observeAllOffers(): Flow<List<ShopOffer>>

  suspend fun addOffer(mr: String, hi: String, en: String): Result<Unit>

  suspend fun updateOffer(
    offerId: String,
    mr: String,
    hi: String,
    en: String,
    active: Boolean,
  ): Result<Unit>

  suspend fun toggleOfferActive(offerId: String, active: Boolean): Result<Unit>

  suspend fun deleteOffer(offerId: String): Result<Unit>
}

class LocalOfferRepository(appContext: Context) : OfferDataSource {
  private val prefs =
    appContext.applicationContext.getSharedPreferences("gourinandan_local_offers", Context.MODE_PRIVATE)
  private val offersState = MutableStateFlow(loadOrSeedOffers())

  override fun observeActiveOffers(): Flow<List<ShopOffer>> =
    offersState.map { list -> list.filter { it.active } }

  override fun observeAllOffers(): Flow<List<ShopOffer>> = offersState

  override suspend fun addOffer(mr: String, hi: String, en: String): Result<Unit> {
    val cleanMr = mr.trim().take(MAX_OFFER_LENGTH)
    val cleanHi = hi.trim().take(MAX_OFFER_LENGTH)
    val cleanEn = en.trim().take(MAX_OFFER_LENGTH)
    if (cleanMr.isEmpty() && cleanHi.isEmpty() && cleanEn.isEmpty()) {
      return Result.failure(IllegalArgumentException("Offer text cannot be empty."))
    }
    val created =
      ShopOffer(
        id = UUID.randomUUID().toString(),
        ownerId = "local_owner",
        mr = cleanMr,
        hi = cleanHi,
        en = cleanEn,
        active = true,
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now(),
      )
    val updated = listOf(created) + offersState.value
    saveOffers(updated)
    offersState.value = updated
    return Result.success(Unit)
  }

  override suspend fun updateOffer(
    offerId: String,
    mr: String,
    hi: String,
    en: String,
    active: Boolean,
  ): Result<Unit> {
    val cleanMr = mr.trim().take(MAX_OFFER_LENGTH)
    val cleanHi = hi.trim().take(MAX_OFFER_LENGTH)
    val cleanEn = en.trim().take(MAX_OFFER_LENGTH)
    if (cleanMr.isEmpty() && cleanHi.isEmpty() && cleanEn.isEmpty()) {
      return Result.failure(IllegalArgumentException("Offer text cannot be empty."))
    }
    val updated =
      offersState.value.map { offer ->
        if (offer.id == offerId) {
          offer.copy(mr = cleanMr, hi = cleanHi, en = cleanEn, active = active, updatedAt = Timestamp.now())
        } else {
          offer
        }
      }
    saveOffers(updated)
    offersState.value = updated
    return Result.success(Unit)
  }

  override suspend fun toggleOfferActive(offerId: String, active: Boolean): Result<Unit> {
    val updated =
      offersState.value.map { offer ->
        if (offer.id == offerId) offer.copy(active = active, updatedAt = Timestamp.now()) else offer
      }
    saveOffers(updated)
    offersState.value = updated
    return Result.success(Unit)
  }

  override suspend fun deleteOffer(offerId: String): Result<Unit> {
    val updated = offersState.value.filterNot { it.id == offerId }
    saveOffers(updated)
    offersState.value = updated
    return Result.success(Unit)
  }

  private fun loadOrSeedOffers(): List<ShopOffer> {
    val raw = prefs.getString(KEY_LOCAL_OFFERS_JSON, null)
    if (raw != null) {
      return runCatching {
        val arr = JSONArray(raw)
        buildList {
          for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            add(
              ShopOffer(
                id = obj.optString("id", UUID.randomUUID().toString()),
                ownerId = "local_owner",
                mr = obj.optString("mr", ""),
                hi = obj.optString("hi", ""),
                en = obj.optString("en", ""),
                active = obj.optBoolean("active", true),
              )
            )
          }
        }
      }.getOrDefault(defaultShopOffers())
    }
    val seeded = defaultShopOffers()
    saveOffers(seeded)
    return seeded
  }

  private fun saveOffers(offers: List<ShopOffer>) {
    val arr = JSONArray()
    offers.forEach { offer ->
      arr.put(
        JSONObject().apply {
          put("id", offer.id)
          put("mr", offer.mr)
          put("hi", offer.hi)
          put("en", offer.en)
          put("active", offer.active)
        }
      )
    }
    prefs.edit().putString(KEY_LOCAL_OFFERS_JSON, arr.toString()).apply()
  }

  private fun defaultShopOffers(): List<ShopOffer> =
    listOf(
      ShopOffer(
        id = "offer_charger_20",
        ownerId = "local_owner",
        mr = "चार्जरवर फ्लॅट २०% सूट",
        hi = "चार्जर पर फ्लैट 20% छूट",
        en = "Charger flat 20 % off",
        active = true,
      ),
      ShopOffer(
        id = "offer_accessories",
        ownerId = "local_owner",
        mr = "टेम्पर्ड ग्लास व बॅक कव्हरवर खास सूट",
        hi = "टेम्पर्ड ग्लास और बैक कवर पर विशेष छूट",
        en = "Special discount on Tempered Glass & Back Cover",
        active = true,
      ),
      ShopOffer(
        id = "offer_new_phone_gift",
        ownerId = "local_owner",
        mr = "नवीन मोबाईल खरेदीवर मोफत आकर्षक गिफ्ट",
        hi = "नए मोबाइल की खरीद पर मुफ्त आकर्षक गिफ्ट",
        en = "Free surprise gift on new smartphone purchase",
        active = true,
      ),
    )

  private companion object {
    const val KEY_LOCAL_OFFERS_JSON = "offers_json"
  }
}

class OfferRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : OfferDataSource {
  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  override fun observeActiveOffers(): Flow<List<ShopOffer>> = flow {
    val uid = requireUserId()
    val path = "offers"
    emitAll(
      db.collection(path)
        .whereEqualTo("active", true)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(ShopOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeAllOffers(): Flow<List<ShopOffer>> = flow {
    val uid = requireUserId()
    val path = "offers"
    emitAll(
      db.collection(path)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(ShopOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override suspend fun addOffer(mr: String, hi: String, en: String): Result<Unit> {
    val cleanMr = mr.trim().take(MAX_OFFER_LENGTH)
    val cleanHi = hi.trim().take(MAX_OFFER_LENGTH)
    val cleanEn = en.trim().take(MAX_OFFER_LENGTH)
    var docPath = "offers"
    return try {
      val uid = requireUserId()
      require(cleanMr.isNotEmpty() || cleanHi.isNotEmpty() || cleanEn.isNotEmpty()) {
        "Offer text cannot be empty."
      }
      val docRef = db.collection("offers").document()
      docPath = docRef.path
      val payload =
        mapOf(
          "ownerId" to uid,
          "mr" to cleanMr,
          "hi" to cleanHi,
          "en" to cleanEn,
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun updateOffer(
    offerId: String,
    mr: String,
    hi: String,
    en: String,
    active: Boolean,
  ): Result<Unit> {
    val cleanMr = mr.trim().take(MAX_OFFER_LENGTH)
    val cleanHi = hi.trim().take(MAX_OFFER_LENGTH)
    val cleanEn = en.trim().take(MAX_OFFER_LENGTH)
    val docPath = "offers/$offerId"
    return try {
      requireUserId()
      require(offerId.isNotBlank()) { "Offer ID must not be blank." }
      require(cleanMr.isNotEmpty() || cleanHi.isNotEmpty() || cleanEn.isNotEmpty()) {
        "Offer text cannot be empty."
      }
      db.collection("offers")
        .document(offerId)
        .update(
          mapOf(
            "mr" to cleanMr,
            "hi" to cleanHi,
            "en" to cleanEn,
            "active" to active,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun toggleOfferActive(offerId: String, active: Boolean): Result<Unit> {
    val docPath = "offers/$offerId"
    return try {
      requireUserId()
      require(offerId.isNotBlank()) { "Offer ID must not be blank." }
      db.collection("offers")
        .document(offerId)
        .update(mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun deleteOffer(offerId: String): Result<Unit> {
    val docPath = "offers/$offerId"
    return try {
      requireUserId()
      require(offerId.isNotBlank()) { "Offer ID must not be blank." }
      db.collection("offers").document(offerId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}

package com.example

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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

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

class OfferRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeActiveOffers(): Flow<List<ShopOffer>> = flow {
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

  fun observeAllOffers(): Flow<List<ShopOffer>> = flow {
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

  suspend fun addOffer(mr: String, hi: String, en: String): Result<Unit> {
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

  suspend fun updateOffer(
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

  suspend fun toggleOfferActive(offerId: String, active: Boolean): Result<Unit> {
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

  suspend fun deleteOffer(offerId: String): Result<Unit> {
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

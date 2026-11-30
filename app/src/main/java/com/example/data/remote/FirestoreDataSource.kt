package com.example.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreDataSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val eventSpacesCollection = firestore.collection("event_spaces")
    private val bookingsCollection = firestore.collection("bookings")
    private val bidsCollection = firestore.collection("bids")

    suspend fun saveEventSpace(spaceId: String, spaceData: Map<String, Any>): Result<Unit> {
        return try {
            eventSpacesCollection.document(spaceId).set(spaceData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getEventSpaces(): Result<List<Map<String, Any>>> {
        return try {
            val snapshot = eventSpacesCollection.get().await()
            val list = snapshot.documents.map { doc ->
                doc.data.orEmpty() + ("id" to doc.id)
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun streamEventSpaces(): Flow<List<Map<String, Any>>> = callbackFlow {
        val listener = eventSpacesCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.documents.map { doc ->
                    doc.data.orEmpty() + ("id" to doc.id)
                }
                trySend(list)
            }
        }
        awaitClose { listener.remove() }
    }
}

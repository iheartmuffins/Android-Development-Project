package com.example.data.remote

import android.net.Uri
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StorageDataSource(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    private val storageRef = storage.reference

    suspend fun uploadVenueCover(imageUri: Uri): Result<String> {
        return try {
            val fileName = "venue_covers/${UUID.randomUUID()}.jpg"
            val imageRef = storageRef.child(fileName)
            imageRef.putFile(imageUri).await()
            val downloadUrl = imageRef.downloadUrl.await()
            Result.success(downloadUrl.toString())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

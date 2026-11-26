package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CatalogueItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogueDao {
    @Query("SELECT * FROM catalogue_items ORDER BY createdAt DESC")
    fun observeAllItems(): Flow<List<CatalogueItemEntity>>

    @Query("SELECT * FROM catalogue_items WHERE spaceId = :spaceId ORDER BY createdAt DESC")
    fun observeItemsForSpace(spaceId: Long): Flow<List<CatalogueItemEntity>>

    @Query("SELECT * FROM catalogue_items WHERE spaceId = :spaceId ORDER BY createdAt DESC")
    suspend fun getItemsForSpaceOnce(spaceId: Long): List<CatalogueItemEntity>

    @Query("SELECT * FROM catalogue_items WHERE id = :id")
    fun observeItemById(id: Long): Flow<CatalogueItemEntity?>

    @Query("SELECT * FROM catalogue_items WHERE id = :id")
    suspend fun getItemByIdOnce(id: Long): CatalogueItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: CatalogueItemEntity): Long

    @Update
    suspend fun updateItem(item: CatalogueItemEntity)

    @Delete
    suspend fun deleteItem(item: CatalogueItemEntity)

    @Query("DELETE FROM catalogue_items WHERE spaceId = :spaceId")
    suspend fun deleteItemsForSpace(spaceId: Long)

    @Query("UPDATE catalogue_items SET isDisabled = :isDisabled WHERE id = :id")
    suspend fun updateDisabledStatus(id: Long, isDisabled: Boolean)

    @Query("SELECT COUNT(*) FROM catalogue_items")
    suspend fun countItems(): Int
}

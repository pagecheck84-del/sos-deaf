package com.example.sosdeaf.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "friends")
data class Friend(@PrimaryKey val slot: Int, val name: String = "دوست ${'$'}slot", val phone: String = "")

@Entity(tableName = "messages")
data class AutoMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val isDefault: Boolean = false
)

@Entity(tableName = "addresses")
data class SavedAddress(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double
)

@Dao
interface SosDao {
    @Query("SELECT * FROM friends ORDER BY slot") fun friends(): Flow<List<Friend>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putFriend(friend: Friend)
    @Query("SELECT * FROM messages ORDER BY id") fun messages(): Flow<List<AutoMessage>>
    @Insert suspend fun addMessage(message: AutoMessage): Long
    @Update suspend fun updateMessage(message: AutoMessage)
    @Delete suspend fun deleteMessage(message: AutoMessage)
    @Query("UPDATE messages SET isDefault=0") suspend fun clearDefault()
    @Query("UPDATE messages SET isDefault=1 WHERE id=:id") suspend fun markDefault(id: Long)
    @Query("SELECT * FROM addresses ORDER BY id") fun addresses(): Flow<List<SavedAddress>>
    @Insert suspend fun addAddress(address: SavedAddress): Long
    @Update suspend fun updateAddress(address: SavedAddress)
    @Delete suspend fun deleteAddress(address: SavedAddress)
}

@Database(entities = [Friend::class, AutoMessage::class, SavedAddress::class], version = 1, exportSchema = false)
abstract class SosDatabase : RoomDatabase() {
    abstract fun dao(): SosDao
}

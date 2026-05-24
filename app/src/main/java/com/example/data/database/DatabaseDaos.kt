package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun registerUser(user: UserEntity)
}

@Dao
interface AnalysisDao {
    @Query("SELECT * FROM saved_analyses WHERE userId = :userId ORDER BY timestamp DESC")
    fun getSavedAnalysesFlow(userId: String): Flow<List<SavedAnalysisEntity>>

    @Query("SELECT * FROM saved_analyses WHERE userId = :userId ORDER BY timestamp DESC")
    suspend fun getSavedAnalyses(userId: String): List<SavedAnalysisEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAnalysis(analysis: SavedAnalysisEntity): Long

    @Query("DELETE FROM saved_analyses WHERE id = :id")
    suspend fun deleteAnalysis(id: Long)
}

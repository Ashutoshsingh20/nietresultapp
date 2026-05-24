package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val username: String,
    val passwordHash: String,
    val name: String = ""
)

@Entity(tableName = "saved_analyses")
data class SavedAnalysisEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val name: String,
    
    // File Names
    val studentFileName: String?,
    val facultyFileName: String?,
    val resultFileName: String?,

    // Headers
    val studentHeaders: List<String>?,
    val facultyHeaders: List<String>?,
    val resultHeaders: List<String>?,

    // Spreadsheet row contents
    val studentRows: List<Map<String, String>>?,
    val facultyRows: List<Map<String, String>>?,
    val resultRows: List<Map<String, String>>?,

    // Column Mappings
    val studentMapping: Map<String, String>?,
    val facultyMapping: Map<String, String>?,
    val resultMapping: Map<String, String>?,

    // Configurations & Thresholds
    val lowThreshold: Double,
    val highThreshold: Double,
    val internalPassingPercent: Double,
    val externalPassingPercent: Double,
    val displayMode: String,
    val cgpaScale: String,
    val customMaxCgpa: Double,
    val subjectSpecificPassingPercent: Map<String, Double>?,

    val timestamp: Long
)

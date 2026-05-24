package com.example.data.database

import androidx.room.TypeConverter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class DatabaseConverters {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    
    private val mapListType = Types.newParameterizedType(
        List::class.java,
        Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
    )
    private val mapAdapter = moshi.adapter<List<Map<String, String>>>(mapListType)

    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val stringListAdapter = moshi.adapter<List<String>>(stringListType)

    private val stringMapType = Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
    private val stringMapAdapter = moshi.adapter<Map<String, String>>(stringMapType)

    private val stringDoubleMapType = Types.newParameterizedType(Map::class.java, String::class.java, Double::class.java)
    private val stringDoubleMapAdapter = moshi.adapter<Map<String, Double>>(stringDoubleMapType)

    @TypeConverter
    fun fromMapList(value: List<Map<String, String>>?): String? {
        return value?.let { mapAdapter.toJson(it) }
    }

    @TypeConverter
    fun toMapList(value: String?): List<Map<String, String>>? {
        return value?.let { mapAdapter.fromJson(it) }
    }

    @TypeConverter
    fun fromStringList(value: List<String>?): String? {
        return value?.let { stringListAdapter.toJson(it) }
    }

    @TypeConverter
    fun toStringList(value: String?): List<String>? {
        return value?.let { stringListAdapter.fromJson(it) }
    }

    @TypeConverter
    fun fromStringMap(value: Map<String, String>?): String? {
        return value?.let { stringMapAdapter.toJson(it) }
    }

    @TypeConverter
    fun toStringMap(value: String?): Map<String, String>? {
        return value?.let { stringMapAdapter.fromJson(it) }
    }

    @TypeConverter
    fun fromStringDoubleMap(value: Map<String, Double>?): String? {
        return value?.let { stringDoubleMapAdapter.toJson(it) }
    }

    @TypeConverter
    fun toStringDoubleMap(value: String?): Map<String, Double>? {
        return value?.let { stringDoubleMapAdapter.fromJson(it) }
    }
}

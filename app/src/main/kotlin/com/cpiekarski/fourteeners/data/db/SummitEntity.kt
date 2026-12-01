package com.cpiekarski.fourteeners.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "register")
data class SummitEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "_id")
    val id: Long? = null,
    @ColumnInfo(name = "mnt_name")
    val mountainName: String? = null,
    @ColumnInfo(name = "mnt_range")
    val mountainRange: String? = null,
    @ColumnInfo(name = "start_time")
    val startTime: String? = null,
    @ColumnInfo(name = "end_time")
    val endTime: String? = null,
    @ColumnInfo(name = "start_elevation")
    val startElevation: Int? = null,
    @ColumnInfo(name = "end_elevation")
    val endElevation: Int? = null,
    @ColumnInfo(name = "peek_elevation")
    val peekElevation: Int? = null,
    @ColumnInfo(name = "start_location")
    val startLocation: String? = null,
    @ColumnInfo(name = "end_location")
    val endLocation: String? = null,
    @ColumnInfo(name = "distance")
    val distance: String? = null,
    @ColumnInfo(name = "summit")
    val summit: Int? = null,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "proof")
    val proof: String? = null
)

package com.cpiekarski.fourteeners.data

import com.cpiekarski.fourteeners.utils.Mountain

data class SummitDraft(
    val peak: Mountain,
    val summited: Boolean,
    val startTime: String,
    val endTime: String? = null,
    val notes: String? = null,
    val proofPath: String? = null,
    val distance: String? = null,
    val startLatitude: Double? = null,
    val startLongitude: Double? = null,
    val startAccuracyMeters: Int? = null
)

data class Progress(
    val uniqueSummits: Int,
    val totalSummits: Int,
    val lastSummitName: String?,
    val lastSummitDate: String? = null
)

data class SummitDetail(
    val id: Long,
    val name: String,
    val range: String,
    val elevationFeet: Int,
    val summited: Boolean,
    val startTime: String?,
    val endTime: String?,
    val notes: String?,
    val proofPath: String?
)

data class SummitRecord(
    val id: Long,
    val name: String,
    val range: String,
    val elevationFeet: Int,
    val summited: Boolean,
    val startTime: String?
)

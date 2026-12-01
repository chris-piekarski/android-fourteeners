package com.cpiekarski.fourteeners.data

import com.cpiekarski.fourteeners.data.db.SummitDao
import com.cpiekarski.fourteeners.data.db.SummitEntity

class SummitRepository(
    private val dao: SummitDao,
    private val catalog: PeakCatalog
) {
    suspend fun save(draft: SummitDraft): Boolean {
        val peak = catalog.peak(draft.peak.getName(), draft.peak.getRange()) ?: return false
        dao.insert(
            SummitEntity(
                mountainName = peak.getName(),
                mountainRange = peak.getRange(),
                startTime = draft.startTime,
                endTime = draft.endTime,
                peekElevation = peak.getElevation(),
                startLocation = locationTuple(draft),
                distance = draft.distance,
                summit = if (draft.summited) 1 else 0,
                notes = draft.notes?.takeIf { it.isNotBlank() },
                proof = draft.proofPath
            )
        )
        return true
    }

    suspend fun progress(): Progress {
        val last = dao.lastSummit()
        return Progress(
            uniqueSummits = dao.countUniqueSummits(),
            totalSummits = dao.countSummits(),
            lastSummitName = last?.mountainName,
            lastSummitDate = last?.startTime
        )
    }

    suspend fun detail(id: Long): SummitDetail? {
        val row = dao.byId(id) ?: return null
        return SummitDetail(
            id = row.id ?: id,
            name = row.mountainName.orEmpty(),
            range = row.mountainRange.orEmpty(),
            elevationFeet = row.peekElevation ?: 0,
            summited = row.summit == 1,
            startTime = row.startTime,
            endTime = row.endTime,
            notes = row.notes,
            proofPath = row.proof
        )
    }

    suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    suspend fun records(): List<SummitRecord> {
        return dao.all().map { row ->
            SummitRecord(
                id = row.id ?: 0L,
                name = row.mountainName.orEmpty(),
                range = row.mountainRange.orEmpty(),
                elevationFeet = row.peekElevation ?: 0,
                summited = row.summit == 1,
                startTime = row.startTime
            )
        }
    }

    private fun locationTuple(draft: SummitDraft): String? {
        val latitude = draft.startLatitude ?: return null
        val longitude = draft.startLongitude ?: return null
        val accuracy = draft.startAccuracyMeters ?: return null
        return "$latitude;$longitude;$accuracy"
    }
}

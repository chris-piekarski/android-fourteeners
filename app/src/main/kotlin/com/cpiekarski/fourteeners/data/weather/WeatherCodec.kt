package com.cpiekarski.fourteeners.data.weather

import org.json.JSONArray
import org.json.JSONObject

object WeatherCodec {
    fun hourlyJson(slots: List<HourSlot>): String {
        val array = JSONArray()
        slots.forEach { slot ->
            array.put(JSONObject().apply {
                put("time", slot.timeMillis)
                putNullable("tempF", slot.tempF)
                putNullable("windMph", slot.windMph)
                putNullable("gustMph", slot.gustMph)
                putNullable("precipPercent", slot.precipPercent)
                put("sky", slot.sky ?: "")
            })
        }
        return array.toString()
    }

    fun hourly(json: String): List<HourSlot> {
        val array = JSONArray(json)
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            HourSlot(
                timeMillis = item.getLong("time"),
                tempF = item.optionalInt("tempF"),
                windMph = item.optionalInt("windMph"),
                gustMph = item.optionalInt("gustMph"),
                precipPercent = item.optionalInt("precipPercent"),
                sky = item.optString("sky").ifBlank { null }
            )
        }
    }

    fun dailyJson(days: List<DaySlot>): String {
        val array = JSONArray()
        days.forEach { day ->
            array.put(JSONObject().apply {
                put("date", day.date)
                putNullable("highF", day.highF)
                putNullable("lowF", day.lowF)
                putNullable("windMph", day.windMph)
                putNullable("precipPercent", day.precipPercent)
                put("fromNws", day.fromNws)
            })
        }
        return array.toString()
    }

    fun daily(json: String): List<DaySlot> {
        val array = JSONArray(json)
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            DaySlot(
                date = item.getString("date"),
                highF = item.optionalInt("highF"),
                lowF = item.optionalInt("lowF"),
                windMph = item.optionalInt("windMph"),
                precipPercent = item.optionalInt("precipPercent"),
                fromNws = item.optBoolean("fromNws")
            )
        }
    }

    private fun JSONObject.putNullable(name: String, value: Int?) {
        if (value == null) put(name, JSONObject.NULL) else put(name, value)
    }

    private fun JSONObject.optionalInt(name: String): Int? {
        if (!has(name) || isNull(name)) return null
        return getInt(name)
    }
}

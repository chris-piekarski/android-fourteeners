package com.cpiekarski.fourteeners.activities

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.register.RegisterEntry
import com.cpiekarski.fourteeners.utils.Mountains
import com.cpiekarski.fourteeners.utils.RegisterDate
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Calendar
import java.util.Locale

class AddBagActivity : Activity(), AdapterView.OnItemSelectedListener {
    private lateinit var rangeSpinner: Spinner
    private lateinit var peakSpinner: Spinner
    private lateinit var dateView: TextView
    private lateinit var startView: TextView
    private lateinit var endView: TextView
    private lateinit var notesView: EditText
    private lateinit var summitedBox: CheckBox

    private val startDate = RegisterDate()
    private var endDate: RegisterDate? = null
    private var dateSet = false
    private var startTimeSet = false
    private var endTimeSet = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_bag)

        rangeSpinner = findViewById(R.id.ranges_spinner)
        peakSpinner = findViewById(R.id.peak_spinner)
        dateView = findViewById(R.id.date)
        startView = findViewById(R.id.start_time)
        endView = findViewById(R.id.end_time)
        notesView = findViewById(R.id.notes)
        summitedBox = findViewById(R.id.summited)

        val ranges = Mountains.getInstance(this).getRanges()
        rangeSpinner.adapter = spinnerAdapter(ranges)
        rangeSpinner.onItemSelectedListener = this
        if (ranges.isEmpty()) {
            peakSpinner.adapter = spinnerAdapter(emptyArray())
        }
    }

    fun cancelAddPeak(view: View) {
        finish()
    }

    fun addAddPeak(view: View) {
        val peak = peakSpinner.selectedItem as? String
        val range = rangeSpinner.selectedItem as? String
        if (peak.isNullOrBlank() || range.isNullOrBlank()) {
            toast(R.string.choose_a_peak)
            return
        }
        if (!dateSet) {
            toast(R.string.choose_a_date)
            return
        }

        val mountain = Mountains.getInstance(this).getMountain(peak, range)
        if (mountain == null) {
            toast(R.string.choose_a_peak)
            return
        }

        val entry = RegisterEntry(this)
        entry.setMountain(mountain)
        entry.setSummit(if (summitedBox.isChecked) SUMMITED else ATTEMPTED)
        entry.setPeekElevation(mountain.getElevation())
        entry.setStartTime(startDate.getStrDate())
        if (endTimeSet) {
            entry.setEndTime(ensureEndDate().getStrDate())
        }
        val notes = notesView.text.toString().trim()
        if (notes.isNotEmpty()) {
            entry.setNotes(notes)
        }

        if (!entry.createEntry()) {
            toast(R.string.save_failed)
            return
        }

        val message = if (summitedBox.isChecked) {
            getString(R.string.saved_summit, mountain.getName())
        } else {
            getString(R.string.saved_attempt, mountain.getName())
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
        if (parent?.id != R.id.ranges_spinner) return
        val range = parent.getItemAtPosition(position) as? String ?: return
        val names = Mountains.getInstance(this).getNamesInRange(range) ?: emptyArray()
        peakSpinner.adapter = spinnerAdapter(names)
    }

    override fun onNothingSelected(parent: AdapterView<*>?) {
    }

    fun showStartTimePickerDialog(view: View) {
        if (!dateSet) {
            toast(R.string.choose_a_date)
            return
        }
        TimePickerDialog(
            this,
            { _, hour, minute ->
                startDate.setTime(hour, minute, 0)
                startTimeSet = true
                startView.text = displayTime(startDate)
            },
            startDate.getIntField(Calendar.HOUR_OF_DAY),
            startDate.getIntField(Calendar.MINUTE),
            false
        ).show()
    }

    fun showEndTimePickerDialog(view: View) {
        if (!dateSet) {
            toast(R.string.choose_a_date)
            return
        }
        val end = ensureEndDate()
        TimePickerDialog(
            this,
            { _, hour, minute ->
                end.setTime(hour, minute, 0)
                endTimeSet = true
                endView.text = displayTime(end)
            },
            end.getIntField(Calendar.HOUR_OF_DAY),
            end.getIntField(Calendar.MINUTE),
            false
        ).show()
    }

    fun showDatePickerDialog(view: View) {
        DatePickerDialog(
            this,
            { _, year, month, day ->
                startDate.setDate(month, day, year)
                if (!startTimeSet) {
                    startDate.setTime(0, 0, 0)
                }
                endDate?.setDate(month, day, year)
                dateSet = true
                dateView.text = displayDate(startDate)
            },
            startDate.getIntField(Calendar.YEAR),
            startDate.getIntField(Calendar.MONTH),
            startDate.getIntField(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun sendGetProofIntent(view: View) {
        toast(R.string.photo_not_yet)
    }

    @Throws(IOException::class)
    fun copy(src: File, dst: File) {
        FileInputStream(src).use { inStream ->
            FileOutputStream(dst).use { outStream ->
                val inChannel = inStream.channel
                val outChannel = outStream.channel
                inChannel.transferTo(0, inChannel.size(), outChannel)
            }
        }
    }

    fun getPath(uri: Uri): String? {
        return null
    }

    fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val height = options.outHeight
        val width = options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2

            while (halfHeight / inSampleSize > reqHeight && halfWidth / inSampleSize > reqWidth) {
                inSampleSize *= 2
            }
        }

        return inSampleSize
    }

    private fun ensureEndDate(): RegisterDate {
        val existing = endDate
        if (existing != null) return existing
        val created = RegisterDate(startDate.getStrDate())
        endDate = created
        return created
    }

    private fun spinnerAdapter(items: Array<String>): ArrayAdapter<String> {
        return ArrayAdapter(this, android.R.layout.simple_spinner_item, items).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    private fun displayDate(date: RegisterDate): String {
        val month = date.getIntField(Calendar.MONTH) + 1
        val day = date.getIntField(Calendar.DAY_OF_MONTH)
        val year = date.getIntField(Calendar.YEAR)
        return "$month/$day/$year"
    }

    private fun displayTime(date: RegisterDate): String {
        return String.format(
            Locale.US,
            "%d:%02d",
            date.getIntField(Calendar.HOUR_OF_DAY),
            date.getIntField(Calendar.MINUTE)
        )
    }

    private fun toast(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val SUMMITED = 1
        private const val ATTEMPTED = 0
    }
}

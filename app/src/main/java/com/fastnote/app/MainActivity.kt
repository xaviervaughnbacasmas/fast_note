package com.fastnote.app

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.fastnote.app.databinding.ActivityMainBinding
import com.fastnote.app.databinding.BottomSheetNoteBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var dbRef: DatabaseReference
    private lateinit var noteAdapter: NoteAdapter
    private val notesList = mutableListOf<Note>()

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (!isGranted) {
                Toast.makeText(this, "Notifications disabled. Goal alarms won't sound.", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser
        if (currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        requestNotificationPermissionIfNeeded()

        binding.tvSubtitle.text = currentUser.email ?: "Your goals & timed reminders"

        binding.btnThemeToggle.text = if (ThemeHelper.isDarkMode(this)) "Light" else "Dark"
        binding.btnThemeToggle.setOnClickListener {
            ThemeHelper.toggleTheme(this)
        }

        dbRef = FirebaseDatabase.getInstance().getReference("notes").child(currentUser.uid)

        noteAdapter = NoteAdapter(
            notes = notesList,
            onToggleComplete = { note, isCompleted ->
                note.id?.let { id ->
                    dbRef.child(id).child("isCompleted").setValue(isCompleted)
                    if (isCompleted) cancelAlarm(id)
                }
            },
            onDeleteClick = { note ->
                confirmAndDeleteNote(note)
            }
        )

        binding.rvNotes.layoutManager = LinearLayoutManager(this)
        binding.rvNotes.adapter = noteAdapter
        binding.rvNotes.setHasFixedSize(true)

        binding.fabAddNote.setOnClickListener {
            showCreateNoteSheet()
        }

        binding.btnLogout.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Log Out")
                .setMessage("Sign out of ${currentUser.email}?")
                .setPositiveButton("Log Out") { _, _ ->
                    auth.signOut()
                    startActivity(Intent(this, LoginActivity::class.java))
                    finish()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        loadNotes()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun showCreateNoteSheet() {
        val dialog = BottomSheetDialog(this)
        val sheetBinding = BottomSheetNoteBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)

        var selectedAlarmMillis: Long? = null

        sheetBinding.btnPickAlarm.setOnClickListener {
            val c = Calendar.getInstance()
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    TimePickerDialog(
                        this,
                        { _, hour, minute ->
                            c.set(year, month, day, hour, minute, 0)
                            if (c.timeInMillis <= System.currentTimeMillis()) {
                                Toast.makeText(this, "Cannot set alarm in the past.", Toast.LENGTH_SHORT).show()
                                selectedAlarmMillis = null
                                sheetBinding.tvSelectedAlarm.text = "No alarm set"
                            } else {
                                selectedAlarmMillis = c.timeInMillis
                                val sdf = SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault())
                                sheetBinding.tvSelectedAlarm.text = "Goal due: ${sdf.format(c.time)}"
                            }
                        },
                        c.get(Calendar.HOUR_OF_DAY),
                        c.get(Calendar.MINUTE),
                        false
                    ).show()
                },
                c.get(Calendar.YEAR),
                c.get(Calendar.MONTH),
                c.get(Calendar.DAY_OF_MONTH)
            ).apply {
                datePicker.minDate = System.currentTimeMillis() - 1000
            }.show()
        }

        sheetBinding.btnSheetSave.setOnClickListener {
            val title = sheetBinding.etSheetTitle.text.toString().trim()
            val content = sheetBinding.etSheetContent.text.toString().trim()

            if (title.isEmpty()) {
                Toast.makeText(this, "Please enter a title for your goal.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val noteId = dbRef.push().key ?: return@setOnClickListener
            val note = Note(
                id = noteId,
                title = title,
                content = content,
                alarmTimeMillis = selectedAlarmMillis,
                isCompleted = false
            )

            dbRef.child(noteId).setValue(note)
                .addOnSuccessListener {
                    selectedAlarmMillis?.let { time ->
                        scheduleGoalAlarm(noteId, title, content, time)
                    }
                    Toast.makeText(this, "Goal saved!", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }

        dialog.show()
    }

    private fun loadNotes() {
        dbRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                notesList.clear()
                for (child in snapshot.children) {
                    val note = child.getValue(Note::class.java)
                    if (note != null) {
                        notesList.add(note)
                    }
                }
                notesList.reverse()
                noteAdapter.notifyDataSetChanged()
                binding.tvEmptyState.visibility = if (notesList.isEmpty()) View.VISIBLE else View.GONE
                binding.tvGoalCount.text = if (notesList.size == 1) "1 Note" else "${notesList.size} Notes"
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@MainActivity, "Database error: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun scheduleGoalAlarm(noteId: String, title: String, content: String, triggerTime: Long) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            Toast.makeText(this, "Please grant Exact Alarm permission to schedule goals.", Toast.LENGTH_LONG).show()
            return
        }

        val intent = Intent(this, AlarmReceiver::class.java).apply {
            putExtra("NOTE_TITLE", title)
            putExtra("NOTE_CONTENT", content)
            putExtra("NOTIFICATION_ID", noteId.hashCode())
        }

        val pendingIntent = PendingIntent.getBroadcast(
            this,
            noteId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
    }

    private fun cancelAlarm(noteId: String) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            noteId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    private fun confirmAndDeleteNote(note: Note) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete Goal")
            .setMessage("Are you sure you want to delete \"${note.title}\"? This will also cancel its alarm.")
            .setPositiveButton("Delete") { _, _ ->
                note.id?.let { id ->
                    cancelAlarm(id)
                    dbRef.child(id).removeValue().addOnSuccessListener {
                        Toast.makeText(this, "Goal deleted", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
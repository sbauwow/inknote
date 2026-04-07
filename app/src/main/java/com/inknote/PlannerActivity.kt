package com.inknote

import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PlannerActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_planner)

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<Button>(R.id.btnDailyPlan).setOnClickListener {
            openTemplate("daily-plan", TaskParser.dailyPlanTemplate())
        }

        findViewById<Button>(R.id.btnJournal).setOnClickListener {
            openTemplate("journal", TaskParser.dailyJournalTemplate())
        }

        findViewById<Button>(R.id.btnWeeklyReview).setOnClickListener {
            openTemplate("weekly-review", TaskParser.weeklyReviewTemplate())
        }

        findViewById<Button>(R.id.btnAllTemplates).setOnClickListener {
            startActivity(Intent(this, TemplatesActivity::class.java))
        }

        loadBoard()
    }

    override fun onResume() {
        super.onResume()
        loadBoard()
    }

    private fun loadBoard() {
        // Frog
        val frog = TaskParser.todaysFrog()
        val frogText: TextView = findViewById(R.id.frogText)
        if (frog != null) {
            frogText.text = frog.text
            frogText.setOnClickListener { openNote(frog.sourceFile) }
        } else {
            frogText.text = "No frog set. Mark a task with [!] or create a Daily Plan."
            frogText.setOnClickListener(null)
        }

        // ABCDE board
        val tasksByPriority = TaskParser.tasksByPriority()
        val containers = mapOf(
            'A' to findViewById<LinearLayout>(R.id.tasksA),
            'B' to findViewById<LinearLayout>(R.id.tasksB),
            'C' to findViewById<LinearLayout>(R.id.tasksC),
            'D' to findViewById<LinearLayout>(R.id.tasksD),
            'E' to findViewById<LinearLayout>(R.id.tasksE)
        )

        var totalOpen = 0
        var totalA = 0

        containers.forEach { (priority, container) ->
            container.removeAllViews()
            val tasks = tasksByPriority[priority] ?: emptyList()
            if (priority == 'A') totalA = tasks.size
            totalOpen += tasks.size

            if (tasks.isEmpty()) {
                val tv = TextView(this).apply {
                    text = "No tasks"
                    textSize = 12f
                    setTextColor(resources.getColor(R.color.eink_secondary, null))
                    setPadding(0, 4, 0, 4)
                }
                container.addView(tv)
            } else {
                tasks.forEach { task -> addTaskRow(container, task) }
            }
        }

        // Completed count
        val allTasks = TaskParser.allTasks()
        val doneToday = allTasks.count { it.done }
        val statsText: TextView = findViewById(R.id.statsText)
        statsText.text = "$totalOpen open tasks ($totalA critical)  |  $doneToday completed total"
    }

    private fun addTaskRow(container: LinearLayout, task: TracyTask) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 6, 0, 6)
        }

        val cb = CheckBox(this).apply {
            isChecked = task.done
            setOnCheckedChangeListener { _, _ ->
                TaskParser.toggleTask(task)
                loadBoard()
            }
        }

        val tv = TextView(this).apply {
            text = buildString {
                if (task.isFrog) append("[FROG] ")
                append(task.text)
                append("  (${task.sourceFile.nameWithoutExtension})")
            }
            textSize = 14f
            setTextColor(resources.getColor(
                if (task.done) R.color.eink_secondary else R.color.eink_fg, null
            ))
            if (task.done) {
                paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            }
            setPadding(8, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { openNote(task.sourceFile) }
        }

        row.addView(cb)
        row.addView(tv)
        container.addView(row)
    }

    private fun openNote(file: File) {
        val intent = Intent(this, EditorActivity::class.java)
        intent.putExtra("file_path", file.absolutePath)
        startActivity(intent)
    }

    private fun openTemplate(prefix: String, template: String) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = fmt.format(Date())
        val filename = "$prefix-$today"
        val file = File(NoteStore.notesDir, "$filename.md")
        if (!file.exists()) {
            file.writeText(template)
        }
        openNote(file)
    }
}

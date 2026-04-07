package com.inknote

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Template(
    val name: String,
    val description: String,
    val prefix: String,
    val generator: () -> String,
    val singleton: Boolean = false  // true = no date suffix, reuse same file
)

class TemplatesActivity : AppCompatActivity() {

    private val templates = listOf(
        Template("Daily Plan", "ABCDE priorities, time blocks, frog",
            "daily-plan", { TaskParser.dailyPlanTemplate() }),
        Template("Journal", "Morning gratitude, evening reflection",
            "journal", { TaskParser.dailyJournalTemplate() }),
        Template("Weekly Review", "80/20 analysis, wins, goal progress",
            "weekly-review", { TaskParser.weeklyReviewTemplate() }),
        Template("Goals", "90-day goals with deadlines and key results",
            "goals", { TaskParser.goalsTemplate() }, singleton = true),
        Template("Shopping List", "Organized by aisle with checkboxes",
            "shopping", { TaskParser.shoppingListTemplate() }),
        Template("Meeting Notes", "Agenda, notes, decisions, action items",
            "meeting", { TaskParser.meetingTemplate() }),
        Template("Book Notes", "Key ideas, quotes, how it applies",
            "book", { TaskParser.bookNotesTemplate() }, singleton = true),
        Template("Habit Tracker", "Monthly habit grid with streaks",
            "habits", { TaskParser.habitTrackerTemplate() }),
        Template("Decision Log", "Pros/cons, 10-10-10 analysis",
            "decision", { TaskParser.decisionTemplate() }),
        Template("Workout", "Exercise log with sets, reps, weight",
            "workout", { TaskParser.workoutTemplate() }),
        Template("Project Plan", "Objectives, milestones, tasks, risks",
            "project", { TaskParser.projectTemplate() }, singleton = true),
        Template("Recipe", "Ingredients, instructions, rating",
            "recipe", { TaskParser.recipeTemplate() }, singleton = true),
        Template("Budget", "Monthly income, expenses, savings goals",
            "budget", { TaskParser.budgetTemplate() }),
        Template("Packing List", "Travel checklist by category",
            "packing", { TaskParser.packingTemplate() }, singleton = true),
        Template("Brain Dump", "Get everything out of your head",
            "braindump", { TaskParser.brainDumpTemplate() }),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_templates)

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        val list: RecyclerView = findViewById(R.id.templateList)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = TemplateAdapter(templates) { template ->
            openTemplate(template)
        }
    }

    private fun openTemplate(template: Template) {
        val filename = if (template.singleton) {
            template.prefix
        } else {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            "${template.prefix}-${fmt.format(Date())}"
        }
        val file = File(NoteStore.notesDir, "$filename.md")
        if (!file.exists()) {
            file.writeText(template.generator())
        }
        val intent = Intent(this, EditorActivity::class.java)
        intent.putExtra("file_path", file.absolutePath)
        startActivity(intent)
        finish()
    }
}

class TemplateAdapter(
    private val templates: List<Template>,
    private val onClick: (Template) -> Unit
) : RecyclerView.Adapter<TemplateAdapter.VH>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_template, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val t = templates[position]
        holder.name.text = t.name
        holder.desc.text = t.description
        holder.itemView.setOnClickListener { onClick(t) }
    }

    override fun getItemCount() = templates.size

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.templateName)
        val desc: TextView = view.findViewById(R.id.templateDesc)
    }
}

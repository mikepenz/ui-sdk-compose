package com.mikepenz.uisdk.sample

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mikepenz.uisdk.core.history.UndoStack
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.time.Duration.Companion.milliseconds

/** One task of the sample app. */
data class Task(
    val id: String,
    val title: String,
    val notes: String = "",
    val project: String = "inbox",
    val priority: String = "medium",
    val assignee: String? = null,
    val labels: List<String> = emptyList(),
    val done: Boolean = false,
    val urgent: Boolean = false,
    val progress: Double = 0.0,
    val hours: Double? = null,
    val due: String? = null,
)

/** The screens reachable from the sidebar. */
enum class Screen(val id: String, val label: String, val glyph: String) {
    Tasks("tasks", "Tasks", "☰"),
    Projects("projects", "Projects", "▤"),
    Settings("settings", "Settings", "⚙"),
}

/** Static data the forms offer. */
object Catalog {
    val priorities = listOf(
        ListOption("low", "Low"),
        ListOption("medium", "Medium"),
        ListOption("high", "High"),
        ListOption("critical", "Critical"),
    )
    val people = listOf(
        ListOption("ada", "Ada Lovelace"),
        ListOption("alan", "Alan Turing"),
        ListOption("grace", "Grace Hopper"),
        ListOption("linus", "Linus Torvalds"),
        ListOption("margaret", "Margaret Hamilton"),
    )
    val labels = listOf(
        ListGroup("Type", listOf(ListOption("bug", "Bug"), ListOption("feature", "Feature"), ListOption("chore", "Chore"))),
        ListGroup("Area", listOf(ListOption("ui", "UI"), ListOption("backend", "Backend"), ListOption("docs", "Docs"))),
    )
    val densities = listOf(ListOption("comfortable", "Comfortable"), ListOption("compact", "Compact"), ListOption("cozy", "Cozy"))
    val projects = listOf(
        TreeItemData(
            "work",
            "Work",
            children = listOf(TreeItemData("web", "Website"), TreeItemData("mobile", "Mobile app"), TreeItemData("infra", "Infrastructure")),
        ),
        TreeItemData("personal", "Personal", children = listOf(TreeItemData("home", "Home"), TreeItemData("learning", "Learning"))),
        TreeItemData("inbox", "Inbox"),
    )

    fun personLabel(id: String): String = people.firstOrNull { it.value == id }?.label ?: id

    fun labelName(id: String): String = labels.flatMap { it.items }.firstOrNull { it.value == id }?.label ?: id
}

/** The seed tasks (eight, deterministic ids `t1`…`t8`). */
fun seedTasks(): List<Task> = listOf(
    Task("t1", "Write release notes", project = "web", priority = "high", labels = listOf("docs"), progress = 40.0),
    Task("t2", "Fix login bug", project = "web", priority = "critical", assignee = "grace", labels = listOf("bug"), urgent = true),
    Task("t3", "Design onboarding", project = "mobile", priority = "medium", labels = listOf("ui", "feature"), progress = 10.0),
    Task("t4", "Review pull requests", project = "web", priority = "medium", assignee = "alan"),
    Task("t5", "Update dependencies", project = "infra", priority = "low", labels = listOf("chore"), done = true, progress = 100.0),
    Task("t6", "Plan sprint", project = "work", priority = "medium", assignee = "ada"),
    Task("t7", "Refactor settings", project = "mobile", priority = "low", labels = listOf("ui")),
    Task("t8", "Read a book", project = "learning", priority = "low", progress = 60.0),
)

/** A toast the view model wants shown; the app turns it into a `Toaster` call. */
data class Notice(val title: String, val description: String? = null, val actionLabel: String? = null, val action: (() -> Unit)? = null)

/** App settings edited on the Settings screen. */
data class Settings(
    val density: String = "comfortable",
    val textScale: Double = 100.0,
    val emailDigest: Boolean = true,
    val desktopAlerts: Boolean = false,
    val soundOn: Boolean = false,
)

/**
 * The app state: a plain ViewModel-like class (no framework). Tasks are an immutable list recorded on the SDK's
 * [UndoStack] (`core.history`) so delete/reorder/edit can be undone; everything else is observable UI state.
 */
@Stable
class TasksViewModel(initial: List<Task> = seedTasks(), undoClock: (() -> Long)? = null) {
    private val history =
        if (undoClock != null) UndoStack(initial, groupDelay = 750.milliseconds, clock = undoClock) else UndoStack(initial, groupDelay = 750.milliseconds)

    var tasks: List<Task> by mutableStateOf(initial)
        private set
    var selected: List<String> by mutableStateOf(emptyList())
    var query: String by mutableStateOf("")
    var screen: Screen by mutableStateOf(Screen.Tasks)
    var dark: Boolean by mutableStateOf(false)
    var settings: Settings by mutableStateOf(Settings())
    var checkedProjects: List<String> by mutableStateOf(emptyList())
    var paletteOpen: Boolean by mutableStateOf(false)
    var confirmDelete: List<String>? by mutableStateOf(null)
    var notifier: (Notice) -> Unit = {}

    /** Tasks passing the search text and the checked projects, in list order. */
    val visible: List<Task>
        get() = tasks.filter { t ->
            (query.isBlank() || t.title.contains(query.trim(), ignoreCase = true)) &&
                (checkedProjects.isEmpty() || t.project in checkedProjects)
        }

    /** The single selected task, or `null` when zero or several are selected. */
    val active: Task? get() = selected.singleOrNull()?.let { id -> tasks.firstOrNull { it.id == id } }

    /** Percentage (0..100) of finished tasks. */
    val doneFraction: Double
        get() = if (tasks.isEmpty()) 0.0 else tasks.count { it.done } * 100.0 / tasks.size

    val canUndo: Boolean get() = history.canUndo()
    val canRedo: Boolean get() = history.canRedo()

    private var nextId = 100

    private fun commit(next: List<Task>, group: String? = null) {
        tasks = next
        history.record(next, group)
    }

    /** Adds a task on top and selects it. */
    fun create(title: String): Task {
        val task = Task("n${nextId++}", title.trim().ifEmpty { "Untitled task" })
        history.seal()
        commit(listOf(task) + tasks)
        selected = listOf(task.id)
        return task
    }

    /** Edits one task; consecutive edits of the same task are grouped into one undo step. */
    fun edit(id: String, group: String? = "edit:$id", change: (Task) -> Task) {
        commit(tasks.map { if (it.id == id) change(it) else it }, group)
    }

    /** Marks [ids] done (or not). */
    fun setDone(ids: Collection<String>, done: Boolean) {
        history.seal()
        commit(tasks.map { if (it.id in ids) it.copy(done = done, progress = if (done) 100.0 else it.progress) else it })
    }

    /** Asks for confirmation to delete [ids] (opens the alert dialog). */
    fun requestDelete(ids: List<String>) {
        if (ids.isNotEmpty()) confirmDelete = ids
    }

    /** Deletes [ids] and offers an Undo toast. */
    fun delete(ids: Collection<String>) {
        val removed = tasks.count { it.id in ids }
        if (removed == 0) return
        history.seal()
        commit(tasks.filterNot { it.id in ids })
        selected = selected.filterNot { it in ids }
        notifier(
            Notice(
                title = if (removed == 1) "Task deleted" else "$removed tasks deleted",
                description = "You can undo this.",
                actionLabel = "Undo",
                action = ::undo,
            ),
        )
    }

    /** Applies a new order of (a subset of) the tasks, keeping the others after them. */
    fun reorder(order: List<String>) {
        val byId = tasks.associateBy { it.id }
        val ordered = order.mapNotNull { byId[it] }
        if (ordered.map { it.id } == tasks.filter { it.id in order }.map { it.id }) return
        val rest = tasks.filter { it.id !in order }
        history.seal()
        commit(ordered + rest)
    }

    /** Steps the task history back. */
    fun undo() {
        history.seal()
        history.undo()?.let {
            tasks = it
            selected = selected.filter { id -> tasks.any { t -> t.id == id } }
        }
    }

    /** Steps the task history forward. */
    fun redo() {
        history.redo()?.let { tasks = it }
    }
}

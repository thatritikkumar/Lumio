package com.example.data.notes

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.service.notification.StatusBarNotification
import com.example.data.audio.LumioMediaCoordinator
import com.example.data.audio.LumioMediaNotificationService
import com.example.data.preferences.LumioWidgetStateStore
import com.example.model.ChecklistItemState
import com.example.model.NotesSyncState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified on-device Notes & Productivity Checklist coordinator.
 *
 * Supports three Play-compliant sync channels simultaneously:
 * 1. Live Notification Access sync from Notes & Tasks apps (Google Keep, Samsung Notes,
 *    Google Tasks, Microsoft To Do, Todoist, TickTick, Notion, ColorNote, Any.do, OneNote, etc.).
 * 2. Native Android Share Sheet (ACTION_SEND text/plain) from any Notes app.
 * 3. Two-way Storage Access Framework (.md / .txt) file linking with persistent URI permission
 *    and ContentObserver auto-reload.
 */
object LumioNotesCoordinator {

    private val lock = Any()
    private val _state = MutableStateFlow(NotesSyncState())
    val state: StateFlow<NotesSyncState> = _state.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var onWidgetSyncNeeded: (() -> Unit)? = null

    @Volatile
    private var fileObserver: ContentObserver? = null

    @Volatile
    private var observedUriString: String = ""

    @Volatile
    private var lastInternalFileWriteAt: Long = 0L

    private const val MAX_ITEMS = 40

    private data class ParsedTask(
        val text: String,
        val isDone: Boolean,
        val hasExplicitCheckbox: Boolean,
    )

    private val KNOWN_NOTES_PACKAGES: Map<String, String> = mapOf(
        "com.google.android.keep" to "Google Keep",
        "com.samsung.android.app.notes" to "Samsung Notes",
        "com.samsung.android.app.reminder" to "Reminder",
        "com.google.android.apps.tasks" to "Google Tasks",
        "com.microsoft.todos" to "Microsoft To Do",
        "com.microsoft.office.onenote" to "OneNote",
        "com.todoist" to "Todoist",
        "com.ticktick.task" to "TickTick",
        "notion.id" to "Notion",
        "com.socialnmobile.dictapps.notepad.color.note" to "ColorNote",
        "com.anydo" to "Any.do",
        "com.evernote" to "Evernote",
        "com.automattic.simplenote" to "Simplenote",
        "com.xaviertobin.noted" to "Bundled Notes",
        "net.gsantner.markor" to "Markor",
        "md.obsidian" to "Obsidian",
        "com.standardnotes" to "Standard Notes",
        "net.cozic.joplin" to "Joplin",
        "org.tasks" to "Tasks.org",
        "io.tinbits.memorigi" to "Memorigi",
        "com.trello" to "Trello",
        "com.asana.app" to "Asana",
        "co.mangotechnologies.clickup" to "ClickUp",
        "com.habitrpg.android.habitica" to "Habitica",
        "com.miui.notes" to "Mi Notes",
        "com.oneplus.note" to "OnePlus Notes",
        "com.coloros.note" to "Notes",
        "com.oplus.note" to "Notes",
        "com.android.notes" to "Notes",
        "com.huawei.notepad" to "Notepad",
        "com.zoho.notebook" to "Notebook",
        "com.fluffydelusions.app.enotesclassiclite" to "Notes",
    )

    private val NOTES_PACKAGE_KEYWORDS = listOf(
        "notes", "notepad", "todo", "tasks", "checklist", "reminder", "keep", "onenote", "obsidian",
    )

    private val EXCLUDED_PACKAGES = setOf(
        "android",
        "com.android.systemui",
        "com.android.phone",
        "com.android.mms",
        "com.google.android.apps.messaging",
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.thoughtcrime.securesms",
        "com.facebook.orca",
        "com.instagram.android",
        "com.snapchat.android",
        "com.discord",
        "com.Slack",
        "com.google.android.gm",
        "com.microsoft.office.outlook",
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.amazon.mShop.android.shopping",
        "com.flipkart.android",
        "com.ubercab.eats",
        "com.dd.doordash",
        "com.application.zomato",
        "in.swiggy.android",
    )

    private val CHECKED_REGEX = Regex(
        """^\s*(?:[-*•]\s*)?(?:\[[xX✓✔]]|[☑✅✓✔])\s*(.+)$"""
    )

    private val UNCHECKED_REGEX = Regex(
        """^\s*(?:[-*•]\s*)?(?:\[\s?]|☐|⬜|□)\s*(.+)$"""
    )

    private val BULLET_REGEX = Regex(
        """^\s*(?:[-*•▪▸►]|\d+[.)])\s+(.+)$"""
    )

    private val HEADING_REGEX = Regex(
        """^\s*#{1,3}\s+(.+)$"""
    )

    fun init(context: Context, onWidgetSyncNeeded: (() -> Unit)? = null) {
        val ctx = context.applicationContext
        appContext = ctx
        if (onWidgetSyncNeeded != null) {
            this.onWidgetSyncNeeded = onWidgetSyncNeeded
        }
        val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
        val stored = synchronized(lock) {
            LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted).also {
                _state.value = it
            }
        }
        if (stored.hasLinkedFile) {
            registerFileObserver(ctx, stored.linkedFileUri)
            syncLinkedFileFromDisk(ctx, notifyWidgets = false)
        }
        if (granted) {
            LumioMediaNotificationService.scanActiveNotificationsNow()
        }
    }

    fun currentState(context: Context): NotesSyncState {
        val ctx = context.applicationContext
        appContext = ctx
        val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
        return synchronized(lock) {
            val fresh = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            _state.value = fresh
            fresh
        }
    }

    fun onNotificationListenerStateChanged(context: Context, connected: Boolean) {
        val ctx = context.applicationContext
        appContext = ctx
        val granted = connected || LumioMediaCoordinator.isNotificationAccessGranted(ctx)
        synchronized(lock) {
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            _state.value = current
        }
        notifyWidgets(ctx)
    }

    fun refreshPermissionAndRescan(context: Context, notifyWidgets: Boolean = true): Int {
        val ctx = context.applicationContext
        appContext = ctx
        val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
        val current = synchronized(lock) {
            LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted).also {
                _state.value = it
            }
        }
        var syncedCount = 0
        if (granted) {
            syncedCount += LumioMediaNotificationService.scanActiveNotificationsNow()
        }
        if (current.hasLinkedFile) {
            if (syncLinkedFileFromDisk(ctx, notifyWidgets = false)) {
                syncedCount += 1
            }
        }
        if (notifyWidgets) {
            notifyWidgets(ctx)
        }
        return syncedCount
    }

    fun processActiveNotifications(context: Context, notifications: Array<StatusBarNotification>?): Int {
        if (notifications.isNullOrEmpty()) return 0
        val ctx = context.applicationContext
        var imported = 0
        notifications.forEach { sbn ->
            if (processNotification(ctx, sbn, notifyWidgets = false)) {
                imported++
            }
        }
        if (imported > 0) {
            notifyWidgets(ctx)
        }
        return imported
    }

    fun processNotification(
        context: Context,
        sbn: StatusBarNotification,
        notifyWidgets: Boolean = true,
    ): Boolean {
        val ctx = context.applicationContext
        appContext = ctx
        val pkg = sbn.packageName ?: return false
        if (pkg == ctx.packageName || pkg in EXCLUDED_PACKAGES) return false

        val notification = sbn.notification ?: return false
        // Ignore media sessions and ongoing silent foreground notifications unless from a known Notes app
        val isKnownNotesApp = KNOWN_NOTES_PACKAGES.containsKey(pkg) ||
            NOTES_PACKAGE_KEYWORDS.any { pkg.lowercase(Locale.US).contains(it) }

        val extras = notification.extras ?: return false
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotBlank() } }
            .orEmpty()

        val combinedBody = buildString {
            if (textLines.isNotEmpty()) {
                append(textLines.joinToString("\n"))
            } else if (bigText.isNotBlank()) {
                append(bigText)
            } else if (text.isNotBlank()) {
                append(text)
            }
        }.trim()

        if (title.isBlank() && combinedBody.isBlank()) return false

        // Non-known apps are only considered if they carry explicit checklist or reminder signals
        if (!isKnownNotesApp) {
            val combinedLower = "$title $combinedBody".lowercase(Locale.US)
            val hasExplicitChecklist = combinedBody.contains("[ ]") ||
                combinedBody.contains("[x]") ||
                combinedBody.contains("☐") ||
                combinedBody.contains("☑") ||
                combinedLower.contains("checklist") ||
                combinedLower.contains("task reminder")
            if (!hasExplicitChecklist) return false
        }

        // Skip generic sync/backup status notifications from notes apps
        val noiseCheck = "$title $combinedBody".lowercase(Locale.US)
        if (noiseCheck.contains("syncing") ||
            noiseCheck.contains("backing up") ||
            noiseCheck.contains("backup complete") ||
            noiseCheck.contains("downloading") ||
            noiseCheck.contains("updated successfully")
        ) {
            return false
        }

        val sourceApp = resolveNotesAppName(ctx, pkg)
        val parsedTasks = extractTasksFromNotification(title, combinedBody)
        if (parsedTasks.isEmpty()) return false

        val changed = synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val merged = mergeParsedTasks(
                existing = current.items,
                parsed = parsedTasks,
                sourceLabel = sourceApp,
                isAutoSynced = true,
            )
            val didChange = merged != current.items
            if (!didChange) return@synchronized false

            val updatedTitle = if (
                current.items.isEmpty() &&
                current.listTitle == "My Checklist" &&
                title.isNotBlank() &&
                parsedTasks.size > 1 &&
                title.length <= 36
            ) {
                title
            } else {
                current.listTitle
            }
            val updated = current.copy(
                listTitle = updatedTitle,
                items = merged,
                notificationAccessGranted = granted,
                lastSyncedLabel = "Synced from $sourceApp · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            if (updated.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, updated)
            }
            true
        }

        if (changed && notifyWidgets) {
            notifyWidgets(ctx)
        }
        return changed
    }

    fun importSharedText(
        context: Context,
        subject: String?,
        sharedText: String,
        sourceLabel: String = "Shared Note",
    ): Int {
        val ctx = context.applicationContext
        appContext = ctx
        val (headingTitle, parsedTasks) = parseChecklistDocument(sharedText)
        if (parsedTasks.isEmpty()) return 0

        val addedCount = synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val beforeCount = current.items.size
            val merged = mergeParsedTasks(
                existing = current.items,
                parsed = parsedTasks,
                sourceLabel = sourceLabel,
                isAutoSynced = true,
            )
            val resolvedTitle = subject?.trim()?.takeIf { it.isNotBlank() && it.length <= 40 }
                ?: headingTitle?.takeIf { it.isNotBlank() && it.length <= 40 }
            val newTitle = if (
                resolvedTitle != null &&
                (current.items.isEmpty() || current.listTitle == "My Checklist")
            ) {
                resolvedTitle
            } else {
                current.listTitle
            }

            val updated = current.copy(
                listTitle = newTitle,
                items = merged,
                notificationAccessGranted = granted,
                lastSyncedLabel = "Imported via Share · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            if (updated.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, updated)
            }
            (merged.size - beforeCount).coerceAtLeast(if (merged != current.items) 1 else 0)
        }

        notifyWidgets(ctx)
        return addedCount
    }

    fun linkFile(context: Context, uri: Uri): Boolean {
        val ctx = context.applicationContext
        appContext = ctx
        val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, takeFlags)
        }.onFailure {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }

        val displayName = resolveFileName(ctx, uri)
        val fileText = readTextFromUri(ctx, uri) ?: return false
        val (headingTitle, parsedTasks) = parseChecklistDocument(fileText)

        synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val nonFileItems = current.items.filterNot { it.sourceLabel == "File" }
            val fileItems = if (parsedTasks.isNotEmpty()) {
                mergeParsedTasks(
                    existing = nonFileItems,
                    parsed = parsedTasks,
                    sourceLabel = "File",
                    isAutoSynced = true,
                )
            } else {
                current.items
            }
            val cleanBaseName = displayName.substringBeforeLast('.').trim()
            val newTitle = headingTitle?.takeIf { it.isNotBlank() && it.length <= 40 }
                ?: if (current.listTitle == "My Checklist" && cleanBaseName.isNotBlank()) {
                    cleanBaseName.take(36)
                } else {
                    current.listTitle
                }

            val updated = current.copy(
                listTitle = newTitle,
                items = fileItems,
                linkedFileUri = uri.toString(),
                linkedFileName = displayName,
                notificationAccessGranted = granted,
                lastSyncedLabel = "Linked $displayName · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            // If file was blank and user already had tasks in Lumio, seed the file immediately
            if (parsedTasks.isEmpty() && updated.items.isNotEmpty()) {
                writeBackToLinkedFileInternal(ctx, updated)
            }
        }

        registerFileObserver(ctx, uri.toString())
        notifyWidgets(ctx)
        return true
    }

    fun unlinkFile(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        unregisterFileObserver(ctx)
        synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val updated = current.copy(
                linkedFileUri = "",
                linkedFileName = "",
                lastSyncedLabel = "File unlinked",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
        }
        notifyWidgets(ctx)
    }

    fun syncLinkedFileFromDisk(context: Context, notifyWidgets: Boolean = true): Boolean {
        val ctx = context.applicationContext
        appContext = ctx
        val uriString = synchronized(lock) {
            LumioWidgetStateStore.readNotesState(
                ctx,
                notificationAccessGranted = LumioMediaCoordinator.isNotificationAccessGranted(ctx),
            ).linkedFileUri
        }
        if (uriString.isBlank()) return false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        val fileText = readTextFromUri(ctx, uri) ?: return false
        val (headingTitle, parsedTasks) = parseChecklistDocument(fileText)

        val changed = synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val now = System.currentTimeMillis()
            // Preserve non-file items, replace file-synced items with exact file state
            val nonFileItems = current.items.filterNot { it.sourceLabel == "File" }
            var nextId = (current.items.maxOfOrNull { it.id } ?: 0) + 1
            val existingByLower = current.items.associateBy { it.text.lowercase(Locale.US) }

            val newFileItems = parsedTasks.map { task ->
                val match = existingByLower[task.text.lowercase(Locale.US)]
                ChecklistItemState(
                    id = match?.id ?: nextId++,
                    text = task.text,
                    isDone = task.isDone,
                    sourceLabel = "File",
                    isAutoSynced = true,
                    updatedAtMillis = now,
                )
            }

            // Combine file items first, then any extra non-file items not already present
            val fileKeys = newFileItems.map { it.text.lowercase(Locale.US) }.toSet()
            val combined = (newFileItems + nonFileItems.filter { it.text.lowercase(Locale.US) !in fileKeys })
                .take(MAX_ITEMS)

            val newTitle = headingTitle?.takeIf { it.isNotBlank() && it.length <= 40 }
                ?: current.listTitle

            val didChange = combined != current.items || newTitle != current.listTitle
            val updated = current.copy(
                listTitle = newTitle,
                items = combined,
                notificationAccessGranted = granted,
                lastSyncedLabel = "File synced · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            didChange
        }

        if (changed && notifyWidgets) {
            notifyWidgets(ctx)
        }
        return changed
    }

    fun addTasksFromInput(context: Context, rawInput: String): Int {
        val ctx = context.applicationContext
        appContext = ctx
        val (_, parsedTasks) = parseChecklistDocument(rawInput)
        if (parsedTasks.isEmpty()) return 0

        val addedCount = synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val before = current.items.size
            val merged = mergeParsedTasks(
                existing = current.items,
                parsed = parsedTasks,
                sourceLabel = if (current.hasLinkedFile) "File" else "Manual",
                isAutoSynced = false,
            )
            val updated = current.copy(
                items = merged,
                notificationAccessGranted = granted,
                lastSyncedLabel = "Updated · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            if (updated.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, updated)
            }
            (merged.size - before).coerceAtLeast(0)
        }

        notifyWidgets(ctx)
        return addedCount
    }

    fun updateListMeta(context: Context, title: String, subtitle: String) {
        val ctx = context.applicationContext
        appContext = ctx
        synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val updated = current.copy(
                listTitle = title.trim().ifBlank { "My Checklist" },
                listSubtitle = subtitle.trim(),
                notificationAccessGranted = granted,
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            if (updated.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, updated)
            }
        }
        notifyWidgets(ctx)
    }

    fun toggleItemById(context: Context, itemId: Int): NotesSyncState {
        val ctx = context.applicationContext
        appContext = ctx
        val updated = synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val now = System.currentTimeMillis()
            val newItems = current.items.map { item ->
                if (item.id == itemId) item.copy(isDone = !item.isDone, updatedAtMillis = now) else item
            }
            val next = current.copy(
                items = newItems,
                notificationAccessGranted = granted,
                lastSyncedLabel = "Updated · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, next, synchronous = true)
            _state.value = next
            if (next.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, next)
            }
            next
        }
        notifyWidgets(ctx)
        return updated
    }

    /**
     * Handles direct Home Screen taps:
     * - slotIndex >= 0: toggles the exact visible item at index [slotIndex] (4x4 rows 0..3).
     * - slotIndex == SLOT_FEATURED_4X2 (-2): toggles the featured task displayed on 4x2
     *   (first open item, or first item if all completed).
     * - slotIndex == SLOT_NEXT_OPEN_2X2 (-1): checks off the next open task, or resets all if complete.
     */
    fun toggleItemAtVisibleIndex(context: Context, slotIndex: Int): NotesSyncState {
        val ctx = context.applicationContext
        appContext = ctx
        val updated = synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            if (current.items.isEmpty()) return@synchronized current
            val now = System.currentTimeMillis()
            val newItems = when {
                slotIndex >= 0 -> {
                    val target = current.items.getOrNull(slotIndex) ?: return@synchronized current
                    current.items.map {
                        if (it.id == target.id) it.copy(isDone = !it.isDone, updatedAtMillis = now) else it
                    }
                }
                slotIndex == SLOT_FEATURED_4X2 -> {
                    val target = current.items.firstOrNull { !it.isDone } ?: current.items.first()
                    current.items.map {
                        if (it.id == target.id) it.copy(isDone = !it.isDone, updatedAtMillis = now) else it
                    }
                }
                else -> {
                    val nextOpen = current.items.firstOrNull { !it.isDone }
                    if (nextOpen != null) {
                        current.items.map {
                            if (it.id == nextOpen.id) it.copy(isDone = true, updatedAtMillis = now) else it
                        }
                    } else {
                        current.items.map { it.copy(isDone = false, updatedAtMillis = now) }
                    }
                }
            }
            val next = current.copy(
                items = newItems,
                notificationAccessGranted = granted,
                lastSyncedLabel = "Updated · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, next, synchronous = true)
            _state.value = next
            if (next.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, next)
            }
            next
        }
        notifyWidgets(ctx)
        return updated
    }

    fun editItemText(context: Context, itemId: Int, newText: String) {
        val clean = newText.trim()
        if (clean.isBlank()) return
        val ctx = context.applicationContext
        appContext = ctx
        synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val now = System.currentTimeMillis()
            val updated = current.copy(
                items = current.items.map {
                    if (it.id == itemId) it.copy(text = clean, updatedAtMillis = now) else it
                },
                notificationAccessGranted = granted,
                lastSyncedLabel = "Updated · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            if (updated.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, updated)
            }
        }
        notifyWidgets(ctx)
    }

    fun deleteItem(context: Context, itemId: Int) {
        val ctx = context.applicationContext
        appContext = ctx
        synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val updated = current.copy(
                items = current.items.filterNot { it.id == itemId },
                notificationAccessGranted = granted,
                lastSyncedLabel = "Updated · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            if (updated.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, updated)
            }
        }
        notifyWidgets(ctx)
    }

    fun clearCompleted(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        synchronized(lock) {
            val granted = LumioMediaCoordinator.isNotificationAccessGranted(ctx)
            val current = LumioWidgetStateStore.readNotesState(ctx, notificationAccessGranted = granted)
            val updated = current.copy(
                items = current.items.filterNot { it.isDone },
                notificationAccessGranted = granted,
                lastSyncedLabel = "Cleared completed · ${formatNowTime()}",
            )
            LumioWidgetStateStore.writeNotesState(ctx, updated, synchronous = true)
            _state.value = updated
            if (updated.hasLinkedFile) {
                writeBackToLinkedFileInternal(ctx, updated)
            }
        }
        notifyWidgets(ctx)
    }

    private fun extractTasksFromNotification(title: String, body: String): List<ParsedTask> {
        val (_, bodyTasks) = parseChecklistDocument(body)
        if (bodyTasks.isNotEmpty()) {
            // If body had only 1 line and looks like a time/subtitle (e.g. "Today, 9:00 AM"), use title instead
            if (bodyTasks.size == 1 && title.isNotBlank() && isLikelyTimestampOrMeta(bodyTasks.first().text)) {
                return listOf(ParsedTask(text = title.take(120), isDone = false, hasExplicitCheckbox = false))
            }
            return bodyTasks.take(12)
        }
        if (title.isNotBlank() && !isLikelyTimestampOrMeta(title)) {
            return listOf(ParsedTask(text = title.take(120), isDone = false, hasExplicitCheckbox = false))
        }
        return emptyList()
    }

    private fun parseChecklistDocument(rawText: String): Pair<String?, List<ParsedTask>> {
        val lines = rawText.replace("\r\n", "\n").replace('\r', '\n').split("\n")
        var headingTitle: String? = null
        val tasks = mutableListOf<ParsedTask>()
        val seen = LinkedHashSet<String>()

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isBlank()) continue

            val headingMatch = HEADING_REGEX.matchEntire(trimmed)
            if (headingMatch != null) {
                if (headingTitle == null) {
                    headingTitle = headingMatch.groupValues[1].trim()
                }
                continue
            }

            val parsed = when {
                CHECKED_REGEX.matches(trimmed) -> {
                    val content = CHECKED_REGEX.matchEntire(trimmed)!!.groupValues[1].trim()
                    ParsedTask(content, isDone = true, hasExplicitCheckbox = true)
                }
                UNCHECKED_REGEX.matches(trimmed) -> {
                    val content = UNCHECKED_REGEX.matchEntire(trimmed)!!.groupValues[1].trim()
                    ParsedTask(content, isDone = false, hasExplicitCheckbox = true)
                }
                BULLET_REGEX.matches(trimmed) -> {
                    val content = BULLET_REGEX.matchEntire(trimmed)!!.groupValues[1].trim()
                    ParsedTask(content, isDone = false, hasExplicitCheckbox = false)
                }
                else -> {
                    // Ignore bare separator lines like "---" or "==="
                    if (trimmed.all { it == '-' || it == '=' || it == '_' || it == '*' }) {
                        null
                    } else {
                        ParsedTask(trimmed, isDone = false, hasExplicitCheckbox = false)
                    }
                }
            } ?: continue

            val cleaned = parsed.text.take(120).trim()
            if (cleaned.isBlank()) continue
            val key = cleaned.lowercase(Locale.US)
            if (seen.add(key)) {
                tasks.add(parsed.copy(text = cleaned))
            }
        }
        return headingTitle to tasks
    }

    private fun mergeParsedTasks(
        existing: List<ChecklistItemState>,
        parsed: List<ParsedTask>,
        sourceLabel: String,
        isAutoSynced: Boolean,
    ): List<ChecklistItemState> {
        val now = System.currentTimeMillis()
        val result = existing.toMutableList()
        var nextId = (existing.maxOfOrNull { it.id } ?: 0) + 1

        parsed.forEach { incoming ->
            val matchIndex = result.indexOfFirst {
                it.text.equals(incoming.text, ignoreCase = true)
            }
            if (matchIndex >= 0) {
                val currentItem = result[matchIndex]
                if (incoming.hasExplicitCheckbox && currentItem.isDone != incoming.isDone) {
                    result[matchIndex] = currentItem.copy(
                        isDone = incoming.isDone,
                        updatedAtMillis = now,
                    )
                }
            } else if (result.size < MAX_ITEMS) {
                result.add(
                    ChecklistItemState(
                        id = nextId++,
                        text = incoming.text,
                        isDone = incoming.isDone,
                        sourceLabel = sourceLabel,
                        isAutoSynced = isAutoSynced,
                        updatedAtMillis = now,
                    )
                )
            }
        }
        return result
    }

    private fun registerFileObserver(context: Context, uriString: String) {
        if (uriString.isBlank()) return
        if (observedUriString == uriString && fileObserver != null) return
        unregisterFileObserver(context)
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                super.onChange(selfChange)
                val now = System.currentTimeMillis()
                if (now - lastInternalFileWriteAt < 1200L) return
                syncLinkedFileFromDisk(context, notifyWidgets = true)
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(uri, false, observer)
            fileObserver = observer
            observedUriString = uriString
        }
    }

    private fun unregisterFileObserver(context: Context) {
        fileObserver?.let { obs ->
            runCatching { context.contentResolver.unregisterContentObserver(obs) }
        }
        fileObserver = null
        observedUriString = ""
    }

    private fun readTextFromUri(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
        }
    }.getOrNull()

    private fun writeBackToLinkedFileInternal(context: Context, state: NotesSyncState) {
        if (state.linkedFileUri.isBlank()) return
        val uri = runCatching { Uri.parse(state.linkedFileUri) }.getOrNull() ?: return
        val content = buildString {
            append("# ").append(state.listTitle.ifBlank { "My Checklist" }).append('\n')
            state.items.forEach { item ->
                val marker = if (item.isDone) "[x]" else "[ ]"
                append("- ").append(marker).append(' ').append(item.text).append('\n')
            }
        }
        runCatching {
            lastInternalFileWriteAt = System.currentTimeMillis()
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                    writer.write(content)
                    writer.flush()
                }
            }
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "checklist.md" } ?: "checklist.md"
    }

    private fun resolveNotesAppName(context: Context, packageName: String): String {
        KNOWN_NOTES_PACKAGES[packageName]?.let { return it }
        return runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
        }.getOrNull() ?: "Notes"
    }

    private fun isLikelyTimestampOrMeta(text: String): Boolean {
        val lower = text.trim().lowercase(Locale.US)
        if (lower.length <= 2) return true
        if (lower.matches(Regex("""^\d{1,2}:\d{2}(\s?[ap]m)?$"""))) return true
        return lower == "reminder" ||
            lower == "reminders" ||
            lower == "pinned note" ||
            lower == "tap to view" ||
            lower == "tap to open" ||
            lower == "snoozed" ||
            lower.startsWith("due ") && lower.length < 18
    }

    private fun formatNowTime(): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

    private fun notifyWidgets(context: Context) {
        onWidgetSyncNeeded?.invoke()
            ?: com.example.widget.LumioAppWidgetProvider.syncAllWidgetsAsync(context, fetchWeather = false)
    }

    const val SLOT_NEXT_OPEN_2X2 = -1
    const val SLOT_FEATURED_4X2 = -2
}

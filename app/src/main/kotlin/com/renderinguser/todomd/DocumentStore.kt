package com.renderinguser.todomd

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import dev.todomd.core.EditFailure
import dev.todomd.core.EditResult
import dev.todomd.core.InvalidUtf8Exception
import dev.todomd.core.MarkdownParser
import dev.todomd.core.ParsedDocument
import dev.todomd.core.PendingEdit
import dev.todomd.core.RawEditorText
import dev.todomd.core.SourceFile
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class DocumentUpdateReason { LOADED, EXTERNAL_CHANGE, EDIT_APPLIED, CONFLICT_REFRESH }

/** Result of a raw Markdown editor auto-save/final-save write (PLAN.md §6.3/§7.2). */
sealed interface RawSaveResult {
    data class Saved(
        val before: SourceFile,
        val after: SourceFile,
        val document: ParsedDocument,
    ) : RawSaveResult
    object Unchanged : RawSaveResult
    data class Conflict(val message: String) : RawSaveResult
    data class Error(val message: String) : RawSaveResult
}

/** Hook called after successful writes and theme/accent changes to refresh widgets. */
object WidgetRefresh {
    fun requestRefresh(context: Context, fullUpdate: Boolean = false) {
        TodoWidgetProvider.requestRefresh(context, fullUpdate)
    }
}

/**
 * Owns reading, polling, conflict-safe writing and snapshot state for the current document
 * (PLAN.md §6.2–§6.3). All I/O and parsing runs on one background executor; results are posted
 * back to the main thread through [Listener].
 *
 * Write contract (PLAN.md §5, [PendingEdit]): re-read the current bytes, apply the pending edit
 * with [PendingEdit.applyToFresh] so a concurrent external change is re-anchored or refused
 * with STALE_SNAPSHOT, write `result.after.render()` with SAF mode `"wt"`, update the snapshot
 * and notify widgets. A stale conflict refreshes the snapshot and reports "File changed on
 * disk — refreshed" instead of clobbering the file.
 */
class DocumentStore(context: Context, private val listener: Listener) {
    interface Listener {
        fun onDocumentUpdate(document: ParsedDocument, reason: DocumentUpdateReason)
        fun onNotice(message: String) {}
        fun onError(message: String) {}
        /** Called after a successful write with the exact before/after bytes and label. */
        fun onEditApplied(before: SourceFile, after: SourceFile, description: String) {}
    }

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "todo-md-doc").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val loadGeneration = AtomicLong(0)
    private val pollInFlight = AtomicBoolean(false)
    private val polling = AtomicBoolean(false)

    @Volatile
    private var activeUri: Uri? = null

    @Volatile
    private var closed = false

    // Executor-confined state (only touched inside executor jobs):
    private var snapshotDoc: ParsedDocument? = null
    private var lastBytes: ByteArray? = null
    private var cachedMeta = DocumentMetadata(null, null)
    private var errorNotified = false

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!polling.get()) return
            mainHandler.postDelayed(this, POLL_INTERVAL_MS)
            pollOnce()
        }
    }

    /** Load [uri] on the background executor. Any earlier in-flight load is ignored. */
    fun load(uri: Uri) {
        activeUri = uri
        val generation = loadGeneration.incrementAndGet()
        executor.execute {
            if (generation != loadGeneration.get()) return@execute
            try {
                val bytes = readBytes(uri)
                val source = SourceFile.fromBytes(bytes)
                val doc = MarkdownParser.parse(source)
                val meta = readMetadata(uri)
                snapshotDoc = doc
                lastBytes = bytes
                cachedMeta = meta
                errorNotified = false
                if (generation == loadGeneration.get()) {
                    WidgetRefresh.requestRefresh(appContext)
                    postUpdate(doc, DocumentUpdateReason.LOADED)
                }
            } catch (e: Exception) {
                if (generation == loadGeneration.get()) {
                    errorNotified = true
                    postError(friendlyMessage(e))
                }
            }
        }
    }

    /** Start the lightweight 1-second poll; call from Activity.onResume. */
    fun startPolling() {
        if (polling.compareAndSet(false, true)) {
            mainHandler.post(pollRunnable)
        }
    }

    /** Stop polling; call from Activity.onPause. Zero work happens while stopped/closed. */
    fun stopPolling() {
        polling.set(false)
        mainHandler.removeCallbacks(pollRunnable)
    }

    fun close() {
        closed = true
        polling.set(false)
        mainHandler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
    }

    /**
     * Queue a conflict-safe write for [pending] on the background executor. Returns false when
     * there is no active document.
     */
    fun applyPending(pending: PendingEdit, onApplied: ((ParsedDocument) -> Unit)? = null): Boolean {
        val uri = activeUri ?: return false
        executor.execute {
            val freshSource = try {
                SourceFile.fromBytes(readBytes(uri))
            } catch (e: Exception) {
                notifyErrorOnce(e)
                return@execute
            }
            when (val result = pending.applyToFresh(freshSource)) {
                is EditResult.Success -> {
                    try {
                        val bytes = result.after.toBytes()
                        writeBytes(uri, bytes)
                        snapshotDoc = result.document
                        lastBytes = bytes
                        cachedMeta = readMetadata(uri)
                        errorNotified = false
                        WidgetRefresh.requestRefresh(appContext)
                        if (onApplied != null) post { onApplied(result.document) }
                        postUpdate(result.document, DocumentUpdateReason.EDIT_APPLIED)
                        postEditApplied(result.before, result.after, pending.description)
                    } catch (e: Exception) {
                        notifyErrorOnce(e)
                    }
                }
                is EditResult.Failure -> {
                    if (result.reason == EditFailure.STALE_SNAPSHOT) {
                        reloadAfterConflict(uri)
                    } else if (result.reason != EditFailure.NO_CHANGE) {
                        postNotice(result.message)
                    }
                }
            }
        }
        return true
    }

    /**
     * Save the raw Markdown editor's displayed text (PLAN.md §6.3): re-read the file, verify
     * bytes still match the last known snapshot, convert via [RawEditorText.apply] preserving
     * BOM/EOLs, write, and report the result. Never writes on conflict.
     */
    fun saveRawText(displayText: String, callback: (RawSaveResult) -> Unit): Boolean {
        val uri = activeUri ?: return false
        executor.execute {
            val freshSource = try {
                SourceFile.fromBytes(readBytes(uri))
            } catch (e: Exception) {
                val msg = friendlyMessage(e)
                post { callback(RawSaveResult.Error(msg)) }
                return@execute
            }
            val known = lastBytes
            if (known != null && !freshSource.toBytes().contentEquals(known)) {
                post { callback(RawSaveResult.Conflict(PendingEdit.STALE_MESSAGE)) }
                return@execute
            }
            try {
                val after = RawEditorText.apply(freshSource, displayText)
                if (after.render() == freshSource.render()) {
                    post { callback(RawSaveResult.Unchanged) }
                    return@execute
                }
                val bytes = after.toBytes()
                writeBytes(uri, bytes)
                val doc = MarkdownParser.parse(after)
                if (activeUri != uri) return@execute
                snapshotDoc = doc
                lastBytes = bytes
                cachedMeta = readMetadata(uri)
                errorNotified = false
                WidgetRefresh.requestRefresh(appContext)
                postUpdate(doc, DocumentUpdateReason.EDIT_APPLIED)
                post { callback(RawSaveResult.Saved(freshSource, after, doc)) }
            } catch (e: Exception) {
                val msg = friendlyMessage(e)
                post { callback(RawSaveResult.Error(msg)) }
            }
        }
        return true
    }

    /**
     * Restore exact [previous] bytes if the document still equals [expectedAfter]; otherwise
     * refuse as a stale snapshot, reload the fresh document and notice the user (PLAN.md §5,
     * §7.5).
     */
    fun restoreSnapshot(previous: SourceFile, expectedAfter: SourceFile): Boolean {
        val uri = activeUri ?: return false
        executor.execute {
            try {
                val freshBytes = readBytes(uri)
                val freshSource = SourceFile.fromBytes(freshBytes)
                if (freshSource.render() != expectedAfter.render()) {
                    val freshDoc = MarkdownParser.parse(freshSource)
                    if (activeUri != uri) return@execute
                    snapshotDoc = freshDoc
                    lastBytes = freshBytes
                    cachedMeta = readMetadata(uri)
                    errorNotified = false
                    postNotice(PendingEdit.STALE_MESSAGE)
                    postUpdate(freshDoc, DocumentUpdateReason.CONFLICT_REFRESH)
                    return@execute
                }
                val bytes = previous.toBytes()
                writeBytes(uri, bytes)
                val restoredDoc = MarkdownParser.parse(previous)
                if (activeUri != uri) return@execute
                snapshotDoc = restoredDoc
                lastBytes = bytes
                cachedMeta = readMetadata(uri)
                errorNotified = false
                WidgetRefresh.requestRefresh(appContext)
                postUpdate(restoredDoc, DocumentUpdateReason.EDIT_APPLIED)
            } catch (e: Exception) {
                notifyErrorOnce(e)
            }
        }
        return true
    }

    private fun reloadAfterConflict(uri: Uri) {
        try {
            val freshBytes = readBytes(uri)
            val freshDoc = MarkdownParser.parse(SourceFile.fromBytes(freshBytes))
            if (activeUri != uri) return
            snapshotDoc = freshDoc
            lastBytes = freshBytes
            cachedMeta = readMetadata(uri)
            errorNotified = false
            postNotice(PendingEdit.STALE_MESSAGE)
            postUpdate(freshDoc, DocumentUpdateReason.CONFLICT_REFRESH)
        } catch (e: Exception) {
            notifyErrorOnce(e)
        }
    }

    private fun pollOnce() {
        val uri = activeUri ?: return
        if (!polling.get() || closed) return
        if (!pollInFlight.compareAndSet(false, true)) return
        executor.execute {
            try {
                if (!polling.get() || closed || activeUri != uri) return@execute
                val freshMeta = readMetadata(uri)
                val decision = DocumentSyncRules.pollDecision(snapshotDoc != null, cachedMeta, freshMeta)
                if (decision == PollDecision.SKIP_UNCHANGED) return@execute

                val bytes = try {
                    readBytes(uri)
                } catch (e: Exception) {
                    notifyErrorOnce(e)
                    return@execute
                }
                val previousBytes = lastBytes
                if (previousBytes != null && bytes.contentEquals(previousBytes)) {
                    // Provider metadata was missing/unstable but the bytes are identical.
                    cachedMeta = freshMeta
                    errorNotified = false
                    return@execute
                }
                val source = SourceFile.fromBytes(bytes)
                val doc = MarkdownParser.parse(source)
                if (activeUri != uri) return@execute
                snapshotDoc = doc
                lastBytes = bytes
                cachedMeta = freshMeta
                errorNotified = false
                postUpdate(doc, DocumentUpdateReason.EXTERNAL_CHANGE)
            } catch (e: Exception) {
                notifyErrorOnce(e)
            } finally {
                pollInFlight.set(false)
            }
        }
    }

    private fun readBytes(uri: Uri): ByteArray {
        if (uri.scheme.equals("file", ignoreCase = true) && uri.path != null) {
            return FileInputStream(File(uri.path!!)).use { it.readBytes() }
        }
        return contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw FileNotFoundException("Could not open document")
    }

    private fun writeBytes(uri: Uri, bytes: ByteArray) {
        if (uri.scheme.equals("file", ignoreCase = true) && uri.path != null) {
            FileOutputStream(File(uri.path!!), false).use { it.write(bytes) }
            return
        }
        contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
            ?: throw IOException("Could not open document for writing")
    }

    private fun readMetadata(uri: Uri): DocumentMetadata {
        if (uri.scheme.equals("file", ignoreCase = true) && uri.path != null) {
            val f = File(uri.path!!)
            return DocumentMetadata(f.lastModified(), f.length())
        }
        return try {
            val modifiedColumn: String
            val sizeColumn: String
            if (uri.authority == "media") {
                modifiedColumn = "date_modified"
                sizeColumn = "_size"
            } else {
                modifiedColumn = DocumentsContract.Document.COLUMN_LAST_MODIFIED
                sizeColumn = DocumentsContract.Document.COLUMN_SIZE
            }
            val projection = arrayOf(modifiedColumn, sizeColumn)
            contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return DocumentMetadata(null, null)
                val modifiedIndex = cursor.getColumnIndex(modifiedColumn)
                val sizeIndex = cursor.getColumnIndex(sizeColumn)
                val modified = if (modifiedIndex >= 0 && !cursor.isNull(modifiedIndex)) cursor.getLong(modifiedIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                DocumentMetadata(modified, size)
            } ?: DocumentMetadata(null, null)
        } catch (_: Exception) {
            DocumentMetadata(null, null)
        }
    }

    private fun notifyErrorOnce(e: Throwable) {
        if (errorNotified) return
        errorNotified = true
        postError(friendlyMessage(e))
    }

    private fun friendlyMessage(e: Throwable): String = when (e) {
        is InvalidUtf8Exception -> e.message ?: "Document is not valid UTF-8"
        is SecurityException -> "Permission to access this file was lost. Tap to pick the file again."
        is FileNotFoundException -> "File not found. It may have been moved or deleted. Tap to pick it again."
        else -> e.message?.takeIf { it.isNotBlank() } ?: "Could not access the document."
    }

    private fun post(block: () -> Unit) {
        if (closed) return
        mainHandler.post { if (!closed) block() }
    }

    private fun postUpdate(document: ParsedDocument, reason: DocumentUpdateReason) {
        post { listener.onDocumentUpdate(document, reason) }
    }

    private fun postEditApplied(before: SourceFile, after: SourceFile, description: String) {
        post { listener.onEditApplied(before, after, description) }
    }

    private fun postNotice(message: String) {
        post { listener.onNotice(message) }
    }

    private fun postError(message: String) {
        post { listener.onError(message) }
    }

    companion object {
        const val POLL_INTERVAL_MS = 1_000L
    }
}

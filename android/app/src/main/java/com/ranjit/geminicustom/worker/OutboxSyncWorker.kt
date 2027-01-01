package com.ranjit.geminicustom.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ranjit.geminicustom.GeminiCustomApp
import com.ranjit.geminicustom.data.remote.ChatStreamRequestDto
import com.ranjit.geminicustom.data.remote.SseEvent
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Hardened offline Outbox sync worker.
 * Automatically flushes queued Room `outbox_queue` messages when connectivity returns.
 */
class OutboxSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as GeminiCustomApp
        val db = app.database
        val outboxDao = db.outboxDao()
        val nodeDao = db.chatNodeDao()
        val convDao = db.conversationDao()
        val api = app.apiClient
        val prefs = app.settingsStore.prefs.first()

        val pending = outboxDao.getPending()
        if (pending.isEmpty()) return Result.success()

        var anyRetryNeeded = false

        for (item in pending) {
            outboxDao.markState(item.id, "sending")
            val conv = convDao.getById(item.conversationId)
            val req = ChatStreamRequestDto(
                conversationId = item.conversationId,
                conversationTitle = conv?.title ?: item.prompt.take(48),
                userNodeId = item.userNodeId,
                assistantNodeId = item.assistantNodeId,
                parentNodeId = item.parentNodeId,
                prompt = item.prompt,
                provider = item.provider,
                model = item.model,
                temperamentId = item.temperamentId,
                densityPreset = item.densityPreset,
                projectSlug = conv?.projectSlug,
                isGenesis = item.parentNodeId == null,
            )

            val accumulated = StringBuilder()
            val thoughtAcc = StringBuilder()
            var streamId: String? = null
            var lastSeq = 0
            var delivered = false

            try {
                api.streamChat(prefs.gatewayUrl, prefs.bearerToken, req).collect { evt ->
                    when (evt) {
                        is SseEvent.Opened -> {
                            streamId = evt.streamId
                            lastSeq = evt.seq
                            nodeDao.updateStreamingContent(item.assistantNodeId, accumulated.toString(), "streaming", streamId, lastSeq)
                        }
                        is SseEvent.Manifest -> {
                            lastSeq = evt.seq
                            nodeDao.updateManifest(item.assistantNodeId, evt.json)
                        }
                        is SseEvent.ThoughtDelta -> {
                            lastSeq = evt.seq
                            thoughtAcc.append(evt.text)
                            nodeDao.updateThought(item.assistantNodeId, thoughtAcc.toString())
                        }
                        is SseEvent.ToolEvent -> {
                            lastSeq = evt.seq
                            nodeDao.updateTools(item.assistantNodeId, evt.rawJson)
                        }
                        is SseEvent.TextDelta -> {
                            lastSeq = evt.seq
                            accumulated.append(evt.delta)
                            nodeDao.updateStreamingContent(item.assistantNodeId, accumulated.toString(), "streaming", streamId, lastSeq)
                        }
                        is SseEvent.Error -> {
                            lastSeq = evt.seq
                            val msg = if (accumulated.isEmpty()) "**Gateway Error:** ${evt.message}" else "${accumulated}\n\n**Error:** ${evt.message}"
                            accumulated.clear().append(msg)
                            nodeDao.updateStreamingContent(item.assistantNodeId, msg, "error", streamId, lastSeq)
                            delivered = true
                        }
                        is SseEvent.Completed -> {
                            lastSeq = evt.seq
                            nodeDao.updateStreamingContent(item.assistantNodeId, accumulated.toString(), evt.status, streamId, lastSeq)
                            delivered = true
                        }
                    }
                }

                if (delivered || accumulated.isNotEmpty()) {
                    val cur = nodeDao.getById(item.assistantNodeId)
                    if (cur?.status == "streaming") {
                        nodeDao.updateStreamingContent(item.assistantNodeId, accumulated.toString(), "complete", streamId, lastSeq)
                    }
                    outboxDao.remove(item.id)
                } else {
                    outboxDao.markState(item.id, "failed")
                    anyRetryNeeded = true
                }
            } catch (_: Exception) {
                outboxDao.markState(item.id, "failed")
                nodeDao.updateStreamingContent(
                    item.assistantNodeId,
                    "Queued offline — will send automatically when connected.",
                    "queued",
                    null,
                    0,
                )
                anyRetryNeeded = true
            }
        }

        return if (anyRetryNeeded) Result.retry() else Result.success()
    }

    companion object {
        private const val WORK_NAME = "gc_outbox_sync"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<OutboxSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, req)
        }
    }
}

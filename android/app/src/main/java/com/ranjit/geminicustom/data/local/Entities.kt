package com.ranjit.geminicustom.data.local

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val projectSlug: String? = null,
    val temperamentId: String = "kindred",
    val densityPreset: String = "dense_600k",
    val activeLeafId: String? = null,
    val genesisNodeId: String? = null,
    val pinnedVaultFilesJson: String = "[]",
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val folderName: String? = null,
    val lastScrollIndex: Int = 0,
    val lastScrollOffsetPx: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(
    tableName = "chat_nodes",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [
        Index(value = ["conversationId", "parentId"]),
        Index(value = ["conversationId", "turnIndex"]),
    ],
)
data class ChatNodeEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val parentId: String? = null,
    val siblingIndex: Int = 0,
    val activeChildId: String? = null,
    val turnIndex: Int = 1,
    val role: String, // "user" | "assistant" | "system" | "synthesis"
    val provider: String? = null,
    val model: String? = null,
    val interactionId: String? = null,
    val contentMd: String,
    val thoughtSummary: String? = null,
    val toolEventsJson: String = "[]",
    val contextManifestJson: String? = null,
    val attachmentsJson: String = "[]",
    val isGenesis: Boolean = false,
    val isPinned: Boolean = false,
    val bookmarkLabel: String? = null,
    val status: String = "complete", // "queued" | "streaming" | "complete" | "error" | "cancelled"
    val streamId: String? = null,
    val lastStreamSeq: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Fts4(contentEntity = ChatNodeEntity::class)
@Entity(tableName = "chat_nodes_fts")
data class ChatNodeFts(
    @ColumnInfo(name = "rowid") @PrimaryKey val rowId: Int,
    val contentMd: String,
    val thoughtSummary: String?,
    val bookmarkLabel: String?,
)

@Immutable
@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey val conversationId: String,
    val textMd: String,
    val attachmentsJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(tableName = "outbox_queue")
data class OutboxEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val parentNodeId: String?,
    val userNodeId: String,
    val assistantNodeId: String,
    val prompt: String,
    val provider: String,
    val model: String,
    val temperamentId: String,
    val densityPreset: String,
    val retryCount: Int = 0,
    val state: String = "queued", // "queued" | "sending" | "failed"
    val createdAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(tableName = "vault_files_mirror")
data class VaultFileEntity(
    @PrimaryKey val relPath: String,
    val fileId: String,
    val category: String,
    val title: String,
    val projectSlug: String = "",
    val alwaysInclude: Boolean = false,
    val tokenCount: Int = 0,
    val contentMd: String = "",
    val updatedAt: String = "",
)

@Fts4(contentEntity = VaultFileEntity::class)
@Entity(tableName = "vault_files_fts")
data class VaultFileFts(
    @ColumnInfo(name = "rowid") @PrimaryKey val rowId: Int,
    val title: String,
    val contentMd: String,
)

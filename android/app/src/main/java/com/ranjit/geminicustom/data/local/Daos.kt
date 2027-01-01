package com.ranjit.geminicustom.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE isArchived = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeActive(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ConversationEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(conv: ConversationEntity)

    @Query("UPDATE conversations SET activeLeafId = :leafId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateActiveLeaf(id: String, leafId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE conversations SET lastScrollIndex = :idx, lastScrollOffsetPx = :offset WHERE id = :id")
    suspend fun saveScroll(id: String, idx: Int, offset: Int)

    @Query("UPDATE conversations SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ChatNodeDao {
    @Query("SELECT * FROM chat_nodes WHERE conversationId = :conversationId ORDER BY turnIndex ASC, createdAt ASC")
    fun observeAllInConversation(conversationId: String): Flow<List<ChatNodeEntity>>

    @Query("SELECT * FROM chat_nodes WHERE conversationId = :conversationId ORDER BY turnIndex ASC, createdAt ASC")
    suspend fun getAllInConversation(conversationId: String): List<ChatNodeEntity>

    @Query("SELECT * FROM chat_nodes WHERE status = 'streaming' ORDER BY createdAt DESC")
    suspend fun getStuckStreaming(): List<ChatNodeEntity>

    @Query("SELECT * FROM chat_nodes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ChatNodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(node: ChatNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(nodes: List<ChatNodeEntity>)

    @Query("UPDATE chat_nodes SET activeChildId = :childId WHERE id = :parentId")
    suspend fun setActiveChild(parentId: String, childId: String)

    @Query("UPDATE chat_nodes SET isPinned = :pinned WHERE id = :nodeId")
    suspend fun setPinned(nodeId: String, pinned: Boolean)

    @Query("UPDATE chat_nodes SET contentMd = :content, status = :status, streamId = :streamId, lastStreamSeq = :lastSeq WHERE id = :nodeId")
    suspend fun updateStreamingContent(nodeId: String, content: String, status: String, streamId: String?, lastSeq: Int)

    @Query("UPDATE chat_nodes SET contextManifestJson = :manifestJson WHERE id = :nodeId")
    suspend fun updateManifest(nodeId: String, manifestJson: String)

    @Query("UPDATE chat_nodes SET thoughtSummary = :thought WHERE id = :nodeId")
    suspend fun updateThought(nodeId: String, thought: String)

    @Query("UPDATE chat_nodes SET toolEventsJson = :toolsJson WHERE id = :nodeId")
    suspend fun updateTools(nodeId: String, toolsJson: String)

    @Query(
        """
        SELECT n.* FROM chat_nodes n
        JOIN chat_nodes_fts f ON n.rowid = f.rowid
        WHERE n.conversationId = :conversationId AND f.chat_nodes_fts MATCH :ftsQuery
        ORDER BY n.turnIndex ASC
        """
    )
    suspend fun searchInConversationFts(conversationId: String, ftsQuery: String): List<ChatNodeEntity>

    @Query(
        """
        SELECT n.* FROM chat_nodes n
        JOIN chat_nodes_fts f ON n.rowid = f.rowid
        WHERE f.chat_nodes_fts MATCH :ftsQuery
        ORDER BY n.createdAt DESC LIMIT 40
        """
    )
    suspend fun searchGlobalFts(ftsQuery: String): List<ChatNodeEntity>
}

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts WHERE conversationId = :conversationId LIMIT 1")
    suspend fun get(conversationId: String): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(draft: DraftEntity)

    @Query("DELETE FROM drafts WHERE conversationId = :conversationId")
    suspend fun clear(conversationId: String)
}

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox_queue WHERE state IN ('queued', 'failed') ORDER BY createdAt ASC")
    suspend fun getPending(): List<OutboxEntity>

    @Query("SELECT COUNT(*) FROM outbox_queue WHERE state IN ('queued', 'failed', 'sending')")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: OutboxEntity)

    @Query("DELETE FROM outbox_queue WHERE id = :id")
    suspend fun remove(id: String)

    @Query("UPDATE outbox_queue SET state = :state, retryCount = retryCount + 1 WHERE id = :id")
    suspend fun markState(id: String, state: String)
}

@Dao
interface VaultMirrorDao {
    @Query("SELECT * FROM vault_files_mirror ORDER BY alwaysInclude DESC, category ASC, title ASC")
    fun observeAll(): Flow<List<VaultFileEntity>>

    @Query("SELECT * FROM vault_files_mirror WHERE relPath = :relPath LIMIT 1")
    suspend fun get(relPath: String): VaultFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(files: List<VaultFileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(file: VaultFileEntity)

    @Query("DELETE FROM vault_files_mirror")
    suspend fun clear()
}

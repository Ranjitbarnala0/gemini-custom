package com.ranjit.geminicustom.domain

import androidx.compose.runtime.Immutable
import com.ranjit.geminicustom.data.local.ChatNodeEntity

@Immutable
data class BranchSlot(
    val node: ChatNodeEntity,
    val siblingIndex: Int,
    val siblingCount: Int,
    val siblings: List<String>,
)

/**
 * Pure DAG conversation-tree engine supporting:
 * - Active path resolution (Root -> ActiveLeaf)
 * - Sibling branch metadata (< 2 / 3 > switcher)
 * - Edit & Branch without deleting history
 * - Cross-model regenerate & Synthesis merge
 * - Fork-from-here subtree cloning
 */
object DagNavigator {

    fun buildActivePath(allNodes: List<ChatNodeEntity>, preferredLeafId: String?): List<BranchSlot> {
        if (allNodes.isEmpty()) return emptyList()
        val byId = allNodes.associateBy { it.id }
        val childrenByParent = allNodes.groupBy { it.parentId }

        // Resolve starting root: prefer genesis or earliest null-parent node
        val roots = (childrenByParent[null] ?: emptyList()).sortedWith(compareBy({ it.siblingIndex }, { it.createdAt }))
        if (roots.isEmpty()) return emptyList()

        // Walk upward from preferredLeafId if valid to learn exact preferred child choice at each fork
        val preferredChoice = mutableMapOf<String?, String>()
        if (preferredLeafId != null && byId.containsKey(preferredLeafId)) {
            var cursor: ChatNodeEntity? = byId[preferredLeafId]
            val seen = mutableSetOf<String>()
            while (cursor != null && seen.add(cursor.id)) {
                preferredChoice[cursor.parentId] = cursor.id
                cursor = cursor.parentId?.let { byId[it] }
            }
        }

        val path = mutableListOf<BranchSlot>()
        var currentParent: String? = null
        val visited = mutableSetOf<String>()

        while (true) {
            val siblings = (childrenByParent[currentParent] ?: emptyList())
                .sortedWith(compareBy({ it.siblingIndex }, { it.createdAt }))
            if (siblings.isEmpty()) break

            val chosenId = preferredChoice[currentParent]
                ?: currentParent?.let { byId[it]?.activeChildId }
            val chosen = siblings.firstOrNull { it.id == chosenId } ?: siblings.last()
            if (!visited.add(chosen.id)) break

            path.add(
                BranchSlot(
                    node = chosen,
                    siblingIndex = siblings.indexOfFirst { it.id == chosen.id }.coerceAtLeast(0),
                    siblingCount = siblings.size,
                    siblings = siblings.map { it.id },
                )
            )
            currentParent = chosen.id
        }
        return path
    }

    /** When user switches `< 2 / 3 >` to siblingId, walk down its remembered activeChildId chain to its leaf. */
    fun resolveLeafForNode(allNodes: List<ChatNodeEntity>, startNodeId: String): String {
        val byId = allNodes.associateBy { it.id }
        val childrenByParent = allNodes.groupBy { it.parentId }
        var current = startNodeId
        val seen = mutableSetOf<String>()
        while (seen.add(current)) {
            val children = (childrenByParent[current] ?: emptyList())
                .sortedWith(compareBy({ it.siblingIndex }, { it.createdAt }))
            if (children.isEmpty()) return current
            val preferred = byId[current]?.activeChildId
            current = children.firstOrNull { it.id == preferred }?.id ?: children.last().id
        }
        return current
    }

    fun buildForkNodes(
        allNodes: List<ChatNodeEntity>,
        targetNodeId: String,
        newConversationId: String,
        idFactory: () -> String,
    ): List<ChatNodeEntity> {
        val byId = allNodes.associateBy { it.id }
        val chain = mutableListOf<ChatNodeEntity>()
        var cursor: ChatNodeEntity? = byId[targetNodeId]
        val seen = mutableSetOf<String>()
        while (cursor != null && seen.add(cursor.id)) {
            chain.add(cursor)
            cursor = cursor.parentId?.let { byId[it] }
        }
        chain.reverse()

        var prevNewId: String? = null
        return chain.mapIndexed { index, old ->
            val newId = idFactory()
            val copy = old.copy(
                id = newId,
                conversationId = newConversationId,
                parentId = prevNewId,
                siblingIndex = 0,
                activeChildId = null,
                turnIndex = index + 1,
                isGenesis = index == 0,
                streamId = null,
            )
            prevNewId = newId
            copy
        }
    }
}

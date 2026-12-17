@file:OptIn(ComposeToolingApi::class)

package io.thernal.console.inspector.ui.engine.tree

import androidx.compose.runtime.RecomposeScope
import androidx.compose.runtime.tooling.ComposeToolingApi
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.runtime.tooling.CompositionGroup
import androidx.compose.runtime.tooling.SourceInformation
import androidx.compose.runtime.tooling.parseSourceInformation
import androidx.compose.ui.layout.LayoutInfo
import io.thernal.console.inspector.ui.host.ContentCapture
import kotlin.time.TimeSource

private class PendingNode(
    val key: Any,
    val id: Int,
    val parentId: Int,
    val depth: Int,
    val name: String?,
    val file: String?,
    val isUnderApp: Boolean,
    val isHost: Boolean,
    val group: CompositionGroup,
) {
    val layouts = mutableListOf<LayoutInfo>()
    val childIds = mutableListOf<Int>()
    var firstLayout: LayoutInfo? = null
}

/** [outer] is the group around this one; only tables without names need the way back up. */
private class Frame(
    val group: CompositionGroup,
    val parent: PendingNode?,
    val isRoot: Boolean,
    val outer: Frame? = null,
) {
    /** Whether a layout inside this group, or the group's own, already took its scopes. */
    var isClaimed = false
}

/**
 * Key of a node that has only its layout to go by. The id is the layout node's own and changes when Compose reuses
 * the node for other content; holding the number instead of the node keeps no dead UI alive.
 */
private data class LayoutKey(val semanticsId: Int)

/**
 * Reads slot tables into an [InspectorSnapshot]. Must run on the thread that owns the composition.
 *
 * A table that names its composables gives a node per named composable. One that names none (R8 drops the names when
 * it minifies an app) gives a node per layout instead, since layouts are all that is left to see.
 */
internal object TreeBuilder {
    private const val MAX_NODES = 20_000

    /** [readTexts] gives the texts per `LayoutInfo.semanticsId`; it is only called when a table has no names. */
    fun build(
        tables: List<CompositionData>,
        appTags: Set<String>,
        readTexts: () -> Map<Int, List<String>> = { emptyMap() },
    ): InspectorSnapshot {
        val mark = TimeSource.Monotonic.markNow()
        val nodes = mutableListOf<PendingNode>()
        val idByGroupIdentity = HashMap<Any?, Int>()
        val infoCache = HashMap<String, SourceInformation?>()

        tables.forEachIndexed { index, data ->
            val isNamed = hasNames(data, infoCache)
            val stack = ArrayDeque<Frame>()
            data.compositionGroups.reversed().forEach { stack.addLast(Frame(it, null, isRoot = index == 0)) }
            while (stack.isNotEmpty() && nodes.size < MAX_NODES) {
                val frame = stack.removeLast()
                val owner = if (isNamed) {
                    visit(frame, nodes, idByGroupIdentity, infoCache)
                } else {
                    visitNameless(frame, nodes, idByGroupIdentity)
                }
                val outer = frame.takeIf { !isNamed }
                frame.group.compositionGroups.reversed().forEach { group ->
                    stack.addLast(Frame(group, owner, frame.isRoot, outer))
                }
            }
        }

        val texts = if (nodes.any { it.name == null && it.isUnderApp }) readTexts() else emptyMap()
        val built = nodes.map { toNode(it, appTags, texts) }
        return InspectorSnapshot(
            nodes = built,
            idByKey = built.associate { it.key to it.id },
            idByGroupIdentity = idByGroupIdentity,
            buildMicros = mark.elapsedNow().inWholeMicroseconds,
            subCompositionCount = (tables.size - 1).coerceAtLeast(0),
        )
    }

    /** Whether any group of [data] names the composable it belongs to; with names on, one of the first groups does. */
    private fun hasNames(
        data: CompositionData,
        infoCache: MutableMap<String, SourceInformation?>,
    ): Boolean {
        val stack = ArrayDeque<CompositionGroup>()
        stack.addAll(data.compositionGroups)
        while (stack.isNotEmpty()) {
            val group = stack.removeLast()
            if (callName(infoOf(group, infoCache)) != null) return true
            stack.addAll(group.compositionGroups)
        }
        return false
    }

    private fun infoOf(
        group: CompositionGroup,
        infoCache: MutableMap<String, SourceInformation?>,
    ): SourceInformation? {
        return group.sourceInfo?.let { raw -> infoCache.getOrPut(raw) { parseSourceInformation(raw) } }
    }

    private fun callName(info: SourceInformation?): String? {
        return info?.takeIf { it.isCall }?.functionName
    }

    private fun visit(
        frame: Frame,
        nodes: MutableList<PendingNode>,
        idByGroupIdentity: MutableMap<Any?, Int>,
        infoCache: MutableMap<String, SourceInformation?>,
    ): PendingNode? {
        val group = frame.group
        val info = infoOf(group, infoCache)
        val name = callName(info)?.takeIf { !isGenericName(it) }
        var owner = frame.parent
        if (name != null) {
            owner = addNode(
                frame = frame,
                nodes = nodes,
                key = group.identity ?: group,
                name = name,
                file = info?.sourceFile,
                isHost = name == HOST_NAME,
            )
        }
        owner?.let { named -> identitiesOf(group).forEach { idByGroupIdentity[it] = named.id } }
        (group.node as? LayoutInfo)?.let { layout -> attachLayout(owner, layout, nodes) }
        return owner
    }

    /**
     * Without names a composable shows only through its layouts, so its scopes go to the first layout inside it, or to
     * the layout around it when it has none of its own.
     */
    private fun visitNameless(
        frame: Frame,
        nodes: MutableList<PendingNode>,
        idByGroupIdentity: MutableMap<Any?, Int>,
    ): PendingNode? {
        val layout = frame.group.node as? LayoutInfo
        if (layout == null) {
            // Known even with no layout around it: a scope the tree does not know reads as new structure.
            identitiesOf(frame.group).forEach { idByGroupIdentity[it] = frame.parent?.id ?: -1 }
            return frame.parent
        }
        val created = addNode(
            frame = frame,
            nodes = nodes,
            key = LayoutKey(layout.semanticsId),
            name = null,
            file = null,
            isHost = frame.isRoot && ContentCapture.isHost(layout),
        )
        var claimed: Frame? = frame
        while (claimed != null && !claimed.isClaimed) {
            claimed.isClaimed = true
            identitiesOf(claimed.group).forEach { idByGroupIdentity[it] = created.id }
            claimed = claimed.outer
        }
        attachLayout(created, layout, nodes)
        return created
    }

    private fun addNode(
        frame: Frame,
        nodes: MutableList<PendingNode>,
        key: Any,
        name: String?,
        file: String?,
        isHost: Boolean,
    ): PendingNode {
        val parent = frame.parent
        val created = PendingNode(
            key = key,
            id = nodes.size,
            parentId = parent?.id ?: -1,
            depth = (parent?.depth ?: -1) + 1,
            name = name,
            file = file,
            isUnderApp = !frame.isRoot || parent?.isUnderApp == true || parent?.isHost == true,
            isHost = isHost,
            group = frame.group,
        )
        parent?.childIds?.add(created.id)
        nodes += created
        return created
    }

    /** Many scopes never get an identity, but the group's own slots hold the scope object. */
    private fun identitiesOf(group: CompositionGroup): List<Any?> {
        return listOf(group.identity) + group.data.filterIsInstance<RecomposeScope>()
    }

    private fun attachLayout(
        owner: PendingNode?,
        layout: LayoutInfo,
        nodes: List<PendingNode>,
    ) {
        owner ?: return
        owner.layouts += layout
        var current: PendingNode? = owner
        while (current != null && current.firstLayout == null) {
            current.firstLayout = layout
            current = nodes.getOrNull(current.parentId)
        }
    }

    private fun toNode(
        pending: PendingNode,
        appTags: Set<String>,
        texts: Map<Int, List<String>>,
    ): InspectorNode {
        val name = pending.name
        // Nothing tells a framework layout from the app's own without a name, so all of the app's layouts are shown.
        val isKnownFramework = name != null && isFrameworkNode(name, pending.file, appTags)
        val text = pending.layouts.takeIf { name == null }?.firstNotNullOfOrNull { shownText(texts[it.semanticsId]) }
        return InspectorNode(
            key = pending.key,
            id = pending.id,
            parentId = pending.parentId,
            depth = pending.depth,
            name = name ?: NO_NAME,
            file = pending.file,
            isFramework = !pending.isUnderApp || isKnownFramework,
            isUnderApp = pending.isUnderApp,
            layouts = pending.layouts,
            primaryLayout = pending.firstLayout,
            childIds = pending.childIds,
            group = pending.group,
            isNamed = name != null,
            text = text,
        )
    }
}

/**
 * Function name of `InspectorHost`, the wrapper that surrounds the app content; everything above it belongs to Console,
 * not the app. Matched by name, so keep this in sync when renaming it. Without names the host is found by its layout
 * instead, see [ContentCapture.isHost].
 */
private const val HOST_NAME = "InspectorHost"

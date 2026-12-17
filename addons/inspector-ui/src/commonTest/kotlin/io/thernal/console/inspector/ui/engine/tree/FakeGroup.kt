package io.thernal.console.inspector.ui.engine.tree

import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.runtime.tooling.CompositionGroup
import androidx.compose.ui.layout.LayoutInfo

/** A slot table group as Compose's tooling shows it; also the table itself, whose groups are its [children]. */
internal class FakeGroup(
    private val children: List<FakeGroup> = emptyList(),
    override val sourceInfo: String? = null,
    override val node: LayoutInfo? = null,
    override val identity: Any = Any(),
) : CompositionGroup, CompositionData {
    override val key: Any = 0
    override val data: Iterable<Any?> = emptyList()
    override val compositionGroups: Iterable<CompositionGroup> = children
    override val isEmpty: Boolean = children.isEmpty()
}

internal fun table(vararg groups: FakeGroup): CompositionData {
    return FakeGroup(children = groups.toList())
}

/** The group of a call to [name]; without a name, what is left of it in a build minified by R8. */
internal fun call(
    name: String?,
    vararg children: FakeGroup,
    identity: Any = Any(),
): FakeGroup {
    return FakeGroup(
        children = children.toList(),
        sourceInfo = name?.let { "C($it)10@100L5:App.kt#abc" },
        identity = identity,
    )
}

/** The group of a layout node. */
internal fun node(
    layout: LayoutInfo,
    vararg children: FakeGroup,
): FakeGroup {
    return FakeGroup(children = children.toList(), node = layout)
}

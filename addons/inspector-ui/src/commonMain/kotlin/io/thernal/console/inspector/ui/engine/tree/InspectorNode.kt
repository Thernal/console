package io.thernal.console.inspector.ui.engine.tree

import androidx.compose.runtime.tooling.CompositionGroup
import androidx.compose.ui.layout.LayoutInfo

/**
 * One named composable call in the composition, or one layout where the build carries no names ([isNamed] false, see
 * [TreeBuilder]). [layouts] are the layout nodes it emits directly, [primaryLayout] the first layout node anywhere
 * below it. [text] is what a layout without a name shows, as of the tree build.
 *
 * [group] is only valid while the slot table is unchanged, so it is read right after a refresh.
 */
internal class InspectorNode(
    val key: Any,
    val id: Int,
    val parentId: Int,
    val depth: Int,
    val name: String,
    val file: String?,
    val isFramework: Boolean,
    val isUnderApp: Boolean,
    val layouts: List<LayoutInfo>,
    val primaryLayout: LayoutInfo?,
    val childIds: List<Int>,
    val group: CompositionGroup,
    val isNamed: Boolean = true,
    val text: String? = null,
) {
    /** What the node is called on screen: its name or, without one, the text it shows, in quotes. */
    val label: String get() = text?.let { "\"$it\"" } ?: name
}

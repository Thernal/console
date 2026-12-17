package io.thernal.console.inspector.ui.engine.tree

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LayoutInfo
import androidx.compose.ui.layout.ModifierInfo
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

/** A layout node that is not on screen: [modifier] and its id are all the tree builder reads. */
internal class FakeLayout(
    override val semanticsId: Int,
    private val modifier: Modifier = Modifier,
) : LayoutInfo {
    override val width = 0
    override val height = 0
    override val coordinates: LayoutCoordinates = NoCoordinates
    override val isPlaced = false
    override val parentInfo: LayoutInfo? = null
    override val density = Density(1f)
    override val layoutDirection = LayoutDirection.Ltr
    override val viewConfiguration: ViewConfiguration get() = error("Not read while building a tree")
    override val isAttached = false

    override fun getModifierInfo(): List<ModifierInfo> {
        return modifier.foldIn(emptyList()) { found, element -> found + ModifierInfo(element, coordinates) }
    }
}

private object NoCoordinates : LayoutCoordinates {
    override val size = IntSize.Zero
    override val providedAlignmentLines = emptySet<AlignmentLine>()
    override val parentLayoutCoordinates: LayoutCoordinates? = null
    override val parentCoordinates: LayoutCoordinates? = null
    override val isAttached = false

    override fun windowToLocal(relativeToWindow: Offset) = relativeToWindow

    override fun localToWindow(relativeToLocal: Offset) = relativeToLocal

    override fun localToRoot(relativeToLocal: Offset) = relativeToLocal

    override fun localPositionOf(
        sourceCoordinates: LayoutCoordinates,
        relativeToSource: Offset,
    ) = relativeToSource

    override fun localBoundingBoxOf(
        sourceCoordinates: LayoutCoordinates,
        clipBounds: Boolean,
    ) = Rect.Zero

    override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
}

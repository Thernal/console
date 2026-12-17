package io.thernal.console.inspector.ui.view.inspector

import io.thernal.console.inspector.ui.engine.tree.FakeLayout
import io.thernal.console.inspector.ui.engine.tree.InspectorSnapshot
import io.thernal.console.inspector.ui.engine.tree.TreeBuilder
import io.thernal.console.inspector.ui.engine.tree.node
import io.thernal.console.inspector.ui.engine.tree.table
import io.thernal.console.inspector.ui.host.ContentCapture
import io.thernal.console.inspector.ui.view.inspector.model.InspectorRowModel
import kotlin.test.Test
import kotlin.test.assertEquals

/** The tab's tree in a build without composable names. */
class NamelessTreeTest {
    private val snapshot: InspectorSnapshot = TreeBuilder.build(
        tables = listOf(
            table(
                node(
                    FakeLayout(semanticsId = 1, modifier = ContentCapture.modifier),
                    node(
                        FakeLayout(semanticsId = 2),
                        node(FakeLayout(semanticsId = 3)),
                        node(FakeLayout(semanticsId = 4)),
                    ),
                ),
            ),
        ),
        appTags = emptySet(),
        readTexts = { mapOf(3 to listOf("Pay now")) },
    )

    private fun rows(query: String): List<InspectorRowModel> {
        return TreeRows.build(
            snapshot = snapshot,
            hideFramework = true,
            collapsed = emptySet(),
            query = query,
            counts = emptyMap(),
            selectedKey = null,
        )
    }

    @Test
    fun `the rows are the app's layouts and the search finds them by the text they show`() {
        assertEquals(listOf("None" to 0, "\"Pay now\"" to 1, "None" to 1), rows(query = "").map { it.name to it.depth })
        assertEquals(listOf("\"Pay now\""), rows(query = "pay").map { it.name })
    }

    @Test
    fun `the copied tree says that the names are missing`() {
        assertEquals(
            "This build carries no composable names: layouts only\nNone\n  \"Pay now\" ×2\n  None\n",
            TreeExporter.export(snapshot = snapshot, hideFramework = true, counts = mapOf(2 to 2)),
        )
    }
}

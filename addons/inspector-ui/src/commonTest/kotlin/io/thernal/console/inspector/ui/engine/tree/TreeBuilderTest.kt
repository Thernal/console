package io.thernal.console.inspector.ui.engine.tree

import androidx.compose.runtime.tooling.CompositionData
import io.thernal.console.inspector.ui.host.ContentCapture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TreeBuilderTest {
    private val host = FakeLayout(semanticsId = HOST_ID, modifier = ContentCapture.modifier)

    /** The same screen with its names and as R8 leaves it: Console's box, the host, a column with two texts. */
    private fun screen(hasNames: Boolean): CompositionData {
        fun name(text: String): String? {
            return text.takeIf { hasNames }
        }
        val column = node(
            FakeLayout(COLUMN_ID),
            call(name("Title"), node(FakeLayout(TITLE_ID))),
            call(name("Field"), node(FakeLayout(FIELD_ID))),
        )
        val hosted = call(name("InspectorHost"), node(host, call(name("Screen"), column)))
        return table(
            call(
                name("ConsoleProvider"),
                node(FakeLayout(CONSOLE_ID), hosted, call(name("InspectorDrawLayer"), node(FakeLayout(OVERLAY_ID)))),
            ),
        )
    }

    private fun build(
        vararg tables: CompositionData,
        appTags: Set<String> = emptySet(),
        texts: Map<Int, List<String>> = emptyMap(),
    ): InspectorSnapshot {
        return TreeBuilder.build(tables = tables.toList(), appTags = appTags, readTexts = { texts })
    }

    private fun InspectorSnapshot.byLayout(id: Int): InspectorNode {
        return nodes.single { node -> node.layouts.any { it.semanticsId == id } }
    }

    @Test
    fun `with names every named call is a node and layouts belong to the call that made them`() {
        val snapshot = build(screen(hasNames = true), texts = mapOf(TITLE_ID to listOf("Hello")))

        assertEquals(
            listOf("ConsoleProvider", "InspectorHost", "Screen", "Title", "Field", "InspectorDrawLayer"),
            snapshot.nodes.map { it.name },
        )
        assertEquals(listOf("Screen", "Title", "Field"), snapshot.nodes.filter { it.isUnderApp }.map { it.label })
        assertEquals("Screen", snapshot.byLayout(COLUMN_ID).name)
        assertFalse(snapshot.lacksNames)
    }

    @Test
    fun `texts are not read while the composables have names`() {
        TreeBuilder.build(listOf(screen(hasNames = true)), emptySet()) { error("Read the texts") }
    }

    @Test
    fun `without names every layout is a node named None`() {
        val snapshot = build(screen(hasNames = false))

        assertEquals(6, snapshot.nodes.size)
        assertEquals(setOf(NO_NAME), snapshot.nodes.map { it.name }.toSet())
        assertTrue(snapshot.nodes.all { it.file == null && it.layouts.single() === it.primaryLayout })
        assertTrue(snapshot.lacksNames)
        val column = snapshot.byLayout(COLUMN_ID)
        assertEquals(column.childIds, listOf(snapshot.byLayout(TITLE_ID).id, snapshot.byLayout(FIELD_ID).id))
    }

    @Test
    fun `without names the app is what sits inside the host's layout`() {
        val snapshot = build(screen(hasNames = false))

        val app = snapshot.nodes.filter { it.isUnderApp }
        assertEquals(listOf(COLUMN_ID, TITLE_ID, FIELD_ID), app.map { it.layouts.single().semanticsId })
        assertEquals(app, snapshot.visibleNodes(hideFramework = true))
    }

    @Test
    fun `app source tags do not hide layouts without names`() {
        val snapshot = build(screen(hasNames = false), appTags = setOf("Screen"))

        assertEquals(3, snapshot.visibleNodes(hideFramework = true).size)
    }

    @Test
    fun `a layout without a name is labelled with the text it shows`() {
        val snapshot = build(screen(hasNames = false), texts = mapOf(TITLE_ID to listOf("Hello"), FIELD_ID to listOf()))

        assertEquals("\"Hello\"", snapshot.byLayout(TITLE_ID).label)
        assertEquals(NO_NAME, snapshot.byLayout(TITLE_ID).name)
        assertEquals(NO_NAME, snapshot.byLayout(FIELD_ID).label)
    }

    @Test
    fun `without names everything outside the app counts as the inspector's own`() {
        val snapshot = build(screen(hasNames = false))

        assertTrue(snapshot.isInspectorOwn(snapshot.byLayout(OVERLAY_ID)))
        assertTrue(snapshot.isInspectorOwn(snapshot.byLayout(HOST_ID)))
        assertFalse(snapshot.isInspectorOwn(snapshot.byLayout(COLUMN_ID)))
    }

    @Test
    fun `without names a scope belongs to its first layout or else to the layout around it`() {
        val snapshot = build(
            table(
                call(null, identity = "beside"),
                call(
                    null,
                    node(
                        host,
                        call(
                            null,
                            call(null, identity = "no layout"),
                            call(null, node(FakeLayout(TITLE_ID), call(null, identity = "inside")), identity = "title"),
                            call(null, node(FakeLayout(FIELD_ID)), identity = "field"),
                            identity = "both",
                        ),
                    ),
                    identity = "host",
                ),
            ),
        )

        fun ownerOf(identity: String): Int? {
            return snapshot.ownerOf(identity)?.layouts?.single()?.semanticsId
        }
        assertEquals(TITLE_ID, ownerOf("title"))
        assertEquals(FIELD_ID, ownerOf("field"))
        assertEquals(TITLE_ID, ownerOf("both"))
        assertEquals(TITLE_ID, ownerOf("inside"))
        assertEquals(HOST_ID, ownerOf("no layout"))
        assertEquals(HOST_ID, ownerOf("host"))
        assertNull(ownerOf("beside"))
        assertTrue(snapshot.knowsIdentity("beside"))
    }

    @Test
    fun `a layout without a name keeps its key across builds until Compose reuses it`() {
        val screen = screen(hasNames = false)
        val key = build(screen).byLayout(TITLE_ID).key

        assertNotNull(build(screen(hasNames = false)).nodeByKey(key))
        assertNull(build(table(node(FakeLayout(semanticsId = 99)))).nodeByKey(key))
    }

    @Test
    fun `layouts of calls without names stay with the nearest name in a table that has names`() {
        val snapshot = build(
            table(
                call("InspectorHost", node(host, call("Screen", call(null, node(FakeLayout(COLUMN_ID)))))),
            ),
        )

        assertEquals(listOf("InspectorHost", "Screen"), snapshot.nodes.map { it.name })
        assertEquals("Screen", snapshot.byLayout(COLUMN_ID).name)
    }

    @Test
    fun `each table is read by its own names`() {
        val list = table(call("Row", node(FakeLayout(ROW_ID))))

        val snapshot = build(screen(hasNames = false), list)

        assertEquals("Row", snapshot.byLayout(ROW_ID).name)
        assertTrue(snapshot.byLayout(ROW_ID).isUnderApp)
        assertEquals(NO_NAME, snapshot.byLayout(FIELD_ID).name)
        assertTrue(snapshot.lacksNames)
    }
}

private const val CONSOLE_ID = 1
private const val HOST_ID = 2
private const val COLUMN_ID = 3
private const val TITLE_ID = 4
private const val FIELD_ID = 5
private const val OVERLAY_ID = 6
private const val ROW_ID = 7

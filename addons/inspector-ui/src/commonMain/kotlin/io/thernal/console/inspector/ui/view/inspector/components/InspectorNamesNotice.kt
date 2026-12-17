package io.thernal.console.inspector.ui.view.inspector.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.thernal.console.designsystem.components.core.DsText
import io.thernal.console.designsystem.foundation.theme.Theme

/** Says why the tree has no names, and what that leaves out. */
@Composable
internal fun InspectorNamesNotice() {
    DsText(
        text = "No composable names in this build: R8 drops them when it minifies an app, and a desktop app has to " +
            "switch them on before its window opens. Layouts show as their text or None; source files, parameters " +
            "and the framework filter are missing.",
        style = Theme.typography.label02,
        color = Theme.colors.warning,
        modifier = Modifier.padding(
            start = Theme.metrics.screenPaddingHorizontal,
            end = Theme.metrics.screenPaddingHorizontal,
            bottom = Theme.dimens.dp8,
        ),
    )
}

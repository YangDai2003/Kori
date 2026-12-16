package org.yangdai.kori.presentation.component.note.plaintext

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.runtime.Composable
import kori.shared.generated.resources.Res
import kori.shared.generated.resources.indent_decrease
import kori.shared.generated.resources.indent_increase
import kori.shared.generated.resources.redo
import kori.shared.generated.resources.templates
import kori.shared.generated.resources.undo
import org.jetbrains.compose.resources.stringResource
import org.yangdai.kori.presentation.component.note.Action
import org.yangdai.kori.presentation.component.note.ActionRowScope
import org.yangdai.kori.presentation.component.note.addAfter
import org.yangdai.kori.presentation.component.note.tab
import org.yangdai.kori.presentation.component.note.unTab


@Composable
fun ActionRowScope.PlainTextActionRow(
    textFieldState: TextFieldState,
    onRowAction: (Action) -> Unit
) = ActionRow {
    ActionRowSection {
        ActionButton(
            hint = stringResource(Res.string.undo),
            actionText = "Z",
            icon = Icons.AutoMirrored.Outlined.Undo,
            enabled = textFieldState.undoState.canUndo,
            onClick = { textFieldState.undoState.undo() }
        )
        ActionButton(
            hint = stringResource(Res.string.redo),
            actionText = "Y",
            icon = Icons.AutoMirrored.Outlined.Redo,
            enabled = textFieldState.undoState.canRedo,
            onClick = { textFieldState.undoState.redo() }
        )
    }

    ActionRowSection {
        ActionButton(
            hint = stringResource(Res.string.indent_increase),
            icon = Icons.AutoMirrored.Outlined.FormatIndentIncrease,
            onClick = { textFieldState.edit { tab() } }
        )
        ActionButton(
            hint = stringResource(Res.string.indent_decrease),
            icon = Icons.AutoMirrored.Outlined.FormatIndentDecrease,
            onClick = { textFieldState.edit { unTab() } }
        )
    }

    if (!isTemplateActionRow)
        ActionRowSection {
            ActionButton(
                hint = stringResource(Res.string.templates),
                icon = Icons.AutoMirrored.Outlined.TextSnippet,
                onClick = { onRowAction(Action.Templates) }
            )
        }
    else
        ActionRowSection {
            ActionButton(
                icon = Icons.Outlined.CalendarToday,
                onClick = { textFieldState.edit { addAfter("{{date}}") } }
            )
            ActionButton(
                icon = Icons.Outlined.AccessTime,
                onClick = { textFieldState.edit { addAfter("{{time}}") } }
            )
        }
}
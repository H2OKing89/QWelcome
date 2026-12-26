package com.kingpaging.qwelcome.ui.templates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorUiState

@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun TemplateEditorScreen(
    editorUiState: TemplateEditorUiState,
    onCreate: (name: String, content: String) -> Unit,
    onUpdate: (name: String, content: String) -> Unit,
    onCancelEditing: () -> Unit,
    onNameChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onNameErrorChange: (Int?) -> Unit,
    onToggleDiscardDialog: (Boolean) -> Unit,
) {
    val template = editorUiState.template ?: return
    key(template.id) {
        TemplateEditorContent(
            template = template,
            defaultContent = template.content,
            editorUiState = editorUiState,
            onCreate = onCreate,
            onUpdate = onUpdate,
            onCancelEditing = onCancelEditing,
            onNameChange = onNameChange,
            onContentChange = onContentChange,
            onNameErrorChange = onNameErrorChange,
            onToggleDiscardDialog = onToggleDiscardDialog,
        )
    }
}

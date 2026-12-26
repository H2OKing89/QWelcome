package com.kingpaging.qwelcome.ui.export

data class ExportActions(
    val onBack: () -> Unit,
    val onFullBackupRequested: () -> Unit,
    val onShareRequested: () -> Unit,
    val onSaveToFileRequested: () -> Unit,
)

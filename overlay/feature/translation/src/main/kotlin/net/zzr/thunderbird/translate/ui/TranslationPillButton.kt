package net.zzr.thunderbird.translate.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.zzr.thunderbird.translate.R

/**
 * One-tap pill button shown under the recipient line in the message header.
 *
 * It is the primary translation entry point (the overflow-menu item remains as a
 * secondary entry) and mirrors the panel state so progress is visible without
 * scrolling to the panel at the bottom of the message: while translating it
 * shows a spinner and tapping it cancels.
 */
@Suppress("LongParameterList")
@Composable
fun TranslationPillButton(
    state: TranslationPanelState,
    onTranslate: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onToggleCollapse: () -> Unit,
    onOpenSettings: () -> Unit,
    onShowPanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loading = state.status == TranslationPanelStatus.LOADING
    val labelRes = when (state.status) {
        TranslationPanelStatus.NOT_STARTED,
        TranslationPanelStatus.CANCELLED,
        -> R.string.tt_translate_menu

        TranslationPanelStatus.LOADING -> R.string.tt_pill_loading
        TranslationPanelStatus.AWAITING_CONSENT -> R.string.tt_pill_consent
        TranslationPanelStatus.NEEDS_CONFIGURATION -> R.string.tt_pill_needs_configuration
        TranslationPanelStatus.FAILED -> R.string.tt_pill_failed
        TranslationPanelStatus.SUCCESS,
        TranslationPanelStatus.CACHE_HIT,
        -> if (state.collapsed) R.string.tt_pill_translated_expand else R.string.tt_pill_translated_collapse
    }
    val onClick: () -> Unit = when (state.status) {
        TranslationPanelStatus.NOT_STARTED,
        TranslationPanelStatus.CANCELLED,
        -> onTranslate

        TranslationPanelStatus.LOADING -> onCancel
        TranslationPanelStatus.AWAITING_CONSENT -> onShowPanel
        TranslationPanelStatus.NEEDS_CONFIGURATION -> onOpenSettings
        TranslationPanelStatus.FAILED -> onRetry
        TranslationPanelStatus.SUCCESS,
        TranslationPanelStatus.CACHE_HIT,
        -> onToggleCollapse
    }
    Row(modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) {
        OutlinedButton(onClick = onClick, shape = CircleShape) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp).padding(end = 0.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(labelRes),
                    modifier = Modifier.padding(start = 8.dp),
                )
            } else {
                Text(text = stringResource(labelRes))
            }
        }
    }
}

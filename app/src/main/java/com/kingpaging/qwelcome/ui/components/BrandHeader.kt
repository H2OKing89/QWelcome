package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R

/** The mark and "Hello", followed by the maker's name when the app bar has room for it. */
@Composable
fun BrandHeader(modifier: Modifier = Modifier) {
    val appName = stringResource(R.string.app_name)
    FlowRow(
        modifier =
            modifier
                .padding(horizontal = 4.dp)
                .clearAndSetSemantics { contentDescription = appName },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        maxLines = 1,
    ) {
        Row(
            modifier = Modifier.alignByBaseline(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.brand_mark),
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.intake_header_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                // Without this a narrow bar cuts the greeting to "Hell".
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Without room it wraps to a second line, and only the first line is drawn.
        Text(
            text = stringResource(R.string.intake_header_maker),
            modifier = Modifier.alignByBaseline(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

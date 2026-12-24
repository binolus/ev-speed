package com.evspeed.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.update.InlineSegmentType
import com.evspeed.app.update.ReleaseBlockType
import com.evspeed.app.update.ReleaseNotesParser

@Composable
fun ReleaseNotesView(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val palette = EvTheme.colors
    val blocks = remember(markdown) { ReleaseNotesParser.parse(markdown, hideTechnicalSections = true) }
    val renderedBlocks = remember(blocks, palette) {
        blocks.map { block ->
            val annotated = buildAnnotatedString {
                ReleaseNotesParser.parseInline(block.text).forEach { seg ->
                    when (seg.type) {
                        InlineSegmentType.PLAIN -> append(seg.text)
                        InlineSegmentType.BOLD -> {
                            pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = palette.textPrimary))
                            append(seg.text)
                            pop()
                        }
                        InlineSegmentType.CODE -> {
                            pushStyle(
                                SpanStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = palette.accentText
                                )
                            )
                            append(seg.text)
                            pop()
                        }
                    }
                }
            }
            block.type to annotated
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        renderedBlocks.forEach { (blockType, annotated) ->
            when (blockType) {
                ReleaseBlockType.HEADING -> {
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                ReleaseBlockType.BULLET -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", color = palette.accent, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
                ReleaseBlockType.SUB_BULLET -> {
                    Row(
                        modifier = Modifier.padding(start = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("-", color = palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
                ReleaseBlockType.PARAGRAPH -> {
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

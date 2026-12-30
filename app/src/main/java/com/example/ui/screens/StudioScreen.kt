package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.GeneratedImageRecord
import com.example.data.model.ImageAspectOption
import com.example.data.model.UserSettings
import com.example.ui.components.GradientActionButton
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.bodyFontFor
import com.example.ui.theme.localizedStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ArtStyles = listOf(
    "Cyberpunk", "Sci-Fi", "Cosmic", "3D Art", "Portrait", "Anime", "Minimal"
)

@Composable
fun StudioScreen(
    settings: UserSettings,
    savedImages: List<GeneratedImageRecord>,
    isGenerating: Boolean,
    errorMessage: String?,
    onGeneratePreview: (String, String, ImageAspectOption) -> Unit,
    onDeleteRecord: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = localizedStrings(settings.language)
    val isHindi = settings.language == AppLanguage.HINDI
    var prompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(ArtStyles.first()) }
    var selectedAspect by remember { mutableStateOf(ImageAspectOption.SQUARE) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                Text(
                    text = strings.studioTitle,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = if (isHindi) bodyFontFor(true) else MaterialTheme.typography.headlineLarge.fontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Text(
                    text = strings.studioSubtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = bodyFontFor(isHindi),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }

        // Honest Firebase Notice Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                shape = RoundedCornerShape(20.dp),
                color = AmberNotice.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, AmberNotice.copy(alpha = 0.42f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = AmberNotice,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.studioFirebaseTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = strings.studioFirebaseBody,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        // Prompt Composer Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = {
                            Text(
                                text = strings.studioPromptHint,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = bodyFontFor(isHindi)
                                )
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = bodyFontFor(isHindi),
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_prompt_input")
                    )

                    // Sample prompt quick-fill chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        strings.studioSamplePrompts.forEach { sample ->
                            Surface(
                                onClick = { prompt = sample },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = sample.take(28) + "…",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = bodyFontFor(isHindi),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // Art Style chips
                    Text(
                        text = strings.studioStyleLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = bodyFontFor(isHindi),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArtStyles.forEach { style ->
                            val active = style == selectedStyle
                            Surface(
                                onClick = { selectedStyle = style },
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Text(
                                    text = style,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // Aspect ratio selector
                    Text(
                        text = strings.studioAspectLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = bodyFontFor(isHindi),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageAspectOption.entries.forEach { option ->
                            val active = option == selectedAspect
                            Surface(
                                onClick = { selectedAspect = option },
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.error
                            )
                        )
                    }

                    if (isGenerating) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                text = strings.studioGenerating,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = bodyFontFor(isHindi),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    } else {
                        GradientActionButton(
                            text = strings.studioGenerateBtn,
                            onClick = {
                                onGeneratePreview(prompt, selectedStyle, selectedAspect)
                            },
                            enabled = prompt.isNotBlank(),
                            icon = Icons.Rounded.AutoAwesome,
                            testTag = "studio_generate_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Gallery Header
        item {
            Text(
                text = strings.studioGalleryTitle,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = if (isHindi) bodyFontFor(true) else MaterialTheme.typography.titleLarge.fontFamily,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            )
        }

        if (savedImages.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = strings.studioEmptyGallery,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        } else {
            items(savedImages, key = { it.id }) { record ->
                PromptPreviewCard(
                    record = record,
                    language = settings.language,
                    onDelete = { onDeleteRecord(record.id) },
                    modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                )
            }
        }
    }
}

@Composable
private fun PromptPreviewCard(
    record: GeneratedImageRecord,
    language: AppLanguage,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isHindi = language == AppLanguage.HINDI
    val dateLabel = remember(record.createdAt) {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(record.createdAt))
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AmberNotice.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = localizedStrings(language).sampleModeBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = AmberNotice,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "${record.style} • ${record.aspectRatio.label}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_studio_record_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete prompt preview",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = record.prompt,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = bodyFontFor(isHindi),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = record.statusNote,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = bodyFontFor(isHindi),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
            )
        }
    }
}

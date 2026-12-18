package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DesignedDocument
import com.example.domain.DocumentDesignStyle
import com.example.domain.WorkDocumentType
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.ElectricCyan
import com.example.ui.viewmodel.DocumentDesignerUiState

@Composable
fun DocumentDesignerScreen(
    state: DocumentDesignerUiState,
    selectedStyle: DocumentDesignStyle,
    onSelectStyle: (DocumentDesignStyle) -> Unit,
    onGenerateDocument: (WorkDocumentType, String, String, String) -> Unit,
    onUpdateDocument: (DesignedDocument) -> Unit,
    onExportPdf: (Uri) -> Unit,
    onSharePdf: () -> Unit,
    onExportWord: (Uri) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var selectedType by rememberSaveable { mutableStateOf(WorkDocumentType.PROPOSAL) }
    var topic by rememberSaveable { mutableStateOf("") }
    var authorOrCompany by rememberSaveable { mutableStateOf("") }
    var extraDetails by rememberSaveable { mutableStateOf("") }
    var isEditingContent by remember { mutableStateOf(false) }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            onExportPdf(uri)
        }
    }

    val createWordLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/msword")
    ) { uri ->
        if (uri != null) {
            onExportWord(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("document_designer_screen")
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("doc_designer_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver"
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Estudio PDF y Documentos",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Diseña PDFs y archivos Word listos para trabajar",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Document Type Chips
        Text(
            text = "1. Tipo de documento de trabajo",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 8.dp)
        ) {
            items(WorkDocumentType.entries, key = { it.id }) { docType ->
                FilterChip(
                    selected = selectedType == docType,
                    onClick = { selectedType = docType },
                    label = { Text(docType.title) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("doc_type_${docType.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Visual Design Style Swatches
        Text(
            text = "2. Plantilla de diseño visual",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 8.dp)
        ) {
            items(DocumentDesignStyle.entries, key = { it.id }) { style ->
                val isSelected = style == selectedStyle
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .width(172.dp)
                        .clickable { onSelectStyle(style) }
                        .testTag("doc_style_${style.id}")
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        // Mini paper swatch preview
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp)
                                    .background(Color(style.headerColorArgb))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .padding(top = 0.dp)
                                    .align(Alignment.TopStart)
                            )
                            Box(
                                modifier = Modifier
                                    .padding(top = 18.dp)
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(Color(style.accentColorArgb))
                            )
                            Box(
                                modifier = Modifier
                                    .padding(start = 8.dp, end = 8.dp, top = 26.dp)
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(style.tintColorArgb))
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = style.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = style.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Inputs
        Text(
            text = "3. Contenido del documento",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            placeholder = { Text(selectedType.placeholder) },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("doc_topic_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = authorOrCompany,
                onValueChange = { authorOrCompany = it },
                label = { Text("Empresa / Autor") },
                placeholder = { Text("Tu marca") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("doc_author_input")
            )
            OutlinedTextField(
                value = extraDetails,
                onValueChange = { extraDetails = it },
                label = { Text("Destinatario / Datos") },
                placeholder = { Text("Opcional") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("doc_extra_input")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val isLoading = state is DocumentDesignerUiState.Loading
        Button(
            onClick = {
                isEditingContent = false
                onGenerateDocument(selectedType, topic, extraDetails, authorOrCompany)
            },
            enabled = topic.isNotBlank() && !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("doc_generate_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = Color(0xFF070B16)
            )
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isLoading) "Diseñando documento..." else "Diseñar Documento con IA",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (isLoading) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = ElectricCyan
            )
        }

        if (state is DocumentDesignerUiState.Error) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        if (state is DocumentDesignerUiState.Ready) {
            val doc = state.document
            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Vista previa del diseño",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                    onClick = { isEditingContent = !isEditingContent },
                    modifier = Modifier.testTag("doc_toggle_edit_button")
                ) {
                    Icon(
                        imageVector = if (isEditingContent) Icons.Default.Visibility else Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isEditingContent) "Ver diseño" else "Editar texto")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Export Actions Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val fileName = sanitizeFilename(doc.title) + ".pdf"
                        createPdfLauncher.launch(fileName)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AuroraViolet,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("doc_save_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("doc_share_pdf_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Enviar")
                }

                OutlinedButton(
                    onClick = {
                        val fileName = sanitizeFilename(doc.title) + ".doc"
                        createWordLauncher.launch(fileName)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("doc_save_word_button")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Word")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isEditingContent) {
                DocumentInlineEditor(
                    doc = doc,
                    onUpdateDocument = onUpdateDocument
                )
            } else {
                DesignedPaperPreview(
                    doc = doc,
                    style = selectedStyle
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DesignedPaperPreview(
    doc: DesignedDocument,
    style: DocumentDesignStyle
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doc_paper_preview")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Designer Header Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(style.headerColorArgb))
                    .padding(18.dp)
            ) {
                Surface(
                    color = Color(style.accentColorArgb),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = doc.documentType.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = doc.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE2E8F0)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${doc.authorOrCompany} • ${doc.dateLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1)
                )
            }

            // Accent Rule
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(style.accentColorArgb))
            )

            // Paper Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (doc.executiveSummary.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(style.tintColorArgb))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(100.dp)
                                .background(Color(style.accentColorArgb))
                        )
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "RESUMEN EJECUTIVO",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(style.headerColorArgb),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = doc.executiveSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF1E293B)
                            )
                        }
                    }
                }

                doc.sections.forEach { section ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = section.heading,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(style.headerColorArgb),
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(2.5.dp)
                                .background(Color(style.accentColorArgb))
                        )
                        if (section.body.isNotBlank()) {
                            Text(
                                text = section.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF334155)
                            )
                        }
                        section.bullets.forEach { bullet ->
                            Row(
                                modifier = Modifier.padding(start = 6.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "• ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(style.accentColorArgb),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF334155)
                                )
                            }
                        }
                    }
                }

                // Footer rule
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFFE2E8F0))
                )
                Text(
                    text = doc.footerNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B)
                )
            }
        }
    }
}

@Composable
private fun DocumentInlineEditor(
    doc: DesignedDocument,
    onUpdateDocument: (DesignedDocument) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = doc.title,
            onValueChange = { onUpdateDocument(doc.copy(title = it)) },
            label = { Text("Título principal") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = doc.subtitle,
            onValueChange = { onUpdateDocument(doc.copy(subtitle = it)) },
            label = { Text("Subtítulo") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = doc.executiveSummary,
            onValueChange = { onUpdateDocument(doc.copy(executiveSummary = it)) },
            label = { Text("Resumen ejecutivo") },
            minLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        doc.sections.forEachIndexed { idx, section ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = section.heading,
                        onValueChange = { newHeading ->
                            val newSections = doc.sections.toMutableList()
                            newSections[idx] = section.copy(heading = newHeading)
                            onUpdateDocument(doc.copy(sections = newSections))
                        },
                        label = { Text("Sección ${idx + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = section.body,
                        onValueChange = { newBody ->
                            val newSections = doc.sections.toMutableList()
                            newSections[idx] = section.copy(body = newBody)
                            onUpdateDocument(doc.copy(sections = newSections))
                        },
                        label = { Text("Contenido") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        OutlinedTextField(
            value = doc.footerNote,
            onValueChange = { onUpdateDocument(doc.copy(footerNote = it)) },
            label = { Text("Pie de página / Firma") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun sanitizeFilename(raw: String): String {
    return raw
        .replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_\\- ]"), "")
        .trim()
        .replace(' ', '_')
        .take(36)
        .ifBlank { "Documento_LuminAI" }
}

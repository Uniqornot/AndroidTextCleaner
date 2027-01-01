package com.example.textprocessor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ======================= DATA CLASSES =======================

data class ActionItem(
    val text: String,
    val icon: ImageVector,
    val transform: (String) -> String
)

data class FeatureItem(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val iconBg: Color,
    val iconTint: Color
)

// ======================= COLORS / THEME =======================

private val BackgroundGray = Color(0xFFF8F9FA)
private val CardWhite = Color(0xFFFFFFFF)
private val BorderGray = Color(0xFFE9ECEF)
private val TextPrimary = Color(0xFF212529)
private val TextSecondary = Color(0xFF6C757D)
private val AccentBlue = Color(0xFF4263EB)
private val IconBgBlue = Color(0xFFE7EBFF)
private val IconBgGreen = Color(0xFFE3FAF0)
private val IconBgIndigo = Color(0xFFEDEBFE)

// ======================= MAIN ACTIVITY =======================

class MainActivity : ComponentActivity() {
    private val processorViewModel: TextProcessorViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    background = BackgroundGray,
                    surface = CardWhite,
                    primary = AccentBlue
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = BackgroundGray) {
                    TextProcessorScreen(processorViewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextProcessorScreen(viewModel: TextProcessorViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current
    val privacyPolicyUrl = stringResource(R.string.privacy_policy_url)
    val clipboardManager = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    val inputText = viewModel.inputText
    val outputText = viewModel.outputText
    val inputStats = viewModel.inputStats
    val outputStats = viewModel.outputStats
    val selectedTab = viewModel.selectedTab
    var showFeaturesSection by rememberSaveable { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    LaunchedEffect(selectedTab) { scrollState.animateScrollTo(0) }
    LaunchedEffect(viewModel.errorMessage) {
        viewModel.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Обработчик текста", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary) },
                actions = {
                    Row(modifier = Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("RU", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundGray, titleContentColor = TextPrimary)
            )
        },
        containerColor = BackgroundGray
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            Text(
                text = "Очистите и отформатируйте ваш текст с помощью продвинутых инструментов обработки",
                fontSize = 13.sp,
                color = TextSecondary,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp)
            )

            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = BackgroundGray,
                contentColor = AccentBlue,
                modifier = Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp)).background(CardWhite).border(BorderStroke(1.dp, BorderGray), RoundedCornerShape(12.dp)),
                divider = {}
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("Исходный текст", fontSize = 14.sp, fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("Обработанный текст", fontSize = 14.sp, fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) }
                )
            }

            Column(modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 16.dp)) {
                Spacer(modifier = Modifier.height(16.dp))

                if (selectedTab == 0) {
                    InputCard(
                        inputText = inputText,
                        onInputChange = viewModel::updateInput,
                        stats = inputStats,
                        onClear = viewModel::clearInput,
                        onPaste = {
                            val clipData = clipboardManager.primaryClip
                            if (clipData != null && clipData.itemCount > 0) {
                                viewModel.updateInput(clipData.getItemAt(0).coerceToText(context)?.toString().orEmpty())
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    ActionButtonsSection(
                        onAction = { transform ->
                            focusManager.clearFocus()
                            viewModel.process(transform)
                        },
                        inputText = inputText,
                        isProcessing = viewModel.isProcessing
                    )
                    if (viewModel.isProcessing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                } else {
                    OutputCard(
                        outputText = outputText,
                        stats = outputStats,
                        onClear = viewModel::clearOutput,
                        onCopy = {
                            val clip = ClipData.newPlainText("Processed Text", outputText)
                            clipboardManager.setPrimaryClip(clip)
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                Toast.makeText(context, "Скопировано в буфер", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                FeaturesSection(expanded = showFeaturesSection, onToggle = { showFeaturesSection = !showFeaturesSection })
                TextButton(onClick = { uriHandler.openUri(privacyPolicyUrl) }) {
                    Text(stringResource(R.string.privacy_policy))
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

// ======================= COMPONENT CARDS =======================

@Composable
fun InputCard(inputText: String, onInputChange: (String) -> Unit, stats: TextStats, onClear: () -> Unit, onPaste: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = CardWhite), border = BorderStroke(1.dp, BorderGray)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Текст для очистки", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onPaste, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.ContentPaste, "Вставить текст", tint = AccentBlue, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Delete, "Очистить текст", tint = Color(0xFFDC3545), modifier = Modifier.size(18.dp)) }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = inputText, onValueChange = onInputChange, modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 350.dp),
                placeholder = { Text("Вставьте ваш текст сюда для очистки...", color = TextSecondary, fontSize = 14.sp) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AccentBlue, unfocusedBorderColor = BorderGray),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Символов: ${stats.characters}", fontSize = 12.sp, color = TextSecondary)
                Text("Слов: ${stats.words}", fontSize = 12.sp, color = TextSecondary)
                Text("Строк: ${stats.lines}", fontSize = 12.sp, color = TextSecondary)
                Text("Абзацев: ${stats.paragraphs}", fontSize = 12.sp, color = TextSecondary)
            }
        }
    }
}

@Composable
fun OutputCard(outputText: String, stats: TextStats, onClear: () -> Unit, onCopy: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = CardWhite), border = BorderStroke(1.dp, BorderGray)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Результат", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onCopy, enabled = outputText.isNotEmpty(), modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.ContentCopy, "Копировать результат", tint = AccentBlue, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Delete, "Очистить текст", tint = Color(0xFFDC3545), modifier = Modifier.size(18.dp)) }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            // Внутренний скроллбокс для безопасного чтения огромных результатов без лагов интерфейса
            Box(modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 350.dp)
                .background(BackgroundGray, RoundedCornerShape(12.dp))
                .verticalScroll(rememberScrollState())
                .padding(12.dp)
            ) {
                if (outputText.isEmpty()) {
                    Text("Обработанный текст появится здесь", color = TextSecondary, fontSize = 14.sp, modifier = Modifier.align(Alignment.Center))
                } else {
                    Text(outputText, fontSize = 14.sp, color = TextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Символов: ${stats.characters}", fontSize = 12.sp, color = TextSecondary)
                Text("Слов: ${stats.words}", fontSize = 12.sp, color = TextSecondary)
                Text("Строк: ${stats.lines}", fontSize = 12.sp, color = TextSecondary)
                Text("Абзацев: ${stats.paragraphs}", fontSize = 12.sp, color = TextSecondary)
            }
        }
    }
}

@Composable
fun ActionButtonsSection(onAction: ((String) -> String) -> Unit, inputText: String, isProcessing: Boolean) {
    val actions = listOf(
        ActionItem("Убрать пробелы", Icons.Filled.ContentCut) { TextProcessor.removeExtraSpaces(it) },
        ActionItem("Одна строка", Icons.Filled.Description) { TextProcessor.toSingleLine(it) },
        ActionItem("Исправить абзацы", Icons.AutoMirrored.Filled.FormatAlignLeft) { TextProcessor.fixParagraphs(it) },
        ActionItem("Нормализовать", Icons.Filled.AutoFixHigh) { TextProcessor.smartNormalize(it) },
        ActionItem("Гомоглифы", Icons.Filled.Abc, TextProcessor::replaceWithHomoglyphs)
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Быстрые действия", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.padding(bottom = 12.dp))

        val enabled = inputText.isNotEmpty() && !isProcessing
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { action ->
                        ActionButton(
                            action = action,
                            onClick = { onAction(action.transform) },
                            modifier = Modifier.weight(1f),
                            enabled = enabled
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = { onAction(TextProcessor::fullClean) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
            enabled = inputText.isNotEmpty() && !isProcessing
        ) {
            Icon(Icons.Filled.CleaningServices, null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Полная очистка текста", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ActionButton(action: ActionItem, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (enabled) BorderGray else BorderGray.copy(alpha = 0.5f)),
        color = CardWhite
    ) {
        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(action.icon, null, tint = if (enabled) AccentBlue else TextSecondary.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(action.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (enabled) TextPrimary else TextSecondary.copy(alpha = 0.5f))
        }
    }
}

@Composable
fun FeaturesSection(expanded: Boolean, onToggle: () -> Unit) {
    val features = listOf(
        FeatureItem("Удаление скрытых символов", "Очистка скрытого форматирования с сохранением Unicode", Icons.Filled.VisibilityOff, IconBgBlue, AccentBlue),
        FeatureItem("Очистка Markdown", "Удаление разметки без потери слов, чисел и ссылок", Icons.Filled.Code, IconBgGreen, Color(0xFF28A745)),
        FeatureItem("Умная типографика", "Прямые кавычки, дефисы и обычные многоточия", Icons.Filled.FormatQuote, IconBgIndigo, Color(0xFF6610F2)),
        FeatureItem("Гомоглифы", "Замена похожих кириллических букв латинскими", Icons.Filled.Abc, IconBgBlue, AccentBlue)
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Возможности процессора", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                null,
                tint = TextSecondary,
                modifier = Modifier.size(24.dp)
            )
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                features.forEach { feature ->
                    FeatureCard(feature)
                }
            }
        }
    }
}

@Composable
fun FeatureCard(feature: FeatureItem) {
    Row(
        modifier = Modifier.fillMaxWidth().background(CardWhite, RoundedCornerShape(12.dp)).border(BorderStroke(1.dp, BorderGray), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(40.dp).background(feature.iconBg, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(feature.icon, null, tint = feature.iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(feature.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(feature.description, fontSize = 12.sp, color = TextSecondary)
        }
    }
}

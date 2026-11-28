package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DefaultLedgers
import com.example.data.model.LedgerEntity
import com.example.data.model.LedgerSummary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.TimeUtils

@Composable
fun LedgerSwitcherBadge(
    activeLedger: LedgerEntity,
    ledgerCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = Color(activeLedger.color)
    val badgeBg = accentColor.copy(alpha = 0.12f).compositeOver(MaterialTheme.colorScheme.surface)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = badgeBg,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
            .heightIn(min = 40.dp)
            .testTag("ledger_switcher_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(22.dp),
                shape = RoundedCornerShape(7.dp),
                color = accentColor
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = CategoryIconHelper.getIcon(activeLedger.iconName),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = activeLedger.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (ledgerCount > 1) {
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.2f).compositeOver(badgeBg)
                ) {
                    Text(
                        text = "$ledgerCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Chuyển sổ chi tiêu",
                tint = accentColor,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerManagerSheet(
    ledgers: List<LedgerEntity>,
    activeLedgerId: String,
    ledgerSummaries: Map<String, LedgerSummary>,
    onSelectLedger: (String) -> Unit,
    onSaveLedger: (id: String?, name: String, description: String, iconName: String, color: Long) -> Unit,
    onDeleteLedger: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dismissKeyboard = rememberKeyboardDismisser()
    val dismissAndRun = rememberDismissAndRun(dismissKeyboard)
    var showCreateEditDialog by remember { mutableStateOf(false) }
    var ledgerToEdit by remember { mutableStateOf<LedgerEntity?>(null) }
    var ledgerToDelete by remember { mutableStateOf<LedgerEntity?>(null) }

    val totalAcrossAllLedgers = remember(ledgerSummaries) {
        ledgerSummaries.values.sumOf { it.netBalance }
    }

    ModalBottomSheet(
        onDismissRequest = { dismissAndRun(onDismiss) },
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("ledger_manager_sheet")
    ) {
        KeyboardAutoDismissEffect(dismissKeyboard)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .dismissKeyboardOnTap(dismissKeyboard)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldPrimary.copy(alpha = 0.14f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quản Lý Sổ Chi Tiêu",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${ledgers.size} sổ • Chọn để chuyển hoặc tạo sổ mới",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { dismissAndRun(onDismiss) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_ledger_sheet_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Đóng")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (ledgers.size > 1) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF064E3B), Color(0xFF0D9488))
                                ),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tổng số dư gộp (${ledgers.size} sổ)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                AutoScaleText(
                                    text = TimeUtils.formatVnd(totalAcrossAllLedgers),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    minFontSize = 14.sp,
                                    maxLines = 1,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "Tất cả sổ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(ledgers, key = { it.id }) { ledger ->
                    val isSelected = ledger.id == activeLedgerId
                    val summary = ledgerSummaries[ledger.id] ?: LedgerSummary(ledger.id)
                    val ledgerColor = Color(ledger.color)
                    val cardBg = if (isSelected) {
                        ledgerColor.copy(alpha = 0.08f).compositeOver(MaterialTheme.colorScheme.surface)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }

                    Card(
                        onClick = {
                            onSelectLedger(ledger.id)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(
                            width = if (isSelected) 1.8.dp else 1.dp,
                            color = if (isSelected) ledgerColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_card_${ledger.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(44.dp),
                                        shape = RoundedCornerShape(13.dp),
                                        color = ledgerColor.copy(alpha = 0.16f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = CategoryIconHelper.getIcon(ledger.iconName),
                                                contentDescription = ledger.name,
                                                tint = ledgerColor,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = ledger.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isSelected) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Đang chọn",
                                                    tint = ledgerColor,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                        if (ledger.description.isNotBlank()) {
                                            Text(
                                                text = ledger.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "${summary.transactionCount} giao dịch",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            ledgerToEdit = ledger
                                            showCreateEditDialog = true
                                        },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("edit_ledger_${ledger.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Sửa sổ ${ledger.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    if (ledgers.size > 1) {
                                        IconButton(
                                            onClick = { ledgerToDelete = ledger },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .testTag("delete_ledger_${ledger.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Xóa sổ ${ledger.name}",
                                                tint = ExpenseRed,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Số dư",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        AutoScaleText(
                                            text = TimeUtils.formatVnd(summary.netBalance),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (summary.netBalance >= 0) ledgerColor else ExpenseRed,
                                            minFontSize = 10.sp,
                                            maxLines = 1,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "Thu",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        AutoScaleText(
                                            text = "+${TimeUtils.formatVnd(summary.totalIncome)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = IncomeGreen,
                                            minFontSize = 10.sp,
                                            maxLines = 1,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "Chi",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        AutoScaleText(
                                            text = "-${TimeUtils.formatVnd(summary.totalExpense)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = ExpenseRed,
                                            minFontSize = 10.sp,
                                            maxLines = 1,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    dismissKeyboard()
                    ledgerToEdit = null
                    showCreateEditDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("create_new_ledger_button")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tạo Sổ Chi Tiêu Mới",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }

    if (showCreateEditDialog) {
        CreateEditLedgerDialog(
            ledgerToEdit = ledgerToEdit,
            onDismiss = {
                showCreateEditDialog = false
                ledgerToEdit = null
            },
            onSave = { id, name, description, iconName, color ->
                onSaveLedger(id, name, description, iconName, color)
                showCreateEditDialog = false
                ledgerToEdit = null
            }
        )
    }

    ledgerToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { dismissAndRun { ledgerToDelete = null } },
            title = {
                KeyboardAutoDismissEffect(dismissKeyboard)
                Text(
                    text = "Xóa \"${target.name}\"?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Toàn bộ giao dịch và hạn mức ngân sách thuộc sổ \"${target.name}\" sẽ bị xóa. Bạn có chắc chắn muốn tiếp tục?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        dismissAndRun {
                            onDeleteLedger(target.id)
                            ledgerToDelete = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("confirm_delete_ledger_button")
                ) {
                    Text("Xóa sổ", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { dismissAndRun { ledgerToDelete = null } }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
fun CreateEditLedgerDialog(
    ledgerToEdit: LedgerEntity? = null,
    onDismiss: () -> Unit,
    onSave: (id: String?, name: String, description: String, iconName: String, color: Long) -> Unit
) {
    var nameText by remember { mutableStateOf(ledgerToEdit?.name ?: "") }
    var descriptionText by remember { mutableStateOf(ledgerToEdit?.description ?: "") }

    val availableIcons = listOf(
        "Person", "Work", "Home", "Flight", "Store",
        "Savings", "AccountBalanceWallet", "Groups", "ShoppingBag",
        "DirectionsCar", "School", "Favorite"
    )

    val availableColors = listOf(
        0xFF059669L,
        0xFF2563EBL,
        0xFF0D9488L,
        0xFFF59E0BL,
        0xFF8B5CF6L,
        0xFFE11D48L,
        0xFFEC4899L,
        0xFF06B6D4L
    )

    var selectedIcon by remember {
        mutableStateOf(ledgerToEdit?.iconName ?: availableIcons.first())
    }
    var selectedColor by remember {
        mutableStateOf(ledgerToEdit?.color ?: availableColors.first())
    }
    val dismissKeyboard = rememberKeyboardDismisser()
    val dismissAndRun = rememberDismissAndRun(dismissKeyboard)
    val platformImeOptions = rememberPlatformImeOptions(dismissKeyboard)
    val descriptionFocusRequester = remember { FocusRequester() }
    var nameFocused by remember { mutableStateOf(false) }
    var descFocused by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { dismissAndRun(onDismiss) },
        title = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .dismissKeyboardOnTap(dismissKeyboard)
            ) {
                KeyboardAutoDismissEffect(dismissKeyboard)
                Text(
                    text = if (ledgerToEdit == null) "Tạo Sổ Chi Tiêu Mới" else "Chỉnh Sửa Sổ",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dismissKeyboardOnTap(dismissKeyboard)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (ledgerToEdit == null) {
                    Text(
                        text = "Mẫu gợi ý nhanh:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(DefaultLedgers.templates) { template ->
                            FilterChip(
                                selected = nameText == template.name,
                                onClick = {
                                    dismissKeyboard()
                                    nameText = template.name
                                    descriptionText = template.description
                                    selectedIcon = template.iconName
                                    selectedColor = template.color
                                },
                                label = { Text(template.name, maxLines = 1, softWrap = false) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(template.color).copy(alpha = 0.16f),
                                    selectedLabelColor = Color(template.color)
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Tên sổ chi tiêu *") },
                    placeholder = { Text("Ví dụ: Sổ công việc, Sổ du lịch...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Next,
                        platformImeOptions = platformImeOptions
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { descriptionFocusRequester.requestFocus() }
                    ),
                    trailingIcon = { KeyboardDoneTrailingButton(nameFocused, dismissKeyboard) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { nameFocused = it.isFocused }
                        .testTag("ledger_name_input")
                )

                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    label = { Text("Mô tả ngắn (không bắt buộc)") },
                    placeholder = { Text("Ví dụ: Chi phí công tác & tiếp khách") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done,
                        platformImeOptions = platformImeOptions
                    ),
                    keyboardActions = KeyboardActions(onDone = { dismissKeyboard() }),
                    trailingIcon = { KeyboardDoneTrailingButton(descFocused, dismissKeyboard) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(descriptionFocusRequester)
                        .onFocusChanged { descFocused = it.isFocused }
                        .testTag("ledger_description_input")
                )

                Text(
                    text = "Biểu tượng:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(availableIcons) { iconName ->
                        val isSelected = selectedIcon == iconName
                        val accent = Color(selectedColor)
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    dismissKeyboard()
                                    selectedIcon = iconName
                                }
                                .then(
                                    if (isSelected) Modifier.border(2.dp, accent, RoundedCornerShape(12.dp))
                                    else Modifier
                                ),
                            color = if (isSelected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CategoryIconHelper.getIcon(iconName),
                                    contentDescription = iconName,
                                    tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Màu nhận diện:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(availableColors) { col ->
                        val isSelected = selectedColor == col
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .clickable {
                                    dismissKeyboard()
                                    selectedColor = col
                                }
                                .then(
                                    if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                    else Modifier
                                )
                        )
                    }
                }

                KeyboardDismissBar(
                    visible = nameFocused || descFocused,
                    onDismissKeyboard = dismissKeyboard
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = nameText.trim()
                    val trimmedDesc = descriptionText.trim()
                    dismissAndRun {
                        onSave(
                            ledgerToEdit?.id,
                            trimmedName,
                            trimmedDesc,
                            selectedIcon,
                            selectedColor
                        )
                    }
                },
                enabled = nameText.trim().isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(selectedColor)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .testTag("save_ledger_button")
            ) {
                Text(
                    text = if (ledgerToEdit == null) "Tạo sổ" else "Lưu thay đổi",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { dismissAndRun(onDismiss) },
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Hủy", maxLines = 1, softWrap = false)
            }
        }
    )
}

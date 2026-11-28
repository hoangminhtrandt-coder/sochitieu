package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BudgetProgress
import com.example.data.model.CategoryEntity
import com.example.data.model.DefaultCategories
import com.example.data.model.TransactionType
import com.example.ui.components.AutoScaleText
import com.example.ui.components.BudgetItemCard
import com.example.ui.components.CategoryIconHelper
import com.example.ui.components.KeyboardAutoDismissEffect
import com.example.ui.components.KeyboardDismissBar
import com.example.ui.components.KeyboardDoneTrailingButton
import com.example.ui.components.LedgerManagerSheet
import com.example.ui.components.LedgerSwitcherBadge
import com.example.ui.components.dismissKeyboardOnTap
import com.example.ui.components.rememberDismissAndRun
import com.example.ui.components.rememberKeyboardDismisser
import com.example.ui.components.rememberPlatformImeOptions
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.viewmodel.FinanceUiState
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.TimeUtils

@Composable
fun BudgetScreen(
    uiState: FinanceUiState,
    viewModel: FinanceViewModel,
    modifier: Modifier = Modifier
) {
    var showBudgetDialog by remember { mutableStateOf(false) }
    var selectedBudgetForEdit by remember { mutableStateOf<BudgetProgress?>(null) }
    var budgetToDeleteConfirm by remember { mutableStateOf<BudgetProgress?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var selectedCategoryForEdit by remember { mutableStateOf<CategoryEntity?>(null) }
    var showLedgerManagerSheet by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("budget_screen_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AutoScaleText(
                            text = "Hạn Mức Ngân Sách",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            minFontSize = 18.sp,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Sổ: ${uiState.activeLedger.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LedgerSwitcherBadge(
                        activeLedger = uiState.activeLedger,
                        ledgerCount = uiState.ledgers.size,
                        onClick = { showLedgerManagerSheet = true },
                        modifier = Modifier.widthIn(max = 180.dp)
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("total_budget_card"),
                    shape = RoundedCornerShape(26.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF064E3B),
                                        Color(0xFF047857),
                                        Color(0xFF0D9488)
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ngân sách tháng ${uiState.currentMonth}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.22f)
                                ) {
                                    val percent = if (uiState.totalBudget > 0)
                                        (uiState.totalBudgetSpent / uiState.totalBudget) * 100
                                    else 0.0
                                    Text(
                                        text = "Đã chi ${TimeUtils.formatZeroDecimal(percent)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            AutoScaleText(
                                text = TimeUtils.formatVnd(uiState.totalBudget),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                minFontSize = 18.sp,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            val overallProgress = if (uiState.totalBudget > 0)
                                (uiState.totalBudgetSpent / uiState.totalBudget).toFloat().coerceIn(0f, 1f)
                            else 0f

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color.White.copy(alpha = 0.25f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(overallProgress)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.White)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Đã chi",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                    AutoScaleText(
                                        text = TimeUtils.formatVnd(uiState.totalBudgetSpent),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        minFontSize = 11.sp,
                                        maxLines = 1,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                val remainingTotal = uiState.totalBudget - uiState.totalBudgetSpent
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = "Còn lại",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                    AutoScaleText(
                                        text = TimeUtils.formatVnd(remainingTotal.coerceAtLeast(0.0)),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        minFontSize = 11.sp,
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

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Danh mục ngân sách (${uiState.budgetProgressList.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedCategoryForEdit = null
                                showCategoryDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("add_custom_category_button")
                        ) {
                            Icon(imageVector = Icons.Default.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tạo danh mục",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                selectedBudgetForEdit = null
                                showBudgetDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("add_budget_button")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Thêm hạn mức",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (uiState.userDefinedCategories.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Danh mục bạn tự tạo (${uiState.userDefinedCategories.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Nhấn để sửa/xóa",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(uiState.userDefinedCategories, key = { it.id }) { cat ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier
                                        .clickable {
                                            selectedCategoryForEdit = cat
                                            showCategoryDialog = true
                                        }
                                        .testTag("user_category_${cat.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color(cat.color).copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = CategoryIconHelper.getIcon(cat.iconName),
                                                contentDescription = cat.name,
                                                tint = Color(cat.color),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = cat.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (cat.budgetLimit > 0) {
                                                Text(
                                                    text = TimeUtils.formatVnd(cat.budgetLimit),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.budgetProgressList.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Savings,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Chưa thiết lập ngân sách",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tùy chỉnh hạn mức cho từng danh mục như Ăn uống, Mua sắm... hoặc tạo danh mục của riêng bạn để quản lý chi tiêu hiệu quả.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(uiState.budgetProgressList, key = { it.budgetId.toString() + "_" + it.categoryId }) { item ->
                    BudgetItemCard(
                        item = item,
                        onEditClick = {
                            selectedBudgetForEdit = item
                            showBudgetDialog = true
                        },
                        onDeleteClick = {
                            budgetToDeleteConfirm = item
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }

    if (showBudgetDialog) {
        BudgetEditDialog(
            existingBudget = selectedBudgetForEdit,
            availableCategories = uiState.expenseCategories,
            onDismiss = {
                showBudgetDialog = false
                selectedBudgetForEdit = null
            },
            onSave = { categoryId, categoryName, limit ->
                viewModel.saveCategoryBudget(categoryId, categoryName, limit)
                showBudgetDialog = false
                selectedBudgetForEdit = null
            },
            onDelete = { budgetId, categoryId ->
                viewModel.deleteBudget(budgetId, categoryId)
                showBudgetDialog = false
                selectedBudgetForEdit = null
            }
        )
    }

    budgetToDeleteConfirm?.let { target ->
        AlertDialog(
            onDismissRequest = { budgetToDeleteConfirm = null },
            title = {
                Text(
                    text = "Xóa ngân sách danh mục?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Bạn có chắc muốn xóa hạn mức chi tiêu cho danh mục \"${target.categoryName}\" (${TimeUtils.formatVnd(target.limit)}) không? Các giao dịch đã lưu sẽ không bị xóa."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteBudget(target.budgetId, target.categoryId)
                        budgetToDeleteConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("confirm_delete_budget_button")
                ) {
                    Text("Xóa")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { budgetToDeleteConfirm = null }
                ) {
                    Text("Hủy")
                }
            }
        )
    }

    if (showCategoryDialog) {
        CreateOrEditCategoryDialog(
            categoryToEdit = selectedCategoryForEdit,
            onDismiss = {
                showCategoryDialog = false
                selectedCategoryForEdit = null
            },
            onSave = { id, name, type, iconName, color, limit ->
                viewModel.saveCategory(
                    id = id,
                    name = name,
                    type = type,
                    iconName = iconName,
                    color = color,
                    budgetLimit = limit
                )
                showCategoryDialog = false
                selectedCategoryForEdit = null
            },
            onDelete = { id ->
                viewModel.deleteCategory(id)
                showCategoryDialog = false
                selectedCategoryForEdit = null
            }
        )
    }

    if (showLedgerManagerSheet) {
        LedgerManagerSheet(
            ledgers = uiState.ledgers,
            activeLedgerId = uiState.activeLedgerId,
            ledgerSummaries = uiState.ledgerSummaries,
            onSelectLedger = { ledgerId -> viewModel.selectLedger(ledgerId) },
            onSaveLedger = { id, name, description, iconName, color ->
                viewModel.saveLedger(id, name, description, iconName, color)
            },
            onDeleteLedger = { ledgerId -> viewModel.deleteLedger(ledgerId) },
            onDismiss = { showLedgerManagerSheet = false }
        )
    }
}

@Composable
fun BudgetEditDialog(
    existingBudget: BudgetProgress? = null,
    availableCategories: List<CategoryEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (categoryId: String, categoryName: String, limit: Double) -> Unit,
    onDelete: (budgetId: Long, categoryId: String) -> Unit
) {
    val categoriesList = if (availableCategories.isNotEmpty()) {
        availableCategories
    } else {
        DefaultCategories.getDefaultEntities().filter { it.type == TransactionType.EXPENSE }
    }

    var selectedCatId by remember {
        mutableStateOf(
            if (existingBudget != null) {
                existingBudget.categoryId
            } else {
                categoriesList.firstOrNull()?.id ?: "food"
            }
        )
    }

    val selectedCat = categoriesList.find { it.id == selectedCatId } ?: categoriesList.first()

    var limitText by remember {
        mutableStateOf(
            if (existingBudget != null && existingBudget.limit > 0)
                existingBudget.limit.toLong().toString()
            else ""
        )
    }

    val presetAmounts = listOf(1000000L, 2000000L, 3000000L, 5000000L, 10000000L)
    val dismissKeyboard = rememberKeyboardDismisser()
    val dismissAndRun = rememberDismissAndRun(dismissKeyboard)
    val platformImeOptions = rememberPlatformImeOptions(dismissKeyboard)
    var limitFocused by remember { mutableStateOf(false) }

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
                    text = if (existingBudget == null) "Thêm Ngân Sách Danh Mục" else "Sửa Ngân Sách ${existingBudget.categoryName}",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dismissKeyboardOnTap(dismissKeyboard)
            ) {
                if (existingBudget == null) {
                    Text(
                        text = "Chọn danh mục:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(categoriesList) { cat ->
                            val isSelected = selectedCatId == cat.id
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    dismissKeyboard()
                                    selectedCatId = cat.id
                                },
                                label = { Text(cat.name, style = MaterialTheme.typography.bodySmall) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Text(
                    text = "Hạn mức ngân sách tháng (VNĐ):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { input -> limitText = input.filter { it.isDigit() } },
                    placeholder = { Text("3000000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                        platformImeOptions = platformImeOptions
                    ),
                    keyboardActions = KeyboardActions(onDone = { dismissKeyboard() }),
                    trailingIcon = { KeyboardDoneTrailingButton(limitFocused, dismissKeyboard) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { limitFocused = it.isFocused }
                        .testTag("budget_amount_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Gợi ý nhanh:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(presetAmounts) { preset ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            onClick = {
                                dismissKeyboard()
                                limitText = preset.toString()
                            }
                        ) {
                            Text(
                                text = TimeUtils.formatVnd(preset.toDouble()),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                KeyboardDismissBar(
                    visible = limitFocused,
                    onDismissKeyboard = dismissKeyboard,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = limitText.toDoubleOrNull() ?: 0.0
                    if (parsed > 0) {
                        dismissAndRun { onSave(selectedCat.id, selectedCat.name, parsed) }
                    } else {
                        dismissKeyboard()
                    }
                },
                enabled = (limitText.toDoubleOrNull() ?: 0.0) > 0,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("confirm_budget_button")
            ) {
                Text("Lưu hạn mức")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingBudget != null) {
                    TextButton(
                        onClick = {
                            dismissAndRun { onDelete(existingBudget.budgetId, existingBudget.categoryId) }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = ExpenseRed),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("delete_budget_dialog_button")
                    ) {
                        Text("Xóa", maxLines = 1, softWrap = false)
                    }
                }
                TextButton(
                    onClick = { dismissAndRun(onDismiss) },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Hủy", maxLines = 1, softWrap = false)
                }
            }
        }
    )
}

@Composable
fun CreateOrEditCategoryDialog(
    categoryToEdit: CategoryEntity? = null,
    onDismiss: () -> Unit,
    onSave: (id: String?, name: String, type: TransactionType, iconName: String, color: Long, budgetLimit: Double) -> Unit,
    onDelete: ((id: String) -> Unit)? = null
) {
    var nameText by remember { mutableStateOf(categoryToEdit?.name ?: "") }
    var selectedType by remember { mutableStateOf(categoryToEdit?.type ?: TransactionType.EXPENSE) }
    var budgetText by remember {
        mutableStateOf(
            if (categoryToEdit != null && categoryToEdit.budgetLimit > 0)
                categoryToEdit.budgetLimit.toLong().toString()
            else ""
        )
    }

    val availableIcons = listOf(
        "Restaurant", "DirectionsCar", "ShoppingBag", "ReceiptLong", "SportsEsports",
        "LocalHospital", "School", "Home", "Payments", "CardGiftcard",
        "TrendingUp", "Work", "Favorite", "AttachMoney", "MoreHoriz"
    )

    val availableColors = listOf(
        0xFFEF4444L,
        0xFF3B82F6L,
        0xFF10B981L,
        0xFFF59E0BL,
        0xFF8B5CF6L,
        0xFFEC4899L,
        0xFF06B6D4L,
        0xFF14B8A6L
    )

    var selectedIcon by remember {
        mutableStateOf(categoryToEdit?.iconName ?: availableIcons.first())
    }

    var selectedColor by remember {
        mutableStateOf(categoryToEdit?.color ?: availableColors.first())
    }
    val dismissKeyboard = rememberKeyboardDismisser()
    val dismissAndRun = rememberDismissAndRun(dismissKeyboard)
    val platformImeOptions = rememberPlatformImeOptions(dismissKeyboard)
    val budgetFocusRequester = remember { FocusRequester() }
    var nameFocused by remember { mutableStateOf(false) }
    var budgetFocused by remember { mutableStateOf(false) }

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
                    text = if (categoryToEdit == null) "Tạo Danh Mục Ngân Sách" else "Sửa Danh Mục: ${categoryToEdit.name}",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dismissKeyboardOnTap(dismissKeyboard)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Tên danh mục:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    placeholder = { Text("Ví dụ: Nuôi thú cưng, Cà phê...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (selectedType == TransactionType.EXPENSE) ImeAction.Next else ImeAction.Done,
                        platformImeOptions = platformImeOptions
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { budgetFocusRequester.requestFocus() },
                        onDone = { dismissKeyboard() }
                    ),
                    trailingIcon = { KeyboardDoneTrailingButton(nameFocused, dismissKeyboard) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { nameFocused = it.isFocused }
                        .testTag("custom_category_name_input")
                )

                Text(
                    text = "Loại giao dịch:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clickable {
                                dismissKeyboard()
                                selectedType = TransactionType.EXPENSE
                            },
                        shape = RoundedCornerShape(9.dp),
                        color = if (selectedType == TransactionType.EXPENSE) ExpenseRed else Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Chi tiêu",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedType == TransactionType.EXPENSE) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clickable {
                                dismissKeyboard()
                                selectedType = TransactionType.INCOME
                            },
                        shape = RoundedCornerShape(9.dp),
                        color = if (selectedType == TransactionType.INCOME) IncomeGreen else Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Thu nhập",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedType == TransactionType.INCOME) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (selectedType == TransactionType.EXPENSE) {
                    Text(
                        text = "Hạn mức chi tiêu hàng tháng (VNĐ):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { input -> budgetText = input.filter { it.isDigit() } },
                        placeholder = { Text("0 (Không bắt buộc)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                            platformImeOptions = platformImeOptions
                        ),
                        keyboardActions = KeyboardActions(onDone = { dismissKeyboard() }),
                        trailingIcon = { KeyboardDoneTrailingButton(budgetFocused, dismissKeyboard) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(budgetFocusRequester)
                            .onFocusChanged { budgetFocused = it.isFocused }
                            .testTag("custom_category_budget_input")
                    )
                }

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
                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    dismissKeyboard()
                                    selectedIcon = iconName
                                }
                                .then(
                                    if (isSelected) Modifier.border(2.dp, EmeraldPrimary, RoundedCornerShape(10.dp))
                                    else Modifier
                                ),
                            color = if (isSelected) EmeraldPrimary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CategoryIconHelper.getIcon(iconName),
                                    contentDescription = iconName,
                                    tint = if (isSelected) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Màu sắc:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(availableColors) { col ->
                        val isSelected = selectedColor == col
                        Box(
                            modifier = Modifier
                                .size(34.dp)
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
                    visible = nameFocused || budgetFocused,
                    onDismissKeyboard = dismissKeyboard
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = nameText.trim()
                    val limit = budgetText.toDoubleOrNull() ?: 0.0
                    dismissAndRun {
                        onSave(
                            categoryToEdit?.id,
                            trimmedName,
                            selectedType,
                            selectedIcon,
                            selectedColor,
                            limit
                        )
                    }
                },
                enabled = nameText.trim().isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .testTag("save_custom_category_button")
            ) {
                Text("Lưu danh mục", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (categoryToEdit != null && !categoryToEdit.isDefault && onDelete != null) {
                    TextButton(
                        onClick = {
                            dismissAndRun { onDelete(categoryToEdit.id) }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = ExpenseRed),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("delete_custom_category_button")
                    ) {
                        Text("Xóa", maxLines = 1, softWrap = false)
                    }
                }
                TextButton(
                    onClick = { dismissAndRun(onDismiss) },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Hủy", maxLines = 1, softWrap = false)
                }
            }
        }
    )
}

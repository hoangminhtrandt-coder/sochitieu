package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.data.model.CategoryEntity
import com.example.data.model.DefaultCategories
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.platform.LocalPlatformServices
import com.example.platform.rememberMediaPickerController
import com.example.ui.components.KeyboardAutoDismissEffect
import com.example.ui.components.KeyboardDismissBar
import com.example.ui.components.KeyboardDoneTrailingButton
import com.example.ui.components.dismissKeyboardOnTap
import com.example.ui.components.rememberDismissAndRun
import com.example.ui.components.rememberKeyboardDismisser
import com.example.ui.components.rememberPlatformImeOptions
import com.example.ui.components.AutoScaleText
import com.example.ui.components.CategoryIconHelper
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.TimeUtils
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTransactionSheet(
    initialTransaction: TransactionEntity? = null,
    defaultType: TransactionType = TransactionType.EXPENSE,
    activeLedgerName: String = "Sổ cá nhân",
    categories: List<CategoryEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        type: TransactionType,
        amount: Double,
        categoryId: String,
        categoryName: String,
        categoryIcon: String,
        categoryColor: Long,
        date: Long,
        note: String,
        wallet: String,
        invoiceUri: String?
    ) -> Unit,
    onDelete: (id: Long) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val platformServices = LocalPlatformServices.current
    val invoiceStorage = platformServices.invoiceStorage
    val feedback = platformServices.messageFeedback
    val coilPlatformContext = LocalPlatformContext.current

    var selectedType by remember {
        mutableStateOf(initialTransaction?.type ?: defaultType)
    }

    var amountText by remember {
        mutableStateOf(
            if (initialTransaction != null && initialTransaction.amount > 0)
                initialTransaction.amount.toLong().toString()
            else ""
        )
    }

    val availableCategories = remember(selectedType, categories) {
        val matching = categories.filter { it.type == selectedType }.map { it.toCategory() }
        if (matching.isNotEmpty()) {
            matching
        } else {
            if (selectedType == TransactionType.EXPENSE)
                DefaultCategories.expenseCategories
            else
                DefaultCategories.incomeCategories
        }
    }

    var selectedCategory by remember(selectedType) {
        mutableStateOf(
            if (initialTransaction != null && initialTransaction.type == selectedType) {
                availableCategories.find { it.id == initialTransaction.categoryId } ?: availableCategories.first()
            } else {
                availableCategories.first()
            }
        )
    }

    var selectedWallet by remember {
        mutableStateOf(initialTransaction?.wallet ?: DefaultCategories.walletOptions.first())
    }

    var noteText by remember {
        mutableStateOf(initialTransaction?.note ?: "")
    }

    var selectedDate by remember {
        mutableLongStateOf(initialTransaction?.date ?: TimeUtils.currentTimeMillis())
    }

    var selectedInvoiceUri by remember {
        mutableStateOf(initialTransaction?.invoiceUri)
    }

    var showFullscreenInvoice by remember { mutableStateOf(false) }

    val mediaPicker = rememberMediaPickerController(
        onImageSaved = { savedPath -> selectedInvoiceUri = savedPath },
        onError = { err -> feedback.showMessage(err) }
    )

    var showDatePickerDialog by remember { mutableStateOf(false) }
    val dismissKeyboard = rememberKeyboardDismisser()
    val dismissAndRun = rememberDismissAndRun(dismissKeyboard)
    val platformImeOptions = rememberPlatformImeOptions(dismissKeyboard)
    var amountFocused by remember { mutableStateOf(false) }
    var noteFocused by remember { mutableStateOf(false) }

    val openDatePicker: () -> Unit = {
        dismissAndRun { showDatePickerDialog = true }
    }

    LaunchedEffect(showDatePickerDialog) {
        if (showDatePickerDialog) {
            dismissKeyboard()
            delay(120)
            dismissKeyboard()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { dismissAndRun(onDismiss) },
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("add_transaction_sheet")
    ) {
        KeyboardAutoDismissEffect(dismissKeyboard)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .dismissKeyboardOnTap(dismissKeyboard)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initialTransaction == null) "Thêm Giao Dịch Mới" else "Chỉnh Sửa Giao Dịch",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldPrimary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "Sổ: $activeLedgerName",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { dismissAndRun(onDismiss) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_sheet_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Đóng")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable {
                            dismissKeyboard()
                            selectedType = TransactionType.EXPENSE
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selectedType == TransactionType.EXPENSE) ExpenseRed else Color.Transparent,
                    shadowElevation = if (selectedType == TransactionType.EXPENSE) 2.dp else 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Chi tiêu (-)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedType == TransactionType.EXPENSE) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable {
                            dismissKeyboard()
                            selectedType = TransactionType.INCOME
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selectedType == TransactionType.INCOME) IncomeGreen else Color.Transparent,
                    shadowElevation = if (selectedType == TransactionType.INCOME) 2.dp else 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Thu nhập (+)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedType == TransactionType.INCOME) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Số tiền (VNĐ)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }
                    amountText = filtered
                },
                placeholder = { Text("0 ₫", fontSize = 24.sp, fontWeight = FontWeight.Bold) },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (selectedType == TransactionType.EXPENSE) ExpenseRed else IncomeGreen
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    platformImeOptions = platformImeOptions
                ),
                keyboardActions = KeyboardActions(onDone = { dismissKeyboard() }),
                trailingIcon = { KeyboardDoneTrailingButton(amountFocused, dismissKeyboard) },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { amountFocused = it.isFocused }
                    .testTag("amount_input_field"),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (selectedType == TransactionType.EXPENSE) ExpenseRed else IncomeGreen,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Chọn danh mục",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                availableCategories.chunked(3).forEach { rowCategories ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowCategories.forEach { category ->
                            val isSelected = selectedCategory.id == category.id
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(72.dp)
                                    .testTag("category_chip_${category.id}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) Color(category.color).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = if (isSelected) BorderStroke(2.dp, Color(category.color)) else null,
                                onClick = {
                                    dismissKeyboard()
                                    selectedCategory = category
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconHelper.getIcon(category.iconName),
                                        contentDescription = category.name,
                                        tint = Color(category.color),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    AutoScaleText(
                                        text = category.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        minFontSize = 9.sp,
                                        maxLines = 1,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        repeat(3 - rowCategories.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Tài khoản / Ví",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(DefaultCategories.walletOptions) { wallet ->
                    val isSelected = selectedWallet == wallet
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            dismissKeyboard()
                            selectedWallet = wallet
                        },
                        label = { Text(wallet, style = MaterialTheme.typography.bodySmall) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.15f),
                            selectedLabelColor = EmeraldPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Thời gian",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )

                TextButton(
                    onClick = openDatePicker,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("open_calendar_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Mở lịch biểu",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Mở lịch biểu",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

            val isTodaySelected = TimeUtils.isToday(selectedDate)
            val isYesterdaySelected = TimeUtils.isYesterday(selectedDate)
            val isCustomDate = !isTodaySelected && !isYesterdaySelected

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = isTodaySelected,
                        onClick = {
                            dismissKeyboard()
                            selectedDate = TimeUtils.currentTimeMillis()
                        },
                        label = { Text("Hôm nay", maxLines = 1, softWrap = false) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.15f),
                            selectedLabelColor = EmeraldPrimary
                        ),
                        modifier = Modifier.testTag("date_today_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = isYesterdaySelected,
                        onClick = {
                            dismissKeyboard()
                            selectedDate = TimeUtils.yesterdayTimestamp()
                        },
                        label = { Text("Hôm qua", maxLines = 1, softWrap = false) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.15f),
                            selectedLabelColor = EmeraldPrimary
                        ),
                        modifier = Modifier.testTag("date_yesterday_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = isCustomDate,
                        onClick = openDatePicker,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (isCustomDate) TimeUtils.formatDate(selectedDate) else "Lịch biểu",
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.15f),
                            selectedLabelColor = EmeraldPrimary
                        ),
                        modifier = Modifier.testTag("date_calendar_chip")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = openDatePicker)
                    .testTag("selected_date_card"),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(
                    1.dp,
                    if (isCustomDate) EmeraldPrimary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = EmeraldPrimary.copy(alpha = 0.15f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = TimeUtils.formatDateWithDayName(selectedDate),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Chạm để chọn ngày khác trên lịch biểu",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Chọn trên lịch",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Ghi chú",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = { Text("Ví dụ: Cơm trưa với bạn bè, Mua sách...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done,
                    platformImeOptions = platformImeOptions
                ),
                keyboardActions = KeyboardActions(onDone = { dismissKeyboard() }),
                trailingIcon = { KeyboardDoneTrailingButton(noteFocused, dismissKeyboard) },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { noteFocused = it.isFocused }
                    .testTag("note_input_field"),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ảnh hoá đơn / Biên lai",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!selectedInvoiceUri.isNullOrBlank()) {
                    Text(
                        text = "✓ Đã đính kèm",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (selectedInvoiceUri.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Đính kèm ảnh hoá đơn, chứng từ giúp bạn dễ dàng lưu trữ và tra cứu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    dismissAndRun { mediaPicker.launchCamera() }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_capture_invoice_camera"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = EmeraldPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Chụp ảnh",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    dismissAndRun { mediaPicker.launchGallery() }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_pick_invoice_gallery"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = EmeraldPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Chọn thư viện",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_preview_card"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            .compositeOver(MaterialTheme.colorScheme.surface)
                    ),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    dismissAndRun { showFullscreenInvoice = true }
                                }
                                .testTag("invoice_thumbnail_preview")
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(coilPlatformContext)
                                    .data(invoiceStorage.resolveImageModel(selectedInvoiceUri!!))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Ảnh hoá đơn",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )

                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.65f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Xem ảnh lớn",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(
                                    onClick = {
                                        dismissAndRun { mediaPicker.launchCamera() }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("btn_retake_invoice_camera")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoCamera,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = EmeraldPrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Chụp lại", style = MaterialTheme.typography.labelMedium)
                                }

                                TextButton(
                                    onClick = {
                                        dismissAndRun { mediaPicker.launchGallery() }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("btn_change_invoice_gallery")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = EmeraldPrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Đổi ảnh", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            IconButton(
                                onClick = {
                                    dismissKeyboard()
                                    invoiceStorage.deleteImageFile(selectedInvoiceUri)
                                    selectedInvoiceUri = null
                                },
                                modifier = Modifier.testTag("delete_invoice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Xóa ảnh hóa đơn",
                                    tint = ExpenseRed
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            KeyboardDismissBar(
                visible = amountFocused || noteFocused,
                onDismissKeyboard = dismissKeyboard,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialTransaction != null) {
                    OutlinedButton(
                        onClick = {
                            dismissAndRun {
                                onDelete(initialTransaction.id)
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("delete_tx_button")
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Xóa")
                    }
                }

                Button(
                    onClick = {
                        val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
                        if (parsedAmount > 0) {
                            val trimmedNote = noteText.trim()
                            dismissAndRun {
                                onSave(
                                    initialTransaction?.id ?: 0L,
                                    selectedType,
                                    parsedAmount,
                                    selectedCategory.id,
                                    selectedCategory.name,
                                    selectedCategory.iconName,
                                    selectedCategory.color,
                                    selectedDate,
                                    trimmedNote,
                                    selectedWallet,
                                    selectedInvoiceUri
                                )
                                onDismiss()
                            }
                        } else {
                            dismissKeyboard()
                        }
                    },
                    enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedType == TransactionType.EXPENSE) ExpenseRed else IncomeGreen
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("save_tx_button")
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (initialTransaction == null) "Lưu Giao Dịch" else "Cập Nhật Giao Dịch",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    if (showFullscreenInvoice && selectedInvoiceUri != null) {
        Dialog(
            onDismissRequest = { dismissAndRun { showFullscreenInvoice = false } },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            KeyboardAutoDismissEffect(dismissKeyboard)
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                color = Color.Black
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = ImageRequest.Builder(coilPlatformContext)
                            .data(invoiceStorage.resolveImageModel(selectedInvoiceUri!!))
                            .crossfade(true)
                            .build(),
                        contentDescription = "Xem ảnh hoá đơn",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 64.dp, bottom = 32.dp, start = 8.dp, end = 8.dp)
                            .testTag("fullscreen_invoice_image")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ảnh hoá đơn / Chứng từ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        IconButton(
                            onClick = { showFullscreenInvoice = false },
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.2f), CircleShape)
                                .testTag("close_fullscreen_invoice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Đóng",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePickerDialog) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate
        )

        DatePickerDialog(
            onDismissRequest = {
                dismissAndRun { showDatePickerDialog = false }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            selectedDate = TimeUtils.utcPickerMillisToLocalMillis(utcMillis, selectedDate)
                        }
                        dismissAndRun { showDatePickerDialog = false }
                    },
                    modifier = Modifier.testTag("date_picker_confirm_button")
                ) {
                    Text(
                        text = "Xác nhận",
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        dismissAndRun { showDatePickerDialog = false }
                    },
                    modifier = Modifier.testTag("date_picker_dismiss_button")
                ) {
                    Text(text = "Hủy")
                }
            }
        ) {
            KeyboardAutoDismissEffect(dismissKeyboard)
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "Chọn ngày giao dịch (Lịch biểu)",
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    }
}

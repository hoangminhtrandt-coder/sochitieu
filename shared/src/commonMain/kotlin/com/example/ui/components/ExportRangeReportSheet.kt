package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportRangeReportSheet(
    allTransactions: List<TransactionEntity>,
    onDismiss: () -> Unit,
    onExportPdf: (startDate: Long, endDate: Long) -> Unit,
    onExportExcel: (startDate: Long, endDate: Long) -> Unit,
    initialStartDate: Long? = null,
    initialEndDate: Long? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val defaultStart = remember {
        val now = TimeUtils.currentTimeMillis()
        TimeUtils.getMonthRange(TimeUtils.currentMonth(now), TimeUtils.currentYear(now)).first
    }
    val defaultEnd = remember { TimeUtils.currentTimeMillis() }

    var startDate by remember { mutableLongStateOf(initialStartDate ?: defaultStart) }
    var endDate by remember { mutableLongStateOf(initialEndDate ?: defaultEnd) }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    val dismissKeyboard = rememberKeyboardDismisser()
    val dismissAndRun = rememberDismissAndRun(dismissKeyboard)

    LaunchedEffect(showStartDatePicker, showEndDatePicker) {
        if (showStartDatePicker || showEndDatePicker) {
            dismissKeyboard()
        }
    }

    val normalizedRange by remember(startDate, endDate) {
        derivedStateOf { TimeUtils.normalizeRange(startDate, endDate) }
    }

    val matchingTransactions by remember(normalizedRange, allTransactions) {
        derivedStateOf {
            val (s, e) = normalizedRange
            allTransactions.filter { it.date in s..e }
        }
    }

    val totalIncome by remember(matchingTransactions) {
        derivedStateOf {
            matchingTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        }
    }

    val totalExpense by remember(matchingTransactions) {
        derivedStateOf {
            matchingTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        }
    }

    val netBalance by remember(totalIncome, totalExpense) {
        derivedStateOf { totalIncome - totalExpense }
    }

    ModalBottomSheet(
        onDismissRequest = { dismissAndRun(onDismiss) },
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("export_range_report_sheet")
    ) {
        KeyboardAutoDismissEffect(dismissKeyboard)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .dismissKeyboardOnTap(dismissKeyboard)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = CircleShape,
                        color = EmeraldPrimary.copy(alpha = 0.15f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Xuất Báo Cáo Thu Chi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Chọn khoảng thời gian tùy chỉnh để xuất báo cáo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { dismissAndRun(onDismiss) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_export_sheet_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Đóng")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Chọn nhanh kỳ báo cáo",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val now = TimeUtils.currentTimeMillis()
                            val (s, e) = TimeUtils.getMonthRange(TimeUtils.currentMonth(now), TimeUtils.currentYear(now))
                            startDate = s
                            endDate = e
                        },
                        label = { Text("Tháng này") },
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val (s, e) = TimeUtils.getLastMonthRange()
                            startDate = s
                            endDate = e
                        },
                        label = { Text("Tháng trước") },
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val (s, e) = TimeUtils.getLast30DaysRange()
                            startDate = s
                            endDate = e
                        },
                        label = { Text("30 ngày qua") },
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val (s, e) = TimeUtils.getYearRange(TimeUtils.currentYear())
                            startDate = s
                            endDate = e
                        },
                        label = { Text("Năm nay") },
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                item {
                    FilterChip(
                        selected = false,
                        onClick = {
                            startDate = 0L
                            endDate = TimeUtils.currentTimeMillis()
                        },
                        label = { Text("Toàn bộ") },
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Khoảng thời gian (Từ ngày - Đến ngày)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { dismissAndRun { showStartDatePicker = true } }
                        .testTag("export_start_date_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Từ ngày",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        AutoScaleText(
                            text = TimeUtils.formatDate(startDate),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            minFontSize = 12.sp,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "đến",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { dismissAndRun { showEndDatePicker = true } }
                        .testTag("export_end_date_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Đến ngày",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        AutoScaleText(
                            text = TimeUtils.formatDate(endDate),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            minFontSize = 12.sp,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_summary_preview_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Xem trước số liệu kỳ này",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldPrimary.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "${matchingTransactions.size} giao dịch",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tổng thu (+)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            AutoScaleText(
                                text = TimeUtils.formatVnd(totalIncome),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = IncomeGreen,
                                minFontSize = 10.sp,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Tổng chi (-)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            AutoScaleText(
                                text = TimeUtils.formatVnd(totalExpense),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = ExpenseRed,
                                minFontSize = 10.sp,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Số dư ròng",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            AutoScaleText(
                                text = TimeUtils.formatVnd(netBalance),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (netBalance >= 0) EmeraldPrimary else ExpenseRed,
                                minFontSize = 10.sp,
                                maxLines = 1,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        val (s, e) = normalizedRange
                        dismissAndRun {
                            onDismiss()
                            onExportPdf(s, e)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("btn_export_range_pdf")
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Xuất PDF",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Button(
                    onClick = {
                        val (s, e) = normalizedRange
                        dismissAndRun {
                            onDismiss()
                            onExportExcel(s, e)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("btn_export_range_excel")
                ) {
                    Icon(
                        imageVector = Icons.Default.TableChart,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Xuất Excel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    if (showStartDatePicker) {
        val startPickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate
        )

        DatePickerDialog(
            onDismissRequest = {
                dismissAndRun { showStartDatePicker = false }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        startPickerState.selectedDateMillis?.let { utcMillis ->
                            startDate = TimeUtils.utcPickerMillisToLocalMillis(utcMillis, startDate)
                        }
                        dismissAndRun { showStartDatePicker = false }
                    },
                    modifier = Modifier.testTag("start_date_picker_confirm")
                ) {
                    Text("Xác nhận", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    dismissAndRun { showStartDatePicker = false }
                }) { Text("Hủy") }
            }
        ) {
            KeyboardAutoDismissEffect(dismissKeyboard)
            DatePicker(
                state = startPickerState,
                title = {
                    Text(
                        text = "Chọn ngày bắt đầu (Từ ngày)",
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    }

    if (showEndDatePicker) {
        val endPickerState = rememberDatePickerState(
            initialSelectedDateMillis = endDate
        )

        DatePickerDialog(
            onDismissRequest = {
                dismissAndRun { showEndDatePicker = false }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        endPickerState.selectedDateMillis?.let { utcMillis ->
                            endDate = TimeUtils.utcPickerMillisToLocalMillis(utcMillis, endDate)
                        }
                        dismissAndRun { showEndDatePicker = false }
                    },
                    modifier = Modifier.testTag("end_date_picker_confirm")
                ) {
                    Text("Xác nhận", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    dismissAndRun { showEndDatePicker = false }
                }) { Text("Hủy") }
            }
        ) {
            KeyboardAutoDismissEffect(dismissKeyboard)
            DatePicker(
                state = endPickerState,
                title = {
                    Text(
                        text = "Chọn ngày kết thúc (Đến ngày)",
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    }
}

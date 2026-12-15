package com.example.tracker.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tracker.data.Plan
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val IndonesianLocale = Locale("id", "ID")

// Data Models for Analytics
data class PlanAnalyticsSummary(
    val totalPlans: Int,
    val completedPlans: Int,
    val completionRate: Int,
    val totalDurationMinutes: Long,
    val busiestDayName: String,
    val peakTimePeriodName: String
)

data class DailyPlanStat(
    val date: LocalDate,
    val dayLabel: String,
    val totalPlans: Int,
    val completedPlans: Int,
    val durationMinutes: Long
)

data class WeeklyPlanStat(
    val weekLabel: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalPlans: Int,
    val completedPlans: Int,
    val completionRate: Int
)

data class MonthlyPlanStat(
    val monthLabel: String,
    val yearMonth: YearMonth,
    val totalPlans: Int,
    val completedPlans: Int,
    val completionRate: Int
)

data class TimePeriodStat(
    val name: String,
    val count: Int,
    val percentage: Int,
    val color: Color
)

data class PlanAnalyticsData(
    val summary: PlanAnalyticsSummary,
    val dailyStats: List<DailyPlanStat>,
    val weeklyStats: List<WeeklyPlanStat>,
    val monthlyStats: List<MonthlyPlanStat>,
    val timePeriodStats: List<TimePeriodStat>
)

fun computePlanAnalytics(plans: List<Plan>, zone: ZoneId = ZoneId.systemDefault()): PlanAnalyticsData {
    val today = LocalDate.now()
    val currentMonth = YearMonth.now()

    // 1. Daily stats (last 7 days including today)
    val dailyStats = (6 downTo 0).map { i ->
        val date = today.minusDays(i.toLong())
        val dayPlans = plans.filter { plan ->
            Instant.ofEpochMilli(plan.startTime).atZone(zone).toLocalDate() == date
        }
        val total = dayPlans.size
        val completed = dayPlans.count { it.isCompleted }
        val duration = dayPlans.sumOf { it.durationMinutes.toLong() }
        val dayLabel = date.format(DateTimeFormatter.ofPattern("EEE", IndonesianLocale)).replaceFirstChar { it.uppercase() }
        DailyPlanStat(
            date = date,
            dayLabel = dayLabel,
            totalPlans = total,
            completedPlans = completed,
            durationMinutes = duration
        )
    }

    // 2. Weekly stats (last 4 weeks)
    val currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weeklyStats = (3 downTo 0).map { i ->
        val weekStart = currentMonday.minusWeeks(i.toLong())
        val weekEnd = weekStart.plusDays(6)
        val weekPlans = plans.filter { plan ->
            val pDate = Instant.ofEpochMilli(plan.startTime).atZone(zone).toLocalDate()
            !pDate.isBefore(weekStart) && !pDate.isAfter(weekEnd)
        }
        val total = weekPlans.size
        val completed = weekPlans.count { it.isCompleted }
        val rate = if (total > 0) (completed * 100) / total else 0
        val weekLabel = "Mg ${4 - i}"
        WeeklyPlanStat(
            weekLabel = weekLabel,
            startDate = weekStart,
            endDate = weekEnd,
            totalPlans = total,
            completedPlans = completed,
            completionRate = rate
        )
    }

    // 3. Monthly stats (last 6 months)
    val monthlyStats = (5 downTo 0).map { i ->
        val ym = currentMonth.minusMonths(i.toLong())
        val monthPlans = plans.filter { plan ->
            YearMonth.from(Instant.ofEpochMilli(plan.startTime).atZone(zone)) == ym
        }
        val total = monthPlans.size
        val completed = monthPlans.count { it.isCompleted }
        val rate = if (total > 0) (completed * 100) / total else 0
        val label = ym.format(DateTimeFormatter.ofPattern("MMM yyyy", IndonesianLocale)).replaceFirstChar { it.uppercase() }
        MonthlyPlanStat(
            monthLabel = label,
            yearMonth = ym,
            totalPlans = total,
            completedPlans = completed,
            completionRate = rate
        )
    }

    // 4. Time Period stats
    var pagiCount = 0
    var siangCount = 0
    var soreCount = 0
    var malamCount = 0

    plans.forEach { plan ->
        val time = Instant.ofEpochMilli(plan.startTime).atZone(zone).toLocalTime()
        when (time.hour) {
            in 5..11 -> pagiCount++
            in 12..16 -> siangCount++
            in 17..20 -> soreCount++
            else -> malamCount++
        }
    }

    val grandTotal = plans.size
    val timePeriodStats = listOf(
        TimePeriodStat("Pagi (05:00 - 11:59)", pagiCount, if (grandTotal > 0) (pagiCount * 100) / grandTotal else 0, Color(0xFFF59E0B)),
        TimePeriodStat("Siang (12:00 - 16:59)", siangCount, if (grandTotal > 0) (siangCount * 100) / grandTotal else 0, Color(0xFF3B82F6)),
        TimePeriodStat("Sore (17:00 - 20:59)", soreCount, if (grandTotal > 0) (soreCount * 100) / grandTotal else 0, Color(0xFF8B5CF6)),
        TimePeriodStat("Malam (21:00 - 04:59)", malamCount, if (grandTotal > 0) (malamCount * 100) / grandTotal else 0, Color(0xFF64748B))
    )

    // 5. Summary metrics
    val totalPlans = plans.size
    val completedPlans = plans.count { it.isCompleted }
    val completionRate = if (totalPlans > 0) (completedPlans * 100) / totalPlans else 0
    val totalDurationMinutes = plans.sumOf { it.durationMinutes.toLong() }

    val dayCountMap = plans.groupingBy {
        Instant.ofEpochMilli(it.startTime).atZone(zone).dayOfWeek
    }.eachCount()
    val busiestDay = dayCountMap.maxByOrNull { it.value }?.key
    val busiestDayName = when (busiestDay) {
        DayOfWeek.MONDAY -> "Senin"
        DayOfWeek.TUESDAY -> "Selasa"
        DayOfWeek.WEDNESDAY -> "Rabu"
        DayOfWeek.THURSDAY -> "Kamis"
        DayOfWeek.FRIDAY -> "Jumat"
        DayOfWeek.SATURDAY -> "Sabtu"
        DayOfWeek.SUNDAY -> "Minggu"
        null -> "-"
    }

    val maxTimePeriod = timePeriodStats.maxByOrNull { it.count }
    val peakTimePeriodName = if (maxTimePeriod != null && maxTimePeriod.count > 0) {
        maxTimePeriod.name.substringBefore(" ")
    } else "-"

    val summary = PlanAnalyticsSummary(
        totalPlans = totalPlans,
        completedPlans = completedPlans,
        completionRate = completionRate,
        totalDurationMinutes = totalDurationMinutes,
        busiestDayName = busiestDayName,
        peakTimePeriodName = peakTimePeriodName
    )

    return PlanAnalyticsData(
        summary = summary,
        dailyStats = dailyStats,
        weeklyStats = weeklyStats,
        monthlyStats = monthlyStats,
        timePeriodStats = timePeriodStats
    )
}

/**
 * Kartu Ringkasan & Tombol Grafik Plan di Bagian Bawah / Header PlanScreen,
 * Mirip seperti tampilan budget pada MoneyScreen.
 */
@Composable
fun PlanAnalyticsCard(
    analyticsData: PlanAnalyticsData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val summary = analyticsData.summary

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Insights,
                        contentDescription = "Grafik Plan",
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column {
                    Text(
                        text = "Statistik & Grafik Plan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (summary.totalPlans > 0) {
                            "${summary.totalPlans} Plan • ${summary.completionRate}% Selesai • ${summary.busiestDayName}"
                        } else {
                            "Tekan untuk melihat grafik aktivitas & waktu"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Lihat Grafik",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

/**
 * Bottom Sheet Modal Grafik Plan
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanAnalyticsBottomSheet(
    analyticsData: PlanAnalyticsData,
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = "Grafik & Analisis Plan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tren aktivitas harian, mingguan, bulanan & waktu",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup")
                }
            }

            Spacer(Modifier.height(12.dp))

            // Body Content Scrollable
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Key Metrics Grid
                SummaryMetricsGrid(analyticsData.summary)

                // Filter Tabs: Harian, Perminggu, Perbulan, Waktu Jam
                var selectedTabIndex by remember { mutableIntStateOf(0) }
                val tabs = listOf("Per Hari", "Weekly", "Perbulan", "Waktu Jam")

                PrimaryTabRow(
                    selectedTabIndex = selectedTabIndex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }

                // Interactive Canvas Chart according to tab
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        when (selectedTabIndex) {
                            0 -> DailyChartView(analyticsData.dailyStats)
                            1 -> WeeklyChartView(analyticsData.weeklyStats)
                            2 -> MonthlyChartView(analyticsData.monthlyStats)
                            3 -> TimeDistributionView(analyticsData.timePeriodStats)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricsGrid(summary: PlanAnalyticsSummary) {
    val colors = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.EventAvailable,
                label = "Total Plan",
                value = "${summary.totalPlans}",
                subtext = "${summary.completedPlans} Selesai",
                containerColor = colors.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.CheckCircle,
                label = "Tingkat Selesai",
                value = "${summary.completionRate}%",
                subtext = if (summary.completionRate >= 80) "Sangat Baik 🎯" else "Pertahankan 👍",
                containerColor = colors.tertiaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.AccessTime,
                label = "Total Waktu Plan",
                value = formatDuration(Duration.ofMinutes(summary.totalDurationMinutes)),
                subtext = "Durasi terencana",
                containerColor = colors.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Schedule,
                label = "Hari & Jam Puncak",
                value = summary.busiestDayName,
                subtext = "Puncak: ${summary.peakTimePeriodName}",
                containerColor = colors.surfaceContainerHigh,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    subtext: String,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun DailyChartView(stats: List<DailyPlanStat>) {
    var selectedIndex by remember { mutableIntStateOf(stats.size - 1) }
    val selectedItem = stats.getOrNull(selectedIndex)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Grafik Harian (7 Hari Terakhir)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            LegendIndicator(
                totalColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                completedColor = MaterialTheme.colorScheme.primary
            )
        }

        DailyCanvasChart(
            stats = stats,
            selectedIndex = selectedIndex,
            onSelectIndex = { selectedIndex = it }
        )

        selectedItem?.let { item ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${item.dayLabel}, ${item.date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", IndonesianLocale))}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Total Durasi: ${formatDuration(Duration.ofMinutes(item.durationMinutes))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${item.completedPlans} / ${item.totalPlans} Selesai",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val pct = if (item.totalPlans > 0) (item.completedPlans * 100) / item.totalPlans else 0
                        Text(
                            text = "$pct% Selesai",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyCanvasChart(
    stats: List<DailyPlanStat>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val maxPlans = remember(stats) { (stats.maxOfOrNull { it.totalPlans } ?: 1).coerceAtLeast(4) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceContainerHighest
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(stats) {
                    detectTapGestures { offset ->
                        val stepX = size.width / stats.size
                        val index = (offset.x / stepX).toInt().coerceIn(0, stats.size - 1)
                        onSelectIndex(index)
                    }
                }
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val bottomPadding = 32.dp.toPx()
            val topPadding = 20.dp.toPx()
            val chartHeight = canvasHeight - bottomPadding - topPadding
            val stepX = canvasWidth / stats.size
            val barWidth = stepX * 0.45f

            // Grid lines
            val gridLines = 3
            for (i in 0 until gridLines) {
                val y = topPadding + chartHeight * (1f - i.toFloat() / (gridLines - 1))
                drawLine(
                    color = surfaceVariant.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(canvasWidth, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                )
            }

            // Draw bars
            stats.forEachIndexed { index, item ->
                val centerX = stepX * index + stepX / 2f
                val left = centerX - barWidth / 2f
                val isSelected = selectedIndex == index

                val totalHeight = (item.totalPlans.toFloat() / maxPlans) * chartHeight
                val completedHeight = (item.completedPlans.toFloat() / maxPlans) * chartHeight

                // Total bar background
                if (item.totalPlans > 0) {
                    drawRoundRect(
                        color = if (isSelected) primaryColor.copy(alpha = 0.25f) else surfaceVariant,
                        topLeft = Offset(left, topPadding + chartHeight - totalHeight),
                        size = Size(barWidth, totalHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                } else {
                    drawCircle(
                        color = surfaceVariant,
                        radius = 3.dp.toPx(),
                        center = Offset(centerX, topPadding + chartHeight - 4.dp.toPx())
                    )
                }

                // Completed bar foreground
                if (item.completedPlans > 0) {
                    drawRoundRect(
                        color = if (isSelected) tertiaryColor else primaryColor,
                        topLeft = Offset(left, topPadding + chartHeight - completedHeight),
                        size = Size(barWidth, completedHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }

                // Selected border
                if (isSelected && item.totalPlans > 0) {
                    drawRoundRect(
                        color = tertiaryColor,
                        topLeft = Offset(left - 2.dp.toPx(), topPadding + chartHeight - totalHeight - 2.dp.toPx()),
                        size = Size(barWidth + 4.dp.toPx(), totalHeight + 4.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }

        // X Labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            stats.forEachIndexed { index, item ->
                val isSelected = selectedIndex == index
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectIndex(index) }
                        .padding(vertical = 4.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text = item.dayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${item.date.dayOfMonth}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyChartView(stats: List<WeeklyPlanStat>) {
    var selectedIndex by remember { mutableIntStateOf(stats.size - 1) }
    val selectedItem = stats.getOrNull(selectedIndex)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Grafik Perminggu (4 Minggu Terakhir)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        WeeklyCanvasChart(
            stats = stats,
            selectedIndex = selectedIndex,
            onSelectIndex = { selectedIndex = it }
        )

        selectedItem?.let { item ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${item.weekLabel} (${item.startDate.format(DateTimeFormatter.ofPattern("d MMM", IndonesianLocale))} - ${item.endDate.format(DateTimeFormatter.ofPattern("d MMM", IndonesianLocale))})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Total Plan: ${item.totalPlans}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${item.completionRate}% Selesai",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${item.completedPlans} plan selesai",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyCanvasChart(
    stats: List<WeeklyPlanStat>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val maxPlans = remember(stats) { (stats.maxOfOrNull { it.totalPlans } ?: 1).coerceAtLeast(4) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceContainerHighest
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(stats) {
                    detectTapGestures { offset ->
                        val stepX = size.width / stats.size
                        val index = (offset.x / stepX).toInt().coerceIn(0, stats.size - 1)
                        onSelectIndex(index)
                    }
                }
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val bottomPadding = 32.dp.toPx()
            val topPadding = 20.dp.toPx()
            val chartHeight = canvasHeight - bottomPadding - topPadding
            val stepX = canvasWidth / stats.size
            val barWidth = stepX * 0.45f

            // Grid lines
            for (i in 0 until 3) {
                val y = topPadding + chartHeight * (1f - i.toFloat() / 2f)
                drawLine(
                    color = surfaceVariant.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(canvasWidth, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                )
            }

            stats.forEachIndexed { index, item ->
                val centerX = stepX * index + stepX / 2f
                val left = centerX - barWidth / 2f
                val isSelected = selectedIndex == index

                val totalHeight = (item.totalPlans.toFloat() / maxPlans) * chartHeight
                val completedHeight = (item.completedPlans.toFloat() / maxPlans) * chartHeight

                if (item.totalPlans > 0) {
                    drawRoundRect(
                        color = if (isSelected) primaryColor.copy(alpha = 0.25f) else surfaceVariant,
                        topLeft = Offset(left, topPadding + chartHeight - totalHeight),
                        size = Size(barWidth, totalHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }

                if (item.completedPlans > 0) {
                    drawRoundRect(
                        color = if (isSelected) tertiaryColor else primaryColor,
                        topLeft = Offset(left, topPadding + chartHeight - completedHeight),
                        size = Size(barWidth, completedHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            stats.forEachIndexed { index, item ->
                val isSelected = selectedIndex == index
                Text(
                    text = item.weekLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectIndex(index) }
                        .padding(4.dp)
                )
            }
        }
    }
}

@Composable
private fun MonthlyChartView(stats: List<MonthlyPlanStat>) {
    var selectedIndex by remember { mutableIntStateOf(stats.size - 1) }
    val selectedItem = stats.getOrNull(selectedIndex)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Grafik Perbulan (6 Bulan Terakhir)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        MonthlyCanvasChart(
            stats = stats,
            selectedIndex = selectedIndex,
            onSelectIndex = { selectedIndex = it }
        )

        selectedItem?.let { item ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = item.monthLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Total Plan: ${item.totalPlans}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${item.completionRate}% Selesai",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${item.completedPlans} plan selesai",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyCanvasChart(
    stats: List<MonthlyPlanStat>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val maxPlans = remember(stats) { (stats.maxOfOrNull { it.totalPlans } ?: 1).coerceAtLeast(4) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceContainerHighest
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(stats) {
                    detectTapGestures { offset ->
                        val stepX = size.width / stats.size
                        val index = (offset.x / stepX).toInt().coerceIn(0, stats.size - 1)
                        onSelectIndex(index)
                    }
                }
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val bottomPadding = 32.dp.toPx()
            val topPadding = 20.dp.toPx()
            val chartHeight = canvasHeight - bottomPadding - topPadding
            val stepX = canvasWidth / stats.size
            val barWidth = stepX * 0.45f

            for (i in 0 until 3) {
                val y = topPadding + chartHeight * (1f - i.toFloat() / 2f)
                drawLine(
                    color = surfaceVariant.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(canvasWidth, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                )
            }

            stats.forEachIndexed { index, item ->
                val centerX = stepX * index + stepX / 2f
                val left = centerX - barWidth / 2f
                val isSelected = selectedIndex == index

                val totalHeight = (item.totalPlans.toFloat() / maxPlans) * chartHeight
                val completedHeight = (item.completedPlans.toFloat() / maxPlans) * chartHeight

                if (item.totalPlans > 0) {
                    drawRoundRect(
                        color = if (isSelected) primaryColor.copy(alpha = 0.25f) else surfaceVariant,
                        topLeft = Offset(left, topPadding + chartHeight - totalHeight),
                        size = Size(barWidth, totalHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }

                if (item.completedPlans > 0) {
                    drawRoundRect(
                        color = if (isSelected) tertiaryColor else primaryColor,
                        topLeft = Offset(left, topPadding + chartHeight - completedHeight),
                        size = Size(barWidth, completedHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            stats.forEachIndexed { index, item ->
                val isSelected = selectedIndex == index
                val shortMonth = item.monthLabel.take(3)
                Text(
                    text = shortMonth,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectIndex(index) }
                        .padding(4.dp)
                )
            }
        }
    }
}

@Composable
private fun TimeDistributionView(stats: List<TimePeriodStat>) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Distribusi Waktu Plan",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        stats.forEach { item ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(item.color)
                        )
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = "${item.count} plan (${item.percentage}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LinearProgressIndicator(
                    progress = { (item.percentage.toFloat() / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = item.color,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }
        }
    }
}

@Composable
private fun LegendIndicator(totalColor: Color, completedColor: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(totalColor))
            Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(completedColor))
            Text("Selesai", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatDuration(duration: Duration): String {
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % 60
    return when {
        hours > 0 && minutes > 0 -> "$hours j $minutes m"
        hours > 0 -> "$hours j"
        else -> "$minutes m"
    }
}

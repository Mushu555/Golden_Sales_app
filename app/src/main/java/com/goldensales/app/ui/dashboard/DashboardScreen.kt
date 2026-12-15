package com.goldensales.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.goldensales.app.data.DailySalesDto
import com.goldensales.app.data.SalesSummaryDto
import com.goldensales.app.data.UserDto
import com.goldensales.app.ui.components.ErrorBox
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.LabelValue
import com.goldensales.app.ui.components.LoadingBox
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.formatMoney
import com.goldensales.app.ui.theme.DangerRed
import com.goldensales.app.ui.theme.Gold
import com.goldensales.app.ui.theme.MutedText
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    user: UserDto,
    onNewSale: () -> Unit,
    onDebtsClick: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Hello, ${user.name.substringBefore(' ')}") {
            IconButton(onClick = viewModel::load) { Icon(Icons.Filled.Refresh, "Refresh") }
        }

        when (val state = viewModel.state) {
            UiState.Loading -> LoadingBox()
            is UiState.Error -> ErrorBox(state.message, onRetry = viewModel::load)
            is UiState.Data -> {
                val data = state.value
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!user.isAdmin) {
                        item {
                            InfoCard {
                                Text(
                                    "Signed in as a salesperson. Figures here cover the sales you made.",
                                    color = MutedText,
                                )
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SummaryCard("Today", data.today, Modifier.weight(1f))
                            SummaryCard("This month", data.thisMonth, Modifier.weight(1f))
                        }
                    }
                    if (data.totalOutstanding != null) {
                        item {
                            InfoCard(onClick = onDebtsClick) {
                                Text("Money owed to you", fontWeight = FontWeight.SemiBold)
                                LabelValue(
                                    "${data.customersOwing ?: 0} customers",
                                    formatMoney(data.totalOutstanding),
                                    valueColor = if (data.totalOutstanding.signum() > 0) DangerRed else MutedText,
                                    bold = true,
                                )
                            }
                        }
                    }
                    item {
                        Button(onClick = onNewSale, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                            Text("New sale")
                        }
                    }
                    item { LastSevenDays(data.lastSevenDays) }
                    if (user.isAdmin) {
                        item {
                            OutlinedButton(onClick = onDebtsClick, modifier = Modifier.fillMaxWidth()) {
                                Text("View customer balances")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, summary: SalesSummaryDto, modifier: Modifier = Modifier) {
    InfoCard(modifier) {
        Text(title, color = MutedText)
        Text(
            formatMoney(summary.totalRevenue),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text("${summary.totalSales} sales", color = MutedText, style = MaterialTheme.typography.bodySmall)
    }
}

/** Simple bar chart of revenue for the last seven days, including days with no sales. */
@Composable
private fun LastSevenDays(rows: List<DailySalesDto>) {
    val today = LocalDate.now()
    val byDate = rows.associateBy { it.date }
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val revenues = days.map { byDate[it.toString()]?.revenue ?: BigDecimal.ZERO }
    val max = revenues.maxOrNull()?.takeIf { it.signum() > 0 } ?: BigDecimal.ONE

    InfoCard {
        Text("Last 7 days", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(120.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEachIndexed { index, day ->
                val fraction = revenues[index].divide(max, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        Modifier
                            .width(18.dp)
                            .fillMaxHeight(fraction.coerceAtLeast(0.02f) * 0.8f)
                            .background(Gold, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                    )
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedText,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LabelValue("7-day total", formatMoney(revenues.fold(BigDecimal.ZERO) { acc, v -> acc + v }), bold = true)
    }
}

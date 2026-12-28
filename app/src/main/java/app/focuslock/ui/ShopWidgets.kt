package app.focuslock.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** 상점의 물건 한 줄. [selected]면 테두리로 강조한다. */
@Composable
fun ShopRow(name: String, note: String?, status: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, picture: @Composable () -> Unit) =
    Surface(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            picture()
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(status, style = MaterialTheme.typography.titleMedium, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

@Composable
fun BuyDialog(name: String, price: Long, balance: Long, onDismiss: () -> Unit, onBuy: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(name) },
    text = { Text(if (balance >= price) "%,d캐시에 구매할까요?".format(price) else "캐시가 %,d 모자랍니다".format(price - balance)) },
    confirmButton = { TextButton({ onDismiss(); onBuy() }, enabled = balance >= price) { Text("구매") } },
    dismissButton = { TextButton(onDismiss) { Text("취소") } },
)

@Composable
fun CashLine(balance: Long) = Text("%,d 캐시".format(balance), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)

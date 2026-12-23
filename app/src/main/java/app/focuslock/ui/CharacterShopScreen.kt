package app.focuslock.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.focuslock.character.*
import app.focuslock.platform.AppGraph
import kotlinx.coroutines.launch

@Composable
fun CharacterShopScreen() {
    val scope = rememberCoroutineScope()
    val st by remember { AppGraph.character.state() }.collectAsState(null)
    val locked by AppGraph.repository.lockStateFlow().collectAsState(null)
    val free = locked?.active != true
    var slot by remember { mutableStateOf(Slot.WEAPON) }
    var confirm by remember { mutableStateOf<Item?>(null) }
    val snack = remember { SnackbarHostState() }
    val s = st ?: return
    val cls = s.cls ?: return
    val gender = s.gender ?: return

    fun run(block: suspend () -> Result<Unit>) = scope.launch {
        block().onFailure { snack.showSnackbar(it.message ?: "안 됐어") }
    }

    Box(Modifier.fillMaxSize()) {
        Page("캐릭터") {
            if (!free) Text("잠금 중에는 이 화면을 쓸 수 없습니다.", color = MaterialTheme.colorScheme.error)
            Text("%,d 캐시".format(s.balance), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            // 지금 장비로 싸우는 모습을 그대로 보여 준다(잠금 화면과 같은 장면).
            BattleScene(Modifier.clip(MaterialTheme.shapes.large))
            Segments(GameClass.values().toList(), cls, { it.label }, enabled = free) { c -> run { AppGraph.character.chooseClass(c, gender) } }
            Segments(Gender.values().toList(), gender, { it.label }, enabled = free) { g -> run { AppGraph.character.chooseClass(cls, g) } }
            TabRow(Slot.values().indexOf(slot), containerColor = MaterialTheme.colorScheme.background) {
                Slot.values().forEach { sl -> Tab(sl == slot, { slot = sl }, text = { Text(sl.label) }) }
            }
            ItemCatalog.forClass(cls, slot).forEach { item ->
                val equipped = s.equipped[slot] == item.id
                val owned = item.id in s.owned
                Surface(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                        .then(if (equipped) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier)
                        .clickable(enabled = free) {
                            when {
                                equipped -> run { AppGraph.character.unequip(slot) }
                                owned -> run { AppGraph.character.equip(item.id) }
                                else -> confirm = item
                            }
                        },
                    shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        Sprite(SpriteLayers.character(cls, gender, s.equipped + (slot to item.id), Pose.IDLE), 72.dp, crop = 60)
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            if (equipped) Text("누르면 벗어", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            when { equipped -> "장착 중"; owned -> "보유"; else -> "%,d".format(item.price) },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (equipped) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
    confirm?.let { item ->
        val enough = s.balance >= item.price
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(item.name) },
            text = { Text(if (enough) "%,d캐시에 살래?".format(item.price) else "캐시가 %,d 모자라".format(item.price - s.balance)) },
            confirmButton = { TextButton({ confirm = null; run { AppGraph.character.buy(item.id) } }, enabled = enough && free) { Text("사기") } },
            dismissButton = { TextButton({ confirm = null }) { Text("취소") } },
        )
    }
}

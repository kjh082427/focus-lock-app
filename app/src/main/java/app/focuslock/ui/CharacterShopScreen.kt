package app.focuslock.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.focuslock.character.*
import app.focuslock.platform.AppGraph
import kotlinx.coroutines.launch

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun CharacterShopScreen() {
    val scope = rememberCoroutineScope()
    val st by remember { AppGraph.character.state() }.collectAsState(null)
    val locked by AppGraph.repository.lockStateFlow().collectAsState(null)
    val lockActive = locked?.active == true
    var slot by remember { mutableStateOf(Slot.HEAD) }
    var confirm by remember { mutableStateOf<Item?>(null) }
    val snack = remember { SnackbarHostState() }
    val s = st ?: return
    val cls = s.cls ?: return
    val gender = s.gender ?: return

    fun run(block: suspend () -> Result<Unit>) = scope.launch {
        block().onFailure { snack.showSnackbar(it.message ?: "안 됐어") }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (lockActive) Text("잠금 중에는 이 화면을 쓸 수 없습니다.", style = MaterialTheme.typography.titleMedium)
            Text("캐시 ${s.balance}", style = MaterialTheme.typography.titleLarge)
            Box(Modifier.fillMaxWidth(), Alignment.Center) { Sprite(SpriteLayers.character(cls, gender, s.equipped, Pose.IDLE)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GameClass.values().forEach { c ->
                    FilterChip(c == cls, { run { AppGraph.character.chooseClass(c, gender) } }, { Text(c.label) }, enabled = !lockActive)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Gender.values().forEach { g ->
                    FilterChip(g == gender, { run { AppGraph.character.chooseClass(cls, g) } }, { Text(g.label) }, enabled = !lockActive)
                }
            }
            PrimaryTabRow(Slot.values().indexOf(slot)) {
                Slot.values().forEach { sl -> Tab(sl == slot, { slot = sl }, text = { Text(sl.label) }) }
            }
            ItemCatalog.all.filter { it.cls == cls && it.slot == slot && !it.basic }.forEach { item ->
                val equipped = s.equipped[slot] == item.id
                val label = when {
                    equipped -> "장착 중"
                    item.id in s.owned -> "보유"
                    else -> "${item.price}캐시"
                }
                ListItem(
                    headlineContent = { Text(item.name) },
                    trailingContent = { Text(label) },
                    modifier = Modifier.clickable(enabled = !lockActive) {
                        when {
                            equipped -> run { AppGraph.character.unequip(slot) }
                            item.id in s.owned -> run { AppGraph.character.equip(item.id) }
                            else -> confirm = item
                        }
                    },
                )
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
    confirm?.let { item ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            text = { Text("${item.name}, ${item.price}캐시에 살래?") },
            confirmButton = {
                TextButton(enabled = s.balance >= item.price && !lockActive, onClick = { confirm = null; run { AppGraph.character.buy(item.id) } }) { Text("사기") }
            },
            dismissButton = { TextButton({ confirm = null }) { Text("취소") } },
        )
    }
}

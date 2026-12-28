package app.focuslock.ui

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
        block().onFailure { snack.showSnackbar(it.message ?: "처리하지 못했습니다") }
    }

    Box(Modifier.fillMaxSize()) {
        Page("캐릭터") {
            if (!free) Text("잠금 중에는 이 화면을 쓸 수 없습니다.", color = MaterialTheme.colorScheme.error)
            CashLine(s.balance)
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
                ShopRow(
                    item.name, if (equipped) "누르면 벗습니다" else null,
                    when { equipped -> "장착 중"; owned -> "보유"; else -> "%,d".format(item.price) }, equipped, free,
                    onClick = {
                        when {
                            equipped -> run { AppGraph.character.unequip(slot) }
                            owned -> run { AppGraph.character.equip(item.id) }
                            else -> confirm = item
                        }
                    },
                ) { Sprite(SpriteLayers.character(cls, gender, s.equipped + (slot to item.id), Pose.IDLE), 72.dp, crop = 60) }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
    confirm?.let { item -> BuyDialog(item.name, item.price, s.balance, { confirm = null }) { run { AppGraph.character.buy(item.id) } } }
}

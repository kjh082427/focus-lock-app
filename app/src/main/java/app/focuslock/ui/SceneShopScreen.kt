package app.focuslock.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.focuslock.platform.AppGraph
import app.focuslock.scene.*
import kotlinx.coroutines.launch

/** 고양이 방·눈사람 마을의 상점. 위의 장면은 잠금 화면과 같다. */
@Composable
fun SceneShopScreen(s: SceneState) {
    val scope = rememberCoroutineScope()
    val locked by AppGraph.repository.lockStateFlow().collectAsState(null)
    val free = locked?.active != true
    val groups = Group.values().filter { it.mode == s.mode }
    var group by remember(s.mode) { mutableStateOf(groups.first()) }
    var confirm by remember { mutableStateOf<SceneItem?>(null) }
    var arranging by remember(s.mode) { mutableStateOf(false) }
    var selected by remember(s.mode) { mutableStateOf<String?>(null) }
    val snack = remember { SnackbarHostState() }
    fun run(then: () -> Unit = {}, block: suspend () -> Result<Unit>) = scope.launch {
        block().fold({ then() }, { snack.showSnackbar(it.message ?: "처리하지 못했습니다") })
    }

    Box(Modifier.fillMaxSize()) {
        Page(s.mode.label) {
            if (!free) Text("잠금 중에는 이 화면을 쓸 수 없습니다.", color = MaterialTheme.colorScheme.error)
            CashLine(s.balance)
            if (s.mode == SceneMode.CAT) {
                RoomEditor(s, arranging && free, selected, { selected = it }) { id, at -> run { AppGraph.scenes.place(id, at) } }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(
                        when {
                            !arranging -> if (s.placed.isEmpty()) "가구를 사서 빈집을 채워 보세요" else "가구를 원하는 자리로 옮길 수 있습니다"
                            selected == null -> "옮길 가구를 끌어 보세요"
                            else -> SceneCatalog.byId(selected!!)?.name.orEmpty()
                        }, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val id = selected
                    if (arranging && id != null) TextButton({ run({ selected = null }) { AppGraph.scenes.store(id) } }, enabled = free) { Text("치우기") }
                    if (arranging) Button({ arranging = false; selected = null }) { Text("완료") }
                    else OutlinedButton({ arranging = true }, enabled = free && s.placed.isNotEmpty()) { Text("배치하기") }
                }
            } else {
                SnowScene(s, Modifier.clip(MaterialTheme.shapes.large))
                Text(villageLine(s.villageMs), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Segments(groups, group, { it.label }) { group = it }
            SceneCatalog.of(group).forEach { item ->
                val owned = item.id in s.owned
                val picked = item.group.pick && s.picked(item.group) == item.id
                val placed = item.id in s.placed
                val furniture = item.group == Group.FURNITURE
                ShopRow(
                    item.name, if (furniture && owned && !placed) "누르면 방에 놓습니다" else item.note,
                    when { !owned -> "%,d".format(item.price); picked -> "사용 중"; furniture -> if (placed) "놓음" else "보관 중"; else -> "보유" },
                    selected = picked || (arranging && selected == item.id), enabled = free,
                    onClick = {
                        when {
                            !owned -> confirm = item
                            item.group.pick -> run { AppGraph.scenes.pick(item.id) }
                            furniture -> { arranging = true; selected = item.id; if (!placed) run { AppGraph.scenes.place(item.id, Furniture.of(item.id)!!.home) } }
                        }
                    },
                ) { ItemThumb(item, 64.dp) }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
    }
    confirm?.let { item ->
        BuyDialog(item.name, item.price, s.balance, { confirm = null }) {
            run({ if (item.group == Group.FURNITURE) { arranging = true; selected = item.id } }) { AppGraph.scenes.buy(item.id) }
        }
    }
}

/** 배치 중이면 가구를 끌어 옮긴다. 손을 떼면 그 자리에 저장된다. */
@Composable
private fun RoomEditor(s: SceneState, arranging: Boolean, selected: String?, onSelect: (String?) -> Unit, onPlace: (String, Spot) -> Unit) {
    var drag by remember { mutableStateOf<Pair<String, Spot>?>(null) }
    LaunchedEffect(s.placed) { drag = null } // 저장이 화면에 반영되면 손가락 자리를 버린다
    val stored by rememberUpdatedState(s.placed)
    val select by rememberUpdatedState(onSelect)
    val place by rememberUpdatedState(onPlace)
    val touch = if (!arranging) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val k = SCENE_W / size.width
            val x = down.position.x * k; val y = down.position.y * k
            // 앞에 보이는 것부터 집는다. 러그는 맨 나중에.
            val id = stored.entries.filter { (i, at) -> Furniture.of(i)?.hit(at, x, y) == true }
                .maxByOrNull { (i, at) -> if (Furniture.of(i)!!.flat) -1f else at.y }?.key
            select(id)
            if (id == null) return@awaitEachGesture
            down.consume()
            val f = Furniture.of(id)!!; val from = stored.getValue(id); var at = from
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) break
                at = f.clamp(Spot(from.x + (c.position.x - down.position.x) * k, from.y + (c.position.y - down.position.y) * k))
                drag = id to at; c.consume()
            }
            if (at != from) place(id, at)
        }
    }
    CatScene(s, Modifier.clip(MaterialTheme.shapes.large).then(touch), placed = drag?.let { s.placed + it } ?: s.placed, lift = if (arranging) selected else null)
}

/** "눈사람 3개 완성 · 다음까지 12분" */
fun villageLine(ms: Long): String =
    "눈사람 ${snowmenAt(ms)}개 완성 · 다음까지 ${((SNOWMAN_MS - ms % SNOWMAN_MS) + 59_999) / 60_000}분"

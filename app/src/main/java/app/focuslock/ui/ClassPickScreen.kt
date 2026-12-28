package app.focuslock.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.focuslock.character.*
import app.focuslock.platform.AppGraph
import kotlinx.coroutines.launch

private val attackLine = mapOf(
    GameClass.WARRIOR to "바로 앞에서 크게 벱니다",
    GameClass.ROGUE to "한 걸음 뛰어들어 찌릅니다",
    GameClass.MAGE to "멀리서 마법을 쏩니다. 맨손으로도 쓸 수 있습니다",
)

@Composable
fun ClassPickScreen() {
    val scope = rememberCoroutineScope()
    var gender by remember { mutableStateOf(Gender.MALE) }
    var cls by remember { mutableStateOf(GameClass.WARRIOR) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("직업을 골라 주세요", style = MaterialTheme.typography.headlineSmall)
        Text("나중에 캐릭터 탭에서 바꿀 수 있습니다. 처음 고르면 300캐시를 드립니다", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Segments(Gender.values().toList(), gender, { it.label }) { gender = it }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GameClass.values().forEach { c ->
                val on = c == cls
                Surface(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                        .then(if (on) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier)
                        .clickable { cls = c },
                    shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(Modifier.padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Sprite(SpriteLayers.character(c, gender, basicOutfit(c), Pose.IDLE), 108.dp, crop = 56)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(c.label, style = MaterialTheme.typography.titleLarge)
                            Text(attackLine.getValue(c), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        PrimaryButton("${cls.label}로 시작", enabled = !busy) {
            busy = true
            scope.launch { AppGraph.character.chooseClass(cls, gender).onFailure { err = it.message ?: "처리하지 못했습니다" }; busy = false }
        }
    }
}

fun basicOutfit(cls: GameClass): Map<Slot, String> =
    listOf(Slot.BODY, Slot.FEET).mapNotNull { s -> ItemCatalog.basic(cls, s)?.let { s to it.id } }.toMap()

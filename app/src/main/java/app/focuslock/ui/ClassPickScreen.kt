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
fun ClassPickScreen(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var gender by remember { mutableStateOf(Gender.MALE) }
    var err by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("직업 골라", style = MaterialTheme.typography.headlineMedium)
        Text("나중에 캐릭터 탭에서 바꿀 수 있어. 처음 고르면 300캐시 줄게")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Gender.values().forEach { g ->
                if (g == gender) Button({ gender = g }) { Text(g.label) } else OutlinedButton({ gender = g }) { Text(g.label) }
            }
        }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        GameClass.values().forEach { cls ->
            Column(
                Modifier.clickable { scope.launch { AppGraph.character.chooseClass(cls, gender).onSuccess { err = null; onDone() }.onFailure { err = it.message ?: "안 됐어" } } },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Sprite(SpriteLayers.character(cls, gender, basicOutfit(cls), Pose.IDLE))
                Text(cls.label, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

fun basicOutfit(cls: GameClass): Map<Slot, String> =
    listOf(Slot.BODY, Slot.FEET).mapNotNull { s -> ItemCatalog.basic(cls, s)?.let { s to it.id } }.toMap()

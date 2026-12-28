package app.focuslock.scene

import app.focuslock.data.Equipped
import app.focuslock.data.Placement
import app.focuslock.data.Repository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class Spot(val x: Float, val y: Float)

data class SceneState(
    val mode: SceneMode,
    val villageMs: Long,
    val owned: Set<String>,
    /** 묶음마다 고른 것(고양이 색, 벽지, 주인공). */
    val picked: Map<Group, String>,
    /** 놓여 있는 가구와 자리. */
    val placed: Map<String, Spot>,
    val balance: Long,
) {
    fun picked(g: Group): String = picked[g] ?: SceneCatalog.default(g)
}

/** 고양이 방과 눈사람 마을의 상점과 배치. RPG는 CharacterService가 맡는다. */
class SceneService(private val repo: Repository, private val today: () -> String, private val now: () -> Long) {
    fun state(): Flow<SceneState> {
        val owned = combine(repo.ownedItemsFlow(SceneMode.CAT.id), repo.ownedItemsFlow(SceneMode.SNOW.id)) { a, b -> SceneCatalog.basics + a + b }
        val picked = combine(repo.equippedFlow(SceneMode.CAT.id), repo.equippedFlow(SceneMode.SNOW.id)) { a, b ->
            (a + b).mapNotNull { e -> Group.values().firstOrNull { it.name == e.slot }?.let { it to e.itemId } }.toMap()
        }
        return combine(repo.modeStateFlow(), owned, picked, repo.placementsFlow(), repo.cashBalanceFlow()) { m, o, p, pl, bal ->
            SceneState(SceneMode.of(m.mode), m.villageMs, o, p, pl.associate { it.itemId to Spot(it.x, it.y) }, bal)
        }
    }

    suspend fun setMode(mode: SceneMode): Result<Unit> = repo.whenUnlocked {
        repo.saveModeState(repo.modeState().copy(mode = mode.id)); Result.success(Unit)
    }

    /** 개발자용: 30분을 기다리지 않고 눈사람 단계를 본다. */
    suspend fun skipVillage(ms: Long) = repo.inTransaction { repo.modeState().let { repo.saveModeState(it.copy(villageMs = it.villageMs + ms)) } }

    /** 산 가구는 기본 자리에 놓이고, 고르는 물건은 바로 고른 상태가 된다. */
    suspend fun buy(id: String): Result<Unit> = repo.whenUnlocked {
        val item = SceneCatalog.byId(id)?.takeIf { !it.basic } ?: return@whenUnlocked fail("살 수 없는 물건입니다")
        repo.purchase(id, item.group.mode.id, item.price, today(), now()).onSuccess {
            Furniture.of(id)?.let { f -> repo.place(Placement(id, f.home.x, f.home.y)) }
            if (item.group.pick) repo.putEquipped(Equipped(item.group.mode.id, item.group.name, id))
        }
    }

    suspend fun pick(id: String): Result<Unit> = ownedItem(id) { item ->
        if (!item.group.pick) return@ownedItem fail("고르는 물건이 아닙니다")
        repo.putEquipped(Equipped(item.group.mode.id, item.group.name, id)); Result.success(Unit)
    }

    suspend fun place(id: String, at: Spot): Result<Unit> = ownedItem(id) {
        val f = Furniture.of(id) ?: return@ownedItem fail("놓을 수 없는 물건입니다")
        val p = f.clamp(at)
        repo.place(Placement(id, p.x, p.y)); Result.success(Unit)
    }

    /** 방에서 치워 보관함에 넣는다. 다시 놓을 수 있다. */
    suspend fun store(id: String): Result<Unit> = ownedItem(id) { repo.unplace(id); Result.success(Unit) }

    private suspend fun ownedItem(id: String, block: suspend (SceneItem) -> Result<Unit>): Result<Unit> = repo.whenUnlocked {
        val item = SceneCatalog.byId(id)
        if (item == null || (!item.basic && !repo.hasItem(id))) fail("아직 사지 않은 물건입니다") else block(item)
    }

    private fun fail(msg: String): Result<Unit> = Result.failure(IllegalStateException(msg))
}

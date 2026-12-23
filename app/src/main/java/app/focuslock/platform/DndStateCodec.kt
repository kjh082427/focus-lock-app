package app.focuslock.platform

data class DndState(val filter: Int, val categories: Int, val callSenders: Int, val messageSenders: Int, val effects: Int)

/** "filter,categories,callSenders,messageSenders,effects" */
internal object DndStateCodec {
    fun encode(s: DndState) = "${s.filter},${s.categories},${s.callSenders},${s.messageSenders},${s.effects}"

    fun decode(s: String?): DndState? {
        val p = s?.trim()?.split(",")?.map { it.trim().toIntOrNull() ?: return null } ?: return null
        if (p.size != 5) return null
        return DndState(p[0], p[1], p[2], p[3], p[4])
    }
}

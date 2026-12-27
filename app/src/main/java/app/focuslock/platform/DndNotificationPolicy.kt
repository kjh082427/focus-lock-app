package app.focuslock.platform

import android.app.NotificationManager
import android.app.NotificationManager.Policy
import android.content.Context
import app.focuslock.lock.NotificationPolicy

class DndNotificationPolicy(context: Context) : NotificationPolicy {
    private val nm = context.getSystemService(NotificationManager::class.java)

    override fun apply(notifOn: Boolean): String {
        val p = nm.notificationPolicy
        val prev = DndStateCodec.encode(
            DndState(nm.currentInterruptionFilter, p.priorityCategories, p.priorityCallSenders,
                p.priorityMessageSenders, p.suppressedVisualEffects),
        )
        if (!nm.isNotificationPolicyAccessGranted) return prev
        val effects = if (notifOn) EFFECTS_NOTIF_ON else EFFECTS_NOTIF_ON or EFFECTS_EXTRA_NOTIF_OFF
        // 정책을 먼저 걸고 필터를 켠다.
        // 허용 앱이 있으면 인강·AI 음성이 들리도록 미디어 소리를 연다.
        val categories = if (AllowedApps.chosen.value.isEmpty()) CATEGORIES else CATEGORIES or Policy.PRIORITY_CATEGORY_MEDIA
        nm.notificationPolicy = Policy(categories, Policy.PRIORITY_SENDERS_ANY, Policy.PRIORITY_SENDERS_ANY, effects)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        return prev
    }

    override fun restore(prev: String?) {
        val s = DndStateCodec.decode(prev) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        runCatching {
            nm.notificationPolicy = Policy(s.categories, s.callSenders, s.messageSenders, s.effects)
            nm.setInterruptionFilter(s.filter)
        }
    }

    private companion object {
        // PROVISIONAL: confirm on device, see docs/superpowers/notes/phone-check.md
        // API 30+에서 개별 효과(PEEK, LIGHTS, FULL_SCREEN_INTENT, AMBIENT, STATUS_BAR, BADGE,
        // NOTIFICATION_LIST)는 deprecated이고 SCREEN_ON/SCREEN_OFF 외에는 무시될 수 있다.
        const val CATEGORIES = Policy.PRIORITY_CATEGORY_CALLS or Policy.PRIORITY_CATEGORY_MESSAGES
        const val EFFECTS_NOTIF_ON = Policy.SUPPRESSED_EFFECT_SCREEN_ON or Policy.SUPPRESSED_EFFECT_PEEK or
            Policy.SUPPRESSED_EFFECT_FULL_SCREEN_INTENT or Policy.SUPPRESSED_EFFECT_LIGHTS or
            Policy.SUPPRESSED_EFFECT_AMBIENT
        const val EFFECTS_EXTRA_NOTIF_OFF = Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST or
            Policy.SUPPRESSED_EFFECT_STATUS_BAR or Policy.SUPPRESSED_EFFECT_BADGE
    }
}

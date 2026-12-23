package app.focuslock.character

import app.focuslock.ui.resolveIds
import org.junit.Assert.assertEquals
import org.junit.Test

class SpriteLayersTest {
    @Test fun baseThenSlotsInOrder() {
        val names = SpriteLayers.character(
            GameClass.WARRIOR, Gender.MALE,
            mapOf(Slot.WEAPON to "warrior_weapon_x", Slot.FEET to "warrior_feet_basic"),
            Pose.ATK2,
        )
        assertEquals(
            listOf("warrior_male_base_atk2", "warrior_feet_basic_male_atk2", "warrior_weapon_x_male_atk2"),
            names,
        )
    }

    @Test fun femaleUsesFemaleFrames() {
        val names = SpriteLayers.character(
            GameClass.MAGE, Gender.FEMALE,
            mapOf(Slot.HEAD to "mage_head_x"),
            Pose.IDLE,
        )
        assertEquals(listOf("mage_female_base_idle", "mage_head_x_female_idle"), names)
    }

    @Test fun monsterName() {
        assertEquals("monster_${SpriteLayers.MONSTER_NAMES[1]}_down", SpriteLayers.monster(1L, MonsterPose.DOWN))
    }

    @Test fun monsterIndexWraps() {
        assertEquals(SpriteLayers.monster(0L, MonsterPose.IDLE), SpriteLayers.monster(3L, MonsterPose.IDLE))
        assertEquals(SpriteLayers.monster(2L, MonsterPose.IDLE), SpriteLayers.monster(-1L, MonsterPose.IDLE))
    }

    @Test fun missingLayerIsSkipped() {
        val ids = resolveIds(listOf("a", "b", "c")) { if (it == "b") 0 else 1 }
        assertEquals(2, ids.size)
    }
}

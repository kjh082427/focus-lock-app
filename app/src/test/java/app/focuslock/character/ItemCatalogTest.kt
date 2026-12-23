package app.focuslock.character

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemCatalogTest {

    private val idPattern = Regex("^(warrior|rogue|mage)_(head|body|weapon|feet)_[a-z0-9]+$")

    @Test
    fun allIdsFollowPattern() {
        ItemCatalog.all.forEach { item ->
            assertTrue(item.id, idPattern.matches(item.id))
            assertTrue(item.id, item.id.startsWith("${item.cls.id}_${item.slot.id}_"))
        }
    }

    @Test
    fun threePurchasablePerClassAndSlot() {
        for (cls in GameClass.values()) {
            for (slot in Slot.values()) {
                assertEquals("$cls $slot", 3, ItemCatalog.forClass(cls, slot).size)
            }
        }
    }

    @Test
    fun forClassIsSortedByPriceAndExcludesBasic() {
        for (cls in GameClass.values()) {
            for (slot in Slot.values()) {
                val list = ItemCatalog.forClass(cls, slot)
                assertTrue(list.none { it.basic })
                assertEquals(list.sortedBy { it.price }, list)
            }
        }
    }

    @Test
    fun basicOnlyBodyAndFeet() {
        for (cls in GameClass.values()) {
            assertNotNull(ItemCatalog.basic(cls, Slot.BODY))
            assertNotNull(ItemCatalog.basic(cls, Slot.FEET))
            assertNull(ItemCatalog.basic(cls, Slot.HEAD))
            assertNull(ItemCatalog.basic(cls, Slot.WEAPON))
            assertEquals(0L, ItemCatalog.basic(cls, Slot.BODY)!!.price)
            assertEquals(0L, ItemCatalog.basic(cls, Slot.FEET)!!.price)
        }
        assertTrue(ItemCatalog.all.filter { it.basic }.size == 6)
    }

    @Test
    fun cheapestWeaponAtMost300() {
        for (cls in GameClass.values()) {
            val cheapest = ItemCatalog.forClass(cls, Slot.WEAPON).first()
            assertTrue("$cls ${cheapest.price}", cheapest.price <= 300L)
        }
    }

    @Test
    fun idsUnique() {
        assertEquals(ItemCatalog.all.size, ItemCatalog.all.map { it.id }.toSet().size)
        assertEquals(42, ItemCatalog.all.size)
    }

    @Test
    fun byIdFindsItem() {
        assertEquals("사슬 두건", ItemCatalog.byId("warrior_head_mailcoif")!!.name)
        assertNull(ItemCatalog.byId("nope"))
    }

    @Test
    fun gameClassOf() {
        assertEquals(GameClass.WARRIOR, GameClass.of("warrior"))
        assertNull(GameClass.of("x"))
        assertNull(GameClass.of(null))
    }

    @Test
    fun genderOf() {
        assertEquals(Gender.MALE, Gender.of("male"))
        assertNull(Gender.of("x"))
    }
}

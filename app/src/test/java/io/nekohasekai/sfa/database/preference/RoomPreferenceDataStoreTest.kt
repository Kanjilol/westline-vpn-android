package io.nekohasekai.sfa.database.preference

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomPreferenceDataStoreTest {
    @Test
    fun `reads are served from memory cache after first load`() {
        val dao = FakeKeyValueDao(
            listOf(KeyValueEntity("enabled").put(true)),
        )
        val store = RoomPreferenceDataStore(dao)

        assertTrue(store.getBoolean("enabled", false))
        dao.replaceStoredValue(KeyValueEntity("enabled").put(false))

        assertTrue(store.getBoolean("enabled", false))
        assertEquals(1, dao.allCalls)
        assertEquals(0, dao.getCalls)
    }

    @Test
    fun `writes update memory cache and database`() {
        val dao = FakeKeyValueDao()
        val store = RoomPreferenceDataStore(dao)

        store.putString("name", "Westline")

        assertEquals("Westline", store.getString("name", null))
        assertEquals("Westline", dao.storedString("name"))
        assertEquals(1, dao.putCalls)
    }

    @Test
    fun `null string removes value from cache and database`() {
        val dao = FakeKeyValueDao(
            listOf(KeyValueEntity("name").put("Westline")),
        )
        val store = RoomPreferenceDataStore(dao)

        assertEquals("Westline", store.getString("name", null))
        store.putString("name", null)

        assertNull(store.getString("name", null))
        assertNull(dao.storedString("name"))
        assertEquals(1, dao.deleteCalls)
    }

    @Test
    fun `reset clears memory cache and database`() {
        val dao = FakeKeyValueDao(
            listOf(KeyValueEntity("enabled").put(true)),
        )
        val store = RoomPreferenceDataStore(dao)

        assertTrue(store.getBoolean("enabled", false))
        val deleted = store.reset()

        assertEquals(1, deleted)
        assertFalse(store.getBoolean("enabled", false))
        assertNull(dao.storedBoolean("enabled"))
    }

    @Test
    fun `wrong stored type returns default instead of crashing`() {
        val dao = FakeKeyValueDao(
            listOf(KeyValueEntity("version").put("bad-value")),
        )
        val store = RoomPreferenceDataStore(dao)

        assertEquals(42L, store.getLong("version", 42L))
    }

    private class FakeKeyValueDao(initialValues: List<KeyValueEntity> = emptyList()) : KeyValueEntity.Dao {
        private val values = LinkedHashMap<String, KeyValueEntity>()
        var allCalls = 0
            private set
        var getCalls = 0
            private set
        var putCalls = 0
            private set
        var deleteCalls = 0
            private set

        init {
            initialValues.forEach(::replaceStoredValue)
        }

        override fun all(): List<KeyValueEntity> {
            allCalls++
            return values.values.map { it.copyValue() }
        }

        override fun get(key: String): KeyValueEntity? {
            getCalls++
            return values[key]?.copyValue()
        }

        override fun put(value: KeyValueEntity): Long {
            putCalls++
            replaceStoredValue(value)
            return 1L
        }

        override fun delete(key: String): Int {
            deleteCalls++
            return if (values.remove(key) != null) 1 else 0
        }

        override fun reset(): Int {
            val deleted = values.size
            values.clear()
            return deleted
        }

        override fun insert(list: List<KeyValueEntity>) {
            list.forEach(::replaceStoredValue)
        }

        fun replaceStoredValue(value: KeyValueEntity) {
            values[value.key] = value.copyValue()
        }

        fun storedString(key: String): String? = values[key]?.string

        fun storedBoolean(key: String): Boolean? = values[key]?.boolean
    }
}

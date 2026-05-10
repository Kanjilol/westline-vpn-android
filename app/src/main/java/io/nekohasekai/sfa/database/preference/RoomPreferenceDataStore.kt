package io.nekohasekai.sfa.database.preference

import androidx.preference.PreferenceDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

@Suppress("MemberVisibilityCanBePrivate", "unused")
open class RoomPreferenceDataStore(private val kvPairDao: KeyValueEntity.Dao) : PreferenceDataStore() {
    private val cacheLock = Any()
    private val cache = LinkedHashMap<String, KeyValueEntity>()

    @Volatile
    private var cacheLoaded = false

    fun preload() {
        ensureCacheLoaded()
    }

    fun getBoolean(key: String) = getCachedEntity(key)?.boolean

    fun getFloat(key: String) = getCachedEntity(key)?.float

    fun getInt(key: String) = getLong(key)?.toInt()

    fun getLong(key: String) = getCachedEntity(key)?.takeIf { it.valueType == KeyValueEntity.TYPE_LONG }?.long

    fun getString(key: String) = getCachedEntity(key)?.string

    fun getStringSet(key: String) = getCachedEntity(key)?.stringSet

    fun reset(): Int {
        return synchronized(cacheLock) {
            val deleted = runBlocking(Dispatchers.IO) {
                kvPairDao.reset()
            }
            cache.clear()
            cacheLoaded = true
            deleted
        }
    }

    override fun getBoolean(key: String, defValue: Boolean) = getBoolean(key) ?: defValue

    override fun getFloat(key: String, defValue: Float) = getFloat(key) ?: defValue

    override fun getInt(key: String, defValue: Int) = getInt(key) ?: defValue

    override fun getLong(key: String, defValue: Long) = getLong(key) ?: defValue

    override fun getString(key: String, defValue: String?) = getString(key) ?: defValue

    override fun getStringSet(key: String, defValue: MutableSet<String>?) = getStringSet(key) ?: defValue

    fun putBoolean(key: String, value: Boolean?) = if (value == null) remove(key) else putBoolean(key, value)

    fun putFloat(key: String, value: Float?) = if (value == null) remove(key) else putFloat(key, value)

    fun putInt(key: String, value: Int?) = if (value == null) remove(key) else putLong(key, value.toLong())

    fun putLong(key: String, value: Long?) = if (value == null) remove(key) else putLong(key, value)

    override fun putBoolean(key: String, value: Boolean) {
        putEntity(KeyValueEntity(key).put(value))
    }

    override fun putFloat(key: String, value: Float) {
        putEntity(KeyValueEntity(key).put(value))
    }

    override fun putInt(key: String, value: Int) {
        putEntity(KeyValueEntity(key).put(value.toLong()))
    }

    override fun putLong(key: String, value: Long) {
        putEntity(KeyValueEntity(key).put(value))
    }

    override fun putString(key: String, value: String?) = if (value == null) {
        remove(key)
    } else {
        putEntity(KeyValueEntity(key).put(value))
    }

    override fun putStringSet(key: String, values: MutableSet<String>?) = if (values == null) {
        remove(key)
    } else {
        putEntity(KeyValueEntity(key).put(values))
    }

    fun remove(key: String) {
        ensureCacheLoaded()
        synchronized(cacheLock) {
            runBlocking(Dispatchers.IO) {
                kvPairDao.delete(key)
            }
            cache.remove(key)
        }
        fireChangeListener(key)
    }

    private fun putEntity(entity: KeyValueEntity) {
        ensureCacheLoaded()
        val stored = entity.copyValue()
        synchronized(cacheLock) {
            runBlocking(Dispatchers.IO) {
                kvPairDao.put(stored.copyValue())
            }
            cache[stored.key] = stored.copyValue()
        }
        fireChangeListener(stored.key)
    }

    private fun getCachedEntity(key: String): KeyValueEntity? {
        ensureCacheLoaded()
        return synchronized(cacheLock) {
            cache[key]?.copyValue()
        }
    }

    private fun ensureCacheLoaded() {
        if (cacheLoaded) return
        synchronized(cacheLock) {
            if (cacheLoaded) return
            val entries = runBlocking(Dispatchers.IO) {
                kvPairDao.all()
            }
            cache.clear()
            entries.forEach { entity ->
                cache[entity.key] = entity.copyValue()
            }
            cacheLoaded = true
        }
    }

    private val listeners = HashSet<OnPreferenceDataStoreChangeListener>()

    private fun fireChangeListener(key: String) {
        val listeners =
            synchronized(listeners) {
                listeners.toList()
            }
        listeners.forEach { it.onPreferenceDataStoreChanged(this, key) }
    }

    fun registerChangeListener(listener: OnPreferenceDataStoreChangeListener) {
        synchronized(listeners) {
            listeners.add(listener)
        }
    }

    fun unregisterChangeListener(listener: OnPreferenceDataStoreChangeListener) {
        synchronized(listeners) {
            listeners.remove(listener)
        }
    }
}

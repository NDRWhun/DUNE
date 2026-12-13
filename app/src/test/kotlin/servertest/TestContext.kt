package org.jellyfin.androidtv.servertest

import android.content.Context
import android.content.SharedPreferences
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap

/**
 * A Context for the app's stores: shared preferences kept in memory, and a new files directory.
 */
fun createTestContext(): Context {
	val preferences = ConcurrentHashMap<String, SharedPreferences>()
	val directory = Files.createTempDirectory("dune-servertest").toFile()

	return mockk<Context>(relaxed = true) {
		every { getSharedPreferences(any(), any()) } answers {
			preferences.getOrPut(firstArg<String>()) { InMemorySharedPreferences() }
		}
		every { getFilesDir() } returns directory
		every { getPackageName() } returns "org.jellyfin.androidtv.servertest"
	}
}

private class InMemorySharedPreferences : SharedPreferences {
	private val values = ConcurrentHashMap<String, Any>()

	private fun read(key: String?): Any? = key?.let { values[it] }

	override fun getAll(): MutableMap<String, *> = HashMap(values)
	override fun getString(key: String?, defValue: String?): String? = read(key) as String? ?: defValue

	@Suppress("UNCHECKED_CAST")
	override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
		(read(key) as Set<String>?)?.toMutableSet() ?: defValues

	override fun getInt(key: String?, defValue: Int): Int = read(key) as Int? ?: defValue
	override fun getLong(key: String?, defValue: Long): Long = read(key) as Long? ?: defValue
	override fun getFloat(key: String?, defValue: Float): Float = read(key) as Float? ?: defValue
	override fun getBoolean(key: String?, defValue: Boolean): Boolean = read(key) as Boolean? ?: defValue
	override fun contains(key: String?): Boolean = read(key) != null
	override fun edit(): SharedPreferences.Editor = InMemoryEditor()

	override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) =
		Unit

	override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) =
		Unit

	private inner class InMemoryEditor : SharedPreferences.Editor {
		private val changes = mutableMapOf<String, Any?>()
		private var clear = false

		override fun putString(key: String?, value: String?) = change(key, value)
		override fun putStringSet(key: String?, values: MutableSet<String>?) = change(key, values?.toSet())
		override fun putInt(key: String?, value: Int) = change(key, value)
		override fun putLong(key: String?, value: Long) = change(key, value)
		override fun putFloat(key: String?, value: Float) = change(key, value)
		override fun putBoolean(key: String?, value: Boolean) = change(key, value)
		override fun remove(key: String?) = change(key, null)

		override fun clear(): SharedPreferences.Editor {
			clear = true
			return this
		}

		override fun commit(): Boolean {
			apply()
			return true
		}

		override fun apply() {
			if (clear) values.clear()
			for ((key, value) in changes) {
				if (value == null) values.remove(key)
				else values[key] = value
			}
			changes.clear()
			clear = false
		}

		private fun change(key: String?, value: Any?): SharedPreferences.Editor {
			changes[requireNotNull(key)] = value
			return this
		}
	}
}

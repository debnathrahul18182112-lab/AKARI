package com.example.data

import android.content.Context
import com.example.model.EqFilter
import com.example.model.EqKind
import com.example.model.EqProfile
import com.example.model.EqShape
import com.example.model.EqTextParser
import com.example.model.EqTunings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class EqualiserStore(private val context: Context, scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("auris_equaliser", Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, false))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _selectedId = MutableStateFlow(prefs.getString(KEY_SELECTED, EqTunings.FLAT.id) ?: EqTunings.FLAT.id)
    val selectedId: StateFlow<String> = _selectedId.asStateFlow()

    private val _headphones = MutableStateFlow<List<EqProfile>>(emptyList())
    val headphones: StateFlow<List<EqProfile>> = _headphones.asStateFlow()

    private val _imported = MutableStateFlow<List<EqProfile>>(readImported())
    val imported: StateFlow<List<EqProfile>> = _imported.asStateFlow()

    val tunings: List<EqProfile> = EqTunings.ALL

    val activeProfile: StateFlow<EqProfile> = combine(
        _enabled,
        _selectedId,
        _headphones,
        _imported,
    ) { on, id, phones, imp ->
        if (!on) return@combine EqTunings.FLAT
        (tunings + phones + imp).firstOrNull { it.id == id } ?: EqTunings.FLAT
    }.stateIn(scope, SharingStarted.Eagerly, EqTunings.FLAT)

    init {
        scope.launch(Dispatchers.IO) {
            _headphones.value = loadHeadphonesAsset()
        }
    }

    fun setEnabled(on: Boolean) {
        _enabled.value = on
        prefs.edit().putBoolean(KEY_ENABLED, on).apply()
    }

    fun selectProfile(id: String) {
        _selectedId.value = id
        prefs.edit().putString(KEY_SELECTED, id).apply()
        if (id != EqTunings.FLAT.id && !_enabled.value) {
            setEnabled(true)
        }
    }

    fun importFromText(fileName: String, content: String): EqProfile? {
        val parsed = EqTextParser.parse(fileName, content) ?: return null
        val updated = listOf(parsed) + _imported.value
        _imported.value = updated
        saveImported(updated)
        selectProfile(parsed.id)
        return parsed
    }

    fun deleteImported(id: String) {
        val updated = _imported.value.filterNot { it.id == id }
        _imported.value = updated
        saveImported(updated)
        if (_selectedId.value == id) {
            selectProfile(EqTunings.FLAT.id)
        }
    }

    private fun loadHeadphonesAsset(): List<EqProfile> = runCatching {
        val raw = context.assets.open("eq_headphones.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(raw)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val brand = obj.optString("b")
                val name = obj.optString("n")
                val by = obj.optString("by")
                val fArr = obj.optJSONArray("f") ?: JSONArray()
                val filters = buildList(fArr.length()) {
                    for (j in 0 until fArr.length()) {
                        val row = fArr.getJSONArray(j)
                        val shape = runCatching { EqShape.valueOf(row.getString(0)) }.getOrDefault(EqShape.PK)
                        add(
                            EqFilter(
                                shape = shape,
                                frequencyHz = row.getDouble(1),
                                gainDb = row.getDouble(2),
                                q = row.getDouble(3),
                            ),
                        )
                    }
                }
                add(
                    EqProfile(
                        id = "hp:${brand.lowercase()}:${name.lowercase()}",
                        name = name,
                        brand = brand,
                        by = by,
                        kind = EqKind.HEADPHONE,
                        filters = filters,
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun readImported(): List<EqProfile> = runCatching {
        val raw = prefs.getString(KEY_IMPORTED, null) ?: return emptyList()
        val arr = JSONArray(raw)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val fArr = obj.optJSONArray("filters") ?: JSONArray()
                val filters = buildList(fArr.length()) {
                    for (j in 0 until fArr.length()) {
                        val f = fArr.getJSONObject(j)
                        add(
                            EqFilter(
                                shape = runCatching { EqShape.valueOf(f.getString("s")) }.getOrDefault(EqShape.PK),
                                frequencyHz = f.getDouble("fc"),
                                gainDb = f.getDouble("g"),
                                q = f.getDouble("q"),
                            ),
                        )
                    }
                }
                add(
                    EqProfile(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        by = obj.optString("by", "Imported"),
                        kind = EqKind.IMPORTED,
                        filters = filters,
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun saveImported(list: List<EqProfile>) {
        val arr = JSONArray()
        for (p in list) {
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("name", p.name)
            obj.put("by", p.by ?: "Imported")
            val fArr = JSONArray()
            for (f in p.filters) {
                fArr.put(
                    JSONObject().apply {
                        put("s", f.shape.name)
                        put("fc", f.frequencyHz)
                        put("g", f.gainDb)
                        put("q", f.q)
                    },
                )
            }
            obj.put("filters", fArr)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_IMPORTED, arr.toString()).apply()
    }

    private companion object {
        const val KEY_ENABLED = "eq_enabled"
        const val KEY_SELECTED = "eq_selected_id"
        const val KEY_IMPORTED = "eq_imported_json"
    }
}

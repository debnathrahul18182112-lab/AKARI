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

    private val _selectedId = MutableStateFlow(
        prefs.getString(KEY_SELECTED, DEFAULT_FEATURED_ID) ?: DEFAULT_FEATURED_ID,
    )
    val selectedId: StateFlow<String> = _selectedId.asStateFlow()

    // Always pre-seeded synchronously with Default Featured profiles (placed BEFORE Apple & other brands)
    private val _headphones = MutableStateFlow<List<EqProfile>>(DEFAULT_FEATURED_HEADPHONES)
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
        (phones + tunings + imp).firstOrNull { it.id == id } ?: DEFAULT_FEATURED_HEADPHONES.first()
    }.stateIn(scope, SharingStarted.Eagerly, EqTunings.FLAT)

    init {
        scope.launch(Dispatchers.IO) {
            val loaded = loadHeadphonesAsset()
            _headphones.value = DEFAULT_FEATURED_HEADPHONES + loaded
        }
    }

    fun setEnabled(on: Boolean) {
        if (on && _selectedId.value == EqTunings.FLAT.id) {
            // Auto-activate Default Featured universal profile so turning EQ ON immediately works
            _selectedId.value = DEFAULT_FEATURED_ID
            prefs.edit().putString(KEY_SELECTED, DEFAULT_FEATURED_ID).apply()
        }
        _enabled.value = on
        prefs.edit().putBoolean(KEY_ENABLED, on).apply()
    }

    fun selectProfile(id: String) {
        _selectedId.value = id
        prefs.edit().putString(KEY_SELECTED, id).apply()
        val shouldEnable = id != EqTunings.FLAT.id
        if (_enabled.value != shouldEnable) {
            _enabled.value = shouldEnable
            prefs.edit().putBoolean(KEY_ENABLED, shouldEnable).apply()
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
            selectProfile(DEFAULT_FEATURED_ID)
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

    companion object {
        const val DEFAULT_FEATURED_ID = "hp:default:universal"
        private const val KEY_ENABLED = "eq_enabled"
        private const val KEY_SELECTED = "eq_selected_id"
        private const val KEY_IMPORTED = "eq_imported_json"

        val DEFAULT_FEATURED_HEADPHONES: List<EqProfile> = listOf(
            EqProfile(
                id = DEFAULT_FEATURED_ID,
                name = "Universal Headphones (Featured)",
                brand = "Default",
                by = "Alya Beat Studio",
                note = "Featured balanced curve · crisp vocals, tight sub-bass & smooth highs for any headphone",
                kind = EqKind.HEADPHONE,
                filters = listOf(
                    EqFilter(EqShape.LSC, 85.0, 3.2, 0.70),
                    EqFilter(EqShape.PK, 240.0, -1.4, 0.90),
                    EqFilter(EqShape.PK, 2800.0, 2.0, 1.15),
                    EqFilter(EqShape.PK, 6200.0, -0.8, 2.20),
                    EqFilter(EqShape.HSC, 11000.0, 1.6, 0.70),
                ),
            ),
            EqProfile(
                id = "hp:default:tws_earbuds",
                name = "TWS Earbuds Balanced",
                brand = "Default",
                by = "Alya Beat Studio",
                note = "Tuned for Bluetooth buds · punchy clean bass without bloating voices",
                kind = EqKind.HEADPHONE,
                filters = listOf(
                    EqFilter(EqShape.LSC, 75.0, 2.8, 0.72),
                    EqFilter(EqShape.PK, 210.0, -2.0, 1.00),
                    EqFilter(EqShape.PK, 1600.0, 1.2, 1.10),
                    EqFilter(EqShape.PK, 3400.0, 1.8, 1.30),
                    EqFilter(EqShape.HSC, 10000.0, 1.4, 0.70),
                ),
            ),
            EqProfile(
                id = "hp:default:phone_speaker",
                name = "Phone Speaker Clarity",
                brand = "Default",
                by = "Alya Beat Studio",
                note = "Clearer voice & fuller warmth on built-in phone speakers with zero rattle",
                kind = EqKind.HEADPHONE,
                filters = listOf(
                    EqFilter(EqShape.LSC, 140.0, 2.2, 0.75),
                    EqFilter(EqShape.PK, 420.0, -1.5, 1.10),
                    EqFilter(EqShape.PK, 2400.0, 2.6, 1.00),
                    EqFilter(EqShape.HSC, 9000.0, 1.2, 0.70),
                ),
            ),
            EqProfile(
                id = "hp:default:wired_studio",
                name = "Wired IEM & Studio Reference",
                brand = "Default",
                by = "Alya Beat Studio",
                note = "Transparent audiophile neutrality with gentle sub-bass extension",
                kind = EqKind.HEADPHONE,
                filters = listOf(
                    EqFilter(EqShape.LSC, 65.0, 1.8, 0.70),
                    EqFilter(EqShape.PK, 3000.0, 1.0, 1.20),
                    EqFilter(EqShape.HSC, 12000.0, 1.2, 0.70),
                ),
            ),
        )
    }
}

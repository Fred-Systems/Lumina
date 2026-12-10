package com.lumina.launcher.util

import android.content.Context
import org.json.JSONArray

class LayoutStore(context: Context) {
    private val sp = context.getSharedPreferences("lumina_layout", Context.MODE_PRIVATE)

    var homePages: List<List<String>>
        get() = decode(sp.getString("home_pages", "[]") ?: "[]")
        set(value) = sp.edit().putString("home_pages", encode(value)).apply()

    var dockPages: List<List<String>>
        get() = decode(sp.getString("dock_pages", "[]") ?: "[]")
        set(value) = sp.edit().putString("dock_pages", encode(value)).apply()

    var dockPage: Int
        get() = sp.getInt("dock_page", 0)
        set(value) = sp.edit().putInt("dock_page", value).apply()

    var homePage: Int
        get() = sp.getInt("home_page", 0)
        set(value) = sp.edit().putInt("home_page", value).apply()

    var categoryOrder: List<String>
        get() = decodeString(sp.getString("categories", "[]") ?: "[]")
        set(value) = sp.edit().putString("categories", encodeString(value)).apply()

    var safeApps: List<String>
        get() = decodeString(sp.getString("safe_apps", "[]") ?: "[]")
        set(value) = sp.edit().putString("safe_apps", encodeString(value)).apply()

    var preset: String
        get() = sp.getString("preset", "Default") ?: "Default"
        set(value) = sp.edit().putString("preset", value).apply()

    private fun decode(raw: String): List<List<String>> {
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { page ->
            val inner = arr.getJSONArray(page)
            (0 until inner.length()).map { inner.getString(it) }
        }
    }

    private fun encode(value: List<List<String>>): String {
        val outer = JSONArray()
        value.forEach { page -> outer.put(JSONArray().also { page.forEach(it::put) }) }
        return outer.toString()
    }

    private fun decodeString(raw: String): List<String> {
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { arr.getString(it) }
    }

    private fun encodeString(value: List<String>): String {
        val arr = JSONArray(); value.forEach(arr::put); return arr.toString()
    }

    fun ensureDefaults(apps: List<String>) {
        // Clean home by default: no apps; the user adds what they want.
        if (homePages.isEmpty()) {
            homePages = listOf(emptyList())
        }
        if (dockPages.isEmpty()) {
            // Default dock: Phone, Camera, Messages, Photos (first matching OEM package each).
            val wanted = listOf(
                listOf("com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer", "com.oneplus.dialer"),
                listOf("com.android.camera2", "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.oneplus.camera"),
                listOf("com.google.android.apps.messaging", "com.android.messaging", "com.samsung.android.messaging", "com.oneplus.mms"),
                listOf("com.google.android.apps.photos", "com.android.gallery3d", "com.samsung.android.gallery", "com.oneplus.gallery")
            )
            val picked = mutableListOf<String>()
            wanted.forEach { candidates ->
                candidates.firstOrNull { it in apps }?.let { if (it !in picked) picked.add(it) }
            }
            apps.firstOrNull { it !in picked }?.let { if (picked.size < 4) picked.add(it) }
            dockPages = listOf(picked.take(4))
        }
    }

    fun applyPreset(name: String) {
        preset = name
        when (name) {
            "Minimal" -> dockPages = listOf(listOf("com.google.android.dialer", "com.android.messaging"))
            "Power user" -> dockPages = listOf(
                listOf("com.google.android.dialer", "com.android.messaging", "com.google.android.gm", "com.google.android.apps.maps", "com.android.camera2"),
                listOf("com.google.android.apps.docs", "com.google.android.calendar", "com.android.chrome")
            )
        }
    }
}

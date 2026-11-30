package com.finz.gamespace

import android.content.Context
import org.json.JSONArray

object LiveStore {

    private fun sp(c: Context) = c.getSharedPreferences("live", Context.MODE_PRIVATE)

    fun str(c: Context, k: String, def: String): String = sp(c).getString(k, def) ?: def

    fun putStr(c: Context, k: String, v: String) {
        sp(c).edit().putString(k, v).apply()
    }

    fun int(c: Context, k: String, def: Int): Int = sp(c).getInt(k, def)

    fun putInt(c: Context, k: String, v: Int) {
        sp(c).edit().putInt(k, v).apply()
    }

    fun bool(c: Context, k: String, def: Boolean): Boolean = sp(c).getBoolean(k, def)

    fun putBool(c: Context, k: String, v: Boolean) {
        sp(c).edit().putBoolean(k, v).apply()
    }

    fun long(c: Context, k: String, def: Long): Long = sp(c).getLong(k, def)

    fun putLong(c: Context, k: String, v: Long) {
        sp(c).edit().putLong(k, v).apply()
    }

    fun on(c: Context, id: String): Boolean = bool(c, "w_${id}_on", false)

    fun setOn(c: Context, id: String, v: Boolean) {
        putBool(c, "w_${id}_on", v)
    }

    fun pos(c: Context, id: String): FloatArray {
        val d = when (id) {
            "health" -> floatArrayOf(0.30f, 0.01f, 0.40f, 0.075f)
            "sub" -> floatArrayOf(0.72f, 0.12f, 0.26f, 0.12f)
            "poll" -> floatArrayOf(0.02f, 0.30f, 0.28f, 0.32f)
            else -> floatArrayOf(0.70f, 0.30f, 0.28f, 0.50f)
        }
        val s = sp(c).getString("w_${id}_pos", null) ?: return d
        val p = s.split(",").mapNotNull { it.toFloatOrNull() }
        return if (p.size == 4) floatArrayOf(p[0], p[1], p[2], p[3]) else d
    }

    fun setPos(c: Context, id: String, p: FloatArray) {
        putStr(c, "w_${id}_pos", p.joinToString(","))
    }

    fun list(c: Context, key: String, def: List<String>): MutableList<String> {
        val raw = sp(c).getString(key, null) ?: return ArrayList(def)
        return try {
            val a = JSONArray(raw)
            val o = ArrayList<String>()
            for (i in 0 until a.length()) o.add(a.getString(i))
            o
        } catch (e: Exception) {
            ArrayList(def)
        }
    }

    fun putList(c: Context, key: String, v: List<String>) {
        val a = JSONArray()
        for (s in v) a.put(s)
        putStr(c, key, a.toString())
    }
}

package com.dynamicisland.android

import android.content.Context

/** Kalibrasi manual pill per instalasi (di HP pengguna tersimpan per perangkat). */
object Calibration {
    private const val PREFS = "pill_calibration"
    private const val KEY_DX_DP = "dx_dp"
    private const val KEY_DY_DP = "dy_dp"

    data class Offset(val dxDp: Int, val dyDp: Int)

    fun get(context: Context): Offset {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Offset(
            dxDp = prefs.getInt(KEY_DX_DP, 0),
            dyDp = prefs.getInt(KEY_DY_DP, 0),
        )
    }

    fun put(context: Context, offset: Offset) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DX_DP, offset.dxDp)
            .putInt(KEY_DY_DP, offset.dyDp)
            .apply()
    }
}

package com.niteflow.app

import android.content.Context

/**
 * Identificador anônimo persistido do dispositivo (UUID).
 *
 * MVP: como o app ainda não tem auth real (Supabase Auth), usamos um UUID
 * gravado em SharedPreferences para identificar cada dispositivo nas tabelas
 * de presença. Será substituído por user_id real quando houver autenticação.
 */
object DeviceId {

    private const val PREFS_NAME = "niteflow_prefs"
    private const val KEY_DEVICE_ID = "device_id"

    /** Obtém ou gera o UUID anônimo do dispositivo atual. */
    fun get(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        var id = prefs.getString(KEY_DEVICE_ID, null)
        if (id == null) {
            id = java.util.UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        }
        return id
    }
}

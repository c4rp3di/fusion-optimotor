package com.optimo.tor

import android.content.Context
import android.content.SharedPreferences

/** Ajustes de OptimoTor. Los de red (puertos, país, puentes) se escriben en el torrc al arrancar Tor: para aplicarlos hay que reconectar. */
class Ajustes(ctx: Context) {
    private val p: SharedPreferences = ctx.applicationContext.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    /** Puerto SOCKS preferido; 0 = automático (9050 si está libre y, si no, otro). */
    var socks: Int
        get() = p.getInt("socks", 0)
        set(v) { p.edit().putInt("socks", v).apply() }

    /** Puerto HTTP preferido; 0 = automático (8118 si está libre y, si no, otro). */
    var http: Int
        get() = p.getInt("http", 0)
        set(v) { p.edit().putInt("http", v).apply() }

    /** Código de país de salida (de, nl…); vacío = cualquiera. */
    var paisSalida: String
        get() = p.getString("pais", "") ?: ""
        set(v) { p.edit().putString("pais", v).apply() }

    /** Puentes normales (uno por línea: «IP:puerto» y opcionalmente la huella de 40 caracteres). Vacío = sin puentes. */
    var puentes: String
        get() = p.getString("puentes", "") ?: ""
        set(v) { p.edit().putString("puentes", v).apply() }

    /** Mostrar la IP y el país de salida en la notificación. */
    var notifSalida: Boolean
        get() = p.getBoolean("notif_salida", true)
        set(v) { p.edit().putBoolean("notif_salida", v).apply() }

    /** Versión de versionCode con la que se instalaron los ficheros geoip. */
    var geoipVersion: Int
        get() = p.getInt("geoip_v", 0)
        set(v) { p.edit().putInt("geoip_v", v).apply() }
}

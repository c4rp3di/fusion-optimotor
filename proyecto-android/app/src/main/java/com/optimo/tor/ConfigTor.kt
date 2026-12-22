package com.optimo.tor

import android.content.Context
import org.torproject.jni.GeoipUtils
import org.torproject.jni.TorService

/** Escribe el torrc con los ajustes del usuario antes de arrancar Tor (la librería lo lee al iniciarse). */
object ConfigTor {
    private const val VERSION_GEOIP = 1

    /** Países de salida que se ofrecen (código, el nombre se saca del sistema). */
    val PAISES = listOf(
        "de", "nl", "fr", "se", "ch", "ro", "us", "gb", "ca", "no", "fi", "at", "is", "lu", "cz",
        "pl", "ua", "md", "bg", "dk", "es", "it", "jp", "sg", "hk", "br", "au"
    )

    private val REGEX_PUENTE = Regex("^(\\[[0-9a-fA-F:.]+\\]|[0-9]{1,3}(\\.[0-9]{1,3}){3}):[0-9]{1,5}(\\s+[0-9A-Fa-f]{40})?$")

    /** Líneas de puentes válidas (normales: sin transporte enchufable, que esta app no incluye) y las que se descartan. */
    fun separarPuentes(texto: String): Pair<List<String>, List<String>> {
        val buenas = ArrayList<String>()
        val malas = ArrayList<String>()
        for (l in texto.lines()) {
            val t = l.trim().removePrefix("Bridge ").trim()
            if (t.isEmpty()) continue
            if (REGEX_PUENTE.matches(t)) buenas.add(t) else malas.add(t)
        }
        return Pair(buenas, malas)
    }

    fun nombrePais(codigo: String): String {
        if (codigo.isEmpty() || codigo == "??") return ""
        return try {
            val n = java.util.Locale.Builder().setRegion(codigo.uppercase()).build().getDisplayCountry(java.util.Locale.forLanguageTag("es"))
            if (n.isEmpty()) codigo.uppercase() else n
        } catch (e: Exception) {
            codigo.uppercase()
        }
    }

    /** Deja listos los ficheros geoip (los necesita Tor para elegir país y para saber el de una IP) y escribe el torrc. */
    fun escribir(ctx: Context) {
        val a = Ajustes(ctx)
        try {
            if (!GeoipUtils.getGeoIPFile(ctx).exists() || !GeoipUtils.getGeoIP6File(ctx).exists() || a.geoipVersion != VERSION_GEOIP) {
                GeoipUtils.overwriteGeoIPFiles(ctx)
                a.geoipVersion = VERSION_GEOIP
            }
        } catch (e: Exception) {
            // Sin geoip no se podrá elegir país ni mostrarlo, pero Tor funciona.
        }
        val sb = StringBuilder()
        sb.append("# Generado por OptimoTor: se reescribe en cada arranque\n")
        val conGeoip = try { GeoipUtils.getGeoIPFile(ctx).exists() && GeoipUtils.getGeoIP6File(ctx).exists() } catch (e: Exception) { false }
        if (conGeoip) {
            sb.append(GeoipUtils.getGeoIPTorrcString(ctx)).append('\n')
            sb.append(GeoipUtils.getGeoIP6TorrcString(ctx)).append('\n')
        }
        if (a.socks in 1024..65535) sb.append("SOCKSPort ").append(a.socks).append('\n')
        if (a.http in 1024..65535) sb.append("HTTPTunnelPort ").append(a.http).append('\n')
        val pais = a.paisSalida
        if (conGeoip && pais.matches(Regex("[a-z]{2}"))) {
            sb.append("ExitNodes {").append(pais).append("}\n")
            sb.append("StrictNodes 1\n")
        }
        val puentes = separarPuentes(a.puentes).first
        if (puentes.isNotEmpty()) {
            sb.append("UseBridges 1\n")
            for (b in puentes) sb.append("Bridge ").append(b).append('\n')
        }
        TorService.getTorrc(ctx).writeText(sb.toString())
    }
}

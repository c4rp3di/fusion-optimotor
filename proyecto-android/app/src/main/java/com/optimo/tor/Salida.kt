package com.optimo.tor

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

/** Consulta la IP por la que Tor sale a internet (pidiéndola a través del propio Tor, nunca por la conexión directa). */
object Salida {
    /** La IP de salida, o null si no se pudo saber. Bloquea: llamar desde un hilo de fondo. */
    fun ip(socks: Int): String? {
        if (socks <= 0) return null
        val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socks))
        val c = URL("https://check.torproject.org/api/ip").openConnection(proxy) as HttpURLConnection
        try {
            c.connectTimeout = 25000
            c.readTimeout = 25000
            c.instanceFollowRedirects = false
            if (c.responseCode != 200) return null
            val texto = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            val ip = JSONObject(texto).optString("IP")
            return if (ip.isEmpty()) null else ip
        } finally {
            c.disconnect()
        }
    }
}

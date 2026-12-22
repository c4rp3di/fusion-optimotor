package com.optimo.tor

/** Estado compartido (mismo proceso) entre el servicio y las pantallas. */
object EstadoTor {
    const val APAGADO = "APAGADO"
    const val INICIANDO = "INICIANDO"
    const val CONECTADO = "CONECTADO"
    const val DETENIENDO = "DETENIENDO"
    const val ERROR = "ERROR"

    @Volatile var estado: String = APAGADO
    /** Progreso de arranque de Tor, 0 a 100. */
    @Volatile var progreso: Int = 0
    /** Puertos locales reales de Tor (0 si aún no se conocen). */
    @Volatile var socks: Int = 0
    @Volatile var http: Int = 0
    /** Mensaje de error (solo con estado ERROR). */
    @Volatile var mensaje: String = ""
    /** Aviso pasajero para la pantalla (p. ej. resultado de «Nueva identidad»). */
    @Volatile var aviso: String = ""

    /** IP y país por los que sales a internet ahora (vacío si no se conocen). */
    @Volatile var ip: String = ""
    @Volatile var pais: String = ""
    @Volatile var ipAntes: String = ""
    @Volatile var paisAntes: String = ""
    @Volatile var consultando: Boolean = false
    @Volatile var ultimaIdentidad: Long = 0L

    /** Actividad: bytes leídos y escritos por Tor, circuitos construidos y hora de conexión. Solo se actualizan con la pantalla visible. */
    @Volatile var bytesLeidos: Long = 0L
    @Volatile var bytesEscritos: Long = 0L
    @Volatile var circuitos: Int = 0
    @Volatile var desde: Long = 0L
    @Volatile var pantallaVisible: Boolean = false

    fun enMarcha(): Boolean = estado == INICIANDO || estado == CONECTADO

    fun salidaTexto(): String {
        if (ip.isEmpty()) return ""
        return if (pais.isEmpty()) ip else "$ip · $pais"
    }
}

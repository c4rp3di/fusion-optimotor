package com.optimo.tor

/** Estado compartido (mismo proceso) entre el servicio y la pantalla. */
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
    @Volatile var mensaje: String = ""

    fun enMarcha(): Boolean = estado == INICIANDO || estado == CONECTADO
}

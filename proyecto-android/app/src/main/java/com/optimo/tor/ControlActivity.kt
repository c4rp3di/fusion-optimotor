package com.optimo.tor

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Puerta de control para Optimo: sin interfaz, hace lo que pide la acción del intent y se cierra al instante.
 * Se abre con intent explícito (com.optimo.tor / com.optimo.tor.ControlActivity) y la acción INICIAR, DETENER, IDENTIDAD o ESTADO.
 * Solo puede usarla una app con el permiso de control (misma firma que OptimoTor). Que sea una actividad y no un servicio es a propósito:
 * Android permite a una app visible (Optimo) abrir una actividad, que a su vez arranca el servicio en primer plano.
 */
class ControlActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val accion = intent?.action
        val s = Intent(this, ServicioTor::class.java)
        when (accion) {
            ServicioTor.ACCION_INICIAR -> startForegroundService(s.setAction(accion))
            ServicioTor.ACCION_DETENER, ServicioTor.ACCION_IDENTIDAD, ServicioTor.ACCION_ESTADO -> startService(s.setAction(accion))
        }
        finish()
    }
}

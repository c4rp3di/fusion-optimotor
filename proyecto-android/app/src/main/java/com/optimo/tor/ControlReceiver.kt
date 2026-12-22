package com.optimo.tor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Órdenes de Optimo por broadcast (protegido con el permiso de control, solo con la misma firma): ESTADO, DETENER e IDENTIDAD.
 * Sirve para cuando Optimo se cierra y ya no puede abrir una actividad. INICIAR no va por aquí (necesita actividad visible: ControlActivity).
 */
class ControlReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            ServicioTor.ACCION_ESTADO -> ServicioTor.difundirEstado(c)
            ServicioTor.ACCION_DETENER, ServicioTor.ACCION_IDENTIDAD -> if (EstadoTor.enMarcha()) {
                try {
                    c.startService(Intent(c, ServicioTor::class.java).setAction(i.action))
                } catch (e: Exception) { }
            }
        }
    }
}

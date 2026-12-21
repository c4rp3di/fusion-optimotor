package com.optimo.tor

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Pantalla mínima: estado, un botón para conectar o desconectar, nueva identidad y los puertos que usa Optimo. */
class PrincipalActivity : Activity() {

    private val manejador = Handler(Looper.getMainLooper())
    private lateinit var estado: TextView
    private lateinit var detalle: TextView
    private lateinit var boton: Button
    private lateinit var identidad: Button

    private val refresco = object : Runnable {
        override fun run() {
            pintar()
            manejador.postDelayed(this, 500)
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(48), dp(24), dp(24))
        }
        raiz.addView(TextView(this).apply {
            text = "OptimoTor"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })
        raiz.addView(TextView(this).apply {
            text = "Tor para Optimo"
            textSize = 14f
            alpha = 0.7f
            gravity = Gravity.CENTER
        })
        estado = TextView(this).apply {
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(0, dp(40), 0, dp(8))
        }
        raiz.addView(estado)
        detalle = TextView(this).apply {
            textSize = 14f
            alpha = 0.8f
            gravity = Gravity.CENTER
        }
        raiz.addView(detalle)
        boton = Button(this).apply {
            setOnClickListener { alternar() }
        }
        raiz.addView(boton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(32) })
        identidad = Button(this).apply {
            text = "Nueva identidad"
            setOnClickListener { startService(Intent(this@PrincipalActivity, ServicioTor::class.java).setAction(ServicioTor.ACCION_IDENTIDAD)) }
        }
        raiz.addView(identidad, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(12) })
        raiz.addView(TextView(this).apply {
            text = "En Optimo: escudo › Anonimato › Proxy o Tor › «Tor con Orbot (HTTP)» (el mismo 127.0.0.1:8118; OptimoTor usa " +
                "esos puertos si están libres). Si el proxy no está en marcha, Optimo no navega: no sale con tu IP real."
            textSize = 12f
            alpha = 0.6f
            setPadding(0, dp(32), 0, 0)
        })
        setContentView(raiz)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        manejador.post(refresco)
    }

    override fun onPause() {
        manejador.removeCallbacks(refresco)
        super.onPause()
    }

    private fun alternar() {
        val s = Intent(this, ServicioTor::class.java)
        if (EstadoTor.enMarcha()) startService(s.setAction(ServicioTor.ACCION_DETENER))
        else startForegroundService(s.setAction(ServicioTor.ACCION_INICIAR))
    }

    private fun pintar() {
        when (EstadoTor.estado) {
            EstadoTor.CONECTADO -> {
                estado.text = "Conectado"
                val http = EstadoTor.http
                val socks = EstadoTor.socks
                detalle.text = "HTTP 127.0.0.1:" + http + "\nSOCKS 127.0.0.1:" + socks
                boton.text = "Desconectar"
            }
            EstadoTor.INICIANDO -> {
                estado.text = "Conectando… " + EstadoTor.progreso + " %"
                detalle.text = "Puede tardar hasta un minuto"
                boton.text = "Cancelar"
            }
            EstadoTor.DETENIENDO -> {
                estado.text = "Deteniendo…"
                detalle.text = ""
                boton.text = "Cancelar"
            }
            EstadoTor.ERROR -> {
                estado.text = "Error"
                detalle.text = EstadoTor.mensaje
                boton.text = "Reintentar"
            }
            else -> {
                estado.text = "Apagado"
                detalle.text = ""
                boton.text = "Conectar"
            }
        }
        identidad.isEnabled = EstadoTor.estado == EstadoTor.CONECTADO
        if (EstadoTor.estado == EstadoTor.CONECTADO && EstadoTor.mensaje.isNotEmpty()) detalle.text = detalle.text.toString() + "\n" + EstadoTor.mensaje
    }
}

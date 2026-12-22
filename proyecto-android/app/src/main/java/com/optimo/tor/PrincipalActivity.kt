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
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView

/** Pantalla principal: estado, salida (IP y país), actividad, conectar o desconectar, nueva identidad y ajustes. */
class PrincipalActivity : Activity() {

    private val manejador = Handler(Looper.getMainLooper())
    private lateinit var estado: TextView
    private lateinit var barra: ProgressBar
    private lateinit var detalle: TextView
    private lateinit var salida: TextView
    private lateinit var salidaAntes: TextView
    private lateinit var actividad: TextView
    private lateinit var aviso: TextView
    private lateinit var boton: Button
    private lateinit var identidad: Button

    private val refresco = object : Runnable {
        override fun run() {
            pintar()
            manejador.postDelayed(this, 700)
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        fun dp(v: Int) = Ui.dp(this, v)

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(40), dp(24), dp(24))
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
            setPadding(0, dp(28), 0, dp(8))
        }
        raiz.addView(estado)
        barra = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
        }
        raiz.addView(barra, Ui.parametros(this, dp(8)))
        detalle = TextView(this).apply {
            textSize = 14f
            alpha = 0.8f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        raiz.addView(detalle)

        boton = Button(this).apply { setOnClickListener { alternar() } }
        raiz.addView(boton, Ui.parametros(this, dp(56), 24))
        identidad = Button(this).apply {
            text = "Nueva identidad"
            setOnClickListener { startService(Intent(this@PrincipalActivity, ServicioTor::class.java).setAction(ServicioTor.ACCION_IDENTIDAD)) }
        }
        raiz.addView(identidad, Ui.parametros(this, dp(56), 8))

        raiz.addView(Ui.titulo(this, "SALIDA A INTERNET"))
        salida = TextView(this).apply { textSize = 16f }
        raiz.addView(salida)
        salidaAntes = TextView(this).apply {
            textSize = 13f
            alpha = 0.7f
        }
        raiz.addView(salidaAntes)
        aviso = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(4), 0, 0)
        }
        raiz.addView(aviso)

        raiz.addView(Ui.titulo(this, "ACTIVIDAD"))
        actividad = TextView(this).apply { textSize = 14f }
        raiz.addView(actividad)

        raiz.addView(Button(this).apply {
            text = "Ajustes"
            setOnClickListener { startActivity(Intent(this@PrincipalActivity, AjustesActivity::class.java)) }
        }, Ui.parametros(this, dp(52), 28))

        raiz.addView(Ui.nota(
            this,
            "En Optimo: escudo › Anonimato › Proxy o Tor. Con Tor elegido, Optimo conecta OptimoTor solo y lo desconecta al dejar de usar Tor o al cerrarse. " +
                "Si el proxy no está en marcha, Optimo no navega: no sale con tu IP real."
        ).apply { setPadding(0, dp(24), 0, 0) })

        val scroll = ScrollView(this)
        scroll.addView(raiz)
        setContentView(scroll)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        EstadoTor.pantallaVisible = true
        manejador.post(refresco)
    }

    override fun onPause() {
        EstadoTor.pantallaVisible = false
        manejador.removeCallbacks(refresco)
        super.onPause()
    }

    private fun alternar() {
        val s = Intent(this, ServicioTor::class.java)
        if (EstadoTor.enMarcha()) startService(s.setAction(ServicioTor.ACCION_DETENER))
        else startForegroundService(s.setAction(ServicioTor.ACCION_INICIAR))
    }

    private fun pintar() {
        val conectado = EstadoTor.estado == EstadoTor.CONECTADO
        barra.visibility = if (EstadoTor.estado == EstadoTor.INICIANDO) android.view.View.VISIBLE else android.view.View.GONE
        when (EstadoTor.estado) {
            EstadoTor.CONECTADO -> {
                estado.text = "Conectado"
                detalle.text = "SOCKS 127.0.0.1:" + EstadoTor.socks + "\nHTTP 127.0.0.1:" + EstadoTor.http
                boton.text = "Desconectar"
            }
            EstadoTor.INICIANDO -> {
                estado.text = "Conectando… " + EstadoTor.progreso + " %"
                barra.progress = EstadoTor.progreso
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
        identidad.isEnabled = conectado

        val a = Ajustes(this)
        salida.text = when {
            !conectado -> "—"
            EstadoTor.consultando && EstadoTor.ip.isEmpty() -> "Consultando…"
            EstadoTor.ip.isEmpty() -> "No disponible"
            else -> EstadoTor.salidaTexto()
        }
        salidaAntes.text = if (conectado && EstadoTor.ipAntes.isNotEmpty() && EstadoTor.ipAntes != EstadoTor.ip) {
            "Antes: " + EstadoTor.ipAntes + (if (EstadoTor.paisAntes.isEmpty()) "" else " · " + EstadoTor.paisAntes)
        } else ""
        val pais = a.paisSalida
        aviso.text = when {
            EstadoTor.aviso.isNotEmpty() -> EstadoTor.aviso
            pais.isNotEmpty() -> "País de salida fijado: " + ConfigTor.nombrePais(pais)
            else -> ""
        }

        actividad.text = if (conectado) {
            "Conectado desde hace " + Ui.duracion(System.currentTimeMillis() - EstadoTor.desde) +
                "\nCircuitos: " + EstadoTor.circuitos +
                "\nRecibido: " + Ui.bytes(EstadoTor.bytesLeidos) + " · Enviado: " + Ui.bytes(EstadoTor.bytesEscritos)
        } else "Sin conexión"
    }
}

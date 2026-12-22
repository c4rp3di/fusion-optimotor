package com.optimo.tor

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Ajustes de OptimoTor: puertos, país de salida, puentes y notificación. Los de red se aplican al reconectar. */
class AjustesActivity : Activity() {

    private lateinit var a: Ajustes
    private lateinit var socks: EditText
    private lateinit var http: EditText
    private lateinit var pais: Button
    private lateinit var puentes: EditText
    private lateinit var notif: Switch
    private var paisElegido = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        a = Ajustes(this)
        paisElegido = a.paisSalida
        fun dp(v: Int) = Ui.dp(this, v)

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(24))
        }
        raiz.addView(TextView(this).apply {
            text = "Ajustes"
            textSize = 26f
            gravity = Gravity.CENTER
        })

        raiz.addView(Ui.titulo(this, "PUERTOS LOCALES"))
        socks = EditText(this).apply {
            hint = "SOCKS (vacío = automático, 9050 si está libre)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(if (a.socks > 0) a.socks.toString() else "")
        }
        raiz.addView(socks)
        http = EditText(this).apply {
            hint = "HTTP (vacío = automático, 8118 si está libre)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(if (a.http > 0) a.http.toString() else "")
        }
        raiz.addView(http)
        raiz.addView(Ui.nota(this, "Entre 1024 y 65535. Si cambias el SOCKS, Optimo lo detecta al conectar; con un puerto ocupado Tor no arranca."))

        raiz.addView(Ui.titulo(this, "PAÍS DE SALIDA"))
        pais = Button(this).apply { setOnClickListener { elegirPais() } }
        raiz.addView(pais, Ui.parametros(this, dp(52)))
        raiz.addView(Ui.nota(this, "Fija el país del último nodo (el que ve la web). Menos nodos disponibles: puede ir más lento o no conectar. Tor es más seguro sin fijar país."))

        raiz.addView(Ui.titulo(this, "PUENTES (AVANZADO)"))
        puentes = EditText(this).apply {
            hint = "Uno por línea: IP:puerto HUELLA"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            setText(a.puentes)
        }
        raiz.addView(puentes)
        raiz.addView(Ui.nota(this, "Para redes que bloquean Tor. Solo puentes normales (IP:puerto y huella de 40 caracteres): obfs4, Snowflake y similares necesitan componentes que esta app no incluye."))

        raiz.addView(Ui.titulo(this, "NOTIFICACIÓN"))
        notif = Switch(this).apply {
            text = "Mostrar IP y país de salida"
            isChecked = a.notifSalida
        }
        raiz.addView(notif)

        raiz.addView(Button(this).apply {
            text = "Guardar"
            setOnClickListener { guardar() }
        }, Ui.parametros(this, dp(56), 28))

        val scroll = ScrollView(this)
        scroll.addView(raiz)
        setContentView(scroll)
        pintarPais()
    }

    private fun pintarPais() {
        pais.text = if (paisElegido.isEmpty()) "Cualquiera (recomendado)" else ConfigTor.nombrePais(paisElegido)
    }

    private fun elegirPais() {
        val codigos = ArrayList<String>()
        codigos.add("")
        codigos.addAll(ConfigTor.PAISES)
        val nombres = codigos.map { if (it.isEmpty()) "Cualquiera (recomendado)" else ConfigTor.nombrePais(it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("País de salida")
            .setSingleChoiceItems(nombres, codigos.indexOf(paisElegido)) { d, i ->
                paisElegido = codigos[i]
                pintarPais()
                d.dismiss()
            }
            .show()
    }

    private fun puerto(e: EditText): Int? {
        val t = e.text.toString().trim()
        if (t.isEmpty()) return 0
        val n = t.toIntOrNull() ?: return null
        return if (n in 1024..65535) n else null
    }

    private fun guardar() {
        val ps = puerto(socks)
        val ph = puerto(http)
        if (ps == null || ph == null) {
            Toast.makeText(this, "Puerto no válido: usa un número entre 1024 y 65535, o déjalo vacío", Toast.LENGTH_LONG).show()
            return
        }
        if (ps != 0 && ps == ph) {
            Toast.makeText(this, "El puerto SOCKS y el HTTP no pueden ser el mismo", Toast.LENGTH_LONG).show()
            return
        }
        val (buenos, malos) = ConfigTor.separarPuentes(puentes.text.toString())
        if (malos.isNotEmpty()) {
            Toast.makeText(
                this,
                "Puente no válido: «" + malos.first() + "». Solo se admiten líneas IP:puerto y, opcionalmente, la huella de 40 caracteres",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        a.socks = ps
        a.http = ph
        a.paisSalida = paisElegido
        a.puentes = buenos.joinToString("\n")
        a.notifSalida = notif.isChecked

        if (EstadoTor.enMarcha()) {
            Toast.makeText(this, "Guardado. Reconectando para aplicar los cambios…", Toast.LENGTH_LONG).show()
            startService(Intent(this, ServicioTor::class.java).setAction(ServicioTor.ACCION_DETENER))
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    startForegroundService(Intent(applicationContext, ServicioTor::class.java).setAction(ServicioTor.ACCION_INICIAR))
                } catch (e: Exception) { }
            }, 2000)
        } else {
            Toast.makeText(this, "Guardado", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}

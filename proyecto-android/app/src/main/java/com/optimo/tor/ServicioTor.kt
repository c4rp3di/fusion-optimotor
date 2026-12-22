package com.optimo.tor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import org.torproject.jni.TorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Servicio en primer plano que mantiene vivo el proceso mientras Tor funciona. Tor lo ejecuta el servicio nativo de la librería
 * ([TorService]), al que este se une. Aquí solo se arranca, se vigila el progreso y se avisa a Optimo.
 *
 * Aviso a Optimo: broadcast [ACCION_EVENTO] dirigido a su paquete y protegido con [PERMISO] (solo lo recibe una app con esa firma),
 * con estado, progreso y los puertos. Optimo también puede preguntar con [ACCION_ESTADO].
 */
class ServicioTor : Service() {

    companion object {
        const val ACCION_INICIAR = "com.optimo.tor.INICIAR"
        const val ACCION_DETENER = "com.optimo.tor.DETENER"
        const val ACCION_IDENTIDAD = "com.optimo.tor.IDENTIDAD"
        const val ACCION_ESTADO = "com.optimo.tor.ESTADO"

        /** Broadcast que recibe Optimo. */
        const val ACCION_EVENTO = "com.optimo.tor.EVENTO"
        const val EXTRA_ESTADO = "estado"
        const val EXTRA_PROGRESO = "progreso"
        const val EXTRA_SOCKS = "socks"
        const val EXTRA_HTTP = "http"
        const val EXTRA_IP = "ip"
        const val EXTRA_PAIS = "pais"

        const val PERMISO = "com.optimo.tor.permission.CONTROL"
        const val PAQUETE_OPTIMO = "com.optimo.navegador"

        private const val CANAL = "tor"
        private const val ID_NOTIF = 1

        /** Avisa a Optimo (y solo a Optimo, y solo si tiene el permiso de control). Se puede llamar sin que el servicio esté en marcha. */
        fun difundirEstado(ctx: Context) {
            try {
                val i = Intent(ACCION_EVENTO)
                    .setPackage(PAQUETE_OPTIMO)
                    .putExtra(EXTRA_ESTADO, EstadoTor.estado)
                    .putExtra(EXTRA_PROGRESO, EstadoTor.progreso)
                    .putExtra(EXTRA_SOCKS, EstadoTor.socks)
                    .putExtra(EXTRA_HTTP, EstadoTor.http)
                    .putExtra(EXTRA_IP, EstadoTor.ip)
                    .putExtra(EXTRA_PAIS, EstadoTor.pais)
                ctx.sendBroadcast(i, PERMISO)
            } catch (e: Exception) { }
        }
    }

    private val hilo = Executors.newSingleThreadScheduledExecutor()
    private var sondeo: ScheduledFuture<*>? = null
    private var vigilante: ScheduledFuture<*>? = null
    @Volatile private var tor: TorService? = null
    private var ligado = false
    private var receptorPuesto = false
    @Volatile private var deseado = false

    private val conexion = object : ServiceConnection {
        override fun onServiceConnected(n: ComponentName, b: IBinder) {
            tor = (b as TorService.LocalBinder).service
        }

        override fun onServiceDisconnected(n: ComponentName) {
            tor = null
        }
    }

    @Volatile private var errorTor: String? = null

    /**
     * Estados que difunde TorService (solo a esta app): STARTING al crearse; ON cuando se ha establecido el primer circuito (ya se puede
     * navegar); STOPPING y OFF al pararse, por una orden nuestra o por un fallo (en ese caso antes llega ACTION_ERROR con el motivo).
     */
    private val receptor = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == TorService.ACTION_ERROR) {
                errorTor = i.getStringExtra(Intent.EXTRA_TEXT)
                return
            }
            when (i.getStringExtra(TorService.EXTRA_STATUS)) {
                TorService.STATUS_STARTING -> if (deseado && EstadoTor.estado != EstadoTor.CONECTADO) poner(EstadoTor.INICIANDO)
                TorService.STATUS_ON -> if (deseado) {
                    EstadoTor.progreso = 100
                    confirmarConexion()
                }
                TorService.STATUS_STOPPING, TorService.STATUS_OFF -> if (deseado) {
                    // Tor se ha parado sin que lo pidiéramos: es un fallo.
                    deseado = false
                    sondeo?.cancel(false)
                    vigilante?.cancel(false)
                    liberar()
                    poner(EstadoTor.ERROR, errorTor ?: "Tor se ha detenido")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACCION_INICIAR -> iniciar()
            ACCION_DETENER -> detener()
            ACCION_IDENTIDAD -> identidad()
            ACCION_ESTADO -> difundir()
            else -> if (!deseado) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        sondeo?.cancel(false)
        vigilante?.cancel(false)
        hilo.shutdownNow()
        liberar()
        super.onDestroy()
    }

    private fun iniciar() {
        crearCanal()
        primerPlano()
        if (deseado) {
            difundir()
            return
        }
        deseado = true
        errorTor = null
        EstadoTor.progreso = 0
        EstadoTor.socks = 0
        EstadoTor.http = 0
        EstadoTor.ip = ""
        EstadoTor.pais = ""
        EstadoTor.aviso = ""
        poner(EstadoTor.INICIANDO)
        try {
            ConfigTor.escribir(this)
        } catch (e: Exception) {
            deseado = false
            poner(EstadoTor.ERROR, "No se pudo preparar la configuración de Tor")
            return
        }
        try {
            if (!receptorPuesto) {
                val f = IntentFilter(TorService.ACTION_STATUS)
                f.addAction(TorService.ACTION_ERROR)
                if (Build.VERSION.SDK_INT >= 33) registerReceiver(receptor, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(receptor, f)
                receptorPuesto = true
            }
            ligado = bindService(Intent(this, TorService::class.java), conexion, Context.BIND_AUTO_CREATE)
        } catch (e: Exception) {
            ligado = false
        }
        if (!ligado) {
            deseado = false
            poner(EstadoTor.ERROR, "No se pudo iniciar Tor")
            return
        }
        sondeo?.cancel(false)
        sondeo = hilo.scheduleWithFixedDelay({ sondear() }, 1, 1, TimeUnit.SECONDS)
    }

    /** Cada segundo, mientras arranca: progreso de Tor (GETINFO status/bootstrap-phase). TorService.getInfo da null si aún no hay control. */
    private fun sondear() {
        val t = tor ?: return
        try {
            val texto = t.getInfo("status/bootstrap-phase") ?: return
            val p = Regex("PROGRESS=(\\d+)").find(texto)?.groupValues?.get(1)?.toIntOrNull() ?: return
            if (p != EstadoTor.progreso && EstadoTor.estado == EstadoTor.INICIANDO) {
                EstadoTor.progreso = p
                actualizarNotificacion()
            }
            if (p >= 100) confirmarConexion()
        } catch (e: Exception) {
            // Aún no está listo: se reintenta en el siguiente ciclo.
        }
    }

    /** Tor ya tiene circuito: lee los puertos reales (los fija TorService al abrir el control; -1 o 0 = aún no / desactivado). */
    private fun confirmarConexion() {
        val t = tor ?: return
        val socks = t.socksPort
        val http = t.httpTunnelPort
        if (socks <= 0 && http <= 0) return
        EstadoTor.socks = maxOf(socks, 0)
        EstadoTor.http = maxOf(http, 0)
        sondeo?.cancel(false)
        if (EstadoTor.estado != EstadoTor.CONECTADO) {
            EstadoTor.desde = System.currentTimeMillis()
            poner(EstadoTor.CONECTADO)
            vigilante?.cancel(false)
            vigilante = hilo.scheduleWithFixedDelay({ vigilar() }, 2, 2, TimeUnit.SECONDS)
            hilo.execute { consultarSalida() }
        }
    }

    /** Cada 2 s con Tor conectado y la pantalla visible: tráfico y circuitos. Con la pantalla oculta no se hace nada. */
    private fun vigilar() {
        val t = tor ?: return
        if (EstadoTor.estado != EstadoTor.CONECTADO || !EstadoTor.pantallaVisible) return
        EstadoTor.bytesLeidos = t.getInfo("traffic/read")?.trim()?.toLongOrNull() ?: EstadoTor.bytesLeidos
        EstadoTor.bytesEscritos = t.getInfo("traffic/written")?.trim()?.toLongOrNull() ?: EstadoTor.bytesEscritos
        val c = t.getInfo("circuit-status")
        if (c != null) EstadoTor.circuitos = c.lines().count { it.contains(" BUILT") }
    }

    /** Averigua la IP y el país por los que sale Tor (pidiéndolo a través de Tor). Bloquea: ejecutar en el hilo de fondo. */
    private fun consultarSalida() {
        val socks = EstadoTor.socks
        if (socks <= 0 || EstadoTor.estado != EstadoTor.CONECTADO) return
        EstadoTor.consultando = true
        try {
            val ip = Salida.ip(socks)
            if (ip != null) {
                EstadoTor.ip = ip
                val cc = tor?.getInfo("ip-to-country/" + ip)?.trim() ?: ""
                EstadoTor.pais = ConfigTor.nombrePais(cc)
            } else {
                EstadoTor.aviso = "No se pudo averiguar la IP de salida"
            }
        } catch (e: Exception) {
            EstadoTor.aviso = "No se pudo averiguar la IP de salida"
        } finally {
            EstadoTor.consultando = false
        }
        actualizarNotificacion()
        difundir()
    }

    private fun identidad() {
        val t = tor ?: return
        if (EstadoTor.estado != EstadoTor.CONECTADO) return
        val ahora = System.currentTimeMillis()
        if (ahora - EstadoTor.ultimaIdentidad < 10000L) {
            EstadoTor.aviso = "Espera unos segundos entre cambios de identidad"
            actualizarNotificacion()
            return
        }
        EstadoTor.ultimaIdentidad = ahora
        hilo.execute {
            try {
                EstadoTor.ipAntes = EstadoTor.ip
                EstadoTor.paisAntes = EstadoTor.pais
                t.torControlConnection?.signal("NEWNYM")
                EstadoTor.aviso = "Identidad nueva pedida. Comprobando la nueva salida…"
                actualizarNotificacion()
                Thread.sleep(2500)
                consultarSalida()
                EstadoTor.aviso = if (EstadoTor.ip.isNotEmpty() && EstadoTor.ip != EstadoTor.ipAntes) "Salida cambiada"
                else "La salida sigue igual (Tor a veces reutiliza el mismo nodo): prueba otra vez"
            } catch (e: Exception) {
                EstadoTor.aviso = "No se pudo cambiar de identidad"
            }
            actualizarNotificacion()
            difundir()
        }
    }

    private fun detener() {
        deseado = false
        sondeo?.cancel(false)
        vigilante?.cancel(false)
        poner(EstadoTor.DETENIENDO)
        liberar()
        poner(EstadoTor.APAGADO)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun liberar() {
        try {
            if (ligado) unbindService(conexion)
        } catch (e: Exception) { }
        ligado = false
        try {
            stopService(Intent(this, TorService::class.java))
        } catch (e: Exception) { }
        try {
            if (receptorPuesto) unregisterReceiver(receptor)
        } catch (e: Exception) { }
        receptorPuesto = false
        tor = null
    }

    private fun poner(estado: String, mensaje: String = "") {
        EstadoTor.estado = estado
        EstadoTor.mensaje = mensaje
        actualizarNotificacion()
        difundir()
    }

    private fun difundir() {
        difundirEstado(this)
    }

    private fun crearCanal() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, "Tor", NotificationManager.IMPORTANCE_LOW))
    }

    private fun primerPlano() {
        val n = notificacion()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID_NOTIF, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID_NOTIF, n)
    }

    private fun actualizarNotificacion() {
        try {
            getSystemService(NotificationManager::class.java).notify(ID_NOTIF, notificacion())
        } catch (e: Exception) { }
    }

    private fun notificacion(): Notification {
        val salida = if (Ajustes(this).notifSalida) EstadoTor.salidaTexto() else ""
        val texto = when (EstadoTor.estado) {
            EstadoTor.CONECTADO -> "Conectado · SOCKS 127.0.0.1:" + EstadoTor.socks + (if (salida.isNotEmpty()) "\nSalida: $salida" else "")
            EstadoTor.INICIANDO -> "Conectando… " + EstadoTor.progreso + " %"
            EstadoTor.DETENIENDO -> "Deteniendo…"
            EstadoTor.ERROR -> EstadoTor.mensaje.ifEmpty { "Error" }
            else -> "Apagado"
        }
        val abrir = PendingIntent.getActivity(this, 0, Intent(this, PrincipalActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val parar = PendingIntent.getService(
            this, 1, Intent(this, ServicioTor::class.java).setAction(ACCION_DETENER), PendingIntent.FLAG_IMMUTABLE
        )
        val nueva = PendingIntent.getService(
            this, 2, Intent(this, ServicioTor::class.java).setAction(ACCION_IDENTIDAD), PendingIntent.FLAG_IMMUTABLE
        )
        val b = Notification.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("OptimoTor")
            .setContentText(texto.lines().first())
            .setStyle(Notification.BigTextStyle().bigText(texto))
            .setContentIntent(abrir)
            .setOngoing(true)
        if (EstadoTor.estado == EstadoTor.CONECTADO) b.addAction(Notification.Action.Builder(null, "Nueva identidad", nueva).build())
        b.addAction(Notification.Action.Builder(null, "Detener", parar).build())
        return b.build()
    }
}

package ec.jat.carga

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/**
 * Servicio que mide la carga aunque la app esté cerrada.
 * Muestra en la notificación cuánto falta y avisa con sonido al llegar al % elegido.
 */
class Vigilante : Service() {

    companion object {
        private const val ID_ESTADO = 1
        private const val ID_AVISO = 2
        private const val CANAL_ESTADO = "estado"
        private const val CANAL_AVISO = "aviso"

        fun iniciar(c: Context) {
            try {
                val i = Intent(c, Vigilante::class.java)
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (ex: Exception) { }
        }
    }

    private val manejador = Handler(Looper.getMainLooper())
    private var registrado = false

    private val receptor = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_BATTERY_CHANGED) procesar(Bateria.desdeIntent(c, i))
            else procesar(Bateria.leer(c))
        }
    }

    private val tic = object : Runnable {
        override fun run() {
            procesar(Bateria.leer(this@Vigilante))
            manejador.postDelayed(this, 20_000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        crearCanales()
        val l = Bateria.leer(this)
        val n = notificacion(l)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID_ESTADO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID_ESTADO, n)
        }
        val f = IntentFilter()
        f.addAction(Intent.ACTION_BATTERY_CHANGED)
        f.addAction(Intent.ACTION_POWER_CONNECTED)
        f.addAction(Intent.ACTION_POWER_DISCONNECTED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receptor, f, Context.RECEIVER_EXPORTED)
        else registerReceiver(receptor, f)
        registrado = true
        manejador.postDelayed(tic, 20_000)
        procesar(l)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        procesar(Bateria.leer(this))
        return START_STICKY
    }

    override fun onDestroy() {
        manejador.removeCallbacks(tic)
        if (registrado) try { unregisterReceiver(receptor) } catch (ex: Exception) { }
        registrado = false
        if (Sesion.activa) Sesion.aplicar(this)
        super.onDestroy()
    }

    private fun procesar(l: Lectura) {
        Sesion.actualizar(this, l)
        val avisar = Sesion.tomarAviso(this, l)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try { nm.notify(ID_ESTADO, notificacion(l)) } catch (ex: Exception) { }
        if (avisar) avisoLlegada(l)
        if (!l.cargando && !Datos.vigilar(this)) stopSelf()
    }

    private fun abrirApp(): PendingIntent {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun notificacion(l: Lectura): Notification {
        val titulo: String
        val texto: String
        if (!l.cargando) {
            titulo = "Sin cargador · ${l.nivel} %"
            texto = "Al conectar el cargador le digo cuánto falta"
        } else if (l.llena) {
            titulo = "🔋 Batería llena (${l.nivel} %)"
            texto = "Ya puede desconectar el cargador"
        } else {
            val r = Estimador.enVivo(this, l)
            val k = Datos.cargador(this, Sesion.cargadorId)
            titulo = if (r.ms100 != null) "Lleno en ${Estimador.texto(r.ms100)} (a las ${Estimador.hora(r.ms100)})"
                     else "Cargando · ${l.nivel} % · midiendo…"
            val w = if (l.watts > 0.1) " · ${"%.1f".format(l.watts)} W" else ""
            texto = "${l.nivel} % · ${k?.nombre ?: Bateria.nombreTipo(l.enchufe)}$w"
        }
        return Notification.Builder(this, CANAL_ESTADO)
            .setSmallIcon(R.drawable.ic_noti)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(abrirApp())
            .build()
    }

    private fun avisoLlegada(l: Lectura) {
        val n = Notification.Builder(this, CANAL_AVISO)
            .setSmallIcon(R.drawable.ic_noti)
            .setContentTitle("🔋 La batería llegó al ${l.nivel} %")
            .setContentText("Ya puede desconectar el cargador")
            .setAutoCancel(true)
            .setContentIntent(abrirApp())
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try { nm.notify(ID_AVISO, n) } catch (ex: Exception) { }
    }

    private fun crearCanales() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val e = NotificationChannel(CANAL_ESTADO, "Tiempo de carga", NotificationManager.IMPORTANCE_LOW)
        e.description = "Muestra cuánto falta para que se llene la batería"
        e.setShowBadge(false)
        nm.createNotificationChannel(e)
        val a = NotificationChannel(CANAL_AVISO, "Aviso de batería cargada", NotificationManager.IMPORTANCE_HIGH)
        a.description = "Suena cuando la batería llega al % elegido"
        nm.createNotificationChannel(a)
    }
}

/** Al prender el teléfono, vuelve a vigilar la carga (si está activado). */
class Arranque : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == "android.intent.action.QUICKBOOT_POWERON") {
            if (Datos.vigilar(c)) Vigilante.iniciar(c)
        }
    }
}

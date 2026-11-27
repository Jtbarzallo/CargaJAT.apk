package ec.jat.carga

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlin.math.abs

/** Una lectura del estado de la batería en este momento. */
class Lectura(
    val nivel: Int,          // 0..100 %
    val enchufe: Int,        // 0 = sin cargador, 1 = pared, 2 = USB, 4 = inalámbrico, 8 = base
    val estado: Int,         // BatteryManager.BATTERY_STATUS_*
    val mA: Int,             // corriente que entra (positiva si está cargando), 0 si no se sabe
    val voltios: Double,
    val tempC: Double,
    val capacidad: Int,      // mAh estimados de la batería
    val sistemaMs: Long      // lo que Android calcula que falta (-1 si no sabe)
) {
    val cargando: Boolean get() = enchufe != 0
    val llena: Boolean get() = nivel >= 100 || estado == BatteryManager.BATTERY_STATUS_FULL
    val watts: Double get() = if (mA > 0 && voltios > 0) mA / 1000.0 * voltios else 0.0
}

object Bateria {

    const val CAPACIDAD_DEFECTO = 5000   // Redmi Note 11: 5000 mAh

    fun leer(c: Context): Lectura {
        val i: Intent? = try {
            c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (ex: Exception) { null }
        return desdeIntent(c, i)
    }

    fun desdeIntent(c: Context, i: Intent?): Lectura {
        val bm = c.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

        var nivel = -1
        var enchufe = 0
        var estado = BatteryManager.BATTERY_STATUS_UNKNOWN
        var voltios = 0.0
        var temp = 0.0
        if (i != null) {
            val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val esc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (lvl >= 0 && esc > 0) nivel = (lvl * 100 / esc)
            enchufe = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            estado = i.getIntExtra(BatteryManager.EXTRA_STATUS, estado)
            var mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0).toDouble()
            if (mv in 1.0..100.0) mv *= 1000.0          // algunos teléfonos dan voltios en vez de milivoltios
            voltios = mv / 1000.0
            temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0
        }
        if (nivel < 0) nivel = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)

        // Corriente: casi todos dan microamperios; algunos dan miliamperios. El signo cambia según la marca.
        var mA = 0
        try {
            val cur = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (cur != Int.MIN_VALUE && cur != 0) {
                val a = abs(cur.toLong())
                mA = (if (a > 10000) a / 1000 else a).toInt()
            }
        } catch (ex: Exception) { }
        if (enchufe == 0) mA = 0

        // Capacidad: contador de carga (µAh) ÷ nivel. Si no tiene sentido, 5000 mAh.
        var cap = Datos.capacidadManual(c)
        if (cap <= 0) {
            cap = CAPACIDAD_DEFECTO
            try {
                val cc = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                if (cc > 0 && nivel >= 10) {
                    val mah = (cc / 1000.0) / (nivel / 100.0)
                    if (mah in 1500.0..12000.0) cap = mah.toInt()
                }
            } catch (ex: Exception) { }
        }

        var sistema = -1L
        if (Build.VERSION.SDK_INT >= 28) {
            try { sistema = bm.computeChargeTimeRemaining() } catch (ex: Exception) { }
        }

        return Lectura(nivel, enchufe, estado, mA, voltios, temp, cap, sistema)
    }

    fun nombreTipo(tipo: Int): String = when (tipo) {
        BatteryManager.BATTERY_PLUGGED_AC -> "Cargador de pared"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB (computadora, carro o power bank)"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Cargador inalámbrico"
        8 -> "Base de carga"
        else -> "Cargador"
    }

    fun icono(tipo: Int): String = when (tipo) {
        BatteryManager.BATTERY_PLUGGED_AC -> "🔌"
        BatteryManager.BATTERY_PLUGGED_USB -> "💻"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "📶"
        else -> "⚡"
    }

    fun velocidad(w: Double): String = when {
        w <= 0.1 -> "midiendo…"
        w < 5 -> "Lenta"
        w < 12 -> "Normal"
        w < 25 -> "Rápida"
        else -> "Súper rápida"
    }
}

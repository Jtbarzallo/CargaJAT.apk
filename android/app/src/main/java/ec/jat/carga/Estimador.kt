package ec.jat.carga

import android.content.Context

/** Calcula cuánto falta para llenar la batería. */
object Estimador {

    /**
     * Cuánto más lento sube cada tramo comparado con la parte rápida.
     * Los teléfonos cargan rápido hasta ~70-80 % y luego van más despacio para cuidar la batería.
     */
    private val FACTOR = doubleArrayOf(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.15, 1.5, 2.4)

    private fun tramo(p: Int) = (p / 10).coerceIn(0, 9)

    class Resultado(
        val ms100: Long?, val ms90: Long?, val ms80: Long?,
        val fuente: String
    )

    /** "Velocidad base" (ms por 1 % en la parte rápida) según lo aprendido de un cargador. */
    private fun baseDe(k: Cargador): Double? {
        if (k.muestras() < 3) return null
        var suma = 0.0; var peso = 0
        for (b in 0 until 10) if (k.n[b] > 0) { suma += k.ms[b] / FACTOR[b] * k.n[b]; peso += k.n[b] }
        return if (peso > 0) suma / peso else null
    }

    private fun porPctDe(k: Cargador, base: Double): (Int) -> Double = { p ->
        val b = tramo(p)
        if (k.n[b] >= 2) k.ms[b] else base * FACTOR[b]
    }

    /** Velocidad base de lo que va de esta carga (últimos 4 % que subió). */
    private fun baseSesion(): Double? {
        val ult = Sesion.pasos.takeLast(4)
        if (ult.isEmpty()) return null
        val v = ult.map { it.ms / FACTOR[tramo(it.desde)] }.sorted()
        return v[v.size / 2]
    }

    private fun baseCorriente(l: Lectura): Double? {
        if (l.mA < 50) return null
        val msPorPct = l.capacidad * 0.01 / (l.mA * 0.9) * 3_600_000.0
        return msPorPct / FACTOR[tramo(l.nivel)]
    }

    private fun suma(desde: Int, hasta: Int, f: (Int) -> Double): Double {
        var t = 0.0
        for (p in desde until hasta) t += f(p)
        return t
    }

    /** Lo que falta en la carga que está ocurriendo ahora. */
    fun enVivo(c: Context, l: Lectura): Resultado {
        if (!l.cargando) return Resultado(null, null, null, "")
        if (l.llena) return Resultado(0L, 0L, 0L, "La batería ya está llena")

        val k = Datos.cargador(c, Sesion.cargadorId)
        val bp = k?.let { baseDe(it) }
        val bs = baseSesion()

        val f: (Int) -> Double
        val fuente: String
        if (k != null && bp != null) {
            val ajuste = if (bs != null) (bs / bp).coerceIn(0.5, 2.0) else 1.0
            val g = porPctDe(k, bp)
            f = { p -> g(p) * ajuste }
            fuente = if (bs != null) "Según lo aprendido de este cargador y cómo va subiendo ahora"
                     else "Según lo aprendido de este cargador en cargas anteriores"
        } else if (bs != null) {
            f = { p -> bs * FACTOR[tramo(p)] }
            fuente = "Según cómo va subiendo ahora (" + Sesion.pasos.size + " % medidos). Se afina en cada carga."
        } else {
            val bc = baseCorriente(l)
            if (bc != null) {
                f = { p -> bc * FACTOR[tramo(p)] }
                fuente = "Aproximado por la corriente que entra. Se afina cuando suba 1 %."
            } else if (l.sistemaMs > 0) {
                return Resultado(l.sistemaMs, null, null, "Cálculo de Android (aproximado)")
            } else {
                return Resultado(null, null, null, "Midiendo… espere a que suba 1 o 2 %")
            }
        }

        // Lo que falta del % actual (si ya vimos cuándo empezó).
        val primero = f(l.nivel)
        val restoPrimero = if (Sesion.tUltimoCambio > 0) {
            val pasado = System.currentTimeMillis() - Sesion.tUltimoCambio
            (primero - pasado).coerceAtLeast(primero * 0.1)
        } else primero

        fun hasta(obj: Int): Long? =
            if (l.nivel >= obj) null else (restoPrimero + suma(l.nivel + 1, obj, f)).toLong()

        return Resultado(hasta(100), hasta(90), hasta(80), fuente)
    }

    /** Cuánto tardaría un cargador guardado en llenar desde cierto % (para comparar cargadores). */
    fun paraCargador(k: Cargador, desde: Int, capacidad: Int): Long? {
        if (desde >= 100) return 0L
        val bp = baseDe(k)
        if (bp != null) return suma(desde, 100, porPctDe(k, bp)).toLong()
        if (k.watts > 0.1) {
            val mA = k.watts / 3.9 * 1000.0
            val base = capacidad * 0.01 / (mA * 0.9) * 3_600_000.0
            return suma(desde, 100) { p -> base * FACTOR[tramo(p)] }.toLong()
        }
        return null
    }

    // ---------------- textos ----------------

    fun texto(ms: Long): String {
        if (ms <= 0) return "listo"
        val min = (ms + 59_999) / 60_000
        if (min < 1) return "menos de 1 min"
        val h = min / 60; val m = min % 60
        return if (h > 0) (if (m > 0) "$h h ${"%02d".format(m)} min" else "$h h") else "$m min"
    }

    fun hora(ms: Long): String {
        val f = java.text.SimpleDateFormat("h:mm a", java.util.Locale("es", "EC"))
        return f.format(java.util.Date(System.currentTimeMillis() + ms))
    }
}

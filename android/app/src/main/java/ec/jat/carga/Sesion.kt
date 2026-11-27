package ec.jat.carga

import android.content.Context

/** La carga que está ocurriendo ahora (desde que se conectó el cargador hasta que se desconecta). */
object Sesion {

    class Paso(val desde: Int, val ms: Long)

    var activa = false
    var tipo = 0
    var inicio = 0L
    var nivelInicio = 0
    var ultimoNivel = -1
    var tUltimoCambio = 0L      // momento en que subió el último % (0 = aún no se vio subir)
    val pasos = ArrayList<Paso>()
    private var aplicados = 0
    var cargadorId: String? = null
    private var sumaW = 0.0
    private var nW = 0
    private var wattsAplicado = false
    private var avisado = false
    private var aprendidoLleno = false
    var ultima: Lectura? = null

    /** Procesa una lectura nueva. */
    @Synchronized
    fun actualizar(c: Context, l: Lectura) {
        ultima = l
        val ahora = System.currentTimeMillis()

        if (l.cargando && !activa) empezar(c, l, ahora)
        else if (l.cargando && activa && l.enchufe != tipo) { terminar(c); empezar(c, l, ahora) }
        else if (!l.cargando && activa) { terminar(c); return }
        if (!activa) return

        // ¿Subió un %?
        if (l.nivel > ultimoNivel) {
            if (tUltimoCambio > 0 && l.nivel == ultimoNivel + 1) {
                val d = ahora - tUltimoCambio
                if (d in 15_000L..3_600_000L) pasos.add(Paso(ultimoNivel, d))
            }
            tUltimoCambio = ahora
            ultimoNivel = l.nivel
        } else if (l.nivel < ultimoNivel) {
            // Bajó aunque está conectado (cargador muy débil o celular muy usado): empezar a medir de nuevo.
            ultimoNivel = l.nivel
            tUltimoCambio = 0
        }

        // Potencia típica: solo en la parte rápida (antes del 80 %), donde se nota el cargador.
        if (l.watts > 0.1 && l.nivel < 80) { sumaW += l.watts; nW++ }

        if (l.llena && !aprendidoLleno) { aprendidoLleno = true; aplicar(c) }
    }

    /** Solo lo usa el servicio: true una sola vez cuando la carga llega al % elegido. */
    @Synchronized
    fun tomarAviso(c: Context, l: Lectura): Boolean {
        if (!activa || !l.cargando || avisado) return false
        val obj = Datos.avisarEn(c)
        if (obj > 0 && l.nivel >= obj) { avisado = true; return true }
        return false
    }

    private fun empezar(c: Context, l: Lectura, ahora: Long) {
        activa = true
        tipo = l.enchufe
        inicio = ahora
        nivelInicio = l.nivel
        ultimoNivel = l.nivel
        tUltimoCambio = 0
        pasos.clear(); aplicados = 0
        sumaW = 0.0; nW = 0; wattsAplicado = false
        aprendidoLleno = false
        val obj = Datos.avisarEn(c)
        avisado = obj > 0 && l.nivel >= obj
        val k = Datos.ultimoDeTipo(c, tipo)
            ?: Datos.crearCargador(c, Datos.nombreLibre(c, Bateria.nombreTipo(tipo)), tipo)
        cargadorId = k.id
    }

    private fun terminar(c: Context) {
        aplicar(c)
        val k = Datos.cargador(c, cargadorId)
        if (k != null && ultimoNivel > nivelInicio) {
            k.sesiones++
            val min = (System.currentTimeMillis() - inicio) / 60000
            Datos.agregarHistorial(c, k.nombre, nivelInicio, ultimoNivel, min)
        }
        activa = false
        Datos.guardar(c)
    }

    /** Pasa lo medido en esta carga al cargador (para que la próxima vez calcule mejor). */
    @Synchronized
    fun aplicar(c: Context) {
        val k = Datos.cargador(c, cargadorId) ?: return
        for (i in aplicados until pasos.size) k.aprenderPaso(pasos[i].desde, pasos[i].ms)
        aplicados = pasos.size
        if (!wattsAplicado && nW >= 5) { k.aprenderWatts(sumaW / nW); wattsAplicado = true }
        k.ultimoUso = System.currentTimeMillis()
        Datos.guardar(c)
    }

    fun wattsPromedio(): Double = if (nW > 0) sumaW / nW else 0.0

    /** Jorge dijo que es otro cargador: lo medido desde ahora (y lo no guardado) va al cargador elegido. */
    @Synchronized
    fun cambiarCargador(c: Context, id: String) {
        cargadorId = id
        Datos.setUltimoDeTipo(c, tipo, id)
    }
}

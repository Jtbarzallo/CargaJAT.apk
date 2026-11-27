package ec.jat.carga

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.min

/** Un cargador que Jorge usa, con lo que la app aprendió de su velocidad. */
class Cargador(val id: String, var nombre: String, var tipo: Int) {
    var watts = 0.0          // potencia típica que entra a la batería
    var nWatts = 0
    val ms = DoubleArray(10) // tiempo promedio (ms) que tarda en subir 1 %, por tramo: 0-9 %, 10-19 %, … 90-99 %
    val n = IntArray(10)     // cuántas mediciones hay en cada tramo
    var sesiones = 0
    var ultimoUso = 0L

    fun muestras(): Int = n.sum()

    fun aprenderPaso(nivelDesde: Int, d: Long) {
        val b = (nivelDesde / 10).coerceIn(0, 9)
        val k = min(n[b] + 1, 20)
        ms[b] += (d - ms[b]) / k
        n[b]++
    }

    fun aprenderWatts(w: Double) {
        if (w <= 0.1) return
        val k = min(nWatts + 1, 10)
        watts += (w - watts) / k
        nWatts++
    }

    fun json(): JSONObject {
        val o = JSONObject()
        o.put("id", id).put("nombre", nombre).put("tipo", tipo)
        o.put("watts", watts).put("nWatts", nWatts).put("sesiones", sesiones).put("ultimoUso", ultimoUso)
        val a = JSONArray(); val b = JSONArray()
        for (i in 0 until 10) { a.put(ms[i]); b.put(n[i]) }
        o.put("ms", a).put("n", b)
        return o
    }

    companion object {
        fun de(o: JSONObject): Cargador {
            val c = Cargador(o.getString("id"), o.optString("nombre", "Cargador"), o.optInt("tipo", 1))
            c.watts = o.optDouble("watts", 0.0)
            c.nWatts = o.optInt("nWatts", 0)
            c.sesiones = o.optInt("sesiones", 0)
            c.ultimoUso = o.optLong("ultimoUso", 0)
            val a = o.optJSONArray("ms"); val b = o.optJSONArray("n")
            for (i in 0 until 10) {
                c.ms[i] = a?.optDouble(i, 0.0) ?: 0.0
                c.n[i] = b?.optInt(i, 0) ?: 0
            }
            return c
        }
    }
}

/**
 * Datos de la app. Regla JAT: todo tiene respaldo.
 * Cada cambio se copia a Descargas/CargaJAT/respaldo_carga_jat.json,
 * que sobrevive si se desinstala la app o se borran sus datos.
 */
object Datos {

    private var cargados = false
    val cargadores = ArrayList<Cargador>()
    private var historial = JSONArray()
    private var ajustes = JSONObject()

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("carga_jat", Context.MODE_PRIVATE)

    fun carpetaRespaldo(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CargaJAT")

    private val NOMBRES = listOf("respaldo_carga_jat.json") + (2..6).map { "respaldo_carga_jat_$it.json" }

    @Synchronized
    fun asegurar(c: Context) {
        if (cargados) return
        cargados = true
        val guardado = prefs(c).getString("datos", null)
        val j = try { if (guardado != null) JSONObject(guardado) else null } catch (ex: Exception) { null }
        if (j != null && j.has("cargadores")) {
            cargarDe(j)
        } else {
            // Primera vez (o se borraron los datos): intenta recuperar el respaldo solo.
            val r = leerRespaldoAuto()
            if (r != null) { cargarDe(r); guardarPrefs(c) }
        }
    }

    private fun cargarDe(j: JSONObject) {
        cargadores.clear()
        val a = j.optJSONArray("cargadores") ?: JSONArray()
        for (i in 0 until a.length()) {
            try { cargadores.add(Cargador.de(a.getJSONObject(i))) } catch (ex: Exception) { }
        }
        historial = j.optJSONArray("historial") ?: JSONArray()
        ajustes = j.optJSONObject("ajustes") ?: JSONObject()
    }

    private fun aJson(): JSONObject {
        val a = JSONArray()
        for (c in cargadores) a.put(c.json())
        return JSONObject()
            .put("app", "Carga JAT")
            .put("guardado", System.currentTimeMillis())
            .put("cargadores", a)
            .put("historial", historial)
            .put("ajustes", ajustes)
    }

    private fun guardarPrefs(c: Context) {
        prefs(c).edit().putString("datos", aJson().toString()).apply()
    }

    @Synchronized
    fun guardar(c: Context) {
        asegurar(c)
        val j = aJson()
        prefs(c).edit().putString("datos", j.toString()).apply()
        escribirRespaldo(j)
    }

    /** Escribe el respaldo. Si el archivo principal quedó de una instalación anterior y no se puede tocar, usa otro nombre. */
    private fun escribirRespaldo(j: JSONObject) {
        val texto = j.toString(1)
        try { carpetaRespaldo().mkdirs() } catch (ex: Exception) { }
        for (nombre in NOMBRES) {
            try {
                File(carpetaRespaldo(), nombre).writeText(texto)
                return
            } catch (ex: Exception) { }
        }
    }

    private fun leerRespaldoAuto(): JSONObject? {
        var mejor: JSONObject? = null
        for (nombre in NOMBRES) {
            try {
                val f = File(carpetaRespaldo(), nombre)
                if (!f.exists()) continue
                val j = JSONObject(f.readText())
                if (!j.has("cargadores")) continue
                if (mejor == null || j.optLong("guardado") > mejor.optLong("guardado")) mejor = j
            } catch (ex: Exception) { }
        }
        return mejor
    }

    /** Recuperar respaldo elegido a mano (botón "Recuperar respaldo"). */
    @Synchronized
    fun restaurarDesdeTexto(c: Context, texto: String): Boolean {
        val j = try { JSONObject(texto) } catch (ex: Exception) { return false }
        if (!j.has("cargadores")) return false
        cargados = true
        cargarDe(j)
        guardar(c)
        return true
    }

    // ---------------- cargadores ----------------

    fun cargador(c: Context, id: String?): Cargador? {
        asegurar(c)
        if (id == null) return null
        return cargadores.firstOrNull { it.id == id }
    }

    fun crearCargador(c: Context, nombre: String, tipo: Int): Cargador {
        asegurar(c)
        val k = Cargador("c" + System.currentTimeMillis(), nombre, tipo)
        cargadores.add(k)
        guardar(c)
        return k
    }

    fun borrarCargador(c: Context, id: String) {
        asegurar(c)
        cargadores.removeAll { it.id == id }
        guardar(c)
    }

    fun nombreLibre(c: Context, base: String): String {
        asegurar(c)
        if (cargadores.none { it.nombre.equals(base, true) }) return base
        var i = 2
        while (cargadores.any { it.nombre.equals("$base $i", true) }) i++
        return "$base $i"
    }

    fun ultimoDeTipo(c: Context, tipo: Int): Cargador? {
        asegurar(c)
        val id = ajustes.optString("ultimo_$tipo", "")
        return cargadores.firstOrNull { it.id == id }
            ?: cargadores.filter { it.tipo == tipo }.maxByOrNull { it.ultimoUso }
    }

    fun setUltimoDeTipo(c: Context, tipo: Int, id: String) {
        asegurar(c)
        ajustes.put("ultimo_$tipo", id)
        guardar(c)
    }

    // ---------------- historial ----------------

    fun agregarHistorial(c: Context, nombre: String, desde: Int, hasta: Int, minutos: Long) {
        asegurar(c)
        historial.put(JSONObject()
            .put("fecha", System.currentTimeMillis())
            .put("cargador", nombre).put("desde", desde).put("hasta", hasta).put("minutos", minutos))
        while (historial.length() > 40) historial.remove(0)
        guardar(c)
    }

    fun historial(c: Context): JSONArray { asegurar(c); return historial }

    // ---------------- ajustes ----------------

    /** % al que avisa con sonido (0 = no avisar). */
    fun avisarEn(c: Context): Int { asegurar(c); return ajustes.optInt("avisar", 100) }
    fun setAvisarEn(c: Context, v: Int) { asegurar(c); ajustes.put("avisar", v); guardar(c) }

    fun vigilar(c: Context): Boolean { asegurar(c); return ajustes.optBoolean("vigilar", true) }
    fun setVigilar(c: Context, v: Boolean) { asegurar(c); ajustes.put("vigilar", v); guardar(c) }

    fun capacidadManual(c: Context): Int { asegurar(c); return ajustes.optInt("capacidad", 0) }
    fun setCapacidadManual(c: Context, v: Int) { asegurar(c); ajustes.put("capacidad", v); guardar(c) }
}

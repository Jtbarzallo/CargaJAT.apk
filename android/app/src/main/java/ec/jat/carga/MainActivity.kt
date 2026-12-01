package ec.jat.carga

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val FONDO = 0xFF0F1524.toInt()
        private const val TARJETA = 0xFF1C2540.toInt()
        private const val TARJETA_SEL = 0xFF3B4D86.toInt()
        private const val ACENTO = 0xFFFFC857.toInt()
        private const val VERDE = 0xFF7BE495.toInt()
        private const val TEXTO = 0xFFFFFFFF.toInt()
        private const val TENUE = 0xFFC9D2E6.toInt()
        private const val ROJO = 0xFFFF7B7B.toInt()
        private const val TEMA = android.R.style.Theme_Material_Dialog_Alert
        private const val PEDIR_RESPALDO = 20
    }

    private val manejador = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() { refrescar(); manejador.postDelayed(this, 2000) }
    }

    private lateinit var txtNivel: TextView
    private lateinit var txtEstado: TextView
    private lateinit var txtEtiquetaLleno: TextView
    private lateinit var txtLleno: TextView
    private lateinit var txtHora: TextView
    private lateinit var txtOtros: TextView
    private lateinit var txtFuente: TextView
    private lateinit var tarjetaCargador: LinearLayout
    private lateinit var txtCargador: TextView
    private lateinit var txtPotencia: TextView
    private lateinit var txtDetalle: TextView
    private lateinit var txtTituloLista: TextView
    private lateinit var contCargadores: LinearLayout
    private lateinit var contHistorial: LinearLayout
    private var firmaListas = ""

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun texto(sp: Float, color: Int = TEXTO, negrita: Boolean = false): TextView {
        val t = TextView(this)
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        t.setTextColor(color)
        if (negrita) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        return t
    }

    private fun fondo(color: Int, radio: Int = 18): GradientDrawable {
        val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(radio).toFloat(); return g
    }

    private fun tarjeta(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.background = fondo(TARJETA)
        l.setPadding(dp(18), dp(16), dp(18), dp(16))
        val p = LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12)
        l.layoutParams = p
        return l
    }

    private fun boton(t: String, accion: () -> Unit): TextView {
        val b = texto(19f, FONDO, true)
        b.text = t
        b.gravity = Gravity.CENTER
        b.background = fondo(ACENTO, 14)
        b.setPadding(dp(14), dp(12), dp(14), dp(12))
        b.setOnClickListener { accion() }
        val p = LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12)
        b.layoutParams = p
        return b
    }

    // =====================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = FONDO
        window.navigationBarColor = FONDO
        Datos.asegurar(this)
        construir()
        pedirPermisos()
        Vigilante.iniciar(this)
    }

    override fun onResume() {
        super.onResume()
        firmaListas = ""
        manejador.post(tic)
    }

    override fun onPause() {
        super.onPause()
        manejador.removeCallbacks(tic)
    }

    private fun pedirPermisos() {
        val faltan = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            faltan.add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT <= 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
            faltan.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (faltan.isNotEmpty()) requestPermissions(faltan.toTypedArray(), 1)
    }

    // =====================================================================
    // Pantalla
    // =====================================================================

    private fun construir() {
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(FONDO)
        val raiz = LinearLayout(this)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setPadding(dp(14), dp(14), dp(14), dp(30))
        scroll.addView(raiz)

        // Encabezado
        val enc = LinearLayout(this)
        enc.gravity = Gravity.CENTER_VERTICAL
        val tit = texto(26f, TEXTO, true); tit.text = "🔋 Carga JAT"
        tit.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        val aj = texto(28f, ACENTO, true); aj.text = "⚙"
        aj.setPadding(dp(14), dp(4), dp(8), dp(4))
        aj.setOnClickListener { ajustes() }
        enc.addView(tit); enc.addView(aj)
        raiz.addView(enc)

        // Tarjeta principal
        val t1 = tarjeta()
        txtNivel = texto(64f, ACENTO, true); txtNivel.gravity = Gravity.CENTER
        txtEstado = texto(20f, TEXTO, true); txtEstado.gravity = Gravity.CENTER
        txtEtiquetaLleno = texto(18f, TENUE); txtEtiquetaLleno.gravity = Gravity.CENTER
        txtEtiquetaLleno.setPadding(0, dp(14), 0, 0)
        txtLleno = texto(42f, TEXTO, true); txtLleno.gravity = Gravity.CENTER
        txtHora = texto(22f, VERDE, true); txtHora.gravity = Gravity.CENTER
        txtOtros = texto(20f, TEXTO); txtOtros.gravity = Gravity.CENTER
        txtOtros.setPadding(0, dp(10), 0, 0)
        txtFuente = texto(15f, TENUE); txtFuente.gravity = Gravity.CENTER
        txtFuente.setPadding(0, dp(10), 0, 0)
        for (v in listOf(txtNivel, txtEstado, txtEtiquetaLleno, txtLleno, txtHora, txtOtros, txtFuente)) t1.addView(v)
        raiz.addView(t1)

        // Tarjeta del cargador conectado
        tarjetaCargador = tarjeta()
        val et = texto(17f, TENUE); et.text = "Cargador conectado"
        txtCargador = texto(24f, ACENTO, true)
        txtPotencia = texto(20f, TEXTO, true)
        txtDetalle = texto(16f, TENUE)
        txtDetalle.setPadding(0, dp(6), 0, 0)
        tarjetaCargador.addView(et)
        tarjetaCargador.addView(txtCargador)
        tarjetaCargador.addView(txtPotencia)
        tarjetaCargador.addView(txtDetalle)
        tarjetaCargador.addView(boton("¿Es otro cargador? Cambiar") { elegirCargador() })
        raiz.addView(tarjetaCargador)

        // Mis cargadores
        val t3 = tarjeta()
        txtTituloLista = texto(21f, TEXTO, true)
        contCargadores = LinearLayout(this); contCargadores.orientation = LinearLayout.VERTICAL
        t3.addView(txtTituloLista)
        t3.addView(contCargadores)
        raiz.addView(t3)

        // Historial
        val t4 = tarjeta()
        val th = texto(21f, TEXTO, true); th.text = "Últimas cargas"
        contHistorial = LinearLayout(this); contHistorial.orientation = LinearLayout.VERTICAL
        t4.addView(th); t4.addView(contHistorial)
        raiz.addView(t4)

        Firma.poner(this, scroll, FONDO, TEXTO)
    }

    private fun refrescar() {
        val l = Bateria.leer(this)
        Sesion.actualizar(this, l)

        txtNivel.text = "${l.nivel} %"

        if (!l.cargando) {
            txtEstado.text = "Sin cargador"
            txtEtiquetaLleno.text = ""
            txtLleno.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            txtLleno.text = "Conecte el cargador para saber cuánto falta"
            txtHora.text = ""
            txtOtros.text = ""
            txtFuente.text = "Abajo puede ver cuánto tardaría cada uno de sus cargadores."
            tarjetaCargador.visibility = View.GONE
        } else {
            tarjetaCargador.visibility = View.VISIBLE
            val k = Datos.cargador(this, Sesion.cargadorId)
            txtEstado.text = if (l.llena) "Batería llena" else "Cargando"
            val r = Estimador.enVivo(this, l)
            txtLleno.setTextSize(TypedValue.COMPLEX_UNIT_SP, 42f)
            if (l.llena) {
                txtEtiquetaLleno.text = ""
                txtLleno.text = "¡Lista! 🔋"
                txtHora.text = "Ya puede desconectarlo"
                txtOtros.text = ""
            } else if (r.ms100 != null) {
                txtEtiquetaLleno.text = "Se llena (100 %) en:"
                txtLleno.text = Estimador.texto(r.ms100)
                txtHora.text = "a las ${Estimador.hora(r.ms100)}"
                val o = StringBuilder()
                if (r.ms90 != null) o.append("90 %: ${Estimador.texto(r.ms90)}  (${Estimador.hora(r.ms90)})")
                if (r.ms80 != null) { if (o.isNotEmpty()) o.append("\n"); o.append("80 %: ${Estimador.texto(r.ms80)}  (${Estimador.hora(r.ms80)})") }
                txtOtros.text = o.toString()
            } else {
                txtEtiquetaLleno.text = "Se llena (100 %) en:"
                txtLleno.text = "midiendo…"
                txtHora.text = ""
                txtOtros.text = ""
            }
            txtFuente.text = r.fuente

            txtCargador.text = "${Bateria.icono(l.enchufe)} ${k?.nombre ?: Bateria.nombreTipo(l.enchufe)}"
            txtPotencia.text = if (l.watts > 0.1)
                "Velocidad: ${Bateria.velocidad(l.watts)} · ${"%.1f".format(l.watts)} W"
            else "Velocidad: midiendo…"
            val d = StringBuilder()
            d.append("Tipo: ${Bateria.nombreTipo(l.enchufe)}")
            if (l.mA > 0) d.append("\nCorriente que entra: ${l.mA} mA")
            if (l.voltios > 0) d.append("\nVoltaje de la batería: ${"%.2f".format(l.voltios)} V")
            if (l.tempC > 0) d.append("\nTemperatura: ${"%.1f".format(l.tempC)} °C" + if (l.tempC >= 42) "  ⚠ caliente, carga más lento" else "")
            txtDetalle.text = d.toString()
            txtDetalle.setTextColor(if (l.tempC >= 42) ROJO else TENUE)
        }

        // Las listas solo se redibujan si algo cambió (para no parpadear)
        val firma = "${l.nivel}|${l.cargando}|${Sesion.cargadorId}|" +
            Datos.cargadores.joinToString { it.id + it.nombre + it.muestras() + it.sesiones + it.nWatts } +
            "|" + Datos.historial(this).length()
        if (firma != firmaListas) {
            firmaListas = firma
            dibujarCargadores(l)
            dibujarHistorial()
        }
    }

    private fun dibujarCargadores(l: Lectura) {
        txtTituloLista.text = if (l.nivel < 100) "Mis cargadores — cuánto tardan desde ${l.nivel} %" else "Mis cargadores"
        contCargadores.removeAllViews()
        if (Datos.cargadores.isEmpty()) {
            val v = texto(18f, TENUE)
            v.text = "Todavía no hay cargadores. Conecte uno y la app lo guarda y aprende cuánto tarda."
            v.setPadding(0, dp(8), 0, 0)
            contCargadores.addView(v)
            contCargadores.addView(boton("💾 Recuperar respaldo") { pedirRespaldo() })
            return
        }
        val lista = Datos.cargadores.sortedWith(compareBy<Cargador> { Estimador.paraCargador(it, 0, l.capacidad) ?: Long.MAX_VALUE })
        for (k in lista) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.VERTICAL
            val enUso = l.cargando && k.id == Sesion.cargadorId
            f.background = fondo(if (enUso) TARJETA_SEL else FONDO, 14)
            f.setPadding(dp(14), dp(12), dp(14), dp(12))
            val p = LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(10)
            f.layoutParams = p

            val n = texto(22f, ACENTO, true)
            n.text = "${Bateria.icono(k.tipo)} ${k.nombre}" + if (enUso) "  (conectado)" else ""
            f.addView(n)

            val desde = Estimador.paraCargador(k, l.nivel, l.capacidad)
            val cero = Estimador.paraCargador(k, 0, l.capacidad)
            val t = texto(20f, TEXTO, true)
            t.text = when {
                l.nivel >= 100 -> if (cero != null) "De 0 a 100 %: ${Estimador.texto(cero)}" else "Aún no sé cuánto tarda"
                desde != null -> "Desde ${l.nivel} %: ${Estimador.texto(desde)}"
                else -> "Aún no sé cuánto tarda (úselo una vez)"
            }
            f.addView(t)

            val info = texto(16f, TENUE)
            val partes = ArrayList<String>()
            if (cero != null && l.nivel < 100) partes.add("De 0 a 100 %: ${Estimador.texto(cero)}")
            if (k.watts > 0.1) partes.add("${Bateria.velocidad(k.watts)} · ~${"%.0f".format(k.watts)} W")
            partes.add(when (k.sesiones) { 0 -> "aprendiendo"; 1 -> "aprendido de 1 carga"; else -> "aprendido de ${k.sesiones} cargas" })
            info.text = partes.joinToString("\n")
            f.addView(info)

            f.setOnClickListener { opcionesCargador(k) }
            contCargadores.addView(f)
        }
        val ayuda = texto(15f, TENUE)
        ayuda.text = "Toque un cargador para cambiarle el nombre o borrarlo. Mientras más lo use, más exacto es el tiempo."
        ayuda.setPadding(0, dp(10), 0, 0)
        contCargadores.addView(ayuda)
    }

    private fun dibujarHistorial() {
        contHistorial.removeAllViews()
        val h = Datos.historial(this)
        if (h.length() == 0) {
            val v = texto(18f, TENUE); v.text = "Aquí aparecerán sus cargas."
            v.setPadding(0, dp(8), 0, 0)
            contHistorial.addView(v)
            return
        }
        val fmt = java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale("es", "EC"))
        var i = h.length() - 1
        var cuenta = 0
        while (i >= 0 && cuenta < 10) {
            val o = h.optJSONObject(i); i--
            if (o == null) continue
            cuenta++
            val v = texto(18f, TEXTO)
            val min = o.optLong("minutos")
            v.text = "${fmt.format(java.util.Date(o.optLong("fecha")))}\n" +
                "${o.optString("cargador")}: ${o.optInt("desde")} % → ${o.optInt("hasta")} % en ${Estimador.texto(min * 60_000)}"
            v.setPadding(0, dp(10), 0, 0)
            contHistorial.addView(v)
        }
    }

    // =====================================================================
    // Diálogos
    // =====================================================================

    private fun elegirCargador() {
        val l = Bateria.leer(this)
        if (!l.cargando) return
        val lista = Datos.cargadores.toList()
        val nombres = lista.map { "${Bateria.icono(it.tipo)} ${it.nombre}" + if (it.id == Sesion.cargadorId) "  ✓" else "" } +
            listOf("➕ Es otro cargador (nuevo)")
        AlertDialog.Builder(this, TEMA)
            .setTitle("¿Qué cargador está usando?")
            .setItems(nombres.toTypedArray()) { _, i ->
                if (i < lista.size) {
                    Sesion.cambiarCargador(this, lista[i].id)
                    firmaListas = ""; refrescar()
                } else nuevoCargador(l.enchufe)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun nuevoCargador(tipo: Int) {
        val e = EditText(this)
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        e.hint = "Ej.: Original Xiaomi, Cargador del carro"
        e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        AlertDialog.Builder(this, TEMA)
            .setTitle("Nombre del cargador")
            .setView(e)
            .setPositiveButton("Guardar") { _, _ ->
                val nom = e.text.toString().trim().ifEmpty { Datos.nombreLibre(this, Bateria.nombreTipo(tipo)) }
                val k = Datos.crearCargador(this, nom, tipo)
                Sesion.cambiarCargador(this, k.id)
                firmaListas = ""; refrescar()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun opcionesCargador(k: Cargador) {
        val l = Bateria.leer(this)
        val ops = ArrayList<Pair<String, () -> Unit>>()
        if (l.cargando && k.id != Sesion.cargadorId)
            ops.add("🔌 Es el que tengo conectado ahora" to { Sesion.cambiarCargador(this, k.id); firmaListas = ""; refrescar() })
        ops.add("✏ Cambiar nombre" to { renombrar(k) })
        ops.add("🗑 Borrar este cargador" to { borrar(k) })
        AlertDialog.Builder(this, TEMA)
            .setTitle(k.nombre)
            .setItems(ops.map { it.first }.toTypedArray()) { _, i -> ops[i].second() }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    private fun renombrar(k: Cargador) {
        val e = EditText(this)
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        e.setText(k.nombre)
        e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        AlertDialog.Builder(this, TEMA)
            .setTitle("Cambiar nombre")
            .setView(e)
            .setPositiveButton("Guardar") { _, _ ->
                val nom = e.text.toString().trim()
                if (nom.isNotEmpty()) { k.nombre = nom; Datos.guardar(this); firmaListas = ""; refrescar() }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun borrar(k: Cargador) {
        if (k.id == Sesion.cargadorId && Sesion.activa) {
            Toast.makeText(this, "Está conectado ahora. Primero elija otro o desconéctelo.", Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this, TEMA)
            .setTitle("¿Borrar \"${k.nombre}\"?")
            .setMessage("Se pierde lo que la app aprendió de este cargador.")
            .setPositiveButton("Borrar") { _, _ -> Datos.borrarCargador(this, k.id); firmaListas = ""; refrescar() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun ajustes() {
        val av = Datos.avisarEn(this)
        val cap = Datos.capacidadManual(this)
        val l = Bateria.leer(this)
        val ops = listOf(
            "🔔 Avisar con sonido al llegar a: " + (if (av > 0) "$av %" else "no avisar"),
            "👁 Medir siempre en segundo plano: " + (if (Datos.vigilar(this)) "Sí" else "No"),
            "🔋 Capacidad de la batería: " + (if (cap > 0) "$cap mAh" else "automática (~${l.capacidad} mAh)"),
            "💾 Recuperar respaldo",
            "🛡 Que el teléfono no cierre la app",
            "ℹ Dónde está el respaldo"
        )
        AlertDialog.Builder(this, TEMA)
            .setTitle("Ajustes")
            .setItems(ops.toTypedArray()) { _, i ->
                when (i) {
                    0 -> elegirAviso()
                    1 -> { Datos.setVigilar(this, !Datos.vigilar(this)); Vigilante.iniciar(this); ajustes() }
                    2 -> elegirCapacidad()
                    3 -> pedirRespaldo()
                    4 -> abrirAjustesApp()
                    5 -> AlertDialog.Builder(this, TEMA)
                        .setTitle("Respaldo")
                        .setMessage("Sus cargadores, lo aprendido y el historial se guardan solos en:\n\nDescargas › CargaJAT › respaldo_carga_jat.json\n\nSi desinstala la app, ese archivo queda. Al volver a instalarla use ⚙ › Recuperar respaldo y elija ese archivo.")
                        .setPositiveButton("Entendido", null).show()
                }
            }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    private fun elegirAviso() {
        val valores = intArrayOf(80, 85, 90, 95, 100, 0)
        val nombres = valores.map { if (it > 0) "$it %" else "No avisar" }
        AlertDialog.Builder(this, TEMA)
            .setTitle("Avisar con sonido al llegar a")
            .setItems(nombres.toTypedArray()) { _, i -> Datos.setAvisarEn(this, valores[i]) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun elegirCapacidad() {
        val e = EditText(this)
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        e.inputType = InputType.TYPE_CLASS_NUMBER
        e.hint = "Ej.: 5000 (0 = automática)"
        val cap = Datos.capacidadManual(this)
        if (cap > 0) e.setText(cap.toString())
        AlertDialog.Builder(this, TEMA)
            .setTitle("Capacidad de la batería (mAh)")
            .setMessage("Normalmente no hace falta cambiarla. El Redmi Note 11 tiene 5000 mAh.")
            .setView(e)
            .setPositiveButton("Guardar") { _, _ ->
                val v = e.text.toString().trim().toIntOrNull() ?: 0
                Datos.setCapacidadManual(this, if (v in 1000..20000) v else 0)
                firmaListas = ""; refrescar()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun abrirAjustesApp() {
        AlertDialog.Builder(this, TEMA)
            .setTitle("Que el teléfono no la cierre")
            .setMessage("En los Xiaomi, para que mida aunque la app esté cerrada:\n\n1. Toque \"Abrir ajustes\".\n2. Ahorro de batería › Sin restricciones.\n3. Active \"Inicio automático\".")
            .setPositiveButton("Abrir ajustes") { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                } catch (ex: Exception) { }
            }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    private fun pedirRespaldo() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        try { startActivityForResult(i, PEDIR_RESPALDO) }
        catch (ex: Exception) { Toast.makeText(this, "No se pudo abrir el selector de archivos", Toast.LENGTH_LONG).show() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PEDIR_RESPALDO || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val txt = try { contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } } catch (ex: Exception) { null }
        if (txt != null && Datos.restaurarDesdeTexto(this, txt)) {
            Toast.makeText(this, "Respaldo recuperado: ${Datos.cargadores.size} cargadores", Toast.LENGTH_LONG).show()
            firmaListas = ""; refrescar()
        } else {
            Toast.makeText(this, "Ese archivo no es un respaldo de Carga JAT", Toast.LENGTH_LONG).show()
        }
    }
}

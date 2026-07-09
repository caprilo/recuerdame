package com.caprilo.recuerdame

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class ConfigActivity : ComponentActivity() {

    private lateinit var txtTituloVisual: TextView
    private lateinit var etNombreAlarma: EditText
    private lateinit var timePicker: TimePicker
    private lateinit var btnAgregarEtapa: Button
    private lateinit var containerEtapasVisibles: LinearLayout
    private lateinit var btnGuardarVisual: Button

    private lateinit var layoutDiasSemana: LinearLayout
    private val estadosDias = BooleanArray(7) { true }
    private val botonesDias = arrayOfNulls<Button>(7)
    private val nombresDias = arrayOf("L", "M", "M", "J", "V", "S", "D")

    private val listaEtapasVisuales = mutableListOf<EtapaFormulario>()
    private var indexEtapaSeleccionadaImagen = -1
    private var idAlarmaEnEdicion: Long? = null

    private data class EtapaFormulario(
        val etPantalla: EditText,
        val etTTS: EditText,
        val swLoop: Switch,
        val swAcelerar: Switch,
        val swVolumen: Switch,
        val txtRutaImagen: TextView,
        val viewRaiz: View,
        var uriImagenSeleccionada: String = ""
    )

    private val selectorImagenLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && indexEtapaSeleccionadaImagen != -1) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { e.printStackTrace() }

            val etapa = listaEtapasVisuales.getOrNull(indexEtapaSeleccionadaImagen)
            etapa?.let {
                it.uriImagenSeleccionada = uri.toString()
                it.txtRutaImagen.text = "Imagen: ...${uri.toString().takeLast(25)}"
                it.txtRutaImagen.setTextColor(Color.parseColor("#34A853"))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scrollViewRaiz = ScrollView(this).apply { setBackgroundColor(Color.WHITE) }
        val layoutPrincipal = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48) }

        txtTituloVisual = TextView(this).apply { text = "DISEÑAR NUEVA ALARMA"; textSize = 18f; setTextColor(Color.BLACK); gravity = Gravity.CENTER; setPadding(0, 0, 0, 24) }

        etNombreAlarma = EditText(this).apply {
            hint = "Nombre de la alarma (Opcional, ej: Pastillas)"
            textSize = 16f; setTextColor(Color.BLACK); setHintTextColor(Color.GRAY)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 24) }
        }

        timePicker = TimePicker(android.view.ContextThemeWrapper(this, android.R.style.Theme_Holo_Light_Dialog_NoActionBar)).apply { setIs24HourView(true) }

        layoutDiasSemana = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 24, 0, 24) }
        }

        for (i in 0..6) {
            val btnDia = Button(this).apply {
                text = nombresDias[i]; textSize = 12f; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#4285F4"))
                layoutParams = LinearLayout.LayoutParams(0, 100, 1f).apply { setMargins(4, 0, 4, 0) }
                setOnClickListener {
                    estadosDias[i] = !estadosDias[i]
                    setBackgroundColor(if (estadosDias[i]) Color.parseColor("#4285F4") else Color.parseColor("#E0E0E0"))
                    setTextColor(if (estadosDias[i]) Color.WHITE else Color.BLACK)
                }
            }
            botonesDias[i] = btnDia; layoutDiasSemana.addView(btnDia)
        }

        btnAgregarEtapa = Button(this).apply { text = "+ AÑADIR ETAPA"; setBackgroundColor(Color.parseColor("#4285F4")); setTextColor(Color.WHITE); setOnClickListener { agregarBloqueEtapaVisual() } }
        containerEtapasVisibles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 24, 0, 24) }

        val layoutBotonesAccion = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 16, 0, 0) } }
        val btnVistaPreviaCompleta = Button(this).apply { text = "👁️ VISTA PREVIA"; textSize = 15f; setBackgroundColor(Color.parseColor("#FF9800")); setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(0, 140, 1f).apply { setMargins(0, 0, 12, 0) }; setOnClickListener { ejecutarVistaPreviaAlarmaCompleta() } }
        btnGuardarVisual = Button(this).apply { text = "GUARDAR ALARMA"; textSize = 15f; setBackgroundColor(Color.parseColor("#34A853")); setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(0, 140, 1f).apply { setMargins(12, 0, 0, 0) }; setOnClickListener { procesarYGuardarAlarmaVisual() } }

        layoutBotonesAccion.addView(btnVistaPreviaCompleta); layoutBotonesAccion.addView(btnGuardarVisual)
        layoutPrincipal.addView(txtTituloVisual); layoutPrincipal.addView(etNombreAlarma); layoutPrincipal.addView(timePicker); layoutPrincipal.addView(layoutDiasSemana); layoutPrincipal.addView(btnAgregarEtapa); layoutPrincipal.addView(containerEtapasVisibles); layoutPrincipal.addView(layoutBotonesAccion)
        scrollViewRaiz.addView(layoutPrincipal); setContentView(scrollViewRaiz)

        val idRecibido = intent.getLongExtra("EDIT_ALARM_ID", -1L)
        if (idRecibido != -1L) buscarYPreCargarAlarma(idRecibido) else agregarBloqueEtapaVisual()
    }
    private fun agregarBloqueEtapaVisual() {
        val contexto = this
        val numEtapa = listaEtapasVisuales.size + 1
        val viewCard = LinearLayout(contexto).apply {
            orientation = LinearLayout.VERTICAL; setPadding(32, 32, 32, 32); setBackgroundColor(Color.parseColor("#F5F5F5"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 32) }
        }

        val txtLabel = TextView(contexto).apply { text = "Etapa #$numEtapa"; textSize = 18f; setTextColor(Color.BLACK); setTypeface(null, android.graphics.Typeface.BOLD); setPadding(0, 0, 0, 16) }
        val paramsControles = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 8, 0, 8) }

        val etPantalla = EditText(contexto).apply { hint = "Texto en pantalla"; textSize = 16f; setTextColor(Color.BLACK); setHintTextColor(Color.GRAY); layoutParams = paramsControles }
        val etTTS = EditText(contexto).apply { hint = "Texto de voz ({dia})"; textSize = 16f; setTextColor(Color.BLACK); setHintTextColor(Color.GRAY); layoutParams = paramsControles }
        val swLoop = Switch(contexto).apply { text = "Repetir en bucle (5s de pausa)"; textSize = 16f; setTextColor(Color.BLACK); layoutParams = paramsControles }
        val swAcelerar = Switch(contexto).apply { text = "Acelerar voz en cada ciclo"; textSize = 16f; setTextColor(Color.BLACK); layoutParams = paramsControles }
        val swVolumen = Switch(contexto).apply { text = "Volumen ascendente (1 min)"; textSize = 16f; setTextColor(Color.BLACK); layoutParams = paramsControles }
        val txtRutaImagen = TextView(contexto).apply { text = "Sin imagen seleccionada"; textSize = 14f; setTextColor(Color.parseColor("#555555")); setPadding(0, 16, 0, 16) }

        val btnSeleccionarImagen = Button(contexto).apply {
            text = "Seleccionar Imagen de Fondo"; textSize = 15f; setBackgroundColor(Color.parseColor("#757575")); setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 120).apply { setMargins(0, 12, 0, 12) }
            setOnClickListener {
                indexEtapaSeleccionadaImagen = containerEtapasVisibles.indexOfChild(viewCard)
                selectorImagenLauncher.launch(arrayOf("image/*"))
            }
        }

        val btnEliminar = Button(contexto).apply {
            text = "Eliminar etapa"; textSize = 15f; setBackgroundColor(Color.parseColor("#BA1A1A")); setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 120).apply { setMargins(0, 12, 0, 0) }
            setOnClickListener {
                if (listaEtapasVisuales.size > 1) {
                    val index = containerEtapasVisibles.indexOfChild(viewCard)
                    containerEtapasVisibles.removeView(viewCard)
                    listaEtapasVisuales.removeAt(index)
                    reordenarLabelsEtapas()
                }
            }
        }

        viewCard.addView(txtLabel); viewCard.addView(etPantalla); viewCard.addView(etTTS); viewCard.addView(swLoop); viewCard.addView(swAcelerar); viewCard.addView(swVolumen); viewCard.addView(txtRutaImagen); viewCard.addView(btnSeleccionarImagen); viewCard.addView(btnEliminar)
        containerEtapasVisibles.addView(viewCard)
        listaEtapasVisuales.add(EtapaFormulario(etPantalla, etTTS, swLoop, swAcelerar, swVolumen, txtRutaImagen, viewCard))
    }

    private fun reordenarLabelsEtapas() {
        for (i in 0 until containerEtapasVisibles.childCount) {
            val card = containerEtapasVisibles.getChildAt(i) as LinearLayout
            (card.getChildAt(0) as TextView).text = "Etapa #${i + 1}"
        }
    }
    private fun buscarYPreCargarAlarma(targetId: Long) {
        val prefs = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
        try {
            val jsonArray = JSONArray(prefs.getString("json_alarmas", "[]") ?: "[]")
            for (i in 0 until jsonArray.length()) {
                val alarmaObj = jsonArray.getJSONObject(i)
                if (alarmaObj.getLong("id") == targetId) {
                    idAlarmaEnEdicion = targetId
                    txtTituloVisual.text = "EDITANDO ALARMA SELECCIONADA"
                    txtTituloVisual.setTextColor(Color.parseColor("#4285F4"))
                    etNombreAlarma.setText(alarmaObj.optString("nombre", ""))

                    val hora = alarmaObj.getInt("hora")
                    val minuto = alarmaObj.getInt("minuto")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        timePicker.hour = hora; timePicker.minute = minuto
                    } else {
                        timePicker.currentHour = hora; timePicker.currentMinute = minuto
                    }

                    val diasArray = alarmaObj.optJSONArray("diasSemana")
                    if (diasArray != null && diasArray.length() == 7) {
                        for (j in 0..6) {
                            estadosDias[j] = diasArray.getBoolean(j)
                            botonesDias[j]?.setBackgroundColor(if (estadosDias[j]) Color.parseColor("#4285F4") else Color.parseColor("#E0E0E0"))
                            botonesDias[j]?.setTextColor(if (estadosDias[j]) Color.WHITE else Color.BLACK)
                        }
                    }

                    containerEtapasVisibles.removeAllViews(); listaEtapasVisuales.clear()
                    val etapasArray = alarmaObj.getJSONArray("etapas")
                    for (j in 0 until etapasArray.length()) {
                        agregarBloqueEtapaVisual()
                        val etapaData = etapasArray.getJSONObject(j)
                        val formulario = listaEtapasVisuales[j]
                        formulario.etPantalla.setText(etapaData.getString("textoPantalla"))
                        formulario.etTTS.setText(etapaData.getString("textoTTS"))
                        formulario.swLoop.isChecked = etapaData.optBoolean("loopTTS", false)
                        formulario.swAcelerar.isChecked = etapaData.optBoolean("acelerarTTS", false)
                        formulario.swVolumen.isChecked = etapaData.optBoolean("volumenAscendiente", false)

                        val rImagen = etapaData.optString("imagen", "")
                        formulario.uriImagenSeleccionada = rImagen
                        if (rImagen.isNotEmpty()) {
                            formulario.txtRutaImagen.text = "Imagen: ...${rImagen.takeLast(25)}"
                            formulario.txtRutaImagen.setTextColor(Color.parseColor("#34A853"))
                        }
                    }
                    break
                }
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun ejecutarVistaPreviaAlarmaCompleta() {
        for (etapa in listaEtapasVisuales) {
            if (etapa.etPantalla.text.trim().isEmpty() || etapa.etTTS.text.trim().isEmpty()) {
                Toast.makeText(this, "Completa todos los textos antes de la vista previa.", Toast.LENGTH_SHORT).show()
                return
            }
        }
        try {
            val idPruebaCompleta = 888L
            val jsonAlarmaObj = JSONObject().apply {
                put("id", idPruebaCompleta); put("hora", 0); put("minuto", 0)
                put("nombre", etNombreAlarma.text.toString().trim())
                put("estado", 1) // Modo Activo para la prueba
                val etapasArray = JSONArray()
                for (etapaForm in listaEtapasVisuales) {
                    etapasArray.put(JSONObject().apply {
                        put("textoPantalla", etapaForm.etPantalla.text.toString())
                        put("textoTTS", etapaForm.etTTS.text.toString())
                        put("loopTTS", etapaForm.swLoop.isChecked)
                        put("acelerarTTS", etapaForm.swAcelerar.isChecked)
                        put("volumenAscendiente", etapaForm.swVolumen.isChecked)
                        put("imagen", etapaForm.uriImagenSeleccionada)
                    })
                }
                put("etapas", etapasArray)
            }

            val prefs = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
            val jsonArrayActual = JSONArray(prefs.getString("json_alarmas", "[]") ?: "[]")
            val nuevoJsonArray = JSONArray()
            for (i in 0 until jsonArrayActual.length()) {
                val obj = jsonArrayActual.getJSONObject(i)
                if (obj.getLong("id") != idPruebaCompleta) nuevoJsonArray.put(obj)
            }
            nuevoJsonArray.put(jsonAlarmaObj)
            prefs.edit().putString("json_alarmas", nuevoJsonArray.toString()).apply()

            val intentAlarma = Intent(this, AlarmActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("ALARM_ID", idPruebaCompleta)
            }
            startActivity(intentAlarma)
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun procesarYGuardarAlarmaVisual() {
        for (etapa in listaEtapasVisuales) {
            if (etapa.etPantalla.text.trim().isEmpty() || etapa.etTTS.text.trim().isEmpty()) {
                Toast.makeText(this, "Completa los campos de texto.", Toast.LENGTH_SHORT).show()
                return
            }
        }
        try {
            val hora = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) timePicker.hour else timePicker.currentHour
            val minuto = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) timePicker.minute else timePicker.currentMinute
            val finalId = idAlarmaEnEdicion ?: System.currentTimeMillis()

            val jsonAlarmaObj = JSONObject().apply {
                put("id", finalId); put("hora", hora); put("minuto", minuto)
                put("nombre", etNombreAlarma.text.toString().trim())

                // Conservar estado tri-estatal numérico (1 por defecto si es nueva)
                val prefsTemp = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
                var estadoPrevio = 1
                try {
                    val arr = JSONArray(prefsTemp.getString("json_alarmas", "[]") ?: "[]")
                    for (k in 0 until arr.length()) {
                        val obj = arr.getJSONObject(k)
                        if (obj.getLong("id") == finalId) { estadoPrevio = obj.optInt("estado", 1); break }
                    }
                } catch(e: Exception){}
                put("estado", estadoPrevio)

                val jsonDiasArray = JSONArray()
                for (b in estadosDias) { jsonDiasArray.put(b) }
                put("diasSemana", jsonDiasArray)

                val etapasArray = JSONArray()
                for (etapaForm in listaEtapasVisuales) {
                    etapasArray.put(JSONObject().apply {
                        put("textoPantalla", etapaForm.etPantalla.text.toString())
                        put("textoTTS", etapaForm.etTTS.text.toString())
                        put("loopTTS", etapaForm.swLoop.isChecked)
                        put("acelerarTTS", etapaForm.swAcelerar.isChecked)
                        put("volumenAscendiente", etapaForm.swVolumen.isChecked)
                        put("imagen", etapaForm.uriImagenSeleccionada)
                    })
                }
                put("etapas", etapasArray)
            }

            val prefs = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
            val original = JSONArray(prefs.getString("json_alarmas", "[]") ?: "[]")
            val nuevo = JSONArray()
            for (i in 0 until original.length()) {
                val obj = original.getJSONObject(i)
                if (obj.getLong("id") != finalId) nuevo.put(obj)
            }
            nuevo.put(jsonAlarmaObj)
            prefs.edit().putString("json_alarmas", nuevo.toString()).apply()
            finish()
        } catch (e: Exception) { e.printStackTrace() }
    }
}

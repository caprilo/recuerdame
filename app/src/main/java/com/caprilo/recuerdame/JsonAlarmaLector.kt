package com.caprilo.recuerdame

import android.content.Context
import android.net.Uri
import org.json.JSONArray

object JsonAlarmaLector {

    fun obtenerEtapasPorAlarmaId(context: Context, idAlarma: Long): List<Etapa> {
        val prefs = context.getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
        val jsonString = prefs.getString("json_alarmas", null) ?: return emptyList()
        return parsearJson(jsonString, idAlarma)
    }

    fun parsearJson(jsonString: String, idAlarma: Long): List<Etapa> {
        val etapasLista = mutableListOf<Etapa>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val alarmaObj = jsonArray.getJSONObject(i)

                // CORRECCIÓN CLAVE: Convertir explícitamente a Long para evitar fallos de coincidencia
                val idEnJson = alarmaObj.optLong("id", -1)

                if (idEnJson == idAlarma) {
                    val etapasArray = alarmaObj.getJSONArray("etapas")

                    for (j in 0 until etapasArray.length()) {
                        val etapaObj = etapasArray.getJSONObject(j)
                        val rutaImagen = etapaObj.optString("imagen", "")
                        val uriResultado = if (rutaImagen.isNotEmpty()) Uri.parse(rutaImagen) else null

                        etapasLista.add(
                            Etapa(
                                textoPantalla = etapaObj.getString("textoPantalla"),
                                textoTTS = etapaObj.getString("textoTTS"),
                                loopTTS = etapaObj.optBoolean("loopTTS", false),
                                acelerarTTS = etapaObj.optBoolean("acelerarTTS", false),
                                volumenAscendiente = etapaObj.optBoolean("volumenAscendiente", false),
                                imagenUri = uriResultado
                            )
                        )
                    }
                    break // Ya encontramos la alarma, salimos del ciclo
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return etapasLista
    }
}
package com.caprilo.recuerdame

import android.net.Uri

data class Etapa(
    val textoPantalla: String,         // Soporta la variable {dia}
    val textoTTS: String,              // Soporta la variable {dia}
    val loopTTS: Boolean = false,      // ¿Repetir el audio en bucle?
    val acelerarTTS: Boolean = false,  // ¿Aumentar velocidad en cada repetición?
    val volumenAscendiente: Boolean = false, // ¿Subir volumen gradualmente?
    val imagenUri: Uri? = null         // <--- ASEGÚRATE DE QUE ESTA LÍNEA ESTÉ EXACTAMENTE ASÍ
)
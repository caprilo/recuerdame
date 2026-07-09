package com.caprilo.recuerdame

import android.app.Service
import android.content.Intent
import android.media.AudioManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import android.os.Build

class AlarmService : Service(), TextToSpeech.OnInitListener {

    private val binder = LocalBinder()
    private lateinit var tts: TextToSpeech
    private lateinit var audioManager: AudioManager
    private var handler = Handler(Looper.getMainLooper())

    private var etapas: List<Etapa> = emptyList()
    private var indexEtapaActual = 0
    private var velocidadActual = 1.0f
    private var volumenActual = 0.1f

    private var ttsListo = false

    private val ttsRunnable = Runnable { reproducirTTSActual() }

    var onEtapaCambiada: ((Etapa) -> Unit)? = null
    var onAlarmasTerminadas: (() -> Unit)? = null

    inner class LocalBinder : Binder() {
        fun getService(): AlarmService = this@AlarmService
    }

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.getDefault()
            ttsListo = true

            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    // Forzar a ejecutar la consulta en el hilo principal de la UI
                    handler.post {
                        val etapa = etapas.getOrNull(indexEtapaActual) ?: return@post
                        if (etapa.loopTTS) {
                            // MODIFICACIÓN SEGURA: Usamos el Runnable específico con la pausa de 5s
                            handler.postDelayed(ttsRunnable, 5000)
                        }
                    }
                }
                override fun onError(utteranceId: String?) {}
            })

            if (etapas.isNotEmpty() && indexEtapaActual == 0) {
                handler.post { reproducirTTSActual() }
            }
        }
    }



    fun iniciarAlarmas(listaEtapas: List<Etapa>) {
        this.etapas = listaEtapas
        this.indexEtapaActual = 0

        val etapa = etapas.getOrNull(indexEtapaActual)
        if (etapa != null) {
            velocidadActual = 1.0f
            // SOLUCIÓN: Si es ascendente, forzar el 5% de volumen de hardware INMEDIATAMENTE
            volumenActual = if (etapa.volumenAscendiente) 0.05f else 1.0f
            onEtapaCambiada?.invoke(etapa)

            if (etapa.volumenAscendiente) {
                ajustarVolumenDispositivo(volumenActual) // <-- Bloquea el volumen antes del audio
                programarSubidaVolumen()
            } else {
                ajustarVolumenDispositivo(1.0f)
            }

            if (ttsListo) {
                reproducirTTSActual()
            }
        }
    }




    fun avanzarEtapa() {
        handler.removeCallbacksAndMessages(null)
        tts.stop()
        indexEtapaActual++
        if (indexEtapaActual < etapas.size) {
            ejecutarEtapaActual()
        } else {
            onAlarmasTerminadas?.invoke()
            stopSelf()
        }
    }

    private fun ejecutarEtapaActual() {
        val etapa = etapas.getOrNull(indexEtapaActual) ?: return

        velocidadActual = 1.0f
        // SOLUCIÓN: Forzar el 5% de volumen de hardware INMEDIATAMENTE en la nueva etapa
        volumenActual = if (etapa.volumenAscendiente) 0.05f else 1.0f

        onEtapaCambiada?.invoke(etapa)

        if (etapa.volumenAscendiente) {
            ajustarVolumenDispositivo(volumenActual) // <-- Bloquea el volumen antes del audio
            programarSubidaVolumen()
        } else {
            ajustarVolumenDispositivo(1.0f)
        }

        reproducirTTSActual()
    }

    private fun reproducirTTSActual() {
        if (!ttsListo) return
        val etapa = etapas.getOrNull(indexEtapaActual) ?: return

        val textoProcesado = reemplazarDiaSemana(etapa.textoTTS)

        if (etapa.acelerarTTS) {
            velocidadActual = (velocidadActual + 0.15f).coerceAtMost(3.0f)
        }

        tts.setSpeechRate(velocidadActual)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val audioAttributes = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            tts.setAudioAttributes(audioAttributes)
        }

        // Volvemos a la cola nativa limpia sin bundles disruptivos
        tts.speak(textoProcesado, TextToSpeech.QUEUE_FLUSH, null, "ALARM_TTS")
    }




    private fun programarSubidaVolumen() {
        handler.postDelayed(object : Runnable {
            override fun run() {
                val etapa = etapas.getOrNull(indexEtapaActual) ?: return
                if (etapa.volumenAscendiente && volumenActual < 1.0f) {
                    // SOLUCIÓN: Incrementos sutiles del 5% cada 3 segundos (Duración total: 60 segundos)
                    volumenActual = (volumenActual + 0.05f).coerceAtMost(1.0f)

                    ajustarVolumenDispositivo(volumenActual)

                    handler.postDelayed(this, 3000)
                }
            }
        }, 3000)
    }

    private fun ajustarVolumenDispositivo(porcentaje: Float) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val volDestino = (maxVol * porcentaje).toInt()

        // El tercer parámetro (0) asegura que el cambio sea silencioso en la UI del teléfono
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volDestino, 0)
    }


    fun reemplazarDiaSemana(texto: String): String {
        val sdf = SimpleDateFormat("EEEE", Locale.getDefault())
        val diaStr = sdf.format(Calendar.getInstance().time)
        return texto.replace("{dia}", diaStr, ignoreCase = true)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        tts.stop()
        tts.shutdown()
        super.onDestroy()
    }

    fun obtenerIndexEtapaActual(): Int {
        return indexEtapaActual
    }

}
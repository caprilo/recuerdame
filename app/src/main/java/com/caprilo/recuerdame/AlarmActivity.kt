package com.caprilo.recuerdame

import android.view.View
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.activity.ComponentActivity

class AlarmActivity : ComponentActivity() {

    private var alarmService: AlarmService? = null
    private var isBound = false
    private var wakeLock: PowerManager.WakeLock? = null

    private lateinit var imageViewFondo: ImageView
    private lateinit var textViewTexto: TextView
    private lateinit var btnListo: Button

    private var idAlarmaDisparada: Long = -1
    private var etapasCargadas: List<Etapa> = emptyList()

    private val UIHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            val binder = service as AlarmService.LocalBinder
            alarmService = binder.getService()
            isBound = true

            alarmService?.onEtapaCambiada = { etapa ->
                textViewTexto.text = alarmService?.reemplazarDiaSemana(etapa.textoPantalla) ?: ""
                actualizarImagenDeFondo(etapa.imagenUri)

                // Remover cualquier temporizador previo de visibilidad pendiente
                UIHandler.removeCallbacksAndMessages(null)

                // SOLUCIÓN: Identificar si estamos en la etapa 2 o superior
                val indexActual = alarmService?.obtenerIndexEtapaActual() ?: 0
                if (indexActual >= 1) { // 0 es etapa 1, 1 es etapa 2
                    btnListo.visibility = View.INVISIBLE // Ocultar el botón por accidente

                    // Programar el despliegue automático tras 2 segundos (2000 ms)
                    UIHandler.postDelayed({
                        btnListo.visibility = View.VISIBLE
                    }, 2000)
                } else {
                    btnListo.visibility = View.VISIBLE // Etapa 1 se muestra de inmediato
                }
            }
            alarmService?.onAlarmasTerminadas = { liberarYSalir() }

            if (etapasCargadas.isNotEmpty()) {
                alarmService?.iniciarAlarmas(etapasCargadas)
            } else {
                alarmService?.iniciarAlarmas(listOf(Etapa("¡Despierta!", "Alarma activa")))
            }
        }

        override fun onServiceDisconnected(arg0: ComponentName) { isBound = false }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        idAlarmaDisparada = intent.getLongExtra("ALARM_ID", -1)
        etapasCargadas = JsonAlarmaLector.obtenerEtapasPorAlarmaId(this, idAlarmaDisparada)

        configurarPantallaBloqueada()

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "AlarmaApp::WakeLockEtapas"
        ).apply { acquire(10 * 60 * 1000L) }

        // Contenedor base de tipo RelativeLayout para permitir superponer componentes (Fondo + Textos)
        val rootLayout = RelativeLayout(this).apply {
            layoutParams = RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.MATCH_PARENT, RelativeLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#FFDAD6"))
        }

        // NUEVO: Componente ImageView que ocupará toda la pantalla en segundo plano
        imageViewFondo = ImageView(this).apply {
            layoutParams = RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.MATCH_PARENT, RelativeLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP // Ajustar la foto proporcionalmente
            visibility = ImageView.GONE // Oculto por defecto si la etapa no tiene imagen
        }

        val layoutControles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            layoutParams = RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.MATCH_PARENT, RelativeLayout.LayoutParams.MATCH_PARENT)
        }

        textViewTexto = TextView(this).apply {
            textSize = 60f // MODIFICACIÓN: Tamaño aumentado drásticamente (de 28f a 42f)
            setTextColor(Color.parseColor("#410002")) // Mantiene el tono vino oscuro legible
            gravity = Gravity.CENTER

            // Forzar estilo negrita para que las letras tengan más cuerpo y peso visual
            setTypeface(null, android.graphics.Typeface.BOLD)

            // Fondo blanco semi-transparente con más espacio para envolver el texto grande cómodamente
            setBackgroundColor(Color.parseColor("#CCFFFFFF")) // Aumentada un poco la opacidad al 80% (CC)
            setPadding(32, 32, 32, 32) // Más relleno interno

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 64) }

            text = etapasCargadas.getOrNull(0)?.textoPantalla?.let {
                it.replace("{dia}", java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(java.util.Calendar.getInstance().time), true)
            } ?: ""
        }

        btnListo = Button(this).apply {
            text = "✔ Listo"; textSize = 32f; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#34A853"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 180)
            setOnClickListener { alarmService?.avanzarEtapa() }
        }

        layoutControles.addView(textViewTexto)
        layoutControles.addView(btnListo)

        // Agregar a la jerarquía: la imagen va primero para que los textos floten sobre ella
        rootLayout.addView(imageViewFondo)
        rootLayout.addView(layoutControles)
        setContentView(rootLayout)

        // Pintar la imagen de la primera etapa inmediatamente si existe
        etapasCargadas.getOrNull(0)?.imagenUri?.let { actualizarImagenDeFondo(it) }

        Intent(this, AlarmService::class.java).also { intent ->
            bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }
    }

    // Procesa y renderiza de forma segura la URI de la imagen en la pantalla
    private fun actualizarImagenDeFondo(uri: android.net.Uri?) {
        if (uri != null && uri.toString().isNotEmpty()) {
            try {
                imageViewFondo.setImageURI(null) // Limpiar rastro anterior

                // 1. Abrir el canal de datos de la imagen de forma segura
                val inputStream = contentResolver.openInputStream(uri) ?: return

                // 2. Leer las dimensiones reales de la foto sin cargarla en memoria todavía
                val opciones = android.graphics.BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                android.graphics.BitmapFactory.decodeStream(inputStream, null, opciones)
                inputStream.close()

                // 3. Obtener el tamaño de la pantalla del dispositivo
                val anchoPantalla = resources.displayMetrics.widthPixels
                val altoPantalla = resources.displayMetrics.heightPixels

                // 4. Calcular el factor de compresión matemática exacto
                var factorEscala = 1
                val anchoOriginal = opciones.outWidth
                val altoOriginal = opciones.outHeight

                if (anchoOriginal > anchoPantalla || altoOriginal > altoPantalla) {
                    val mitadAncho = anchoOriginal / 2
                    val mitadAlto = altoOriginal / 2
                    while ((mitadAncho / factorEscala) >= anchoPantalla && (mitadAlto / factorEscala) >= altoPantalla) {
                        factorEscala *= 2
                    }
                }

                // 5. Decodificar la imagen final optimizada y escalada para la pantalla
                val inputStreamFinal = contentResolver.openInputStream(uri)
                opciones.apply {
                    inJustDecodeBounds = false
                    inSampleSize = factorEscala // Aplica la reducción de tamaño
                }
                val bitmapOptimizado = android.graphics.BitmapFactory.decodeStream(inputStreamFinal, null, opciones)
                inputStreamFinal?.close()

                // 6. Pintar el Bitmap en la interfaz y asegurar el encuadre correcto
                if (bitmapOptimizado != null) {
                    imageViewFondo.setImageBitmap(bitmapOptimizado)

                    // CORRECCIÓN: Escala inteligente que llena la pantalla manteniendo la proporción real de la imagen
                    imageViewFondo.scaleType = ImageView.ScaleType.CENTER_CROP

                    imageViewFondo.visibility = View.VISIBLE
                } else {
                    imageViewFondo.visibility = View.GONE
                }

            } catch (e: Exception) {
                e.printStackTrace()
                imageViewFondo.visibility = View.GONE
            }
        } else {
            imageViewFondo.visibility = View.GONE
        }
    }


    private fun configurarPantallaBloqueada() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun liberarYSalir() {
        UIHandler.removeCallbacksAndMessages(null)
        if (wakeLock?.isHeld == true) wakeLock?.release()
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
        finish()
    }

    override fun onDestroy() {
        liberarYSalir()
        super.onDestroy()
    }
}

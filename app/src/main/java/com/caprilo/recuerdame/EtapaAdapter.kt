package com.caprilo.recuerdame

import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.recyclerview.widget.RecyclerView

class EtapaAdapter(
    private val context: Context,
    private val etapas: MutableList<Etapa>
) : RecyclerView.Adapter<EtapaAdapter.EtapaViewHolder>() {

    inner class EtapaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtEtapaNum = view.findViewById<TextView>(1)
        val etPantalla = view.findViewById<EditText>(2)
        val etTTS = view.findViewById<EditText>(3)
        val swLoop = view.findViewById<Switch>(4)
        val swAcelerar = view.findViewById<Switch>(5)
        val swVolumen = view.findViewById<Switch>(6)
        val btnEliminar = view.findViewById<Button>(7)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EtapaViewHolder {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.parseColor("#F5F5F5"))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 24) }
            layoutParams = params
        }

        // Crear elementos dinámicamente con IDs fijos para el ViewHolder
        val txtEtapaNum = TextView(context).apply { id = 1; textSize = 16f; setTextColor(Color.BLACK) }
        val etPantalla = EditText(context).apply { id = 2; hint = "Texto en Pantalla (ej: ¡Despierta!)"; textSize = 14f }
        val etTTS = EditText(context).apply { id = 3; hint = "Texto de voz TTS (ej: Buenos días {dia})"; textSize = 14f }
        val swLoop = Switch(context).apply { id = 4; text = "Repetir voz en bucle" }
        val swAcelerar = Switch(context).apply { id = 5; text = "Acelerar voz en cada ciclo" }
        val swVolumen = Switch(context).apply { id = 6; text = "Volumen ascendente progresivo" }
        val btnEliminar = Button(context).apply { id = 7; text = "Eliminar Etapa"; setBackgroundColor(Color.parseColor("#BA1A1A")); setTextColor(Color.WHITE) }

        layout.addView(txtEtapaNum)
        layout.addView(etPantalla)
        layout.addView(etTTS)
        layout.addView(swLoop)
        layout.addView(swAcelerar)
        layout.addView(swVolumen)
        layout.addView(btnEliminar)

        return EtapaViewHolder(layout)
    }

    override fun onBindViewHolder(holder: EtapaViewHolder, position: Int) {
        val etapa = etapas[position]

        holder.txtEtapaNum.text = "Etapa #${position + 1}"
        holder.etPantalla.setText(etapa.textoPantalla)
        holder.etTTS.setText(etapa.textoTTS)
        holder.swLoop.isChecked = etapa.loopTTS
        holder.swAcelerar.isChecked = etapa.acelerarTTS
        holder.swVolumen.isChecked = etapa.volumenAscendiente

        // Escuchar cambios de texto e清 Actualizar la lista en tiempo real
        holder.etPantalla.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { etapas[holder.adapterPosition] = etapas[holder.adapterPosition].copy(textoPantalla = s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        holder.etTTS.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { etapas[holder.adapterPosition] = etapas[holder.adapterPosition].copy(textoTTS = s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        holder.swLoop.setOnCheckedChangeListener { _, isChecked -> etapas[holder.adapterPosition] = etapas[holder.adapterPosition].copy(loopTTS = isChecked) }
        holder.swAcelerar.setOnCheckedChangeListener { _, isChecked -> etapas[holder.adapterPosition] = etapas[holder.adapterPosition].copy(acelerarTTS = isChecked) }
        holder.swVolumen.setOnCheckedChangeListener { _, isChecked -> etapas[holder.adapterPosition] = etapas[holder.adapterPosition].copy(volumenAscendiente = isChecked) }

        holder.btnEliminar.setOnClickListener {
            if (etapas.size > 1) {
                etapas.removeAt(holder.adapterPosition)
                notifyItemRemoved(holder.adapterPosition)
                notifyItemRangeChanged(holder.adapterPosition, etapas.size)
            } else {
                Toast.makeText(context, "La alarma debe tener al menos una etapa", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun getItemCount(): Int = etapas.size
}

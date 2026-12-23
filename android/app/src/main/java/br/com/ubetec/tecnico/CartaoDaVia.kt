package br.com.ubetec.tecnico

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * v1.12: o próximo alerta da via (radar, obra…), logo acima do velocímetro e na mesma largura, para a rua ficar livre: placa,
 * distância e o que é. Fica vermelho quando o técnico passa do limite do radar.
 */
@SuppressLint("ViewConstructor")
class CartaoDaVia(contexto: Context) : LinearLayout(contexto) {
    private val d = resources.displayMetrics.density
    private val fundo = GradientDrawable().apply { cornerRadius = 20 * d }
    private val placa = ImageView(contexto)
    private val distancia = texto(23f)
    private val nome = texto(14f)
    private val placas = HashMap<String, Bitmap>()
    private var modelo = ""

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background = fundo
        elevation = 6 * d
        visibility = View.GONE
        val lado = (10 * d).roundToInt()
        setPadding(lado, lado, lado, lado)
        placa.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(placa, LayoutParams((58 * d).roundToInt(), (58 * d).roundToInt()))
        distancia.maxLines = 1
        distancia.minWidth = (92 * d).roundToInt()   // letra grande no celular: o cartão alarga em vez de cortar
        addView(distancia, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = (4 * d).roundToInt() })
        addView(nome, LayoutParams((92 * d).roundToInt(), LayoutParams.WRAP_CONTENT))
    }

    private fun texto(tamanho: Float) = TextView(context).apply {
        textSize = tamanho
        setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        maxLines = 2
        includeFontPadding = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun mostrar(a: Alerta, metros: Int, acima: Boolean) {
        if (a.modelo != modelo) {
            modelo = a.modelo
            placa.setImageBitmap(placas.getOrPut(modelo) { PlacasDaVia.desenhar(modelo, (58 * d).roundToInt(), false) })
        }
        distancia.text = AvisadorDeVia.escrita(metros)
        nome.text = if (acima) "Reduza" else a.titulo
        fundo.setColor(Color.parseColor(if (acima) "#F2B91C1C" else "#F20F1B2D"))
        contentDescription = "${a.titulo} a ${distancia.text}. ${if (acima) "Reduza a velocidade." else a.detalhe}"
        if (visibility != View.VISIBLE) {
            animate().cancel()
            alpha = 0f
            visibility = View.VISIBLE
            animate().alpha(1f).setDuration(200L).start()
        }
    }

    fun esconder() {
        if (visibility != View.VISIBLE) return
        animate().cancel()
        visibility = View.GONE
    }
}

package br.com.ubetec.tecnico

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/** v1.12: velocímetro da navegação: velocidade, limite da via (placa) e o arco que enche até o limite. Vermelho acima dele. */
@SuppressLint("ViewConstructor")
class VelocimetroView(contexto: Context) : View(contexto) {
    private var kmh = 0
    private var limite: Int? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density

    init { descrever() }

    fun mostrar(velocidade: Int, limiteDaVia: Int?) {
        val l = limiteDaVia?.takeIf { it in 10..130 }
        if (velocidade == kmh && l == limite) return
        kmh = velocidade.coerceAtLeast(0)
        limite = l
        descrever()
        invalidate()
    }

    private fun descrever() { contentDescription = "Velocidade $kmh quilômetros por hora" + (limite?.let { ", limite $it" } ?: "") }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((106 * d).toInt(), (98 * d).toInt())

    private fun texto(c: Canvas, t: String, x: Float, y: Float, tam: Float, cor: Int, forte: Boolean) {
        p.reset(); p.isAntiAlias = true; p.color = cor; p.textSize = tam * d; p.textAlign = Paint.Align.CENTER
        p.typeface = if (forte) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        c.drawText(t, x, y - (p.ascent() + p.descent()) / 2, p)
    }

    override fun onDraw(c: Canvas) {
        val r = 38 * d
        val x = 41 * d
        val y = height - 41 * d
        val l = limite
        val acima = l != null && kmh > l + 3
        p.reset(); p.isAntiAlias = true; p.color = if (acima) Color.parseColor("#F2B91C1C") else Color.parseColor("#F20F1B2D")
        c.drawCircle(x, y, r, p)
        // arco: enche até o limite da via (ou até 120, quando a via não informa)
        p.style = Paint.Style.STROKE; p.strokeWidth = 5 * d; p.strokeCap = Paint.Cap.ROUND
        val a = RectF(x - r + 5 * d, y - r + 5 * d, x + r - 5 * d, y + r - 5 * d)
        p.color = Color.parseColor("#4DFFFFFF"); c.drawArc(a, 135f, 270f, false, p)
        val parte = (kmh / (l ?: 120).toFloat()).coerceIn(0f, 1f)
        if (parte > 0.01f) { p.color = if (acima) Color.WHITE else if (l != null && parte > .93f) Color.parseColor("#FBBF24") else Color.parseColor("#60A5FA"); c.drawArc(a, 135f, 270f * parte, false, p) }
        texto(c, kmh.toString(), x, y - 3 * d, if (kmh > 99) 24f else 28f, Color.WHITE, true)
        texto(c, "km/h", x, y + 19 * d, 11f, Color.parseColor("#E2E8F0"), false)
        if (l != null) {   // placa do limite
            val px = x + 42 * d
            val py = y - 34 * d
            p.reset(); p.isAntiAlias = true; p.color = Color.WHITE; c.drawCircle(px, py, 20 * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 4.5f * d; p.color = Color.parseColor("#DC2626"); c.drawCircle(px, py, 16.5f * d, p)
            texto(c, l.toString(), px, py, if (l > 99) 12f else 15f, Color.parseColor("#0F172A"), true)
        }
    }
}

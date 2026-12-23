package br.com.ubetec.tecnico

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.roundToInt

/**
 * v1.12: placas dos alertas na via (desenhos próprios): radar com o limite, obra, acidente, buraco, via fechada, alagamento,
 * semáforo e pedágio. No mapa ficam em pé num poste, viradas para o motorista; no cartão e na lista aparece só a placa.
 * Modelo desconhecido vira a placa de atenção.
 */
object PlacasDaVia {
    /** altura da placa com o poste, para largura 1 */
    private const val COM_POSTE = 1.42f

    private val NAVY = Color.parseColor("#0F1B2D")
    private val TINTA = Color.parseColor("#0B1220")
    private val VERMELHO = Color.parseColor("#DC2626")
    private val LARANJA = Color.parseColor("#FB923C")
    private val AMARELO = Color.parseColor("#FACC15")
    private val AZUL = Color.parseColor("#1D4ED8")

    /** desenha numa área de 100 de largura; largura em pixels */
    fun desenhar(modelo: String, largura: Int, poste: Boolean): Bitmap {
        val b = Bitmap.createBitmap(largura, if (poste) (largura * COM_POSTE).roundToInt() else largura, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.scale(largura / 100f, largura / 100f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (poste) {
            cheio(p, Color.parseColor("#55000000"))
            c.drawOval(RectF(32f, 133f, 68f, 142f), p)
            caixa(c, p, 45.5f, 88f, 54.5f, 138f, 4.5f, Color.parseColor("#334155"))
            caixa(c, p, 47.5f, 88f, 52.5f, 136.5f, 2.5f, Color.parseColor("#E2E8F0"))
        }
        when {
            modelo.startsWith("radar_") -> radar(c, p, modelo.substring(6))
            modelo == "radar" -> radar(c, p, "")
            modelo == "obra" -> { losango(c, p, LARANJA); cone(c, p) }
            modelo == "semaforo" -> semaforo(c, p)
            modelo == "pedagio" -> pedagio(c, p)
            modelo == "acidente" -> { losango(c, p, AMARELO); batida(c, p) }
            modelo == "buraco" -> { losango(c, p, AMARELO); buraco(c, p) }
            modelo == "alagamento" -> { losango(c, p, AMARELO); ondas(c, p) }
            modelo == "via_fechada" -> fechada(c, p)
            else -> { losango(c, p, AMARELO); caixa(c, p, 45f, 27f, 55f, 56f, 5f, TINTA); cheio(p, TINTA); c.drawCircle(50f, 66f, 6f, p) }
        }
        return b
    }

    private fun cheio(p: Paint, cor: Int) { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = cor }

    private fun traco(p: Paint, cor: Int, largura: Float) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = largura
        p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = cor
    }

    private fun caixa(c: Canvas, p: Paint, e: Float, t: Float, d: Float, b: Float, raio: Float, cor: Int) { cheio(p, cor); c.drawRoundRect(RectF(e, t, d, b), raio, raio, p) }

    private fun texto(c: Canvas, p: Paint, t: String, x: Float, y: Float, tamanho: Float, cor: Int) {
        cheio(p, cor)
        p.textSize = tamanho
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        c.drawText(t, x, y - (p.ascent() + p.descent()) / 2, p)
    }

    /** placa de limite de velocidade com a câmera no canto; sem o limite, só a câmera */
    private fun radar(c: Canvas, p: Paint, limite: String) {
        cheio(p, Color.WHITE); c.drawCircle(50f, 50f, 48f, p)
        cheio(p, VERMELHO); c.drawCircle(50f, 50f, 43f, p)
        if (limite.isEmpty()) {
            cheio(p, NAVY); c.drawCircle(50f, 50f, 34f, p)
            camera(c, p, 50f, 50f, 1.9f)
            return
        }
        cheio(p, Color.WHITE); c.drawCircle(50f, 50f, 33f, p)
        texto(c, p, limite, 50f, 49f, if (limite.length > 2) 30f else 38f, TINTA)
        cheio(p, Color.WHITE); c.drawCircle(80f, 80f, 19.5f, p)
        cheio(p, NAVY); c.drawCircle(80f, 80f, 16.5f, p)
        camera(c, p, 80f, 80f, 0.92f)
    }

    /** câmera de vigilância: corpo, lente e suporte */
    private fun camera(c: Canvas, p: Paint, x: Float, y: Float, e: Float) {
        caixa(c, p, x - 11 * e, y - 7 * e, x + 5 * e, y + 6 * e, 3 * e, Color.WHITE)
        cheio(p, Color.WHITE)
        c.drawPath(Path().apply { moveTo(x + 5 * e, y - 1 * e); lineTo(x + 12 * e, y - 6 * e); lineTo(x + 12 * e, y + 5 * e); lineTo(x + 5 * e, y + 1.5f * e); close() }, p)
        cheio(p, NAVY); c.drawCircle(x - 3 * e, y - .5f * e, 3.6f * e, p)
    }

    private fun losango(c: Canvas, p: Paint, cor: Int) {
        c.save()
        c.rotate(45f, 50f, 50f)
        caixa(c, p, 16f, 16f, 84f, 84f, 13f, Color.WHITE)
        caixa(c, p, 19.5f, 19.5f, 80.5f, 80.5f, 10f, TINTA)
        caixa(c, p, 23.5f, 23.5f, 76.5f, 76.5f, 7f, cor)
        c.restore()
    }

    private fun cone(c: Canvas, p: Paint) {
        cheio(p, TINTA)
        c.drawPath(Path().apply { moveTo(46.5f, 25f); lineTo(53.5f, 25f); lineTo(63f, 60f); lineTo(37f, 60f); close() }, p)
        caixa(c, p, 32f, 59f, 68f, 66f, 3f, TINTA)
        cheio(p, Color.WHITE)
        c.drawPath(Path().apply { moveTo(44.4f, 32.5f); lineTo(55.6f, 32.5f); lineTo(57.5f, 39.5f); lineTo(42.5f, 39.5f); close() }, p)
        c.drawPath(Path().apply { moveTo(40.7f, 46f); lineTo(59.3f, 46f); lineTo(61.2f, 53f); lineTo(38.8f, 53f); close() }, p)
    }

    /** carro de lado, inclinado, com os riscos da batida na frente */
    private fun batida(c: Canvas, p: Paint) {
        c.save()
        c.rotate(-12f, 48f, 54f)
        caixa(c, p, 24f, 47f, 66f, 60f, 5f, TINTA)
        cheio(p, TINTA)
        c.drawPath(Path().apply { moveTo(31f, 48f); lineTo(37f, 37f); lineTo(52f, 37f); lineTo(59f, 48f); close() }, p)
        for (x in listOf(34f, 56f)) { cheio(p, AMARELO); c.drawCircle(x, 60f, 7f, p); cheio(p, TINTA); c.drawCircle(x, 60f, 4.8f, p) }
        c.restore()
        traco(p, VERMELHO, 4.5f)
        c.drawLine(70f, 38f, 75f, 32f, p)
        c.drawLine(73f, 46f, 81f, 44f, p)
        c.drawLine(72f, 54f, 77f, 58f, p)
    }

    /** a pista afunda no meio */
    private fun buraco(c: Canvas, p: Paint) {
        traco(p, TINTA, 8f)
        c.drawPath(Path().apply { moveTo(24f, 47f); lineTo(35f, 47f); quadTo(40f, 47f, 42f, 54f); quadTo(45f, 64f, 50f, 64f); quadTo(55f, 64f, 58f, 54f); quadTo(60f, 47f, 65f, 47f); lineTo(76f, 47f) }, p)
        cheio(p, VERMELHO)
        c.drawPath(Path().apply { moveTo(43f, 26f); lineTo(57f, 26f); lineTo(57f, 36f); lineTo(63f, 36f); lineTo(50f, 50f); lineTo(37f, 36f); lineTo(43f, 36f); close() }, p)
    }

    private fun ondas(c: Canvas, p: Paint) {
        for (y in listOf(38f, 51f, 64f)) {
            val meia = if (y == 51f) 24f else 15f
            traco(p, TINTA, 6f)
            c.drawPath(Path().apply { moveTo(50f - meia, y); quadTo(50f - meia * .75f, y - 7f, 50f - meia / 2, y); quadTo(50f - meia / 4, y + 7f, 50f, y); quadTo(50f + meia / 4, y - 7f, 50f + meia / 2, y); quadTo(50f + meia * .75f, y + 7f, 50f + meia, y) }, p)
        }
    }

    private fun fechada(c: Canvas, p: Paint) {
        cheio(p, Color.WHITE); c.drawCircle(50f, 50f, 48f, p)
        cheio(p, VERMELHO); c.drawCircle(50f, 50f, 43f, p)
        caixa(c, p, 21f, 41f, 79f, 59f, 4f, Color.WHITE)
    }

    private fun semaforo(c: Canvas, p: Paint) {
        caixa(c, p, 26f, 2f, 74f, 98f, 17f, Color.WHITE)
        caixa(c, p, 30f, 6f, 70f, 94f, 13f, TINTA)
        listOf("#EF4444" to 22f, "#FBBF24" to 50f, "#22C55E" to 78f).forEach { (cor, y) -> cheio(p, Color.parseColor(cor)); c.drawCircle(50f, y, 11.5f, p) }
    }

    /** cancela do pedágio */
    private fun pedagio(c: Canvas, p: Paint) {
        caixa(c, p, 6f, 6f, 94f, 94f, 20f, Color.WHITE)
        caixa(c, p, 10f, 10f, 90f, 90f, 16f, AZUL)
        caixa(c, p, 22f, 40f, 36f, 76f, 3f, Color.WHITE)
        caixa(c, p, 18f, 74f, 40f, 80f, 2f, Color.WHITE)
        c.save()
        c.rotate(-24f, 29f, 44f)
        caixa(c, p, 24f, 38f, 86f, 50f, 6f, Color.WHITE)
        listOf(40f, 55f, 70f).forEach { x -> caixa(c, p, x, 38f, x + 8f, 50f, 1f, VERMELHO) }
        c.restore()
    }
}

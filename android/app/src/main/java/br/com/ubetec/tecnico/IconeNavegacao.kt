package br.com.ubetec.tecnico

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader

/** v1.12: ícone do técnico na navegação (desenhos próprios, apontando para cima = sentido da rota). Versão plana: aparece na
 *  lista de Personalizar e no mapa quando o modelo 3D não abre. Os nomes dos ícones e das cores são os dos arquivos .glb. */
object IconeNavegacao {
    val ICONES = linkedMapOf("ubetec" to "Símbolo UBETEC", "seta" to "Seta", "carro" to "Carro", "furgao" to "Furgão", "moto" to "Moto")
    /** tamanho na tela dos modelos 3D (assets/navegacao): pontos (dp) por unidade do modelo */
    val PONTOS_POR_UNIDADE = mapOf("ubetec" to 19.0, "seta" to 14.0, "carro" to 27.0, "furgao" to 27.0, "moto" to 34.0)
    val CORES = linkedMapOf("azul" to "#1D4ED8", "verde" to "#0F7A55", "laranja" to "#EA580C", "vermelho" to "#B91C1C", "preto" to "#111827")
    val NOMES_CORES = linkedMapOf("azul" to "Azul UBETEC", "verde" to "Verde", "laranja" to "Laranja", "vermelho" to "Vermelho", "preto" to "Preto")

    fun cor(nome: String): Int = Color.parseColor(CORES[nome] ?: CORES["azul"])

    private fun clara(c: Int, f: Float) = Color.rgb(
        (Color.red(c) + (255 - Color.red(c)) * f).toInt(), (Color.green(c) + (255 - Color.green(c)) * f).toInt(), (Color.blue(c) + (255 - Color.blue(c)) * f).toInt())

    /** desenha numa área de 100 x 100 */
    fun desenhar(icone: String, nomeCor: String, lado: Int): Bitmap {
        val b = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.scale(lado / 100f, lado / 100f)
        val base = cor(nomeCor)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun cheio(x: Int) { p.reset(); p.isAntiAlias = true; p.color = x; p.style = Paint.Style.FILL }
        fun caixa(l: Float, t: Float, r: Float, bt: Float, raio: Float, x: Int) { cheio(x); c.drawRoundRect(RectF(l, t, r, bt), raio, raio, p) }
        when (icone) {
            "seta" -> {
                val s = Path().apply { moveTo(50f, 8f); lineTo(84f, 88f); lineTo(50f, 70f); lineTo(16f, 88f); close() }
                p.style = Paint.Style.STROKE; p.strokeWidth = 12f; p.strokeJoin = Paint.Join.ROUND; p.color = Color.WHITE; c.drawPath(s, p)
                cheio(base); c.drawPath(s, p)
            }
            "carro", "furgao" -> {
                val furgao = icone == "furgao"
                caixa(23f, 4f, 77f, 96f, if (furgao) 12f else 20f, Color.WHITE)
                caixa(27f, 8f, 73f, 92f, if (furgao) 9f else 17f, base)
                caixa(32f, if (furgao) 16f else 26f, 68f, if (furgao) 29f else 41f, 5f, Color.parseColor("#0F172A"))
                if (furgao) caixa(32f, 34f, 68f, 87f, 4f, clara(base, .25f))
                else { caixa(33f, 45f, 67f, 65f, 5f, clara(base, .25f)); caixa(33f, 69f, 67f, 79f, 4f, Color.parseColor("#0F172A")) }
                caixa(30f, 9f, 39f, 13f, 2f, Color.parseColor("#FEF9C3")); caixa(61f, 9f, 70f, 13f, 2f, Color.parseColor("#FEF9C3"))
            }
            "moto" -> {
                caixa(39f, 2f, 61f, 98f, 11f, Color.WHITE)
                caixa(20f, 22f, 80f, 34f, 6f, Color.WHITE)
                caixa(44f, 6f, 56f, 28f, 6f, Color.parseColor("#0F172A")); caixa(44f, 72f, 56f, 94f, 6f, Color.parseColor("#0F172A"))
                caixa(24f, 25f, 76f, 31f, 3f, Color.parseColor("#0F172A"))
                caixa(42f, 30f, 58f, 76f, 8f, base)
                cheio(Color.WHITE); c.drawCircle(50f, 50f, 14f, p); cheio(clara(base, .2f)); c.drawCircle(50f, 50f, 11f, p)
            }
            else -> {   // símbolo UBETEC: U branco e bolinha, com a ponta mostrando o sentido
                val ponta = Path().apply { moveTo(50f, 1f); lineTo(69f, 26f); lineTo(31f, 26f); close() }
                cheio(Color.WHITE); c.drawPath(ponta, p); c.drawCircle(50f, 57f, 41f, p)
                p.shader = LinearGradient(14f, 18f, 86f, 96f, clara(base, .28f), base, Shader.TileMode.CLAMP)
                c.drawCircle(50f, 57f, 36f, p)
                cheio(base); c.drawPath(Path().apply { moveTo(50f, 7f); lineTo(61f, 22f); lineTo(39f, 22f); close() }, p)
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 9f; p.strokeCap = Paint.Cap.ROUND; p.color = Color.WHITE
                c.drawPath(Path().apply { moveTo(35f, 40f); lineTo(35f, 58f); arcTo(RectF(35f, 43f, 65f, 73f), 180f, -180f); lineTo(65f, 40f) }, p)
                cheio(Color.parseColor("#93C5FD")); c.drawCircle(50f, 55f, 5f, p)
            }
        }
        return b
    }
}

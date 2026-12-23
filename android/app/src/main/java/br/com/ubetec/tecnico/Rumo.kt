package br.com.ubetec.tecnico

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** v1.12: contas de direção da navegação (sem nada do Android, para dar para testar no computador). Graus: 0 = norte, 90 = leste. */
object Rumo {
    private const val R = Math.PI / 180

    /** direção de um ponto para o outro; pontos = (longitude, latitude) */
    fun entre(a: DoubleArray, b: DoubleArray): Double {
        val leste = (b[0] - a[0]) * cos((a[1] + b[1]) / 2 * R)
        return (atan2(leste, b[1] - a[1]) / R + 360) % 360
    }

    fun metros(a: DoubleArray, b: DoubleArray): Double =
        111195.0 * hypot((b[0] - a[0]) * cos((a[1] + b[1]) / 2 * R), b[1] - a[1])

    /** direção da linha no ponto em que já se andou tantos metros; null quando a linha não tem tamanho */
    fun naLinha(pontos: List<DoubleArray>, andou: Double): Double? {
        var soma = 0.0
        var ultima: Double? = null
        for (i in 1 until pontos.size) {
            val m = metros(pontos[i - 1], pontos[i])
            if (m < 0.5) continue
            ultima = entre(pontos[i - 1], pontos[i])
            soma += m
            if (soma > andou) return ultima
        }
        return ultima
    }

    /**
     * Inclina um modelo deitado (símbolo, seta) para a face ficar virada para quem olha, seja qual for o rumo dele: assim o
     * símbolo nunca aparece pelas costas. Devolve os giros x e y em graus, na ordem da Mapbox (z, depois x, depois y).
     */
    fun inclinar(rumo: Double, camera: Double, inclinacaoDaCamera: Double): DoubleArray {
        val t = inclinacaoDaCamera * 0.49 * R
        val lado = (camera + 180 - rumo) * R   // de que lado está quem olha, em relação à frente do modelo
        return doubleArrayOf(atan2(sin(t) * cos(lado), cos(t)) / R, asin(sin(t) * sin(lado)) / R)
    }
}

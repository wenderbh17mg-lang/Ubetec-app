package br.com.ubetec.tecnico

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** v1.12: a luz do mapa 3D acompanha o sol de verdade no lugar em que o técnico está (sem internet, só conta). */
object LuzDoSol {
    /** altura do sol acima do horizonte, em graus */
    fun altura(lat: Double, lng: Double, millis: Long): Double {
        val r = Math.PI / 180
        val d = millis / 86400000.0 + 2440587.5 - 2451545.0            // dias desde 01/01/2000 12h
        val g = (357.529 + 0.98560028 * d) * r
        val l = (280.459 + 0.98564736 * d + 1.915 * sin(g) + 0.020 * sin(2 * g)) * r
        val e = 23.439 * r
        val ascensao = atan2(cos(e) * sin(l), cos(l))
        val declinacao = asin(sin(e) * sin(l))
        val hora = ((18.697374558 + 24.06570982441908 * d) % 24.0) * 15 * r + lng * r - ascensao
        return asin(sin(lat * r) * sin(declinacao) + cos(lat * r) * cos(declinacao) * cos(hora)) / r
    }

    /** "dawn" (amanhecer), "day", "dusk" (entardecer) ou "night": os nomes que o mapa da Mapbox usa */
    fun luz(lat: Double, lng: Double, millis: Long): String {
        val a = altura(lat, lng, millis)
        return when {
            a > 8 -> "day"
            a < -6 -> "night"
            altura(lat, lng, millis + 600000L) > a -> "dawn"
            else -> "dusk"
        }
    }
}

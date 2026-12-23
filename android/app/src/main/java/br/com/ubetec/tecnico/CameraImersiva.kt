package br.com.ubetec.tecnico

/**
 * v1.12: contas da câmera da navegação (sem nada do Android, para dar para testar no computador).
 * Imersiva: baixa e perto, atrás do veículo, com o horizonte aparecendo. Afasta com a velocidade e sobe um pouco perto
 * das curvas, para a esquina não ficar escondida atrás de um prédio.
 */
class CameraImersiva {
    enum class Visao { IMERSIVA, ALTA, DE_CIMA }

    var zoom = 18.6; private set
    var inclinacao = 70.0; private set
    private var comecou = false

    /** zoom e inclinação ideais para a velocidade (km/h) e a distância até a próxima manobra (metros) */
    fun alvo(visao: Visao, kmh: Double, metros: Double): Pair<Double, Double> {
        val perto = proximidade(kmh, metros)
        val base = porFaixa(kmh, ZOOM)
        val z = base + (minOf(18.9, base + 0.8) - base) * perto
        return when (visao) {
            Visao.IMERSIVA -> Pair(z, porFaixa(kmh, INCLINACAO) - 12.0 * perto)
            Visao.ALTA -> Pair(z - 0.9, 50.0)
            Visao.DE_CIMA -> Pair(z - 1.3, 0.0)
        }
    }

    /** 0 = longe da curva, 1 = chegando nela; em alta velocidade começa a preparar mais cedo */
    fun proximidade(kmh: Double, metros: Double): Double {
        val alcance = maxOf(160.0, kmh * 4.0)
        return ((alcance - metros) / (alcance * 0.75)).coerceIn(0.0, 1.0)
    }

    /** anda um passo (1 por segundo) na direção do alvo; direto = sem suavizar (primeira vez ou troca de visão) */
    fun passo(visao: Visao, kmh: Double, metros: Double, direto: Boolean = false) {
        val (z, i) = alvo(visao, kmh, metros)
        val f = if (direto || !comecou) 1.0 else 0.3
        comecou = true
        zoom += (z - zoom) * f
        inclinacao += (i - inclinacao) * f
    }

    private fun porFaixa(x: Double, faixas: Array<DoubleArray>): Double {
        if (x <= faixas.first()[0]) return faixas.first()[1]
        for (k in 1 until faixas.size) {
            val (x0, y0) = faixas[k - 1]
            val (x1, y1) = faixas[k]
            if (x <= x1) return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
        }
        return faixas.last()[1]
    }

    private companion object {
        val ZOOM = arrayOf(doubleArrayOf(15.0, 18.7), doubleArrayOf(40.0, 18.3), doubleArrayOf(60.0, 17.8), doubleArrayOf(80.0, 17.3), doubleArrayOf(110.0, 16.7))
        val INCLINACAO = arrayOf(doubleArrayOf(20.0, 70.0), doubleArrayOf(80.0, 69.0), doubleArrayOf(110.0, 67.0))
    }
}

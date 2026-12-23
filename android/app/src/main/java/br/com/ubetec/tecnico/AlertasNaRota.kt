package br.com.ubetec.tecnico

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * v1.12: alertas na via (radar, obra, acidente, pedágio, semáforo): contas sem nada do Android, para dar para testar no
 * computador. O texto, a placa e o momento de avisar vêm da plataforma: dá para melhorar sem versão nova do app.
 */
data class Alerta(
    val id: String,
    val tipo: String,
    val lat: Double,
    val lng: Double,
    val titulo: String,
    val detalhe: String,
    /** frase com {d} no lugar da distância; vazia = só aparece no mapa */
    val fala: String,
    /** desenho da placa (PlacasDaVia) */
    val modelo: String,
    val velocidade: Int?,
    /** avisa quando faltam tantos segundos, entre o mínimo e o máximo de metros */
    val segundos: Double,
    val minimo: Double,
    val maximo: Double,
    /** aviso de outro técnico: depois de passar, pergunta "Ainda está lá?" */
    val confirmar: Boolean,
    /** metros desde o começo da rota */
    val m: Double
)

/** a rota como uma régua: quantos metros há até cada ponto desde a saída. Pontos = (longitude, latitude) */
class LinhaDaRota(val pontos: List<DoubleArray>) {
    private val soma = DoubleArray(pontos.size)

    init { for (i in 1 until pontos.size) soma[i] = soma[i - 1] + Rumo.metros(pontos[i - 1], pontos[i]) }

    /** metros até o ponto i da rota */
    fun ate(i: Int): Double = if (pontos.isEmpty()) 0.0 else soma[i.coerceIn(0, pontos.size - 1)]

    /** metros até quem está em p, no trecho que a Mapbox informou */
    fun ate(trecho: Int, p: DoubleArray): Double {
        if (pontos.size < 2) return 0.0
        val i = trecho.coerceIn(0, pontos.size - 2)
        return soma[i] + min(Rumo.metros(pontos[i], p), soma[i + 1] - soma[i])
    }

    /** para onde a rota vai depois de tantos metros */
    fun rumo(m: Double): Double? {
        if (pontos.size < 2) return null
        var i = soma.binarySearch(m).let { if (it >= 0) it + 1 else -it - 1 }.coerceIn(1, pontos.size - 1)
        while (i < pontos.size - 1 && soma[i] - soma[i - 1] < 0.5) i++
        return Rumo.entre(pontos[i - 1], pontos[i])
    }

    /** onde fica a placa de quem está a m metros da saída: na beira direita da rua, a tantos metros do meio */
    fun naBeira(m: Double, afastado: Double): DoubleArray? {
        if (pontos.size < 2) return null
        val i = soma.binarySearch(m).let { if (it >= 0) it else -it - 1 }.coerceIn(1, pontos.size - 1)
        val p = pontos[i - 1]
        val q = pontos[i]
        val t = (soma[i] - soma[i - 1]).let { if (it <= 0) 0.0 else ((m - soma[i - 1]) / it).coerceIn(0.0, 1.0) }
        val lado = Math.toRadians((rumo(m) ?: 0.0) + 90)
        val lat = p[1] + t * (q[1] - p[1])
        return doubleArrayOf(p[0] + t * (q[0] - p[0]) + afastado * sin(lado) / (111195.0 * cos(Math.toRadians(lat))), lat + afastado * cos(lado) / 111195.0)
    }

    /** alertas já conhecidos que também ficam nesta rota (até 25 m da linha): valem enquanto a plataforma não responde */
    fun encaixar(lista: List<Alerta>): List<Alerta> = lista.mapNotNull { a ->
        var perto = 25.0
        var onde = -1.0
        for (i in 1 until pontos.size) {
            val p = pontos[i - 1]
            val q = pontos[i]
            if (a.lat < min(p[1], q[1]) - 0.0004 || a.lat > max(p[1], q[1]) + 0.0004 || a.lng < min(p[0], q[0]) - 0.0004 || a.lng > max(p[0], q[0]) + 0.0004) continue
            val k = cos(Math.toRadians(a.lat))
            val bx = (q[0] - p[0]) * k
            val by = q[1] - p[1]
            val px = (a.lng - p[0]) * k
            val py = a.lat - p[1]
            val t = (bx * bx + by * by).let { if (it == 0.0) 0.0 else ((px * bx + py * by) / it).coerceIn(0.0, 1.0) }
            val d = 111195.0 * hypot(px - t * bx, py - t * by)
            if (d < perto) { perto = d; onde = soma[i - 1] + t * (soma[i] - soma[i - 1]) }
        }
        if (onde < 0) null else a.copy(m = onde)
    }.sortedBy { it.m }

    companion object {
        /** linha codificada da Mapbox (polyline de 6 casas) */
        fun de(codigo: String): LinhaDaRota {
            val pts = ArrayList<DoubleArray>()
            var i = 0
            var lat = 0
            var lng = 0
            fun ler(): Int {
                var r = 0
                var d = 0
                var b: Int
                do { b = codigo[i++].code - 63; r = r or ((b and 31) shl d); d += 5 } while (b >= 32 && i < codigo.length)
                return if (r and 1 != 0) (r shr 1).inv() else r shr 1
            }
            while (i < codigo.length - 1) { lat += ler(); lng += ler(); pts.add(doubleArrayOf(lng / 1e6, lat / 1e6)) }
            return LinhaDaRota(pts)
        }
    }
}

/** decide, a cada passo da navegação, o que mostrar, falar e perguntar */
class AvisadorDeVia {
    class Passo(
        /** o próximo alerta, quando já está na hora de mostrar */
        val mostrar: Alerta?,
        val metros: Int,
        /** acima do limite do radar */
        val acima: Boolean,
        val falar: String?,
        val apitar: Boolean,
        val perguntar: Alerta?
    )

    private val falados = HashSet<String>()
    private val vistos = HashSet<String>()
    private val perguntados = HashSet<String>()
    private var apitou = 0L

    /** lista em ordem de caminho; eu = metros que o técnico já andou na rota */
    fun passo(lista: List<Alerta>, eu: Double, kmh: Double, agora: Long): Passo {
        val v = kmh / 3.6
        var mostrar: Alerta? = null
        var falar: String? = null
        var perguntar: Alerta? = null
        for (a in lista) {
            val falta = a.m - eu
            if (falta < -200) continue
            if (falta > 5000) break
            if (a.fala.isEmpty()) continue
            if (falta < -10) {
                if (a.confirmar && a.id in vistos && perguntados.add(a.id)) perguntar = a
                continue
            }
            if (falta > (v * a.segundos).coerceIn(a.minimo, a.maximo)) continue
            if (mostrar == null) { mostrar = a; vistos.add(a.id) }
            // perto demais para falar (rota nova que já começa em cima do radar): só mostra
            if (falar == null && a.id !in falados) { falados.add(a.id); if (falta > 35) falar = a.fala.replace("{d}", falada(falta)) }
        }
        val falta = mostrar?.let { it.m - eu } ?: 0.0
        val limite = mostrar?.velocidade
        val acima = limite != null && kmh > limite + 3
        val apitar = acima && falar == null && falta > 0 && falta < max(120.0, v * 10) && agora - apitou > 4000
        if (apitar) apitou = agora
        return Passo(mostrar, max(0.0, falta).roundToInt(), acima, falar, apitar, perguntar)
    }

    companion object {
        /** distância como se fala: "a 300 metros" */
        fun falada(m: Double): String = when {
            m < 75 -> "à frente"
            m < 950 -> "a ${if (m < 275) (m / 50).roundToInt() * 50 else (m / 100).roundToInt() * 100} metros"
            m < 1250 -> "a 1 quilômetro"
            m < 1750 -> "a 1 quilômetro e meio"
            else -> "a ${(m / 1000).roundToInt()} quilômetros"
        }

        /** distância como se escreve no cartão: "300 m", "1,2 km" */
        fun escrita(m: Int): String = if (m >= 995) "${((m / 100.0).roundToInt() / 10.0).toString().replace('.', ',').removeSuffix(",0")} km" else "${max(1, (m / 10.0).roundToInt()) * 10} m"
    }
}

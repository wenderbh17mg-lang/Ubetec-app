package br.com.ubetec.tecnico

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import org.json.JSONArray
import org.json.JSONObject

/**
 * v1.12: conversa com a plataforma sobre a via: radares e obras da rota, "Avisar na via" e "Ainda está lá?". O endereço e o
 * login vêm da página a cada navegação e ficam só na memória. Sem internet ou com a plataforma antiga, a navegação segue igual.
 */
class ServidorDaVia(private val api: String, private val chave: String) {
    class Opcao(val tipo: String, val titulo: String)

    private val fila = Executors.newSingleThreadExecutor()
    private val tela = Handler(Looper.getMainLooper())
    @Volatile private var fechado = false
    @Volatile private var recusado = false

    val ligado: Boolean get() = !recusado && chave.isNotEmpty() && (api.startsWith("https://") || api.startsWith("http://localhost"))

    /** alertas na linha da rota (polyline de 6 casas), em ordem de caminho; null = não deu para buscar */
    fun alertas(linha: String, limites: List<Int>, depois: (List<Alerta>?, List<Opcao>) -> Unit) {
        pedir("/app/alertas-rota", JSONObject().put("linha", linha).put("limites", JSONArray(limites))) { _, r ->
            val lista = r?.optJSONArray("alertas")
            if (lista == null) { depois(null, emptyList()); return@pedir }
            val opcoes = r.optJSONArray("avisar") ?: JSONArray()
            depois((0 until lista.length()).mapNotNull { i -> lista.optJSONObject(i)?.let { ler(it) } }.sortedBy { it.m },
                (0 until opcoes.length()).mapNotNull { i -> opcoes.optJSONObject(i)?.let { Opcao(it.optString("tipo"), it.optString("titulo")) } })
        }
    }

    /** o técnico viu uma obra, um acidente…; devolve se deu certo e a frase para mostrar */
    fun avisar(tipo: String, lat: Double, lng: Double, rumo: Double?, depois: (Boolean, String) -> Unit) {
        val corpo = JSONObject().put("tipo", tipo).put("lat", lat).put("lng", lng)
        if (rumo != null) corpo.put("rumo", rumo)
        pedir("/app/avisos-via", corpo) { codigo, r ->
            val certo = codigo in 200..299
            val reserva = when { certo -> "Aviso enviado."; recusado -> "Seu login venceu. Entre de novo para avisar."; codigo == 0 -> "Sem internet. O aviso não foi enviado."; else -> "O aviso não foi enviado. Tente de novo." }
            depois(certo, if (recusado) reserva else r?.optString(if (certo) "mensagem" else "erro").orEmpty().ifEmpty { reserva })
        }
    }

    fun aindaEstaLa(alerta: Alerta, ainda: Boolean) {
        val id = alerta.id.removePrefix("a:").toIntOrNull() ?: return
        pedir("/app/avisos-via/$id/ainda", JSONObject().put("ainda", ainda)) { _, _ -> }
    }

    fun fechar() { fechado = true; fila.shutdown() }

    private fun ler(o: JSONObject): Alerta? {
        val quando = o.optJSONObject("avisar") ?: JSONObject()
        val lat = o.optDouble("lat", Double.NaN)
        val lng = o.optDouble("lng", Double.NaN)
        val m = o.optDouble("m", Double.NaN)
        if (lat.isNaN() || lng.isNaN() || m.isNaN()) return null
        return Alerta(
            id = o.optString("id"), tipo = o.optString("tipo"), lat = lat, lng = lng,
            titulo = o.optString("titulo"), detalhe = o.optString("detalhe"), fala = o.optString("fala"),
            modelo = o.optString("modelo").filter { it.isLetterOrDigit() || it == '_' },   // vira nome de imagem no mapa
            velocidade = o.optInt("velocidade", 0).takeIf { it > 0 },
            segundos = quando.optDouble("segundos", 20.0), minimo = quando.optDouble("min", 250.0), maximo = quando.optDouble("max", 1000.0),
            confirmar = o.optBoolean("confirmar", false), m = m)
    }

    private fun pedir(caminho: String, corpo: JSONObject, depois: (Int, JSONObject?) -> Unit) {
        if (!ligado) { depois(0, null); return }
        try {
            fila.execute {
                var codigo = 0
                var resposta: JSONObject? = null
                var con: HttpURLConnection? = null
                try {
                    con = URL(api + caminho).openConnection() as HttpURLConnection
                    con.requestMethod = "POST"
                    con.connectTimeout = 10000
                    con.readTimeout = 15000
                    con.doOutput = true
                    con.setRequestProperty("Authorization", "Bearer $chave")
                    con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    con.setRequestProperty("Accept", "application/json")
                    con.setRequestProperty("User-Agent", "UBETEC-App (Android ${Build.VERSION.RELEASE})")
                    con.outputStream.use { it.write(corpo.toString().toByteArray(Charsets.UTF_8)) }
                    codigo = con.responseCode
                    val corrente = if (codigo < 400) con.inputStream else con.errorStream
                    resposta = corrente?.use { JSONObject(it.readBytes().toString(Charsets.UTF_8)) }
                } catch (e: Exception) {
                    Log.w("UbetecNavegacao", "via: $caminho ${e.message}")
                } finally { con?.disconnect() }
                if (codigo == 401) recusado = true   // login vencido: segue só com o que vem na rota
                tela.post { if (!fechado) depois(codigo, resposta) }
            }
        } catch (_: RejectedExecutionException) {}
    }
}

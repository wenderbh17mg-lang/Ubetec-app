package br.com.ubetec.tecnico

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

/**
 * v1.12: voz da navegação. A voz padrão soava robotizada: aqui o app escolhe, entre as vozes em português do Brasil
 * do celular, a de maior qualidade (as naturais, que usam a internet, primeiro). Sem internet, repete a frase na
 * melhor voz guardada no aparelho. "Trocar voz" passa para a próxima e a escolha fica salva.
 */
class VozNavegacao(contexto: Context) {
    private val ctx = contexto.applicationContext
    private val ajustes = ctx.getSharedPreferences("ubetec_navegacao", Context.MODE_PRIVATE)
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val principal = Handler(Looper.getMainLooper())
    private val ptBr = Locale("pt", "BR")
    private val som = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private var foco: AudioFocusRequest? = null
    private var pronta = false
    private var encerrada = false
    private var vozes: List<Voice> = emptyList()
    private var atual: Voice? = null
    private var espera: String? = null
    private var seq = 0
    private val frases = HashMap<String, String>()
    var muda = false
        set(v) { field = v; if (v) { tts.stop(); soltarFoco() } }

    private val tts: TextToSpeech = TextToSpeech(ctx) { r -> principal.post { iniciar(r) } }

    private fun iniciar(resultado: Int) {
        if (encerrada || resultado != TextToSpeech.SUCCESS) return
        tts.language = ptBr
        tts.setAudioAttributes(som)
        vozes = try {
            tts.voices.orEmpty().filter {
                it.locale.language.equals("pt", true) && it.locale.country.equals("BR", true) &&
                    !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }.sortedWith(compareByDescending<Voice> { it.isNetworkConnectionRequired }.thenByDescending { it.quality }.thenBy { it.name })
        } catch (e: Exception) { emptyList() }
        atual = vozes.firstOrNull { it.name == ajustes.getString("voz", null) } ?: vozes.firstOrNull()
        atual?.let { tts.voice = it }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) {}
            override fun onDone(id: String) { principal.post { frases.remove(id); if (!tts.isSpeaking) soltarFoco() } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String) { principal.post { semInternet(id) } }
            override fun onError(id: String, codigo: Int) { principal.post { semInternet(id) } }
        })
        pronta = true
        espera?.let { espera = null; falar(it) }
    }

    /** a voz natural falhou (sem internet): repete na voz guardada no aparelho; a próxima frase tenta a natural de novo */
    private fun semInternet(id: String) {
        val texto = frases.remove(id)
        val local = vozes.firstOrNull { !it.isNetworkConnectionRequired }
        if (texto == null || local == null || id.startsWith("local") || encerrada || muda) { soltarFoco(); return }
        dizer(texto, local, "local")
    }

    fun falar(texto: String?) {
        if (texto.isNullOrBlank() || muda || encerrada) return
        if (!pronta) { espera = texto; return }
        dizer(texto, atual, "nav")
    }

    private fun dizer(texto: String, voz: Voice?, prefixo: String) {
        voz?.let { if (tts.voice?.name != it.name) tts.voice = it }
        pegarFoco()
        val id = "$prefixo-${++seq}"
        frases[id] = texto
        if (tts.speak(texto, TextToSpeech.QUEUE_ADD, Bundle(), id) != TextToSpeech.SUCCESS) semInternet(id)
    }

    /** passa para a próxima voz, fala um exemplo e guarda. Devolve "2 de 5", ou null se só houver uma. */
    fun trocar(): String? {
        if (!pronta || vozes.size < 2) return null
        val i = (vozes.indexOfFirst { it.name == atual?.name } + 1) % vozes.size
        atual = vozes[i]
        ajustes.edit().putString("voz", vozes[i].name).apply()
        tts.stop()
        falar("Em 200 metros, vire à direita.")
        return "${i + 1} de ${vozes.size}"
    }

    @Suppress("DEPRECATION")
    private fun pegarFoco() {
        if (Build.VERSION.SDK_INT >= 26) {
            val f = foco ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(som).build().also { foco = it }
            audio.requestAudioFocus(f)
        } else audio.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
    }

    @Suppress("DEPRECATION")
    private fun soltarFoco() {
        if (Build.VERSION.SDK_INT >= 26) foco?.let { audio.abandonAudioFocusRequest(it) } else audio.abandonAudioFocus(null)
    }

    fun encerrar() {
        encerrada = true
        soltarFoco()
        try { tts.stop(); tts.shutdown() } catch (_: Exception) {}
    }
}

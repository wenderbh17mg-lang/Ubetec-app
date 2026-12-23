package br.com.ubetec.tecnico

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.getcapacitor.JSObject
import com.mapbox.api.directions.v5.DirectionsCriteria
import com.mapbox.api.directions.v5.models.Bearing
import com.mapbox.api.directions.v5.models.RouteOptions
import com.mapbox.bindgen.Expected
import com.mapbox.bindgen.Value
import com.mapbox.common.MapboxOptions
import com.mapbox.common.location.Location
import com.mapbox.geojson.Point
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.EdgeInsets
import com.mapbox.maps.ImageHolder
import com.mapbox.maps.MapView
import com.mapbox.maps.Style
import com.mapbox.maps.plugin.LocationPuck2D
import com.mapbox.maps.plugin.animation.camera
import com.mapbox.maps.plugin.attribution.attribution
import com.mapbox.maps.plugin.compass.compass
import com.mapbox.maps.plugin.locationcomponent.location
import com.mapbox.maps.plugin.logo.logo
import com.mapbox.maps.plugin.scalebar.scalebar
import com.mapbox.navigation.base.ExperimentalPreviewMapboxNavigationAPI
import com.mapbox.navigation.base.extensions.applyDefaultNavigationOptions
import com.mapbox.navigation.base.formatter.DistanceFormatterOptions
import com.mapbox.navigation.base.formatter.UnitType
import com.mapbox.navigation.base.options.NavigationOptions
import com.mapbox.navigation.base.route.NavigationRoute
import com.mapbox.navigation.base.route.NavigationRouterCallback
import com.mapbox.navigation.base.route.RouterFailure
import com.mapbox.navigation.base.trip.model.RouteLegProgress
import com.mapbox.navigation.base.trip.model.RouteProgress
import com.mapbox.navigation.core.MapboxNavigation
import com.mapbox.navigation.core.arrival.ArrivalObserver
import com.mapbox.navigation.core.directions.session.RoutesObserver
import com.mapbox.navigation.core.formatter.MapboxDistanceFormatter
import com.mapbox.navigation.core.lifecycle.MapboxNavigationApp
import com.mapbox.navigation.core.lifecycle.MapboxNavigationObserver
import com.mapbox.navigation.core.lifecycle.requireMapboxNavigation
import com.mapbox.navigation.core.trip.session.LocationMatcherResult
import com.mapbox.navigation.core.trip.session.LocationObserver
import com.mapbox.navigation.core.trip.session.RouteProgressObserver
import com.mapbox.navigation.core.trip.session.VoiceInstructionsObserver
import com.mapbox.navigation.tripdata.maneuver.api.MapboxManeuverApi
import com.mapbox.navigation.tripdata.speedlimit.api.MapboxSpeedInfoApi
import com.mapbox.navigation.ui.base.util.MapboxNavigationConsumer
import com.mapbox.navigation.ui.components.maneuver.view.MapboxManeuverView
import com.mapbox.navigation.ui.components.speedlimit.view.MapboxSpeedInfoView
import com.mapbox.navigation.ui.maps.camera.NavigationCamera
import com.mapbox.navigation.ui.maps.camera.data.MapboxNavigationViewportDataSource
import com.mapbox.navigation.ui.maps.camera.lifecycle.NavigationBasicGesturesHandler
import com.mapbox.navigation.ui.maps.camera.state.NavigationCameraState
import com.mapbox.navigation.ui.maps.location.NavigationLocationProvider
import com.mapbox.navigation.ui.maps.route.arrow.api.MapboxRouteArrowApi
import com.mapbox.navigation.ui.maps.route.arrow.api.MapboxRouteArrowView
import com.mapbox.navigation.ui.maps.route.arrow.model.RouteArrowOptions
import com.mapbox.navigation.ui.maps.route.line.api.MapboxRouteLineApi
import com.mapbox.navigation.ui.maps.route.line.api.MapboxRouteLineView
import com.mapbox.navigation.ui.maps.route.line.model.MapboxRouteLineApiOptions
import com.mapbox.navigation.ui.maps.route.line.model.MapboxRouteLineViewOptions
import com.mapbox.navigation.voice.api.MapboxSpeechApi
import com.mapbox.navigation.voice.api.MapboxVoiceInstructionsPlayer
import com.mapbox.navigation.voice.model.SpeechAnnouncement
import com.mapbox.navigation.voice.model.SpeechError
import com.mapbox.navigation.voice.model.SpeechValue
import com.mapbox.navigation.voice.model.SpeechVolume
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * v1.12: navegação 3D nativa da Mapbox ("Mapa UBETEC"). Aberta pelo plugin UbetecApp.navegar({token, lat, lng, nome,
 * endereco, escuro}). Mapa Mapbox Standard (prédios, árvores e luz do horário), voz em português, faixas, limite de
 * velocidade, trânsito na rota e novo caminho sozinho quando sai dela. O token público (pk.) vem da plataforma e não
 * fica no app. O GPS para a empresa continua no serviço de sempre (BackgroundGeolocation, na página).
 * Eventos para a página ("navegacao"): {tipo: "chegou" | "checkin" | "saiu" | "erro", id, motivo?}.
 */
@OptIn(ExperimentalPreviewMapboxNavigationAPI::class)
class NavegacaoActivity : AppCompatActivity() {

    companion object {
        /** dados da navegação aberta: se o Android fechar só esta tela (ícone do app, bolinha), a MainActivity reabre */
        @JvmStatic var emAndamento: Bundle? = null
        private const val TAG = "UbetecNavegacao"

        @JvmStatic fun abrir(c: Context, dados: Bundle) {
            emAndamento = dados
            c.startActivity(Intent(c, NavegacaoActivity::class.java).putExtras(dados))
        }
    }

    private val ptBr = Locale("pt", "BR")
    private lateinit var destino: Point
    private var osId = ""
    private var nomeDestino = ""
    private var escuro = true
    private var pediuRota = false
    private var temRota = false
    private var chegou = false
    private var mudo = false
    private var tentativas = 0
    private var terminou = false

    private lateinit var mapa: MapView
    private lateinit var manobra: MapboxManeuverView
    private lateinit var velocidade: MapboxSpeedInfoView
    private lateinit var topo: LinearLayout
    private lateinit var painel: LinearLayout
    private lateinit var lateral: LinearLayout
    private lateinit var tempo: TextView
    private lateinit var detalhe: TextView
    private lateinit var aviso: TextView
    private lateinit var btCentro: TextView
    private lateinit var btVoz: TextView
    private lateinit var btCheckin: TextView

    private lateinit var camera: NavigationCamera
    private lateinit var visao: MapboxNavigationViewportDataSource
    private lateinit var manobraApi: MapboxManeuverApi
    private lateinit var linhaApi: MapboxRouteLineApi
    private lateinit var linhaView: MapboxRouteLineView
    private val setaApi = MapboxRouteArrowApi()
    private lateinit var setaView: MapboxRouteArrowView
    private lateinit var falaApi: MapboxSpeechApi
    private lateinit var falaPlayer: MapboxVoiceInstructionsPlayer
    private val velocidadeApi = MapboxSpeedInfoApi()
    private val distancia: DistanceFormatterOptions by lazy {
        DistanceFormatterOptions.Builder(this).locale(ptBr).unitType(UnitType.METRIC).build()
    }
    private val posicao = NavigationLocationProvider()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    // ---------- voz ----------
    private val aoTerminarFala = MapboxNavigationConsumer<SpeechAnnouncement> { falaApi.clean(it) }
    private val aoGerarFala = MapboxNavigationConsumer<Expected<SpeechError, SpeechValue>> { r ->
        r.fold({ e -> falaPlayer.play(e.fallback, aoTerminarFala) }, { v -> falaPlayer.play(v.announcement, aoTerminarFala) })
    }
    private val aoFalar = VoiceInstructionsObserver { falaApi.generate(it, aoGerarFala) }

    // ---------- posição ----------
    private val aoMover = object : LocationObserver {
        override fun onNewRawLocation(rawLocation: Location) {
            // a primeira posição já serve para pedir a rota
            if (!pediuRota) pedirRota(rawLocation)
        }

        override fun onNewLocationMatcherResult(locationMatcherResult: LocationMatcherResult) {
            val l = locationMatcherResult.enhancedLocation
            posicao.changePosition(location = l, keyPoints = locationMatcherResult.keyPoints)
            visao.onLocationChanged(l)
            visao.evaluate()
            velocidadeApi.updatePostedAndCurrentSpeed(locationMatcherResult, distancia)?.let { velocidade.render(it) }
            if (!pediuRota) pedirRota(l)
        }
    }

    // ---------- progresso ----------
    private val aoProgredir = RouteProgressObserver { p ->
        visao.onRouteProgressChanged(p)
        visao.evaluate()
        mapa.mapboxMap.style?.let { setaView.renderManeuverUpdate(it, setaApi.addUpcomingManeuverArrow(p)) }
        if (!chegou) {
            val m = manobraApi.getManeuvers(p)
            m.fold({ e -> Log.w(TAG, "manobra: ${e.errorMessage}") }, {
                manobra.visibility = View.VISIBLE
                aviso.visibility = View.GONE
                manobra.renderManeuvers(m)
            })
            mostrarTempo(p)
        }
    }

    private fun mostrarTempo(p: RouteProgress) {
        val min = max(1, (p.durationRemaining / 60.0).roundToInt())
        val km = p.distanceRemaining
        val dist = if (km >= 1000) String.format(ptBr, "%.1f km", km / 1000f) else "${max(10, (km / 10f).roundToInt() * 10)} m"
        val hora = SimpleDateFormat("HH:mm", ptBr).format(Date(System.currentTimeMillis() + (p.durationRemaining * 1000).toLong()))
        tempo.text = if (min >= 60) "${min / 60} h ${String.format(ptBr, "%02d", min % 60)} min" else "$min min"
        detalhe.text = "$dist · chegada às $hora"
    }

    // ---------- rota ----------
    private val aoMudarRota = RoutesObserver { r ->
        if (r.navigationRoutes.isNotEmpty()) {
            linhaApi.setNavigationRoutes(r.navigationRoutes) { v -> mapa.mapboxMap.style?.let { linhaView.renderRouteDrawData(it, v) } }
            visao.onRouteChanged(r.navigationRoutes.first())
            visao.evaluate()
        } else {
            mapa.mapboxMap.style?.let { s ->
                linhaApi.clearRouteLine { v -> linhaView.renderClearRouteLineValue(s, v) }
                setaView.render(s, setaApi.clearArrows())
            }
            visao.clearRouteData()
            visao.evaluate()
        }
    }

    private val aoChegar = object : ArrivalObserver {
        override fun onWaypointArrival(routeProgress: RouteProgress) {}
        override fun onNextRouteLegStart(routeLegProgress: RouteLegProgress) {}
        override fun onFinalDestinationArrival(routeProgress: RouteProgress) {
            if (chegou) return
            chegou = true
            manobra.visibility = View.GONE
            tempo.text = "Você chegou"
            detalhe.text = nomeDestino
            btCheckin.visibility = View.VISIBLE
            avisarPagina("chegou")
        }
    }

    private val navegacao: MapboxNavigation by requireMapboxNavigation(
        // ligados enquanto a tela existir: com o celular bloqueado ou em outro app a voz continua
        onCreatedObserver = object : MapboxNavigationObserver {
            @SuppressLint("MissingPermission")
            override fun onAttached(mapboxNavigation: MapboxNavigation) {
                mapboxNavigation.registerRoutesObserver(aoMudarRota)
                mapboxNavigation.registerLocationObserver(aoMover)
                mapboxNavigation.registerRouteProgressObserver(aoProgredir)
                mapboxNavigation.registerVoiceInstructionsObserver(aoFalar)
                mapboxNavigation.registerArrivalObserver(aoChegar)
                try { mapboxNavigation.startTripSession() } catch (e: Exception) { falhar("gps", e.message) }
            }

            override fun onDetached(mapboxNavigation: MapboxNavigation) {
                mapboxNavigation.unregisterRoutesObserver(aoMudarRota)
                mapboxNavigation.unregisterLocationObserver(aoMover)
                mapboxNavigation.unregisterRouteProgressObserver(aoProgredir)
                mapboxNavigation.unregisterVoiceInstructionsObserver(aoFalar)
                mapboxNavigation.unregisterArrivalObserver(aoChegar)
                mapboxNavigation.setNavigationRoutes(emptyList())
                mapboxNavigation.stopTripSession()
            }
        },
        onInitialize = this::iniciarNavegacao
    )

    private fun iniciarNavegacao() {
        MapboxNavigationApp.setup(NavigationOptions.Builder(applicationContext).distanceFormatterOptions(distancia).build())
    }

    private fun pedirRota(de: Location) {
        pediuRota = true
        aviso.text = "Calculando a melhor rota…"
        val rumos = de.bearing?.let { listOf(Bearing.builder().angle(it).degrees(45.0).build(), null) }
        navegacao.requestRoutes(
            RouteOptions.builder()
                .applyDefaultNavigationOptions(DirectionsCriteria.PROFILE_DRIVING_TRAFFIC)
                .language("pt-BR")
                .voiceUnits(DirectionsCriteria.METRIC)
                .coordinatesList(listOf(Point.fromLngLat(de.longitude, de.latitude), destino))
                .apply { if (rumos != null) bearingsList(rumos) }
                .build(),
            object : NavigationRouterCallback {
                override fun onCanceled(routeOptions: RouteOptions, routerOrigin: String) {}
                override fun onFailure(reasons: List<RouterFailure>, routeOptions: RouteOptions) {
                    Log.w(TAG, "rota: $reasons")
                    if (++tentativas < 3) mapa.postDelayed({ if (!isFinishing) pediuRota = false }, 2500L)
                    else falhar("rota", reasons.firstOrNull()?.message)
                }

                override fun onRoutesReady(routes: List<NavigationRoute>, routerOrigin: String) {
                    if (isFinishing) return
                    temRota = true
                    navegacao.setNavigationRoutes(routes)
                    camera.requestNavigationCameraToFollowing()
                }
            }
        )
    }

    // ---------- tela ----------
    private val corFundo get() = if (escuro) Color.parseColor("#0F1B2D") else Color.WHITE
    private val corTexto get() = if (escuro) Color.WHITE else Color.parseColor("#0F172A")
    private val corApoio get() = if (escuro) Color.parseColor("#A9B8CC") else Color.parseColor("#475569")

    private fun caixa(cor: Int, raio: Int) = GradientDrawable().apply { setColor(cor); cornerRadius = dp(raio).toFloat() }

    private fun botao(texto: String, cor: Int, letra: Int, toque: () -> Unit) = TextView(this).apply {
        text = texto
        textSize = 15f
        setTextColor(letra)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minHeight = dp(48)
        setPadding(dp(16), dp(10), dp(16), dp(10))
        background = caixa(cor, 14)
        isClickable = true
        isFocusable = true
        ViewCompat.setAccessibilityDelegate(this, object : androidx.core.view.AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: androidx.core.view.accessibility.AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.widget.Button"
            }
        })
        setOnClickListener { toque() }
    }

    private fun montarTela(): View {
        val raiz = FrameLayout(this)
        mapa = MapView(this)
        raiz.addView(mapa, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        topo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        manobra = MapboxManeuverView(this).apply { visibility = View.GONE }
        aviso = TextView(this).apply {
            text = "Procurando o GPS…"
            textSize = 17f
            setTextColor(corTexto)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = caixa(corFundo, 16)
            elevation = dp(6).toFloat()
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        topo.addView(manobra, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        topo.addView(aviso, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        raiz.addView(topo, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP))

        lateral = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
        btVoz = botao("Voz ligada", corFundo, corTexto) { alternarVoz() }
        val btRota = botao("Ver rota", corFundo, corTexto) { camera.requestNavigationCameraToOverview() }
        listOf(btVoz, btRota).forEach { b ->
            b.elevation = dp(4).toFloat()
            lateral.addView(b, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { bottomMargin = dp(10) })
        }
        raiz.addView(lateral, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd = dp(12) })

        velocidade = MapboxSpeedInfoView(this)
        raiz.addView(velocidade, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.START or Gravity.CENTER_VERTICAL).apply { marginStart = dp(12) })

        painel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(corFundo)
                val r = dp(22).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
            elevation = dp(10).toFloat()
        }
        btCentro = botao("Voltar para a navegação", Color.parseColor("#2563EB"), Color.WHITE) { camera.requestNavigationCameraToFollowing() }
            .apply { visibility = View.GONE }
        painel.addView(btCentro, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(10) })
        val linha = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tempo = TextView(this).apply { text = nomeDestino; textSize = 24f; setTextColor(corTexto); typeface = android.graphics.Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        detalhe = TextView(this).apply { text = intent.getStringExtra("endereco") ?: ""; textSize = 15f; setTextColor(corApoio); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
        textos.addView(tempo)
        textos.addView(detalhe)
        linha.addView(textos, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(12) })
        linha.addView(botao("Sair", Color.parseColor("#B91C1C"), Color.WHITE) { encerrar("saiu") })
        painel.addView(linha)
        btCheckin = botao("Fazer check-in", Color.parseColor("#0F7A55"), Color.WHITE) { encerrar("checkin") }.apply { visibility = View.GONE }
        painel.addView(btCheckin, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        raiz.addView(painel, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))

        ViewCompat.setOnApplyWindowInsetsListener(raiz) { _, w ->
            val s = w.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            topo.setPadding(s.left + dp(12), s.top + dp(10), s.right + dp(12), 0)
            painel.setPadding(s.left + dp(18), dp(16), s.right + dp(18), s.bottom + dp(16))
            painel.post { ajustarMargens() }
            WindowInsetsCompat.CONSUMED
        }
        painel.addOnLayoutChangeListener { _, _, t, _, b, _, ot, _, ob -> if (b - t != ob - ot) painel.post { ajustarMargens() } }
        return raiz
    }

    /** a câmera, o logo e os créditos da Mapbox ficam livres do painel de baixo e da faixa da manobra */
    private fun ajustarMargens() {
        if (!::visao.isInitialized) return
        val baixo = painel.height.toDouble()
        val deitado = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val cima = if (deitado) dp(70).toDouble() else dp(190).toDouble()
        visao.followingPadding = EdgeInsets(cima, dp(40).toDouble(), baixo + dp(50), dp(40).toDouble())
        visao.overviewPadding = EdgeInsets(cima, dp(50).toDouble(), baixo + dp(40), dp(50).toDouble())
        visao.evaluate()
        mapa.logo.updateSettings { marginBottom = (baixo + dp(8)).toFloat() }
        mapa.attribution.updateSettings { marginBottom = (baixo + dp(8)).toFloat() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // o token precisa existir antes de o mapa nascer
        val token = intent.getStringExtra("token") ?: ""
        MapboxOptions.accessToken = token
        super.onCreate(savedInstanceState)
        osId = intent.getStringExtra("id") ?: ""
        nomeDestino = intent.getStringExtra("nome") ?: ""
        escuro = intent.getBooleanExtra("escuro", true)
        destino = Point.fromLngLat(intent.getDoubleExtra("lng", 0.0), intent.getDoubleExtra("lat", 0.0))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(montarTela())

        visao = MapboxNavigationViewportDataSource(mapa.mapboxMap)
        visao.options.followingFrameOptions.defaultPitch = 60.0
        camera = NavigationCamera(mapa.mapboxMap, mapa.camera, visao)
        mapa.camera.addCameraAnimationsLifecycleListener(NavigationBasicGesturesHandler(camera))
        camera.registerNavigationCameraStateChangeObserver { e ->
            val seguindo = e == NavigationCameraState.FOLLOWING || e == NavigationCameraState.TRANSITION_TO_FOLLOWING
            btCentro.visibility = if (seguindo || !temRota || chegou) View.GONE else View.VISIBLE
        }

        manobraApi = MapboxManeuverApi(MapboxDistanceFormatter(distancia))
        falaApi = MapboxSpeechApi(this, "pt-BR")
        falaPlayer = MapboxVoiceInstructionsPlayer(this, "pt-BR")
        linhaApi = MapboxRouteLineApi(MapboxRouteLineApiOptions.Builder().vanishingRouteLineEnabled(true).build())
        // no Mapbox Standard a rota entra no "slot" do meio: por cima das ruas e por baixo dos prédios e nomes
        linhaView = MapboxRouteLineView(MapboxRouteLineViewOptions.Builder(this).slotName("middle").build())
        setaView = MapboxRouteArrowView(RouteArrowOptions.Builder(this).withSlotName("top").build())

        mapa.scalebar.enabled = false
        mapa.compass.enabled = false
        mapa.location.apply {
            setLocationProvider(posicao)
            locationPuck = LocationPuck2D(bearingImage = ImageHolder.from(com.mapbox.navigation.ui.components.R.drawable.mapbox_navigation_puck_icon))
            puckBearingEnabled = true
            enabled = true
        }
        mapa.mapboxMap.setCamera(CameraOptions.Builder().center(destino).zoom(14.0).pitch(45.0).build())
        mapa.mapboxMap.loadStyle(Style.STANDARD) { estilo ->
            estilo.setStyleImportConfigProperty("basemap", "lightPreset", Value.valueOf(luzDoDia()))
            estilo.setStyleImportConfigProperty("basemap", "show3dObjects", Value.valueOf(true))
            linhaView.initializeLayers(estilo)
            linhaApi.getRouteDrawData { v -> linhaView.renderRouteDrawData(estilo, v) }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = encerrar("saiu")
        })
        if (!token.startsWith("pk.")) falhar("token", null)
        else mapa.postDelayed({ if (!temRota && !isFinishing) falhar("tempo", null) }, 45000L)
    }

    /** luz do mapa 3D pela hora do celular */
    private fun luzDoDia(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        5 -> "dawn"
        in 6..16 -> "day"
        17 -> "dusk"
        else -> "night"
    }

    private fun alternarVoz() {
        mudo = !mudo
        falaPlayer.volume(SpeechVolume(if (mudo) 0f else 1f))
        btVoz.text = if (mudo) "Voz desligada" else "Voz ligada"
    }

    private fun avisarPagina(tipo: String, motivo: String? = null) {
        val d = JSObject()
        d.put("tipo", tipo)
        d.put("id", osId)
        if (motivo != null) d.put("motivo", motivo)
        UbetecAppPlugin.avisar("navegacao", d)
    }

    private fun encerrar(tipo: String, motivo: String? = null) {
        if (terminou) return
        terminou = true
        emAndamento = null
        BolhaService.ignorarProximaSaida = true
        avisarPagina(tipo, motivo)
        finish()
    }

    /** sem token, sem rota ou sem GPS: a página abre a navegação de sempre */
    private fun falhar(motivo: String, detalhe: String?) {
        Log.w(TAG, "falhou: $motivo $detalhe")
        runOnUiThread { encerrar("erro", motivo) }
    }

    override fun onStart() { super.onStart(); BolhaService.aoVoltarAoApp(this) }

    override fun onStop() {
        if (!isFinishing && !isChangingConfigurations) BolhaService.aoSairDoApp(this)
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        manobraApi.cancel()
        linhaApi.cancel()
        linhaView.cancel()
        falaApi.cancel()
        falaPlayer.shutdown()
    }
}

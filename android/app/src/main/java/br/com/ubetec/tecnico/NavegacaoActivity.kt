package br.com.ubetec.tecnico

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.getcapacitor.JSObject
import com.mapbox.api.directions.v5.DirectionsCriteria
import com.mapbox.api.directions.v5.models.Bearing
import com.mapbox.api.directions.v5.models.RouteOptions
import com.mapbox.bindgen.Value
import com.mapbox.common.MapboxOptions
import com.mapbox.common.location.Location
import com.mapbox.geojson.Point
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.EdgeInsets
import com.mapbox.maps.ImageHolder
import com.mapbox.maps.MapView
import com.mapbox.maps.MapboxExperimental
import com.mapbox.maps.Style
import com.mapbox.maps.plugin.LocationPuck2D
import com.mapbox.maps.plugin.LocationPuck3D
import com.mapbox.maps.plugin.ModelScaleMode
import com.mapbox.maps.plugin.animation.camera
import com.mapbox.maps.plugin.attribution.attribution
import com.mapbox.maps.plugin.compass.compass
import com.mapbox.maps.plugin.gestures.gestures
import com.mapbox.maps.plugin.locationcomponent.LocationComponentConstants
import com.mapbox.maps.plugin.locationcomponent.OnIndicatorBearingChangedListener
import com.mapbox.maps.plugin.locationcomponent.OnIndicatorPositionChangedListener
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
import com.mapbox.navigation.base.trip.model.RouteProgressState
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
import com.mapbox.navigation.ui.components.maneuver.model.ManeuverViewOptions
import com.mapbox.navigation.ui.components.maneuver.view.MapboxManeuverView
import com.mapbox.navigation.ui.maps.camera.NavigationCamera
import com.mapbox.navigation.ui.maps.camera.data.MapboxNavigationViewportDataSource
import com.mapbox.navigation.ui.maps.camera.lifecycle.NavigationBasicGesturesHandler
import com.mapbox.navigation.ui.maps.camera.state.NavigationCameraState
import com.mapbox.navigation.ui.maps.camera.transition.NavigationCameraTransitionOptions
import com.mapbox.navigation.ui.maps.location.NavigationLocationProvider
import com.mapbox.navigation.ui.maps.route.arrow.api.MapboxRouteArrowApi
import com.mapbox.navigation.ui.maps.route.arrow.api.MapboxRouteArrowView
import com.mapbox.navigation.ui.maps.route.arrow.model.RouteArrowOptions
import com.mapbox.navigation.ui.maps.route.line.api.MapboxRouteLineApi
import com.mapbox.navigation.ui.maps.route.line.api.MapboxRouteLineView
import com.mapbox.navigation.ui.maps.route.line.model.MapboxRouteLineApiOptions
import com.mapbox.navigation.ui.maps.route.line.model.MapboxRouteLineViewOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * v1.12: navegação 3D nativa da Mapbox ("Mapa UBETEC"). Aberta pelo plugin UbetecApp.navegar({token, lat, lng, nome,
 * endereco, escuro}). Mapa Mapbox Standard (prédios, árvores e luz do horário), voz em português, faixas, limite de
 * velocidade, trânsito na rota e novo caminho sozinho quando sai dela. O token público (pk.) vem da plataforma e não
 * fica no app. O GPS para a empresa continua no serviço de sempre (BackgroundGeolocation, na página).
 *
 * Imersão: tela cheia, câmera baixa atrás do veículo (CameraImersiva), veículo ou símbolo da UBETEC em 3D (assets/navegacao,
 * feitos por ferramentas/modelos3d.py), pino 3D no destino, luz do mapa pelo sol de verdade (LuzDoSol), rota que some atrás do veículo e
 * mergulho da rota inteira até a rua no começo. Os botões somem sozinhos; "⋮" ou um toque no mapa traz de volta.
 * Direção: andando vale o GPS; parado ou bem devagar, vale a direção da rota (Rumo). Quem mexeu no mapa volta sozinho para a
 * navegação assim que começa a andar.
 * Eventos para a página ("navegacao"): {tipo: "chegou" | "checkin" | "saiu" | "erro", id, motivo?}.
 */
@OptIn(ExperimentalPreviewMapboxNavigationAPI::class, MapboxExperimental::class)
class NavegacaoActivity : AppCompatActivity() {

    companion object {
        /** dados da navegação aberta: se o Android fechar só esta tela (ícone do app, bolinha), a MainActivity reabre */
        @JvmStatic var emAndamento: Bundle? = null
        private const val TAG = "UbetecNavegacao"
        private const val PINO = "ubetec-destino"
        private const val JA = """{"duration":0,"delay":0}"""
        /** O.S. que já teve o mergulho do começo (ao voltar para a tela, vai direto para a rua) */
        private var mergulhou = ""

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
    private lateinit var velocimetro: VelocimetroView
    private lateinit var topo: LinearLayout
    private lateinit var painel: LinearLayout
    private lateinit var lateral: LinearLayout
    private lateinit var tempo: TextView
    private lateinit var detalhe: TextView
    private lateinit var aviso: TextView
    private lateinit var btCentro: TextView
    private lateinit var btVoz: TextView
    private lateinit var btOpcoes: TextView
    private lateinit var btRapida: TextView
    private lateinit var rua: TextView
    private var maisRapida: NavigationRoute? = null
    private var olhouRapida = 0L
    private lateinit var btCheckin: TextView

    private lateinit var camera: NavigationCamera
    private lateinit var visao: MapboxNavigationViewportDataSource
    private lateinit var manobraApi: MapboxManeuverApi
    private lateinit var linhaApi: MapboxRouteLineApi
    private lateinit var linhaView: MapboxRouteLineView
    private val setaApi = MapboxRouteArrowApi()
    private lateinit var setaView: MapboxRouteArrowView
    private lateinit var voz: VozNavegacao
    private val velocidadeApi = MapboxSpeedInfoApi()
    private val distancia: DistanceFormatterOptions by lazy {
        DistanceFormatterOptions.Builder(this).locale(ptBr).unitType(UnitType.METRIC).build()
    }
    private val posicao = NavigationLocationProvider()

    // imersão
    private val cam = CameraImersiva()
    private var kmh = 0.0
    private var ateManobra = Double.MAX_VALUE
    private var luzAtual = "day"
    private var olhouLuz = 0L
    private var sem3d = false
    private var andando = false
    private var rumoDaRota: Double? = null   // para onde a rota vai no ponto em que o técnico está
    private var ultima: LocationMatcherResult? = null
    private var rumoDoIcone = 0.0
    private var alturaDaChapa = 0.0          // símbolo e seta: chapa que vira a face para a câmera (dp acima do chão; 0 = veículo)
    private var flutua = false
    private var semTransicao = false
    private var seguindo = false
    private var vaiMergulhar = false
    private val deitado get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    private var recorteEsq = 0   // câmera do celular ou barra na lateral, com ele deitado
    private var recorteDir = 0

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    // ---------- voz ----------
    private val aoFalar = VoiceInstructionsObserver { voz.falar(it.announcement()) }

    // ---------- posição ----------
    private val aoMover = object : LocationObserver {
        override fun onNewRawLocation(rawLocation: Location) {
            // a primeira posição já serve para pedir a rota
            if (!pediuRota) pedirRota(rawLocation)
        }

        override fun onNewLocationMatcherResult(locationMatcherResult: LocationMatcherResult) {
            val l = locationMatcherResult.enhancedLocation
            kmh = (l.speed?.takeIf { it.isFinite() } ?: 0.0) * 3.6
            ultima = locationMatcherResult
            mostrarPosicao(locationMatcherResult)
            verSeAnda()
            velocimetro.mostrar(kmh.roundToInt(), velocidadeApi.updatePostedAndCurrentSpeed(locationMatcherResult, distancia)?.postedSpeed)
            acompanharSol(l.latitude, l.longitude)
            mostrarRua(locationMatcherResult.road.components.firstOrNull { it.text.isNotBlank() }?.text)
            if (!pediuRota) pedirRota(l)
        }
    }

    /** parado ou bem devagar o GPS não sabe para que lado o carro está virado: ícone e câmera seguem a direção da rota */
    private fun mostrarPosicao(r: LocationMatcherResult) {
        val rota = rumoDaRota
        if (rota != null && kmh < 8) {
            val l = r.enhancedLocation.toBuilder().bearing(rota).build()
            posicao.changePosition(location = l, keyPoints = emptyList())
            visao.onLocationChanged(l)
        } else {
            posicao.changePosition(location = r.enhancedLocation, keyPoints = r.keyPoints)
            visao.onLocationChanged(r.enhancedLocation)
        }
        moverCamera()
    }

    /** começou a andar: a navegação volta sozinha, mesmo que o técnico tenha mexido no mapa */
    private fun verSeAnda() {
        val agora = kmh >= 5 || (andando && kmh >= 2)
        if (agora && !andando && !seguindo && temRota && !chegou) camera.requestNavigationCameraToFollowing()
        andando = agora
    }

    /** direção da rota no ponto em que o técnico está; só faz falta devagar */
    private fun olharRumoDaRota(p: RouteProgress) {
        val antes = rumoDaRota
        val passo = p.currentLegProgress?.currentStepProgress
        val pontos = passo?.stepPoints
        rumoDaRota = if (p.currentState == RouteProgressState.OFF_ROUTE || kmh >= 12) null
            else if (passo == null || pontos == null) antes
            else Rumo.naLinha(pontos.map { doubleArrayOf(it.longitude(), it.latitude()) }, passo.distanceTraveled + 2.0) ?: antes
        if (antes == null && rumoDaRota != null) ultima?.let { mostrarPosicao(it) }
    }

    // ---------- progresso ----------
    private val aoProgredir = RouteProgressObserver { p ->
        ateManobra = p.currentLegProgress?.currentStepProgress?.distanceRemaining?.toDouble() ?: Double.MAX_VALUE
        visao.onRouteProgressChanged(p)
        visao.evaluate()
        olharRumoDaRota(p)
        linhaApi.updateWithRouteProgress(p) { v -> mapa.mapboxMap.style?.let { linhaView.renderRouteLineUpdate(it, v) } }
        mapa.mapboxMap.style?.let { setaView.renderManeuverUpdate(it, setaApi.addUpcomingManeuverArrow(p)) }
        if (!chegou) {
            val m = manobraApi.getManeuvers(p)
            m.fold({ e -> Log.w(TAG, "manobra: ${e.errorMessage}") }, {
                manobra.visibility = View.VISIBLE
                aviso.visibility = View.GONE
                manobra.renderManeuvers(m)
            })
            mostrarTempo(p)
            procurarMaisRapida()
        }
    }

    /** o trecho já percorrido some atrás do veículo */
    private val aoAndar = OnIndicatorPositionChangedListener { ponto ->
        val v = linhaApi.updateTraveledRouteLine(ponto)
        mapa.mapboxMap.style?.let { linhaView.renderRouteLineUpdate(it, v) }
    }

    // ---------- imersão ----------
    private fun visaoEscolhida() = when (ajuste("visao", "imersiva")) {
        "alta" -> CameraImersiva.Visao.ALTA
        "cima" -> CameraImersiva.Visao.DE_CIMA
        else -> CameraImersiva.Visao.IMERSIVA
    }

    private fun moverCamera(direto: Boolean = false) {
        cam.passo(visaoEscolhida(), kmh, ateManobra, direto)
        visao.followingZoomPropertyOverride(cam.zoom)
        visao.followingPitchPropertyOverride(cam.inclinacao)
        visao.evaluate()
    }

    /** começo da viagem: mostra a rota inteira e desce até a rua */
    private fun mergulhar() {
        if (mergulhou == osId) { camera.requestNavigationCameraToFollowing(); return }
        mergulhou = osId
        camera.requestNavigationCameraToOverview(NavigationCameraTransitionOptions.Builder().maxDuration(1200L).build())
        mapa.postDelayed({
            if (!isFinishing) camera.requestNavigationCameraToFollowing(NavigationCameraTransitionOptions.Builder().maxDuration(2800L).build())
        }, 2800L)
    }

    /** mexeu no mapa ou abriu "Ver rota" andando: a câmera volta sozinha em 6 s (parado, volta quando começar a andar: verSeAnda) */
    private val voltarParaRua = Runnable {
        if (!isFinishing && temRota && !chegou && !seguindo && andando) camera.requestNavigationCameraToFollowing()
    }

    /** esconde as barras do Android; passar o dedo da borda mostra de novo por alguns segundos */
    private fun telaCheia() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) telaCheia()
    }

    private val esconderOpcoes = Runnable {
        lateral.animate().alpha(0f).setDuration(350L).withEndAction { lateral.visibility = View.GONE }.start()
    }

    private fun mostrarOpcoes() {
        lateral.removeCallbacks(esconderOpcoes)
        lateral.animate().cancel()
        lateral.visibility = View.VISIBLE
        lateral.alpha = 1f
        // com o leitor de tela ligado os botões ficam sempre à vista
        val leitor = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        if (!leitor.isTouchExplorationEnabled) lateral.postDelayed(esconderOpcoes, 7000L)
    }

    private fun alternarOpcoes() {
        if (lateral.visibility == View.VISIBLE) { lateral.removeCallbacks(esconderOpcoes); esconderOpcoes.run() } else mostrarOpcoes()
    }

    private val aoGirar = OnIndicatorBearingChangedListener { rumo -> rumoDoIcone = rumo; acertarModelos() }

    /**
     * A cada quadro: o símbolo e a seta viram a face para a câmera (nunca aparecem pelas costas) e o símbolo flutua de leve
     * enquanto anda; o pino do destino fica em pé, de frente.
     */
    private fun acertarModelos() {
        val estilo = mapa.mapboxMap.style ?: return
        val vista = mapa.mapboxMap.cameraState
        val metros = metrosPorPonto(vista.zoom)
        val onda = if (andando) 2.5 * (1 + sin(SystemClock.uptimeMillis() / 350.0)) else 0.0
        val icone = LocationComponentConstants.MODEL_LAYER
        if (alturaDaChapa > 0 && !sem3d && estilo.styleLayerExists(icone)) {
            if (!semTransicao) {
                semTransicao = true
                estilo.setStyleLayerProperty(icone, "model-translation-transition", Value.valueOf(hashMapOf("duration" to Value.valueOf(0L), "delay" to Value.valueOf(0L))))
            }
            val giro = Rumo.inclinar(rumoDoIcone, vista.bearing, vista.pitch)
            medida(estilo, icone, "model-rotation", giro[0], giro[1], 0.0)
            medida(estilo, icone, "model-translation", 0.0, 0.0, (alturaDaChapa + if (flutua) onda else 0.0) * metros)
        }
        if (estilo.styleLayerExists(PINO)) {
            medida(estilo, PINO, "model-rotation", 90.0 - vista.pitch, 0.0, vista.bearing)
            medida(estilo, PINO, "model-translation", 0.0, 0.0, onda * metros)
        }
    }

    private fun medida(estilo: Style, camada: String, nome: String, x: Double, y: Double, z: Double) {
        estilo.setStyleLayerProperty(camada, nome, Value.valueOf(listOf(Value.valueOf(x), Value.valueOf(y), Value.valueOf(z))))
    }

    /** pino 3D em pé no destino: dá para ver de longe quando entra na rua certa */
    private fun colocarPino(estilo: Style) {
        estilo.addStyleModel(PINO, "asset://navegacao/destino.glb")
        val fonte = """{"type":"geojson","data":{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":[${destino.longitude()},${destino.latitude()}]}}}"""
        val camada = """{"id":"$PINO","type":"model","slot":"top","source":"$PINO","layout":{"model-id":"$PINO"},"paint":{"model-scale":${escalaDoModelo(15.0)},"model-emissive-strength":${brilho()},"model-rotation-transition":$JA,"model-translation-transition":$JA}}"""
        Value.fromJson(fonte).value?.let { estilo.addStyleSource(PINO, it) }
        Value.fromJson(camada).value?.let { v -> estilo.addStyleLayer(v, null).error?.let { Log.w(TAG, "pino: $it") } }
    }

    /** quantos metros cabem em 1 ponto da tela, no zoom z */
    private fun metrosPorPonto(z: Double) = 78271.516964 * cos(Math.toRadians(destino.latitude())) / 2.0.pow(z)

    /** nome da rua em que o técnico está, logo acima do painel */
    private fun mostrarRua(nome: String?) {
        if (nome.isNullOrBlank() || !temRota || chegou) { rua.visibility = View.GONE; return }
        if (rua.text.toString() != nome) rua.text = nome
        rua.visibility = View.VISIBLE
    }

    /** a Mapbox acompanha as rotas alternativas com o trânsito: oferece a que economiza 2 minutos ou mais */
    private fun procurarMaisRapida() {
        val agora = System.currentTimeMillis()
        if (agora - olhouRapida < 15000L) return
        olhouRapida = agora
        val rotas = navegacao.getNavigationRoutes()
        val total = rotas.firstOrNull()?.directionsRoute?.duration() ?: return
        val melhor = navegacao.getAlternativeMetadataFor(rotas).minByOrNull { it.infoFromStartOfPrimary.duration }
        val ganho = if (melhor == null) 0 else ((total - melhor.infoFromStartOfPrimary.duration) / 60.0).toInt()
        if (melhor != null && ganho >= 2) {
            maisRapida = melhor.navigationRoute
            btRapida.text = "Rota $ganho min mais rápida · Usar"
            btRapida.visibility = View.VISIBLE
        } else { maisRapida = null; btRapida.visibility = View.GONE }
    }

    private fun usarMaisRapida() {
        val nova = maisRapida ?: return
        maisRapida = null
        btRapida.visibility = View.GONE
        navegacao.setNavigationRoutes(listOf(nova) + navegacao.getNavigationRoutes().filter { it.id != nova.id })
        camera.requestNavigationCameraToFollowing()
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
            if (vaiMergulhar) { vaiMergulhar = false; mergulhar() }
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
            rua.visibility = View.GONE
            btRapida.visibility = View.GONE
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
                .alternatives(true)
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
                    vaiMergulhar = true
                    navegacao.setNavigationRoutes(routes)
                    mostrarOpcoes()
                }
            }
        )
    }

    // ---------- tela ----------
    private val corFundo get() = if (escuro) Color.parseColor("#F20F1B2D") else Color.parseColor("#F7FFFFFF")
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
        manobra = MapboxManeuverView(this).apply {
            visibility = View.GONE
            updateManeuverViewOptions(ManeuverViewOptions.Builder().maneuverBackgroundColor(R.color.nav_manobra)
                .subManeuverBackgroundColor(R.color.nav_manobra_seguinte).upcomingManeuverBackgroundColor(R.color.nav_manobra_seguinte).build())
        }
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
        val btPersonalizar = botao("Personalizar", corFundo, corTexto) { personalizar() }
        listOf(btVoz, btPersonalizar, btRota).forEach { b ->
            b.elevation = dp(4).toFloat()
            lateral.addView(b, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { bottomMargin = dp(10) })
        }
        lateral.visibility = View.GONE
        raiz.addView(lateral, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.END or Gravity.BOTTOM).apply { marginEnd = dp(12) })

        velocimetro = VelocimetroView(this)
        raiz.addView(velocimetro, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.START or Gravity.BOTTOM).apply { marginStart = dp(10) })

        painel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(10).toFloat()
        }
        btCentro = botao("Voltar para a navegação", Color.parseColor("#2563EB"), Color.WHITE) { camera.requestNavigationCameraToFollowing() }
            .apply { visibility = View.GONE }
        rua = TextView(this).apply {
            textSize = 15f; setTextColor(corTexto); typeface = android.graphics.Typeface.DEFAULT_BOLD
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = Gravity.CENTER; visibility = View.GONE
            setPadding(0, 0, 0, dp(8))
        }
        painel.addView(rua, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        btRapida = botao("", Color.parseColor("#0F7A55"), Color.WHITE) { usarMaisRapida() }.apply { visibility = View.GONE }
        painel.addView(btRapida, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(10) })
        painel.addView(btCentro, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(10) })
        val linha = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tempo = TextView(this).apply { text = nomeDestino; textSize = 24f; setTextColor(corTexto); typeface = android.graphics.Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        detalhe = TextView(this).apply { text = intent.getStringExtra("endereco") ?: ""; textSize = 15f; setTextColor(corApoio); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
        textos.addView(tempo)
        textos.addView(detalhe)
        linha.addView(textos, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(12) })
        btOpcoes = botao("⋮", if (escuro) Color.parseColor("#24344C") else Color.parseColor("#E2E8F0"), corTexto) { alternarOpcoes() }.apply {
            textSize = 22f
            minWidth = dp(48)
            setPadding(0, 0, 0, 0)
            contentDescription = "Opções da navegação"
        }
        linha.addView(btOpcoes, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(10) })
        linha.addView(botao("Sair", Color.parseColor("#B91C1C"), Color.WHITE) { encerrar("saiu") })
        painel.addView(linha)
        btCheckin = botao("Fazer check-in", Color.parseColor("#0F7A55"), Color.WHITE) { encerrar("checkin") }.apply { visibility = View.GONE }
        painel.addView(btCheckin, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        raiz.addView(painel, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))

        ViewCompat.setOnApplyWindowInsetsListener(raiz) { _, w ->
            val s = w.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            recorteEsq = s.left
            recorteDir = s.right
            topo.setPadding(s.left + dp(12), s.top + dp(10), if (deitado) 0 else s.right + dp(12), 0)
            painel.setPadding(s.left + dp(18), dp(16), if (deitado) dp(18) else s.right + dp(18), s.bottom + dp(16))
            organizar()
            WindowInsetsCompat.CONSUMED
        }
        painel.addOnLayoutChangeListener { _, _, t, _, b, _, ot, _, ob -> if (b - t != ob - ot) painel.post { ajustarMargens() } }
        return raiz
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ViewCompat.requestApplyInsets(painel)
        organizar()
    }

    /** celular deitado: a manobra e o painel ficam numa coluna à esquerda e o mapa aparece inteiro à direita */
    private fun organizar() {
        val larg = if (deitado) recorteEsq + min(dp(380), (resources.displayMetrics.widthPixels * 0.42).roundToInt()) else MATCH_PARENT
        listOf(topo, painel).forEach { v -> (v.layoutParams as FrameLayout.LayoutParams).let { it.width = larg; v.layoutParams = it } }
        val r = dp(22).toFloat()
        painel.background = GradientDrawable().apply {
            setColor(corFundo)
            cornerRadii = floatArrayOf(if (deitado) 0f else r, if (deitado) 0f else r, r, r, 0f, 0f, 0f, 0f)
        }
        painel.post { ajustarMargens() }
    }

    /** a câmera, o logo e os créditos da Mapbox ficam livres do painel e da faixa da manobra */
    private fun ajustarMargens() {
        if (!::visao.isInitialized) return
        val baixo = if (deitado) 0 else painel.height
        val coluna = if (deitado) painel.width else 0
        // o veículo fica no terço de baixo da tela: sobra rua e horizonte pela frente
        visao.followingPadding = margens(if (deitado) dp(60) else dp(190), coluna + dp(40), baixo + dp(if (deitado) 64 else 88), dp(40))
        visao.overviewPadding = margens(if (deitado) dp(40) else dp(190), coluna + dp(50), baixo + dp(if (deitado) 50 else 40), dp(50))
        visao.evaluate()
        (velocimetro.layoutParams as FrameLayout.LayoutParams).let { it.marginStart = coluna + dp(10); it.bottomMargin = baixo + dp(32); velocimetro.layoutParams = it }
        (lateral.layoutParams as FrameLayout.LayoutParams).let { it.marginEnd = recorteDir + dp(12); it.bottomMargin = baixo + dp(4); lateral.layoutParams = it }
        mapa.logo.updateSettings { marginLeft = (coluna + dp(4)).toFloat(); marginBottom = (baixo + dp(8)).toFloat() }
        mapa.attribution.updateSettings { marginLeft = (coluna + dp(92)).toFloat(); marginBottom = (baixo + dp(8)).toFloat() }
    }

    private fun margens(cima: Int, esq: Int, baixo: Int, dir: Int) = EdgeInsets(cima.toDouble(), esq.toDouble(), baixo.toDouble(), dir.toDouble())

    override fun onCreate(savedInstanceState: Bundle?) {
        // o token precisa existir antes de o mapa nascer
        val token = intent.getStringExtra("token") ?: ""
        MapboxOptions.accessToken = token
        super.onCreate(savedInstanceState)
        osId = intent.getStringExtra("id") ?: ""
        nomeDestino = intent.getStringExtra("nome") ?: ""
        destino = Point.fromLngLat(intent.getDoubleExtra("lng", 0.0), intent.getDoubleExtra("lat", 0.0))
        luzAtual = luzEscolhida(destino.latitude(), destino.longitude())
        escuro = intent.getBooleanExtra("escuro", true) || luzAtual == "night" || luzAtual == "dusk"   // à noite, nada de painel branco no rosto
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        setContentView(montarTela())
        telaCheia()

        visao = MapboxNavigationViewportDataSource(mapa.mapboxMap)
        visao.options.followingFrameOptions.apply {
            defaultPitch = 70.0
            pitchNearManeuvers.enabled = false              // sem isto o mapa deita (2D) perto das curvas
            maximizeViewableGeometryWhenPitchZero = false   // na visão de cima o veículo continua embaixo
            bearingSmoothing.maxBearingAngleDiff = 20.0     // a câmera acompanha a frente do veículo
        }
        moverCamera(true)
        camera = NavigationCamera(mapa.mapboxMap, mapa.camera, visao)
        mapa.camera.addCameraAnimationsLifecycleListener(NavigationBasicGesturesHandler(camera))
        camera.registerNavigationCameraStateChangeObserver { e ->
            seguindo = e == NavigationCameraState.FOLLOWING || e == NavigationCameraState.TRANSITION_TO_FOLLOWING
            btCentro.visibility = if (seguindo || !temRota || chegou) View.GONE else View.VISIBLE
            mapa.removeCallbacks(voltarParaRua)
            if (!seguindo) mapa.postDelayed(voltarParaRua, 6000L)
        }

        manobraApi = MapboxManeuverApi(MapboxDistanceFormatter(distancia))
        voz = VozNavegacao(this)
        linhaApi = MapboxRouteLineApi(MapboxRouteLineApiOptions.Builder().vanishingRouteLineEnabled(true).build())
        // no Mapbox Standard a rota entra no "slot" do meio: por cima das ruas e por baixo dos prédios e nomes
        // e com um brilho em volta; o que fica atrás do veículo ou de um prédio aparece só de leve
        linhaView = MapboxRouteLineView(MapboxRouteLineViewOptions.Builder(this).slotName("middle").lineDepthOcclusionFactor(0.85)
            .routeLineBlurEnabled(true).routeLineBlurWidth(16.0).routeLineBlurOpacity(0.5)
            .originWaypointIcon(R.drawable.nav_vazio).build())   // na partida já está o ícone do técnico
        setaView = MapboxRouteArrowView(RouteArrowOptions.Builder(this).withSlotName("middle").build())

        mapa.scalebar.enabled = false
        mapa.compass.enabled = false
        mapa.location.apply {
            setLocationProvider(posicao)
            puckBearingEnabled = true
            enabled = true
            addOnIndicatorPositionChangedListener(aoAndar)
            addOnIndicatorBearingChangedListener(aoGirar)
        }
        aplicarIcone()
        // o modelo 3D não abriu neste celular: volta para o ícone plano (nunca fica sem ícone)
        mapa.mapboxMap.subscribeMapLoadingError { e ->
            if (!sem3d && e.message.contains(".glb", true) && !e.message.contains("destino", true)) { Log.w(TAG, "modelo 3D: ${e.message}"); sem3d = true; aplicarIcone() }
        }
        mapa.mapboxMap.subscribeCameraChanged { acertarModelos() }
        mapa.gestures.addOnMapClickListener { mostrarOpcoes(); false }
        mapa.mapboxMap.setCamera(CameraOptions.Builder().center(destino).zoom(14.0).pitch(45.0).build())
        mapa.mapboxMap.loadStyle(Style.STANDARD) { estilo ->
            aplicarLuz()
            aplicarLugares()
            colocarPino(estilo)
            linhaView.initializeLayers(estilo)
            linhaApi.getRouteDrawData { v -> linhaView.renderRouteDrawData(estilo, v) }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = encerrar("saiu")
        })
        if (!token.startsWith("pk.")) falhar("token", null)
        else mapa.postDelayed({ if (!temRota && !isFinishing) falhar("tempo", null) }, 45000L)
    }

    /** luz do mapa: a escolhida em Personalizar ou a do sol, no lugar em que o técnico está */
    private fun luzEscolhida(lat: Double, lng: Double) = ajuste("luz", "auto").let { if (it == "auto") LuzDoSol.luz(lat, lng, System.currentTimeMillis()) else it }

    private fun acompanharSol(lat: Double, lng: Double) {
        val agora = System.currentTimeMillis()
        if (agora - olhouLuz < 120000L) return
        olhouLuz = agora
        val nova = luzEscolhida(lat, lng)
        if (nova != luzAtual) { luzAtual = nova; aplicarLuz(); aplicarIcone() }
    }

    private fun alternarVoz() {
        mudo = !mudo
        voz.muda = mudo
        btVoz.text = if (mudo) "Voz desligada" else "Voz ligada"
    }

    // ---------- personalizar (guardado por usuário, neste celular) ----------
    private val ajustes by lazy { getSharedPreferences("ubetec_nav_" + (intent.getStringExtra("usuario") ?: ""), Context.MODE_PRIVATE) }
    private fun ajuste(k: String, padrao: String) = ajustes.getString(k, padrao) ?: padrao
    private fun guardar(k: String, v: String) { ajustes.edit().putString(k, v).apply() }

    /** o ícone em 3D mantém o tamanho na tela em qualquer zoom (metros por unidade do modelo, zoom a zoom) */
    private fun escalaDoModelo(pontosPorUnidade: Double): String {
        val e = { z: Double -> String.format(Locale.US, "[\"literal\",[%1$.8f,%1$.8f,%1$.8f]]", pontosPorUnidade * metrosPorPonto(z)) }
        return "[\"interpolate\",[\"exponential\",0.5],[\"zoom\"],10,${e(10.0)},20,${e(20.0)}]"
    }

    private fun aplicarIcone() {
        val icone = ajuste("icone", "ubetec").takeIf { it in IconeNavegacao.ICONES } ?: "ubetec"
        val cor = ajuste("cor", "azul").takeIf { it in IconeNavegacao.CORES } ?: "azul"
        alturaDaChapa = when (icone) { "ubetec" -> 31.0; "seta" -> 24.0; else -> 0.0 }
        flutua = icone == "ubetec" && ajuste("movimento", "sim") == "sim"
        semTransicao = false
        mapa.location.updateSettings {
            if (sem3d) {
                locationPuck = LocationPuck2D(bearingImage = ImageHolder.from(IconeNavegacao.desenhar(icone, cor, dp(58))))
                pulsingEnabled = true
                pulsingColor = IconeNavegacao.cor(cor)
            } else {
                pulsingEnabled = false
                locationPuck = LocationPuck3D(
                    modelUri = "asset://navegacao/${icone}_$cor.glb",
                    modelScaleExpression = escalaDoModelo(IconeNavegacao.PONTOS_POR_UNIDADE[icone] ?: 19.0),
                    modelTranslation = listOf(0f, 0f, (alturaDaChapa * metrosPorPonto(mapa.mapboxMap.cameraState.zoom)).toFloat()),
                    modelRotation = listOf(if (alturaDaChapa > 0) -34f else 0f, 0f, 0f),   // os modelos já nascem virados para a frente
                    modelScaleMode = ModelScaleMode.MAP,
                    modelEmissiveStrength = brilho()
                )
            }
        }
        acertarModelos()
    }

    private fun aplicarLuz() {
        val estilo = mapa.mapboxMap.style ?: return
        estilo.setStyleImportConfigProperty("basemap", "lightPreset", Value.valueOf(luzAtual))
        if (estilo.styleLayerExists(PINO)) estilo.setStyleLayerProperty(PINO, "model-emissive-strength", Value.valueOf(brilho().toDouble()))
    }

    /** luz própria dos modelos 3D: mais forte quando o mapa escurece */
    private fun brilho() = when (luzAtual) { "day" -> 0.25f; "dawn" -> 0.45f; "dusk" -> 0.55f; else -> 0.8f }

    /** comércios e pontos de ônibus: escondidos por padrão, para sobrar a rua; prédios em 3D: à vista por padrão */
    private fun aplicarLugares() {
        val mostrar = Value.valueOf(ajuste("lugares", "nao") == "sim")
        mapa.mapboxMap.style?.apply {
            setStyleImportConfigProperty("basemap", "showPointOfInterestLabels", mostrar)
            setStyleImportConfigProperty("basemap", "showTransitLabels", mostrar)
            setStyleImportConfigProperty("basemap", "show3dObjects", Value.valueOf(ajuste("predios", "sim") == "sim"))
        }
    }

    private val VISOES = linkedMapOf("imersiva" to "Imersiva, perto da rua", "alta" to "Do alto, inclinada", "cima" to "De cima, sem inclinar")
    private val LUZES = linkedMapOf("auto" to "Automática, pelo sol", "day" to "Dia", "dawn" to "Amanhecer", "dusk" to "Entardecer", "night" to "Noite")
    private val LUGARES = linkedMapOf("nao" to "Esconder", "sim" to "Mostrar")
    private val PREDIOS = linkedMapOf("sim" to "Mostrar", "nao" to "Esconder, mapa mais leve")
    private val MOVIMENTOS = linkedMapOf("sim" to "Flutuando", "nao" to "Parado")

    private fun escolher(titulo: String, chave: String, padrao: String, opcoes: Map<String, String>, figura: ((String) -> Bitmap)? = null, depois: () -> Unit) {
        val ks = opcoes.keys.toList()
        val lista = object : ArrayAdapter<String>(this, android.R.layout.select_dialog_singlechoice, opcoes.values.toList()) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                if (figura != null && v is TextView) v.setCompoundDrawablesRelativeWithIntrinsicBounds(v.compoundDrawablesRelative[0], null, BitmapDrawable(resources, figura(ks[position])), null)
                return v
            }
        }
        AlertDialog.Builder(this).setTitle(titulo)
            .setSingleChoiceItems(lista, ks.indexOf(ajuste(chave, padrao))) { d, i -> guardar(chave, ks[i]); depois(); d.dismiss() }
            .setNegativeButton("Voltar") { _, _ -> personalizar() }.show()
    }

    private fun personalizar() {
        val icone = ajuste("icone", "ubetec")
        val cor = ajuste("cor", "azul")
        val itens = arrayListOf<Pair<String, () -> Unit>>(
            "Meu ícone: ${IconeNavegacao.ICONES[icone]}" to { escolher("Meu ícone", "icone", "ubetec", IconeNavegacao.ICONES, { IconeNavegacao.desenhar(it, cor, dp(40)) }) { aplicarIcone() } },
            "Cor: ${IconeNavegacao.NOMES_CORES[cor]}" to { escolher("Cor do ícone", "cor", "azul", IconeNavegacao.NOMES_CORES, { IconeNavegacao.desenhar(icone, it, dp(40)) }) { aplicarIcone() } },
            "Câmera: ${VISOES[ajuste("visao", "imersiva")]}" to { escolher("Câmera", "visao", "imersiva", VISOES) { moverCamera(true); camera.requestNavigationCameraToFollowing() } },
            "Luz do mapa: ${LUZES[ajuste("luz", "auto")]}" to { escolher("Luz do mapa", "luz", "auto", LUZES) { luzAtual = luzEscolhida(destino.latitude(), destino.longitude()); olhouLuz = 0L; aplicarLuz(); aplicarIcone() } },
            "Comércios no mapa: ${LUGARES[ajuste("lugares", "nao")]}" to { escolher("Comércios e pontos de ônibus no mapa", "lugares", "nao", LUGARES) { aplicarLugares() } },
            "Prédios em 3D: ${PREDIOS[ajuste("predios", "sim")]}" to { escolher("Prédios em 3D", "predios", "sim", PREDIOS) { aplicarLugares() } },
            "Trocar a voz" to { trocarVoz() })
        if (icone == "ubetec") itens.add(2, "Movimento do símbolo: ${MOVIMENTOS[ajuste("movimento", "sim")]}" to { escolher("Movimento do símbolo", "movimento", "sim", MOVIMENTOS) { aplicarIcone() } })
        AlertDialog.Builder(this).setTitle("Personalizar a navegação")
            .setItems(itens.map { it.first }.toTypedArray()) { _, i -> itens[i].second() }
            .setNegativeButton("Fechar", null).show()
    }

    private fun trocarVoz() {
        if (mudo) alternarVoz()
        val qual = voz.trocar()
        AlertDialog.Builder(this).setTitle(if (qual == null) "Só há uma voz neste celular" else "Voz $qual")
            .setPositiveButton("Usar esta", null)
            .apply { if (qual != null) setNeutralButton("Ouvir outra") { _, _ -> trocarVoz() } }.show()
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
        mapa.removeCallbacks(voltarParaRua)
        lateral.removeCallbacks(esconderOpcoes)
        mapa.location.removeOnIndicatorPositionChangedListener(aoAndar)
        mapa.location.removeOnIndicatorBearingChangedListener(aoGirar)
        super.onDestroy()
        manobraApi.cancel()
        linhaApi.cancel()
        linhaView.cancel()
        voz.encerrar()
    }
}

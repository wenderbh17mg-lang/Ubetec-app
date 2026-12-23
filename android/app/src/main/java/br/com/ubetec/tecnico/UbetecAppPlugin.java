package br.com.ubetec.tecnico;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.content.Context;
import android.provider.Settings;
import android.view.Window;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import androidx.core.content.FileProvider;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/**
 * Ponte do app UBETEC com a plataforma (window.Capacitor.Plugins.UbetecApp):
 *  - bordas(): altura da barra de status/gestos em pixels de CSS;
 *  - barras({escuroTopo, escuroBase}): ícones claros ou escuros nas barras, conforme o tema da tela;
 *  - info(): versão do app e se o Firebase (avisos com o app fechado) está incluído nesta versão;
 *  - abrirAjustesAvisos(): abre os ajustes de notificação do UBETEC no Android;
 *  - atualizar({url}): v1.4 — baixa a versão nova do app (evento "atualizacao" com o progresso) e abre o
 *    instalador do Android. Se o Android ainda não deixa o UBETEC instalar apps, abre o ajuste e devolve
 *    {permissao:false}. Só aceita endereços https do GitHub (onde as versões são publicadas).
 *  - v1.6: ativo() → {ligado, bateriaLivre}; sempreAtivo({ligado}) liga/desliga o "UBETEC ativo" em segundo plano;
 *    liberarBateria() abre o pedido do Android para não restringir a bateria do UBETEC.
 *  - v1.8: barras() também recebe corTopo/corBase ("#RRGGBB") para pintar as faixas fora da área segura.
 *  - v1.7: vibrar({padrao:[vibra, pausa, vibra…] em ms, forca:1–255}) vibra o celular com a intensidade escolhida
 *    nos "Sons e avisos" da plataforma (o navegador do app não vibrava: faltava a permissão VIBRATE).
 *  - v1.9: botão flutuante (igual Uber/99) — bolha() → {suportado, permissao, ligada, modo, sessao, atividade};
 *    bolhaConfig({ligada, modo:"atividade"|"sempre"}); bolhaSessao({ativa, atividade}) (técnico logado / em expediente
 *    ou atividade); bolhaPermissao() abre o ajuste "Sobrepor a outros apps" do Android; bolhaPular() = a próxima saída é
 *    para uma tela do próprio app (escolher arquivo/galeria) e não mostra a bolinha. Ao voltar para o app, avisa a
 *    página com o evento "voltou" ({bolhaPermissao}) para a tela atualizar sozinha (e "saiu" ao sair da frente).
 *  - v1.10: voz do próprio Android (o navegador do app não tem reconhecimento nem síntese de voz) — vozInfo() →
 *    {reconhecer, falar, microfone}; ouvir({sessao, idioma, parciais, alternativas, silencioMs}) → {sessao, texto,
 *    alternativas, erro?} com os eventos "vozParcial" ({sessao, texto}) e "vozEstado" ({sessao, estado}); pararOuvir()
 *    (entrega o que ouviu), cancelarOuvir(); falar({texto, idioma, velocidade, tom, volume}) → {ok, erro?} quando
 *    termina; calar(); abrirAjustesApp() abre os ajustes do UBETEC no Android (microfone bloqueado). Ver VozAndroid.
 *  - v1.12: navegar({token, id, lat, lng, nome, endereco, escuro, api, chave}) abre a navegação 3D da Mapbox (NavegacaoActivity);
 *    api e chave = endereço da plataforma e login de quem dirige, para os alertas na via (radares, obras e avisos);
 *    evento "navegacao" ({tipo: "chegou"|"checkin"|"saiu"|"erro", id, motivo?}).
 */
@CapacitorPlugin(
    name = "UbetecApp",
    permissions = { @Permission(alias = "microfone", strings = { Manifest.permission.RECORD_AUDIO }) }
)
public class UbetecAppPlugin extends Plugin {

    // ---------- v1.12: navegação 3D nativa da Mapbox ----------
    private static volatile UbetecAppPlugin atual;

    @Override
    public void load() { atual = this; }

    /** avisa a página de fora do plugin; guardado (retain) se ela ainda não estiver ouvindo */
    static void avisar(String evento, JSObject dados) {
        UbetecAppPlugin p = atual;
        if (p != null) p.notifyListeners(evento, dados, true);
    }

    /** navegar({token, id, lat, lng, nome, endereco, escuro, api, chave}) abre a NavegacaoActivity; o resto vem no evento "navegacao". */
    @PluginMethod
    public void navegar(PluginCall call) {
        String token = call.getString("token", "");
        Double lat = call.getDouble("lat"), lng = call.getDouble("lng");
        Activity a = getActivity();
        if (a == null || token == null || !token.startsWith("pk.") || lat == null || lng == null) { call.reject("Dados da navegação incompletos."); return; }
        if (androidx.core.content.ContextCompat.checkSelfPermission(a, Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            call.reject("Sem permissão de localização precisa.", "SEM_GPS"); return;
        }
        android.os.Bundle d = new android.os.Bundle();
        d.putString("token", token);
        d.putString("id", call.getString("id", ""));
        d.putString("usuario", call.getString("usuario", ""));
        d.putString("nome", call.getString("nome", ""));
        d.putString("endereco", call.getString("endereco", ""));
        d.putDouble("lat", lat);
        d.putDouble("lng", lng);
        d.putBoolean("escuro", !Boolean.FALSE.equals(call.getBoolean("escuro", true)));
        d.putString("api", call.getString("api", ""));
        d.putString("chave", call.getString("chave", ""));
        a.runOnUiThread(() -> {
            BolhaService.ignorarProximaSaida = true;   // é uma tela do próprio app
            NavegacaoActivity.abrir(a, d);
            call.resolve();
        });
    }

    // ---------- v1.10: voz do próprio Android ----------
    private VozAndroid vozAndroid;

    private VozAndroid vozAndroid() {
        if (vozAndroid == null) vozAndroid = new VozAndroid(getContext(), (evento, dados) -> notifyListeners(evento, dados));
        return vozAndroid;
    }

    @PluginMethod
    public void vozInfo(PluginCall call) {
        JSObject r = new JSObject();
        r.put("reconhecer", vozAndroid().reconhecimentoDisponivel());
        r.put("falar", true);
        PermissionState st = getPermissionState("microfone");
        r.put("microfone", st == PermissionState.GRANTED ? "permitido" : st == PermissionState.DENIED ? "negado" : "perguntar");
        call.resolve(r);
    }

    @PluginMethod
    public void ouvir(PluginCall call) {
        if (getPermissionState("microfone") != PermissionState.GRANTED) {
            BolhaService.ignorarProximaSaida = true;   // a janela de permissão do Android não é uma saída do app
            requestPermissionForAlias("microfone", call, "microfoneRespondido");
            return;
        }
        vozAndroid().ouvir(call);
    }

    @PermissionCallback
    private void microfoneRespondido(PluginCall call) {
        if (getPermissionState("microfone") == PermissionState.GRANTED) {
            vozAndroid().ouvir(call);
            return;
        }
        JSObject r = new JSObject();
        Integer sessao = call.getInt("sessao", 0);
        r.put("sessao", sessao == null ? 0 : sessao.intValue());
        r.put("texto", "");
        r.put("alternativas", new JSArray());
        r.put("erro", "not-allowed");
        call.resolve(r);
    }

    @PluginMethod
    public void pararOuvir(PluginCall call) {
        vozAndroid().pararOuvir();
        call.resolve();
    }

    @PluginMethod
    public void cancelarOuvir(PluginCall call) {
        vozAndroid().cancelarOuvir();
        call.resolve();
    }

    @PluginMethod
    public void falar(PluginCall call) {
        vozAndroid().falar(call);
    }

    @PluginMethod
    public void calar(PluginCall call) {
        vozAndroid().calar();
        call.resolve();
    }

    /** v1.10: microfone negado de vez — abre os ajustes do UBETEC no Android (Permissões › Microfone). */
    @PluginMethod
    public void abrirAjustesApp(PluginCall call) {
        BolhaService.ignorarProximaSaida = true;
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) {
            call.reject("Não foi possível abrir os ajustes.");
        }
    }

    @PluginMethod
    public void bordas(PluginCall call) {
        call.resolve(MainActivity.bordasAtuais());
    }

    @PluginMethod
    public void barras(PluginCall call) {
        final boolean escuroTopo = Boolean.TRUE.equals(call.getBoolean("escuroTopo", false));
        final boolean escuroBase = Boolean.TRUE.equals(call.getBoolean("escuroBase", false));
        final Activity a = getActivity();
        if (a == null) { call.resolve(); return; }
        // v1.8: cores do topo e da base ("#RRGGBB") para pintar as faixas fora da área segura
        MainActivity.cores(corDe(call.getString("corTopo")), corDe(call.getString("corBase")));
        a.runOnUiThread(() -> {
            try {
                Window w = a.getWindow();
                WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
                c.setAppearanceLightStatusBars(!escuroTopo);
                c.setAppearanceLightNavigationBars(!escuroBase);
            } catch (Exception ignorado) { }
            call.resolve();
        });
    }

    private static Integer corDe(String hex) {
        try { return hex != null && hex.matches("#[0-9a-fA-F]{6}") ? android.graphics.Color.parseColor(hex) : null; } catch (Exception e) { return null; }
    }

    @PluginMethod
    public void info(PluginCall call) {
        JSObject r = new JSObject();
        try {
            PackageInfo p = getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0);
            r.put("versao", p.versionName);
            r.put("codigo", Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode);
        } catch (Exception e) {
            r.put("versao", "");
        }
        // o plugin do Google gera o recurso "google_app_id" quando o google-services.json entra no app
        int id = getContext().getResources().getIdentifier("google_app_id", "string", getContext().getPackageName());
        r.put("firebase", id != 0);
        r.put("android", Build.VERSION.SDK_INT);
        r.put("atualizador", true);   // v1.4: sabe baixar e instalar a versão nova
        r.put("sempreAtivo", true);   // v1.6: sabe ficar ativo em segundo plano
        r.put("vibrar", true);        // v1.7: sabe vibrar com intensidade
        r.put("areaSegura", true);    // v1.8: a plataforma fica dentro da área segura (bordas sempre 0)
        r.put("bolha", true);         // v1.9: sabe mostrar o botão flutuante
        r.put("bolhaPermissao", BolhaService.permitido(getContext()));
        r.put("cameraNativa", true);  // v1.9: <queries> de IMAGE_CAPTURE/VIDEO_CAPTURE no manifesto
        r.put("navegacao3d", true);   // v1.12: navegação 3D nativa da Mapbox
        r.put("voz", true);           // v1.10: ouvir e falar com a voz do próprio Android
        Vibrator vb = vibrador();
        r.put("temVibrador", vb != null && vb.hasVibrator());
        r.put("instalarPermitido", Build.VERSION.SDK_INT < 26 || getContext().getPackageManager().canRequestPackageInstalls());
        call.resolve(r);
    }

    @PluginMethod
    public void abrirAjustesAvisos(PluginCall call) {
        BolhaService.ignorarProximaSaida = true;
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= 26) {
                i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, getContext().getPackageName());
            } else {
                i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName()));
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) {
            call.reject("Não foi possível abrir os ajustes.");
        }
    }

    private Vibrator vibrador() {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager vm = (VibratorManager) getContext().getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                return vm != null ? vm.getDefaultVibrator() : null;
            }
            return (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Exception e) { return null; }
    }

    @PluginMethod
    public void vibrar(PluginCall call) {
        Vibrator vb = vibrador();
        if (vb == null || !vb.hasVibrator()) { call.reject("Este celular não tem motor de vibração."); return; }
        long[] tempos;
        try {
            com.getcapacitor.JSArray arr = call.getArray("padrao");
            int n = arr == null ? 0 : Math.min(arr.length(), 20);
            if (n == 0) tempos = new long[] { 0, 200 };
            else {
                tempos = new long[n + 1];
                tempos[0] = 0;   // começa já
                for (int i = 0; i < n; i++) tempos[i + 1] = Math.max(10, Math.min(2000, arr.getLong(i)));
            }
        } catch (Exception e) { tempos = new long[] { 0, 200 }; }
        int forca = Math.max(1, Math.min(255, call.getInt("forca", 170)));
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                int[] amps = new int[tempos.length];
                for (int i = 0; i < tempos.length; i++) amps[i] = (i % 2 == 1) ? (vb.hasAmplitudeControl() ? forca : VibrationEffect.DEFAULT_AMPLITUDE) : 0;
                vb.vibrate(VibrationEffect.createWaveform(tempos, amps, -1));
            } else {
                vb.vibrate(tempos, -1);
            }
            call.resolve();
        } catch (Exception e) {
            call.reject("Não foi possível vibrar.");
        }
    }

    @PluginMethod
    public void ativo(PluginCall call) {
        JSObject r = new JSObject();
        r.put("ligado", AtivoService.ligado(getContext()));
        r.put("bateriaLivre", MainActivity.bateriaLivre(getContext()));
        call.resolve(r);
    }

    @PluginMethod
    public void sempreAtivo(PluginCall call) {
        boolean v = !Boolean.FALSE.equals(call.getBoolean("ligado", true));
        AtivoService.definir(getContext(), v);
        JSObject r = new JSObject();
        r.put("ligado", v);
        call.resolve(r);
    }

    @PluginMethod
    public void liberarBateria(PluginCall call) {
        MainActivity.pedirBateria(getContext());
        call.resolve();
    }

    // ---------- v1.9: botão flutuante ----------
    @PluginMethod
    public void bolha(PluginCall call) {
        call.resolve(BolhaService.estado(getContext()));
    }

    @PluginMethod
    public void bolhaConfig(PluginCall call) {
        BolhaService.configurar(getContext(), call.getBoolean("ligada"), call.getString("modo"));
        call.resolve(BolhaService.estado(getContext()));
    }

    @PluginMethod
    public void bolhaSessao(PluginCall call) {
        BolhaService.sessao(getContext(), call.getBoolean("ativa"), call.getBoolean("atividade"));
        call.resolve(BolhaService.estado(getContext()));
    }

    @PluginMethod
    public void bolhaPermissao(PluginCall call) {
        JSObject r = BolhaService.estado(getContext());
        if (BolhaService.permitido(getContext())) { call.resolve(r); return; }
        BolhaService.ignorarProximaSaida = true;
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            r.put("abriu", true);
        } catch (Exception e) {
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                r.put("abriu", true);
            } catch (Exception ignorado) { r.put("abriu", false); }
        }
        call.resolve(r);
    }

    /** v1.9: a página vai abrir uma tela do próprio app (escolher arquivo, galeria…): sem bolinha nessa saída. */
    @PluginMethod
    public void bolhaPular(PluginCall call) {
        BolhaService.ignorarProximaSaida = true;
        call.resolve();
    }

    /** v1.9: o app voltou para a frente (ex.: depois do ajuste "Sobrepor a outros apps"): a página atualiza a tela. */
    @Override
    protected void handleOnResume() {
        super.handleOnResume();
        try {
            JSObject ev = new JSObject();
            ev.put("bolhaPermissao", BolhaService.permitido(getContext()));
            notifyListeners("voltou", ev);
        } catch (Exception ignorado) { }
    }

    /** v1.9: o app saiu da frente (Waze, Maps, ajustes…): a página anota a hora (para saber, na volta, se foi uma saída rápida). */
    @Override
    protected void handleOnPause() {
        super.handleOnPause();
        try { notifyListeners("saiu", new JSObject()); } catch (Exception ignorado) { }
        if (vozAndroid != null) vozAndroid.aoPausar();   // v1.10: fora da frente, o microfone para de ouvir
    }

    /** v1.10: fecha o reconhecedor e a voz do Android junto com o app. */
    @Override
    protected void handleOnDestroy() {
        super.handleOnDestroy();
        if (vozAndroid != null) vozAndroid.encerrar();
    }

    private volatile boolean baixando = false;

    @PluginMethod
    public void atualizar(final PluginCall call) {
        final String url = call.getString("url", "");
        if (url == null || !url.matches("^https://(github\\.com|objects\\.githubusercontent\\.com|release-assets\\.githubusercontent\\.com)/.+\\.apk$")) {
            call.reject("Endereço da atualização inválido.");
            return;
        }
        BolhaService.ignorarProximaSaida = true;   // ajuste ou instalador do Android: sem bolinha nessa saída
        if (Build.VERSION.SDK_INT >= 26 && !getContext().getPackageManager().canRequestPackageInstalls()) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getContext().getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
            } catch (Exception ignorado) { }
            JSObject r = new JSObject();
            r.put("permissao", false);
            call.resolve(r);
            return;
        }
        if (baixando) { call.reject("A atualização já está sendo baixada."); return; }
        baixando = true;
        new Thread(() -> {
            HttpURLConnection con = null;
            try {
                File pasta = new File(getContext().getCacheDir(), "atualizacao");
                if (!pasta.exists()) pasta.mkdirs();
                File apk = new File(pasta, "UBETEC.apk");
                if (apk.exists()) apk.delete();
                URL u = new URL(url);
                int saltos = 0;
                while (true) {
                    con = (HttpURLConnection) u.openConnection();
                    con.setInstanceFollowRedirects(false);
                    con.setConnectTimeout(15000);
                    con.setReadTimeout(30000);
                    int st = con.getResponseCode();
                    if (st >= 300 && st < 400 && saltos < 6) {
                        String loc = con.getHeaderField("Location");
                        con.disconnect();
                        u = new URL(u, loc);
                        if (!"https".equals(u.getProtocol())) throw new Exception("Redirecionamento inseguro.");
                        saltos++;
                        continue;
                    }
                    if (st != 200) throw new Exception("O servidor respondeu " + st + ".");
                    break;
                }
                long total = con.getContentLengthLong();
                long feito = 0;
                int ultimo = -1;
                try (InputStream in = con.getInputStream(); OutputStream out = new FileOutputStream(apk)) {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        feito += n;
                        int pct = total > 0 ? (int) (feito * 100 / total) : -1;
                        if (pct != ultimo) {
                            ultimo = pct;
                            JSObject ev = new JSObject();
                            ev.put("progresso", pct);
                            ev.put("baixado", feito);
                            ev.put("total", total);
                            notifyListeners("atualizacao", ev);
                        }
                    }
                }
                if (total > 0 && feito != total) throw new Exception("Download incompleto.");
                Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", apk);
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri, "application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                JSObject r = new JSObject();
                r.put("permissao", true);
                r.put("instalador", true);
                call.resolve(r);
            } catch (Exception e) {
                call.reject("Não foi possível baixar a atualização: " + e.getMessage());
            } finally {
                if (con != null) con.disconnect();
                baixando = false;
            }
        }).start();
    }
}

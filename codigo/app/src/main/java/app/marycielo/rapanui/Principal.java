package app.marycielo.rapanui;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.json.JSONException;
import org.json.JSONObject;

public class Principal extends Activity {
  /** Dirección interna: nunca sale a internet, todo lo que pide la pantalla se contesta aquí. */
  private static final String CASA = "https://app.invalid/";
  private WebView w;
  private volatile boolean ocupado, abrio;
  private volatile String html, pestana = "";

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    w = new WebView(this);
    w.getSettings().setJavaScriptEnabled(true);
    w.getSettings().setAllowContentAccess(false);
    w.getSettings().setAllowFileAccess(false);
    w.addJavascriptInterface(new Puente(), "Puente");
    w.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        if ("https".equals(r.getUrl().getScheme())) try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (android.content.ActivityNotFoundException e) { /* sin navegador */ }
        return true;
      }
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        String u = r.getUrl().toString();
        try {
          if (u.equals(CASA)) return html != null ? new WebResourceResponse("text/html", "utf-8", new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8))) : new WebResourceResponse("text/html", "utf-8", getAssets().open("index.html"));
          if (u.matches("https://app\\.invalid/fuentes/[a-z-]+\\.woff2")) return new WebResourceResponse("font/woff2", null, getAssets().open(u.substring(CASA.length())));
        } catch (IOException e) { /* cae al vacío de abajo */ }
        return new WebResourceResponse("text/plain", "utf-8", 404, "No", null, new ByteArrayInputStream(new byte[0]));
      }
    });
    w.setOnApplyWindowInsetsListener((v, i) -> {
      if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); ((View) v.getParent()).setPadding(s.left, s.top, s.right, s.bottom); }
      return i;
    });
    setContentView(w);
    vestir();
    abrir();
    recibir(getIntent()); Aviso.programar(this);
  }
  /** Abre la pantalla. Si una versión descargada no responde en 10 segundos, vuelve a la que vino con la app. */
  private void abrir() {
    abrio = false; html = Version.pantalla(this); w.loadUrl(CASA);
    if (html != null) w.postDelayed(() -> { if (!abrio && !isDestroyed()) { Version.descartar(this); Version.fase("fallo"); abrir(); } }, 10000);
  }
  /** Las barras del teléfono toman el color del aspecto elegido. */
  private void vestir() {
    Aspecto a = Aspecto.de(Datos.ajustes(this).optString("aspecto")); View d = getWindow().getDecorView();
    d.setBackgroundColor(a.barra); w.setBackgroundColor(a.barra); getWindow().setStatusBarColor(a.barra); getWindow().setNavigationBarColor(a.barra);
    if (Build.VERSION.SDK_INT >= 30) { int m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS; WindowInsetsController k = d.getWindowInsetsController(); if (k != null) k.setSystemBarsAppearance(a.clara ? m : 0, m); }
    else d.setSystemUiVisibility(a.clara ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
  }
  @Override protected void onResume() {
    super.onResume(); refrescar(false);
    new Thread(() -> { Version.buscar(getApplicationContext(), false); avisa(); }).start();
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); recibir(i); }
  @Override protected void onDestroy() { w.destroy(); super.onDestroy(); }
  @Override public void onBackPressed() { w.evaluateJavascript("!!(window.atras&&atras())", r -> { if (!"true".equals(r)) finish(); }); }

  /** Pide permiso para avisar; si ya se negó antes, abre los ajustes del teléfono. */
  private void permitir() {
    if (Aviso.permiso(this)) { avisa(); return; }
    boolean primera = !Datos.prefs(this).getBoolean("pidioAvisos", false); Datos.prefs(this).edit().putBoolean("pidioAvisos", true).apply();
    if (Build.VERSION.SDK_INT >= 33 && (primera || shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS))) requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 1);
    else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
  }
  @Override public void onRequestPermissionsResult(int n, String[] p, int[] r) { super.onRequestPermissionsResult(n, p, r); avisa(); }

  /** Respuesta del instalador del teléfono. */
  @SuppressWarnings("deprecation")
  private void recibir(Intent i) {
    String ac = i == null ? null : i.getAction(); if (Widget.NOCHE.equals(ac) || Widget.TARDE.equals(ac) || Widget.MAR.equals(ac)) { pestana = Widget.NOCHE.equals(ac) ? "noche" : Widget.TARDE.equals(ac) ? "tarde" : "mar"; setIntent(new Intent()); avisa(); return; }
    if (i == null || !Version.INSTALAR.equals(i.getAction()) || !i.hasExtra(PackageInstaller.EXTRA_STATUS)) return;
    int e = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE); setIntent(new Intent());
    if (e == PackageInstaller.STATUS_PENDING_USER_ACTION) {
      // Solo se abre la confirmación de una instalación que esta app pidió.
      int id = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1); PackageInstaller.SessionInfo s = getPackageManager().getPackageInstaller().getSessionInfo(id); boolean mia = s != null && getPackageName().equals(s.getInstallerPackageName());
      Intent p = i.getParcelableExtra(Intent.EXTRA_INTENT); if (mia && p != null) startActivity(p);
    } else if (e != PackageInstaller.STATUS_SUCCESS && e != PackageInstaller.STATUS_FAILURE_ABORTED) { Version.fase("fallo"); avisa(); }
  }

  /** Al abrir solo pide datos si tienen más de 30 minutos; el botón siempre pide. */
  private void refrescar(boolean siempre) {
    if (ocupado) return;
    if (!siempre) try { JSONObject p = new JSONObject(Datos.pronostico(this)); if (p.optInt("v") == Pronostico.V && System.currentTimeMillis() - p.getLong("generado") < 30 * 60000L) { avisa(); return; } } catch (JSONException e) { /* aún no hay datos */ }
    ocupado = true; avisa();
    new Thread(() -> { Datos.actualizar(getApplicationContext()); ocupado = false; Widget.pintar(getApplicationContext(), false); avisa(); }).start();
  }
  private void avisa() { runOnUiThread(() -> { if (!isDestroyed()) w.evaluateJavascript("window.avisar&&avisar()", null); }); }

  final class Puente {
    @JavascriptInterface public String pronostico() { return Datos.pronostico(Principal.this); }
    /** Pestaña con que se abre; se usa una sola vez. */
    @JavascriptInterface public String pestana() { String s = pestana; pestana = ""; return s; }
    @JavascriptInterface public String error() { return Datos.error(Principal.this); }
    @JavascriptInterface public String notas() { return Datos.notas(Principal.this); }
    @JavascriptInterface public boolean ocupado() { return ocupado; }
    @JavascriptInterface public void refrescar() { runOnUiThread(() -> Principal.this.refrescar(true)); }
    @JavascriptInterface public void anotar(String sitio, int real) { try { if (real >= 0 && real <= 3) Datos.anotar(Principal.this, sitio, real); } catch (JSONException | IllegalArgumentException e) { /* nada que guardar */ } }
    @JavascriptInterface public void deshacer() { try { Datos.borrarUltima(Principal.this); } catch (JSONException e) { /* nada que borrar */ } }
    @JavascriptInterface public void anotarMas(String sitio, int real, String mas) { try { if (real >= 0 && real <= 3) Datos.anotar(Principal.this, sitio, real, new JSONObject(mas)); } catch (JSONException | IllegalArgumentException e) { /* nada que guardar */ } }
    @JavascriptInterface public void borrar(int i) { try { Datos.borrar(Principal.this, i); } catch (JSONException e) { /* nada que borrar */ } }
    @JavascriptInterface public void compartir(String texto) {
      startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), "Compartir mis notas"));
    }
    @JavascriptInterface public void copiar(String texto) {
      runOnUiThread(() -> ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Mis notas", texto)));
    }
    @JavascriptInterface public void listo() { abrio = true; Version.abrio(Principal.this); }
    @JavascriptInterface public String ajustes() { return Datos.ajustes(Principal.this).toString(); }
    @JavascriptInterface public void guardarAjustes(String s) {
      try { Datos.prefs(Principal.this).edit().putString("ajustes", new JSONObject(s).toString()).commit(); } catch (JSONException e) { return; }
      runOnUiThread(() -> { vestir(); Aviso.programar(getApplicationContext()); Widget.pintar(getApplicationContext(), false); });
    }
    @JavascriptInterface public boolean avisa() { return Aviso.permiso(Principal.this); }
    @JavascriptInterface public void permitirAvisos() { runOnUiThread(Principal.this::permitir); }
    @JavascriptInterface public void probarAviso() { runOnUiThread(() -> { if (Aviso.permiso(Principal.this)) Aviso.ejemplo(getApplicationContext()); else permitir(); }); }
    @JavascriptInterface public String version() { return Version.estado(Principal.this); }
    @JavascriptInterface public void buscarVersion() { trabajar("buscando", () -> Version.buscar(getApplicationContext(), true)); }
    @JavascriptInterface public void aplicarVersion() {
      trabajar("bajando", () -> { if (Version.aplicar(getApplicationContext())) runOnUiThread(() -> { if (!isDestroyed()) abrir(); }); });
    }
    private void trabajar(String f, Runnable r) { Version.fase(f); avisa(); new Thread(() -> { r.run(); avisa(); }).start(); }
  }
}

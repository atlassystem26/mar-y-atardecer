package app.marycielo.rapanui;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.util.Base64;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Versiones nuevas. Las de contenido (pantalla y ajustes de las reglas) se cambian dentro de la app;
 * las que tocan Android se instalan con el instalador del teléfono.
 * Solo se acepta lo firmado con la misma llave con que se firmó esta app.
 */
final class Version {
  static final String BASE = "https://raw.githubusercontent.com/atlassystem26/mar-y-atardecer/main/";
  /** Número del contenido que viene dentro de este APK. */
  static final int INCLUIDO = 11;
  static final String INSTALAR = "app.marycielo.rapanui.INSTALAR";
  private static volatile String fase = "";

  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("version", Context.MODE_PRIVATE); }
  private static File archivo(Context c) { return new File(c.getFilesDir(), "contenido.json"); }

  // ---- Lo que se puede probar sin teléfono ----
  static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }
  static String sha(byte[] b) throws GeneralSecurityException { return hex(MessageDigest.getInstance("SHA-256").digest(b)); }
  /** Abre el aviso {datos, firma}: devuelve los datos solo si la firma corresponde. */
  static JSONObject abrir(byte[] sobre, PublicKey llave) throws GeneralSecurityException, JSONException {
    JSONObject o = new JSONObject(new String(sobre, StandardCharsets.UTF_8)); byte[] d = o.getString("datos").getBytes(StandardCharsets.UTF_8);
    java.security.Signature v = java.security.Signature.getInstance("SHA256withRSA"); v.initVerify(llave); v.update(d);
    try { if (!v.verify(Base64.getDecoder().decode(o.getString("firma")))) throw new GeneralSecurityException("firma distinta"); }
    catch (IllegalArgumentException e) { throw new GeneralSecurityException("firma ilegible", e); }
    return new JSONObject(new String(d, StandardCharsets.UTF_8));
  }
  /** "apk", "contenido" o "" según lo que ofrece el aviso y lo que hay instalado. */
  static String tipo(JSONObject a, int apk, int contenido, int malo) {
    JSONObject p = a.optJSONObject("apk"), k = a.optJSONObject("contenido");
    if (p != null && p.optInt("codigo") > apk) return "apk";
    if (k != null && k.optInt("n") > contenido && k.optInt("n") != malo && k.optInt("min") <= apk) return "contenido";
    return "";
  }
  static byte[] revisar(byte[] b, JSONObject parte) throws GeneralSecurityException, JSONException {
    if (!sha(b).equals(parte.getString("sha256"))) throw new GeneralSecurityException("archivo distinto"); return b;
  }
  static String ruta(JSONObject parte) throws JSONException {
    String f = parte.getString("archivo"); if (!f.matches("[a-z0-9][a-z0-9.-]{0,60}")) throw new JSONException("nombre no válido"); return BASE + f;
  }

  // ---- En el teléfono ----
  private static PublicKey llave(Context c) throws GeneralSecurityException, PackageManager.NameNotFoundException {
    PackageManager m = c.getPackageManager(); Signature[] s;
    if (android.os.Build.VERSION.SDK_INT >= 28) s = m.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES).signingInfo.getApkContentsSigners();
    else s = firmasAntes(m, c.getPackageName());
    return CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(s[0].toByteArray())).getPublicKey();
  }
  @SuppressWarnings("deprecation") @android.annotation.SuppressLint("PackageManagerGetSignatures")
  private static Signature[] firmasAntes(PackageManager m, String p) throws PackageManager.NameNotFoundException { return m.getPackageInfo(p, PackageManager.GET_SIGNATURES).signatures; }

  @SuppressWarnings("deprecation")
  private static PackageInfo yo(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0); } catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); } }
  @SuppressWarnings("deprecation") private static int apk(Context c) { return yo(c).versionCode; }

  /** El contenido descargado, o null si manda el que viene en el APK. */
  private static JSONObject descargado(Context c) {
    if (prefs(c).getInt("n", 0) <= INCLUIDO) return null;
    try { return new JSONObject(new String(Files.readAllBytes(archivo(c).toPath()), StandardCharsets.UTF_8)); } catch (IOException | JSONException e) { return null; }
  }
  static synchronized void cargarReglas(Context c) {
    JSONObject d = descargado(c);
    try { Reglas.aplicar(d == null ? null : d.optJSONObject("reglas")); }
    catch (JSONException e) { try { Reglas.aplicar(null); } catch (JSONException x) { throw new IllegalStateException(x); } }
  }
  /** La pantalla que toca mostrar; null si es la incluida. Una que no llegó a abrir dos veces seguidas se descarta. */
  static synchronized String pantalla(Context c) {
    JSONObject d = descargado(c); if (d == null) return null;
    int i = prefs(c).getInt("intentos", 0); if (i >= 2) { descartar(c); return null; }
    prefs(c).edit().putInt("intentos", i + 1).commit();
    String h = d.optString("html"); return h.isEmpty() ? null : h;
  }
  static void abrio(Context c) { prefs(c).edit().putInt("intentos", 0).commit(); }
  static synchronized void descartar(Context c) {
    prefs(c).edit().putInt("malo", prefs(c).getInt("n", 0)).remove("n").remove("nombre").putInt("intentos", 0).commit();
    archivo(c).delete(); cargarReglas(c);
  }

  static String estado(Context c) {
    try {
      SharedPreferences p = prefs(c); JSONObject o = new JSONObject();
      o.put("actual", descargado(c) != null ? p.getString("nombre", "") : yo(c).versionName);
      String t = pendiente(c); JSONObject a = t.isEmpty() ? null : new JSONObject(p.getString("aviso", "{}"));
      if (a != null) { o.put("nombre", a.optString("nombre")); o.put("novedades", a.optString("novedades")); o.put("instala", t.equals("apk")); }
      o.put("estado", !fase.isEmpty() && !(a != null && (fase.equals("aldia") || fase.equals("error"))) ? fase : a != null ? "hay" : "");
      return o.toString();
    } catch (JSONException e) { return "{}"; }
  }
  private static String pendiente(Context c) {
    try { SharedPreferences p = prefs(c); return tipo(new JSONObject(p.getString("aviso", "{}")), apk(c), Math.max(INCLUIDO, p.getInt("n", 0)), p.getInt("malo", 0)); } catch (JSONException e) { return ""; }
  }
  /** Mira si hay versión nueva. Sin apuro lo hace cada 12 horas como máximo y no muestra errores. */
  static void buscar(Context c, boolean pedido) {
    long ahora = System.currentTimeMillis();
    if (!pedido && Math.abs(ahora - prefs(c).getLong("busco", 0)) < 12 * 3600000L) return;
    try {
      JSONObject a = abrir(Datos.baja(BASE + "version.json", 65536), llave(c));
      prefs(c).edit().putString("aviso", a.toString()).putLong("busco", ahora).commit();
      fase = pedido ? "aldia" : "";
    } catch (IOException | JSONException | GeneralSecurityException | PackageManager.NameNotFoundException | RuntimeException e) { fase = pedido ? "error" : ""; }
  }
  static void fase(String f) { fase = f; }

  /** Baja y aplica. Devuelve true si cambió la pantalla y hay que recargarla. */
  static boolean aplicar(Context c) {
    String t = pendiente(c); if (t.isEmpty()) { fase = ""; return false; }
    try {
      JSONObject a = new JSONObject(prefs(c).getString("aviso", "{}")), parte = a.getJSONObject(t);
      byte[] b = revisar(Datos.baja(ruta(parte), 20_000_000), parte);
      if (t.equals("apk")) { instalar(c, b); fase = ""; return false; }
      JSONObject d = new JSONObject(new String(b, StandardCharsets.UTF_8)); if (d.getString("html").isEmpty()) throw new JSONException("sin pantalla");
      Reglas.aplicar(d.optJSONObject("reglas"));
      synchronized (Version.class) {
        File n = new File(c.getFilesDir(), "contenido.nuevo"); try (OutputStream s = new FileOutputStream(n)) { s.write(b); }
        if (!n.renameTo(archivo(c))) throw new IOException("no se pudo guardar");
        prefs(c).edit().putInt("n", parte.getInt("n")).putString("nombre", a.optString("nombre")).putInt("intentos", 0).commit();
      }
      fase = ""; return true;
    } catch (IOException | JSONException | GeneralSecurityException | RuntimeException e) { cargarReglas(c); fase = "fallo"; return false; }
  }
  private static void instalar(Context c, byte[] apk) throws IOException {
    PackageInstaller pi = c.getPackageManager().getPackageInstaller();
    PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
    sp.setAppPackageName(c.getPackageName()); sp.setSize(apk.length);
    // Desde Android 12, si la app ya se instaló a sí misma una vez, el teléfono puede no volver a preguntar.
    if (android.os.Build.VERSION.SDK_INT >= 31) sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
    int id = pi.createSession(sp);
    try (PackageInstaller.Session s = pi.openSession(id)) {
      try (OutputStream o = s.openWrite("app", 0, apk.length)) { o.write(apk); s.fsync(o); }
      int f = PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
      s.commit(PendingIntent.getActivity(c, id, new Intent(c, Principal.class).setAction(INSTALAR), f).getIntentSender());
    } catch (IOException | RuntimeException e) { pi.abandonSession(id); throw e; }
  }
}

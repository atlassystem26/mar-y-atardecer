package app.marycielo.rapanui;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Guarda el último pronóstico y las notas en el teléfono. No envía nada de la persona. */
final class Datos {
  static final TimeZone ISLA = TimeZone.getTimeZone("Pacific/Easter");
  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("datos", Context.MODE_PRIVATE); }
  static String pronostico(Context c) { return prefs(c).getString("pronostico", ""); }
  static String error(Context c) { return prefs(c).getString("error", ""); }
  static String notas(Context c) { String s = prefs(c).getString("notas", "[]"); try { return migrarNotas(new JSONArray(s)).toString(); } catch (JSONException e) { return s; } }

  static String formato(String f, long t) { SimpleDateFormat s = new SimpleDateFormat(f, new Locale("es", "CL")); s.setTimeZone(ISLA); return s.format(t); }

  /** Trae todo y guarda. Si falla, deja el pronóstico anterior y anota que falló. */
  static boolean actualizar(Context c) {
    Version.cargarReglas(c);
    try {
      JSONArray aire = pide(Pronostico.urlAire()), agua = pide(Pronostico.urlAgua());
      List<JSONArray> mar = new ArrayList<>();
      for (String m : Pronostico.MAR) { try { mar.add(pide(Pronostico.urlMar(m))); } catch (IOException | JSONException e) { mar.add(null); } }
      JSONArray viento = null; try { viento = pide(Pronostico.urlViento()); } catch (IOException | JSONException e) { /* queda el viento de aire */ }
      JSONArray lejos = null; try { lejos = pide(Tarde.url(System.currentTimeMillis())); } catch (IOException | JSONException e) { /* el puntaje usa las nubes de la isla */ }
      JSONObject o = Pronostico.armar(aire, viento, agua, mar, lejos, System.currentTimeMillis());
      prefs(c).edit().putString("pronostico", o.toString()).putString("error", "").commit();
      return true;
    } catch (IOException | JSONException | RuntimeException e) {
      prefs(c).edit().putString("error", "No pude actualizar").commit();
      return false;
    }
  }
  private static JSONArray pide(String u) throws IOException, JSONException { return new JSONArray(new String(baja(u, 4_000_000), StandardCharsets.UTF_8)); }
  static byte[] baja(String u, int tope) throws IOException {
    HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
    h.setConnectTimeout(15000); h.setReadTimeout(20000);
    try {
      if (h.getResponseCode() != 200) throw new IOException("respuesta " + h.getResponseCode());
      ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] p = new byte[16384]; int n;
      try (InputStream i = h.getInputStream()) { while ((n = i.read(p)) > 0) { b.write(p, 0, n); if (b.size() > tope) throw new IOException("respuesta muy grande"); } }
      return b.toByteArray();
    } finally { h.disconnect(); }
  }

  static final long RATO = 30 * 60000L;
  /** Lo que la persona eligió ver con el botón del widget ("mar", "tarde" o "noche"), o nada si ya pasó el rato. */
  static String vista(Context c, long ahora) { return vigente(prefs(c).getString("vista", ""), prefs(c).getLong("vistaHasta", 0), ahora); }
  static String vigente(String v, long hasta, long ahora) { return ahora < hasta && hasta - ahora <= RATO ? v : ""; }
  static void elegir(Context c, String v, long ahora) { prefs(c).edit().putString("vista", v).putLong("vistaHasta", ahora + RATO).commit(); }

  /** La fecha y hora que conviene mostrar en el widget. Día de trabajo: la hora de salida, hasta que pase. Día libre: ahora. De noche: mañana. */
  static String[] momento(long ahora, JSONObject aj) {
    Calendar k = Calendar.getInstance(ISLA); k.setTimeInMillis(ahora);
    int salida = Math.max(Pronostico.DESDE, Math.min(Pronostico.HASTA, aj.optInt("salida", 18)));
    int h = k.get(Calendar.HOUR_OF_DAY); if (k.get(Calendar.MINUTE) >= 30) h++;
    String dia = "Hoy";
    if (h > Pronostico.HASTA) { k.add(Calendar.DAY_OF_MONTH, 1); dia = "Mañana"; h = libre(k, aj) ? 13 : salida; }
    else if (!libre(k, aj)) h = Math.max(h, salida);
    if (h < Pronostico.DESDE) h = Pronostico.DESDE;
    return new String[] {formato("yyyy-MM-dd", k.getTimeInMillis()), String.format(Locale.ROOT, "%02d", h), dia};
  }
  static boolean libre(Calendar k, JSONObject aj) {
    int d = k.get(Calendar.DAY_OF_WEEK) - 1; JSONArray l = aj.optJSONArray("libres");
    if (l == null) return d == 0 || d == 6;
    for (int i = 0; i < l.length(); i++) if (l.optInt(i, -1) == d) return true;
    return false;
  }
  /** Quien ya había elegido sitios recibe Hanga Te'e en lugar de Vaihu y se suma Hanga Kio'e, una sola vez. */
  static JSONObject migrar(JSONObject a) throws JSONException {
    JSONArray v = a.optJSONArray("sitios"); if (v == null || a.has("sitios5")) return a;
    java.util.Set<String> x = new java.util.HashSet<>(); for (int i = 0; i < v.length(); i++) x.add(v.optString(i).equals("vaihu") ? "hangatee" : v.optString(i)); x.add("hangakioe");
    JSONArray n = new JSONArray(); for (String id : Dibujo.IDS) if (x.contains(id)) n.put(id);
    a.put("sitios", n); a.put("sitios5", true); return a;
  }
  static JSONObject ajustes(Context c) { try { return migrar(new JSONObject(prefs(c).getString("ajustes", "{}"))); } catch (JSONException e) { return new JSONObject(); } }

  /** Antes había tres niveles para snorkel; ahora "bueno" va entre piscina y movido. Las notas viejas se corren una sola vez. */
  static JSONArray migrarNotas(JSONArray a) throws JSONException {
    for (int i = 0; i < a.length(); i++) {
      JSONObject n = a.getJSONObject(i); if (n.has("escala")) continue;
      if (!n.optString("sitio").equals("anakena") && n.optInt("real") > 0) n.put("real", n.getInt("real") + 1);
      JSONObject d = n.optJSONObject("dijo"); if (d != null && d.optInt("nivel") > 0) d.put("nivel", d.getInt("nivel") + 1);
      n.put("escala", 4);
    }
    return a;
  }
  /** Guarda cómo estaba el mar junto con lo que la app decía a esa hora, para contar aciertos. */
  static void anotar(Context c, String sitio, int real) throws JSONException { anotar(c, sitio, real, new JSONObject()); }
  /** mas: hora (la de hoy en que lo vio), entrada, adentro y texto; todo es opcional. */
  static synchronized void anotar(Context c, String sitio, int real, JSONObject mas) throws JSONException {
    long t = cuando(System.currentTimeMillis(), mas.optInt("hora", -1)); boolean sol = sitio.equals("atardecer"); if (!sol) Reglas.sitio(sitio);
    JSONObject n = new JSONObject(); n.put("t", t); n.put("cuando", formato("yyyy-MM-dd HH:mm", t)); n.put("sitio", sitio); n.put("real", real); n.put("escala", 4); n.put("id", System.currentTimeMillis());
    for (String x : new String[] {"entrada", "adentro"}) if (mas.has(x)) n.put(x, Math.max(0, Math.min(2, mas.getInt(x))));
    String tx = mas.optString("texto").trim(); if (!tx.isEmpty()) n.put("texto", tx.substring(0, Math.min(600, tx.length())));
    Calendar k = Calendar.getInstance(ISLA); k.setTimeInMillis(t);
    int h = Math.max(Pronostico.DESDE, Math.min(Pronostico.HASTA, k.get(Calendar.HOUR_OF_DAY) + (k.get(Calendar.MINUTE) >= 30 ? 1 : 0)));
    String p = pronostico(c);
    if (!p.isEmpty()) {
      JSONObject d = new JSONObject(p).getJSONObject("dias").optJSONObject(formato("yyyy-MM-dd", t));
      JSONObject o = d == null ? null : d.getJSONObject("horas").optJSONObject(String.format(Locale.ROOT, "%02d", h));
      if (sol) { if (d != null && d.has(sitio)) n.put("dijo", d.getJSONObject(sitio)); }
      else if (o != null && o.has(sitio)) n.put("dijo", o.getJSONObject(sitio));
    }
    JSONArray a = new JSONArray(notas(c)); a.put(n); prefs(c).edit().putString("notas", a.toString()).commit();
  }
  /** El momento de hoy, en la isla, a esa hora; ahora si no hay hora o todavía no llega. */
  static long cuando(long ahora, int hora) {
    if (hora < 0 || hora > 23) return ahora; Calendar k = Calendar.getInstance(ISLA); k.setTimeInMillis(ahora); k.set(Calendar.HOUR_OF_DAY, hora); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); return Math.min(ahora, k.getTimeInMillis());
  }
  static synchronized void borrar(Context c, int i) throws JSONException {
    JSONArray a = new JSONArray(notas(c)); if (i >= 0 && i < a.length()) a.remove(i); prefs(c).edit().putString("notas", a.toString()).commit();
  }
  static synchronized void borrarUltima(Context c) throws JSONException {
    JSONArray a = new JSONArray(notas(c)); if (a.length() > 0) a.remove(a.length() - 1); prefs(c).edit().putString("notas", a.toString()).commit();
  }
}

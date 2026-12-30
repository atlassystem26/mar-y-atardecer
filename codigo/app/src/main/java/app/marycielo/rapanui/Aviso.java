package app.marycielo.rapanui;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Cada noche mira el pronóstico de mañana y avisa solo si viene algo espectacular. */
public class Aviso extends BroadcastReceiver {
  static final String HORA = "app.marycielo.rapanui.AVISO", RESERVA = "app.marycielo.rapanui.AVISO_RESERVA", CANAL = "espectacular";
  static final class Cosa { final String tipo, titulo, detalle; Cosa(String t, String a, String b) { tipo = t; titulo = a; detalle = b; } }

  // ---- Qué merece un aviso ----
  private static String m(double x) { double r = Math.round(x * 2) / 2.0; return r == Math.floor(r) ? String.valueOf((int) r) : String.valueOf(r).replace('.', ','); }
  private static String rato(List<Integer> h) { int a = h.get(0), z = a; for (int x : h) if (x == z + 1) z = x; return a == z ? "a las " + a + ":00" : "de " + a + ":00 a " + z + ":00"; }
  private static boolean ve(JSONObject aj, String id) { return Dibujo.elegido(aj.optJSONArray("sitios"), id); }

  /** Lo espectacular de mañana, de lo más a lo menos importante. */
  static List<Cosa> manana(JSONObject p, JSONObject aj, long ahora) throws JSONException {
    List<Cosa> l = new ArrayList<>(); Calendar k = Calendar.getInstance(Datos.ISLA); k.setTimeInMillis(ahora); k.add(Calendar.DAY_OF_MONTH, 1);
    JSONObject d = p.getJSONObject("dias").optJSONObject(Datos.formato("yyyy-MM-dd", k.getTimeInMillis())); if (d == null) return l;
    int de = Datos.libre(k, aj) ? Pronostico.DESDE : Math.max(Pronostico.DESDE, Math.min(Pronostico.HASTA, aj.optInt("salida", 18))); JSONObject hs = d.getJSONObject("horas");
    List<Integer> ho = new ArrayList<>(); JSONObject an = null; String mejor = null; List<Integer> hp = null; JSONObject pi = null; int mp = 0;
    if (ve(aj, "anakena")) for (int h = de; h <= Pronostico.HASTA; h++) { JSONObject s = sitio(hs, h, "anakena"); if (s != null && s.optInt("olas") == 3 && s.optInt("grandes") >= 80) { if (ho.isEmpty() || ho.get(ho.size() - 1) == h - 1) ho.add(h); if (an == null) an = s; } }
    if (an != null) l.add(new Cosa("olas", "Olas enormes en Anakena", rato(ho) + (an.isNull("hasta") ? "" : ", " + m(an.getDouble("desde")) + " a " + m(an.getDouble("hasta")) + " m") + (an.optInt("cara", 1) == 0 ? ", limpias" : "")));
    for (int i = 0; i < Dibujo.IDS.length; i++) {
      if (!ve(aj, Dibujo.IDS[i])) continue; List<Integer> x = new ArrayList<>(); JSONObject uno = null;
      for (int h = de; h <= Pronostico.HASTA; h++) { JSONObject s = sitio(hs, h, Dibujo.IDS[i]); if (s != null && lindo(s)) { if (x.isEmpty() || x.get(x.size() - 1) == h - 1) x.add(h); if (uno == null) uno = s; } }
      if (uno != null && uno.optInt("piscina") > mp) { mp = uno.optInt("piscina"); mejor = Dibujo.NOMBRE[i]; hp = x; pi = uno; }
    }
    if (mejor != null) l.add(new Cosa("snorkel", ("Piscina en " + mejor).replace("en Último", "en el último"), rato(hp) + ", agua a " + Math.round(pi.getDouble("agua")) + "° y aire a " + Math.round(pi.getDouble("aire")) + "°"));
    JSONObject a = d.optJSONObject("atardecer"), n = d.optJSONObject("noche");
    if (a != null && a.optInt("nivel") == 3 && !a.optString("seguridad").equals("baja") && !Dibujo.oculto(aj, "sol")) l.add(new Cosa("atardecer", "Atardecer espectacular", "a las " + a.getString("hora") + ", " + a.getInt("puntos") + " de 100"));
    if (n != null && !Dibujo.oculto(aj, "noche")) {
      JSONArray ev = n.getJSONArray("eventos"); boolean duda = n.optString("seguridad").equals("baja");
      if (ev.length() > 0 && n.getInt("nota") >= 1) l.add(new Cosa("evento", ev.getJSONObject(0).getString("t"), "cielo " + Dibujo.NOTA[n.getInt("nota")].toLowerCase(Locale.ROOT)));
      else if (n.getInt("nota") == 3 && !duda) l.add(new Cosa("estrellas", "Noche excelente para estrellas", "mejor de " + n.getString("mejor")));
    }
    return l;
  }
  private static JSONObject sitio(JSONObject hs, int h, String id) { JSONObject x = hs.optJSONObject(String.format(Locale.ROOT, "%02d", h)); return x == null ? null : x.optJSONObject(id); }
  /** Muy piscina, con agua y aire agradables, sin lluvia y sin cielo tapado. */
  static boolean lindo(JSONObject s) { return s.optInt("nivel", 9) == 0 && s.optInt("piscina") >= 60 && s.optDouble("agua", 0) >= 23 && s.optDouble("aire", 0) >= 22 && s.optDouble("lluvia", 0) < 0.2 && s.optDouble("nubes", 100) <= 60; }

  /** Lo mismo no se repite dos noches seguidas, salvo que mañana sea día libre. antes: tipo -> último día avisado. */
  static boolean nuevo(List<Cosa> l, JSONObject antes, JSONObject aj, long ahora) {
    Calendar k = Calendar.getInstance(Datos.ISLA); k.setTimeInMillis(ahora); k.add(Calendar.DAY_OF_MONTH, 1); if (!l.isEmpty() && Datos.libre(k, aj)) return true;
    long hoy = dia(ahora); for (Cosa c : l) if (c.tipo.equals("evento") || hoy - antes.optLong(c.tipo, -99) >= 3) return true; return false;
  }
  private static long dia(long t) { return Noche.mediodia(Datos.formato("yyyy-MM-dd", t)) / 86400000L; }
  static String texto(List<Cosa> l) {
    StringBuilder b = new StringBuilder(); for (int i = 0; i < l.size(); i++) { Cosa c = l.get(i); String d = c.detalle.substring(0, 1).toUpperCase(Locale.ROOT) + c.detalle.substring(1); b.append(i == 0 ? d : "\n" + c.titulo + ": " + c.detalle).append("."); } return b.toString();
  }

  // ---- Cuándo ----
  static boolean quiere(Context c) { return Datos.ajustes(c).optBoolean("avisos", true); }
  static int hora(Context c) { return Math.max(17, Math.min(23, Datos.ajustes(c).optInt("avisoHora", 21))); }
  static boolean permiso(Context c) { return c.getSystemService(NotificationManager.class).areNotificationsEnabled(); }
  static long proxima(long ahora, int hora) { Calendar k = Calendar.getInstance(Datos.ISLA); k.setTimeInMillis(ahora); k.set(Calendar.HOUR_OF_DAY, hora); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0); if (k.getTimeInMillis() <= ahora) k.add(Calendar.DAY_OF_MONTH, 1); return k.getTimeInMillis(); }
  private static PendingIntent alarma(Context c, String a) { return PendingIntent.getBroadcast(c, 0, new Intent(c, Aviso.class).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }
  /** Deja puesta la próxima alarma. Se puede llamar las veces que sea: reemplaza la anterior. */
  static void programar(Context c) {
    AlarmManager m = c.getSystemService(AlarmManager.class); if (!quiere(c)) { m.cancel(alarma(c, HORA)); m.cancel(alarma(c, RESERVA)); return; }
    m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, proxima(System.currentTimeMillis(), hora(c)), alarma(c, HORA));
  }
  @Override public void onReceive(Context c, Intent i) {
    String a = i.getAction(); long t = System.currentTimeMillis();
    if (HORA.equals(a)) {
      // Primero trae datos frescos; si en 15 minutos no hubo conexión, usa los guardados.
      Datos.prefs(c).edit().putLong("avisar", dia(t)).commit(); c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t + 15 * 60000L, alarma(c, RESERVA)); Refresco.pedir(c);
    } else if (RESERVA.equals(a)) revisar(c);
    programar(c);
  }
  /** Si esta noche toca revisar y aún no se hizo, revisa y avisa si corresponde. */
  static synchronized void revisar(Context c) {
    long t = System.currentTimeMillis(); if (Datos.prefs(c).getLong("avisar", 0) != dia(t)) return; Datos.prefs(c).edit().remove("avisar").commit(); if (!quiere(c)) return;
    try {
      JSONObject p = new JSONObject(Datos.pronostico(c)), aj = Datos.ajustes(c), antes = new JSONObject(Datos.prefs(c).getString("avisados", "{}")); if (t - p.getLong("generado") > 24 * 3600000L) return;
      List<Cosa> l = manana(p, aj, t); if (!nuevo(l, antes, aj, t) || !permiso(c)) return;
      mostrar(c, "Mañana: " + minuscula(l.get(0).titulo), texto(l), l.get(0).tipo); for (Cosa x : l) antes.put(x.tipo, dia(t)); Datos.prefs(c).edit().putString("avisados", antes.toString()).commit();
    } catch (JSONException | RuntimeException e) { /* sin pronóstico que leer no hay aviso */ }
  }
  static String minuscula(String s) { return s.substring(0, 1).toLowerCase(Locale.ROOT) + s.substring(1); }
  static void ejemplo(Context c) {
    try { List<Cosa> l = manana(new JSONObject(Datos.pronostico(c)), Datos.ajustes(c), System.currentTimeMillis()); if (!l.isEmpty()) { mostrar(c, "Mañana: " + minuscula(l.get(0).titulo), texto(l), l.get(0).tipo); return; } } catch (JSONException | RuntimeException e) { /* muestra la prueba */ }
    mostrar(c, "Los avisos funcionan", "Mañana no se ve nada espectacular. Cuando lo haya, te llegará así.", "olas");
  }
  private static void mostrar(Context c, String titulo, String texto, String tipo) {
    NotificationManager n = c.getSystemService(NotificationManager.class); n.createNotificationChannel(new NotificationChannel(CANAL, "Algo espectacular mañana", NotificationManager.IMPORTANCE_DEFAULT));
    String a = tipo.equals("atardecer") ? Widget.TARDE : tipo.equals("evento") || tipo.equals("estrellas") ? Widget.NOCHE : Widget.MAR;
    n.notify(1, new Notification.Builder(c, CANAL).setSmallIcon(R.drawable.ic_aviso).setColor(0xFF0B4A57).setContentTitle(titulo).setContentText(texto.split("\n")[0]).setStyle(new Notification.BigTextStyle().bigText(texto)).setAutoCancel(true)
      .setContentIntent(PendingIntent.getActivity(c, 1, new Intent(c, Principal.class).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
  }
}

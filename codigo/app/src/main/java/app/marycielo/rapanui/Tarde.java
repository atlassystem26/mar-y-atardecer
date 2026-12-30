package app.marycielo.rapanui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Puntaje del atardecer, de 0 a 100. Sigue lo que describe la NOAA: el color se pinta en las nubes medias y altas,
 *  las bajas lo apagan, y hacia donde se pone el sol tiene que quedar una franja despejada. Los pesos son supuestos: falta calibrarlos con notas. */
final class Tarde {
  static final String[] NOTA = {"Malo", "Regular", "Bueno", "Espectacular"}, VALE = {"No vale la pena", "Solo si andas cerca", "Vale la pena ir", "No te lo pierdas"};
  static String vale(JSONObject a) { int n = a.optInt("nivel"); return n >= 2 && a.optString("seguridad").equals("baja") ? "Promete, con dudas" : VALE[n]; }
  /** Distancias, en km, donde se mira si hay nubes que le tapen la luz al sol. */
  static final double[] LEJOS = {80, 200};
  static int nivel(double p) { return p >= 75 ? 3 : p >= 55 ? 2 : p >= 30 ? 1 : 0; }

  static String url(long ahora) {
    double az = Math.toRadians(Astro.verSol(puesta(Datos.formato("yyyy-MM-dd", ahora)))[1]); StringBuilder a = new StringBuilder(), o = new StringBuilder();
    for (double k : LEJOS) { if (a.length() > 0) { a.append(","); o.append(","); } a.append(String.format(Locale.ROOT, "%.2f", -27.15 + k / 111.2 * Math.cos(az))); o.append(String.format(Locale.ROOT, "%.2f", -109.44 + k / 98.9 * Math.sin(az))); }
    return "https://api.open-meteo.com/v1/forecast?latitude=" + a + "&longitude=" + o + "&timezone=Pacific/Easter&forecast_days=7&hourly=cloud_cover_low,cloud_cover_mid&models=" + String.join(",", Pronostico.AIRE);
  }
  static long puesta(String fecha) { long d = Noche.mediodia(fecha); return Noche.cruce(Astro::verSol, d, d + 12 * 3600000L, -0.83, false); }

  /** Nubes de 0 a 100. frente: cuánto tapan las nubes lejanas del lado del sol, de 0 a 1; NaN si no hay dato. */
  static double puntos(double baja, double media, double alta, double frente, double lluvia) {
    if (Double.isNaN(baja) || Double.isNaN(media) || Double.isNaN(alta)) return Double.NaN;
    double tela = 1 - (1 - media / 100) * (1 - 0.7 * alta / 100), color = tela <= 0.5 ? 0.45 + 1.1 * tela : tela <= 0.7 ? 1 : 1 - 0.25 * (tela - 0.7) / 0.3;
    double cerca = 1 - 0.75 * Math.max(0, (baja - 20) / 80), f = Double.isNaN(frente) ? tapa(baja, media) : frente;
    return Math.max(0, Math.min(100, 100 * color * cerca * (1 - 0.8 * f) * (lluvia >= 0.3 ? 0.4 : 1)));
  }
  static double tapa(double baja, double media) { return 1 - (1 - 0.9 * baja / 100) * (1 - 0.5 * media / 100); }
  private static double entre(JSONObject h, String k, long t) {
    long a = Math.floorDiv(t, 3600000L) * 3600000L; try { double x = Pronostico.num(h, k, Pronostico.busca(h, Datos.formato("yyyy-MM-dd'T'HH:mm", a))), y = Pronostico.num(h, k, Pronostico.busca(h, Datos.formato("yyyy-MM-dd'T'HH:mm", a + 3600000L))), u = (t - a) / 3600000.0; return Double.isNaN(y) ? x : Double.isNaN(x) ? y : x + (y - x) * u; } catch (JSONException e) { return Double.NaN; }
  }
  /** h: tiempo en la costa oeste. lejos: los puntos mar adentro, o null. */
  static JSONObject armar(String fecha, JSONObject h, JSONArray lejos) throws JSONException {
    long t = puesta(fecha); if (t < 0) return null;
    List<Double> p = new ArrayList<>(), lb = new ArrayList<>(), lt = new ArrayList<>(), lf = new ArrayList<>(), tem = new ArrayList<>(), vie = new ArrayList<>();
    for (String m : Pronostico.AIRE) {
      double b = entre(h, "cloud_cover_low_" + m, t), c = entre(h, "cloud_cover_mid_" + m, t), a = entre(h, "cloud_cover_high_" + m, t), f = Double.NaN;
      if (lejos != null) { double s = 0, q = 0; for (int i = 0; i < lejos.length(); i++) { JSONObject x = lejos.getJSONObject(i).getJSONObject("hourly"); double v = tapa(entre(x, "cloud_cover_low_" + m, t), entre(x, "cloud_cover_mid_" + m, t)); if (!Double.isNaN(v)) { s += v; q++; } } if (q > 0) f = s / q; }
      double v = puntos(b, c, a, f, entre(h, "precipitation_" + m, t)); if (Double.isNaN(v)) continue;
      p.add(v); lb.add(b); lt.add(100 * (1 - (1 - c / 100) * (1 - 0.7 * a / 100))); lf.add(Double.isNaN(f) ? tapa(b, c) : f); tem.add(entre(h, "temperature_2m_" + m, t)); vie.add(entre(h, "wind_speed_10m_" + m, t));
    }
    if (p.isEmpty()) return null;
    double s = 0, lo = 100, hi = 0; for (double x : p) { s += x / p.size(); lo = Math.min(lo, x); hi = Math.max(hi, x); }
    int pt = (int) Math.round(s); JSONObject o = new JSONObject(); o.put("t", t); o.put("hora", Noche.hora(t)); o.put("puntos", pt); o.put("nivel", nivel(pt)); o.put("desde", Math.round(lo)); o.put("hasta", Math.round(hi));
    o.put("seguridad", p.size() < Pronostico.AIRE.length || hi - lo > 40 ? "baja" : hi - lo > 20 ? "media" : "alta");
    long fin = Noche.cruce(Astro::verSol, t, t + 3 * 3600000L, -6, false); o.put("fin", Noche.hora(fin < 0 ? t + 1500000L : fin));
    double tela = Pronostico.mediana(lt), baja = Pronostico.mediana(lb), f = Pronostico.mediana(lf);
    o.put("porque", (tela < 15 ? "Cielo casi limpio: el sol se ve hasta el mar, con menos colores." : tela > 85 ? "Mucha nube alta o media: si el sol pasa por debajo, se pinta todo." : "Nubes altas o medias que pueden tomar color.")
      + (f > 0.55 ? " Hacia el horizonte hay nubes que tapan la luz." : f < 0.25 ? " El horizonte se ve despejado." : " Hay algunas nubes hacia el horizonte.") + (baja > 50 ? " Muchas nubes bajas sobre la isla." : ""));
    o.put("corto", f > 0.55 ? "Horizonte con nubes" : baja > 50 ? "Muchas nubes bajas" : tela < 15 ? "Cielo limpio, menos color" : "Nubes que toman color");
    o.put("aire", Pronostico.seguro(Pronostico.mediana(tem))); o.put("viento", Pronostico.seguro(Pronostico.mediana(vie))); return o;
  }
  /** Los atardeceres que faltan, por fecha. */
  static List<JSONObject> vienen(JSONObject dias, long ahora) throws JSONException {
    List<JSONObject> l = new ArrayList<>(); for (java.util.Iterator<String> i = dias.keys(); i.hasNext(); ) { JSONObject a = dias.getJSONObject(i.next()).optJSONObject("atardecer"); if (a != null && a.optLong("t") > ahora) l.add(a); }
    l.sort((x, y) -> Long.compare(x.optLong("t"), y.optLong("t"))); return l;
  }
  /** Lugar que ocupa cada uno, con 1 para el de más puntos. */
  static int lugar(List<JSONObject> l, int i) { int n = 1; for (int j = 0; j < l.size(); j++) { int d = l.get(j).optInt("puntos") - l.get(i).optInt("puntos"); if (d > 0 || d == 0 && j < i) n++; } return n; }
}

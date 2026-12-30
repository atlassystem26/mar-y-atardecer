package app.marycielo.rapanui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Convierte las respuestas de Open-Meteo en el pronóstico que muestran la app y el widget. */
final class Pronostico {
  static final String[] MAR = {"meteofrance_wave", "ncep_gfswave025", "ecmwf_wam", "dwd_gwam"};
  static final String[] AIRE = {"ecmwf_ifs025", "gfs_seamless", "icon_seamless"};
  static final String[] TREN = {"wind_wave", "swell_wave", "secondary_swell_wave", "tertiary_swell_wave"};
  /** Sube cuando cambia lo que se guarda: así la app nueva no se queda con datos viejos. */
  static final int V = 4;
  static final int DESDE = 8, HASTA = 20;

  static String base() {
    StringBuilder a = new StringBuilder(), o = new StringBuilder();
    for (Reglas.Sitio s : Reglas.SITIOS) { a.append(a.length() > 0 ? "," : "").append(s.lat); o.append(o.length() > 0 ? "," : "").append(s.lon); }
    return "latitude=" + a + "&longitude=" + o + "&timezone=Pacific/Easter&forecast_days=7";
  }
  static String urlAire() {
    return "https://api.open-meteo.com/v1/forecast?" + base() + "&past_days=1&hourly=temperature_2m,wind_speed_10m,wind_direction_10m,cloud_cover_low,cloud_cover_mid,cloud_cover_high,precipitation&daily=sunset&models=" + String.join(",", AIRE);
  }
  static String urlAgua() { return "https://marine-api.open-meteo.com/v1/marine?" + base() + "&hourly=sea_surface_temperature,sea_level_height_msl"; }
  static String urlMar(String modelo) {
    StringBuilder c = new StringBuilder("wave_height,wave_direction,wave_period");
    for (String p : TREN) c.append(",").append(p).append("_height,").append(p).append("_direction,").append(p).append("_period");
    return "https://marine-api.open-meteo.com/v1/marine?" + base() + "&hourly=" + c + "&models=" + modelo;
  }

  static double num(JSONObject h, String k, int j) {
    JSONArray a = h.optJSONArray(k);
    return a == null || j < 0 || j >= a.length() || a.isNull(j) ? Double.NaN : a.optDouble(j, Double.NaN);
  }
  static double mediana(List<Double> v) {
    List<Double> a = new ArrayList<>(); for (double x : v) if (!Double.isNaN(x)) a.add(x);
    if (a.isEmpty()) return Double.NaN;
    double[] d = new double[a.size()]; for (int i = 0; i < d.length; i++) d[i] = a.get(i); Arrays.sort(d);
    int m = d.length / 2; return d.length % 2 == 1 ? d[m] : (d[m - 1] + d[m]) / 2;
  }
  static int busca(JSONObject h, String t) throws JSONException {
    JSONArray a = h.getJSONArray("time"); for (int i = 0; i < a.length(); i++) if (a.getString(i).equals(t)) return i; return -1;
  }
  static Object seguro(double x) { return Double.isNaN(x) ? JSONObject.NULL : (Object) (Math.round(x * 100) / 100.0); }

  /** alta: todos iguales. media: uno solo se aparta, y por un nivel. baja: el resto, o faltan modelos. */
  static String seguridad(List<Integer> v, int completos) {
    int min = 9, max = -1; for (int x : v) { min = Math.min(min, x); max = Math.max(max, x); }
    if (v.size() < completos) return "baja";
    if (min == max) return "alta";
    int a = 0; for (int x : v) if (x == min) a++;
    return max - min == 1 && (a == 1 || a == v.size() - 1) ? "media" : "baja";
  }
  /** El valor central; si hay empate, el mayor (para el snorkel, el más cauto). */
  static int central(List<Integer> v) { List<Integer> a = new ArrayList<>(v); a.sort(null); return a.get(a.size() / 2); }
  static int centralBajo(List<Integer> v) { List<Integer> a = new ArrayList<>(v); a.sort(null); return a.get((a.size() - 1) / 2); }

  /** 0 tapado, 1 puede ser, 2 despejado, 3 promete. Primera versión, sin calibrar. */
  static int cielo(double baja, double media, double alta) {
    if (Double.isNaN(baja) || Double.isNaN(media) || Double.isNaN(alta)) return -1;
    double color = Math.max(media, alta);
    if (baja >= 60 || media > 85) return 0;
    if (baja >= 35) return 1;
    return color < 20 ? 2 : 3;
  }

  /** mar: una respuesta por modelo, o null si ese modelo falló. */
  static JSONObject armar(JSONArray aire, JSONArray agua, List<JSONArray> mar, long ahora) throws JSONException {
    int hay = 0; for (JSONArray m : mar) if (m != null) hay++;
    if (hay < 3) throw new JSONException("faltan modelos de oleaje");
    JSONObject dias = new JSONObject();
    for (int i = 0; i < Reglas.SITIOS.length; i++) {
      Reglas.Sitio s = Reglas.SITIOS[i];
      JSONObject ha = aire.getJSONObject(i).getJSONObject("hourly"), hs = agua.getJSONObject(i).getJSONObject("hourly");
      JSONArray t = ha.getJSONArray("time");
      for (int j = 0; j < t.length(); j++) {
        String ts = t.getString(j); int hora = Integer.parseInt(ts.substring(11, 13)); if (hora < DESDE || hora > HASTA || busca(hs, ts) < 0) continue;
        double x = 0, y = 0; List<Double> vel = new ArrayList<>(), tem = new ArrayList<>();
        for (String m : AIRE) {
          tem.add(num(ha, "temperature_2m_" + m, j));
          double v = num(ha, "wind_speed_10m_" + m, j), d = num(ha, "wind_direction_10m_" + m, j);
          if (Double.isNaN(v) || Double.isNaN(d)) continue;
          vel.add(v); x += v * Math.cos(Math.toRadians(d)); y += v * Math.sin(Math.toRadians(d));
        }
        double kmh = mediana(vel), dir = (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
        List<Integer> niv = new ArrayList<>(), ols = new ArrayList<>(); List<Double> alt = new ArrayList<>(), pct = new ArrayList<>(); int turb = 0; boolean aleja = false;
        for (int mi = 0; mi < mar.size(); mi++) {
          JSONArray m = mar.get(mi); if (m == null) continue;
          JSONObject h = m.getJSONObject(i).getJSONObject("hourly"); int k = busca(h, ts);
          List<Reglas.Tren> tr = new ArrayList<>();
          for (String p : TREN) { double a = num(h, p + "_height", k), q = num(h, p + "_period", k); if (!Double.isNaN(a) && q > 0) tr.add(new Reglas.Tren(a, num(h, p + "_direction", k), q)); }
          if (tr.isEmpty()) { double a = num(h, "wave_height", k); if (Double.isNaN(a)) continue; tr.add(new Reglas.Tren(a, num(h, "wave_direction", k), num(h, "wave_period", k))); }
          Reglas.Resultado r = Reglas.evaluar(s, tr, kmh, dir, MAR[mi]);
          niv.add(r.nivel); ols.add(r.olas); alt.add(r.ola); pct.add(r.pct); if (r.turbia) turb++; aleja |= r.aleja;
        }
        if (niv.isEmpty()) continue;
        double sst = num(hs, "sea_surface_temperature", busca(hs, ts));
        JSONObject o = new JSONObject();
        o.put("nivel", central(niv)); o.put("seguridad", Double.isNaN(kmh) ? "baja" : seguridad(niv, MAR.length)); o.put("votos", new JSONArray(niv));
        o.put("ola", seguro(mediana(alt))); o.put("pct", seguro(mediana(pct))); o.put("turbia", turb * 2 >= niv.size()); o.put("aleja", aleja);
        if (s.id.equals("anakena")) { o.put("olas", centralBajo(ols)); o.put("olasSeguridad", seguridad(ols, MAR.length)); }
        o.put("viento", seguro(kmh)); o.put("vientoDir", seguro(dir)); o.put("aire", seguro(mediana(tem))); o.put("agua", seguro(sst)); o.put("aguaTexto", Reglas.agua(sst));
        String f = ts.substring(0, 10);
        JSONObject dia = dias.optJSONObject(f); if (dia == null) { dia = new JSONObject(); dia.put("horas", new JSONObject()); dias.put(f, dia); }
        JSONObject horas = dia.getJSONObject("horas"); String hh = ts.substring(11, 13);
        if (!horas.has(hh)) horas.put(hh, new JSONObject());
        horas.getJSONObject(hh).put(s.id, o);
      }
    }
    // Atardecer: el punto de Hanga Roa sirve para Tahai y la caleta.
    JSONObject costa = aire.getJSONObject(2), hc = costa.getJSONObject("hourly"), dc = costa.getJSONObject("daily");
    JSONArray fechas = dc.getJSONArray("time");
    for (int i = 0; i < fechas.length(); i++) {
      JSONObject dia = dias.optJSONObject(fechas.getString(i)); if (dia == null) continue;
      String puesta = null; List<Integer> v = new ArrayList<>();
      for (String m : AIRE) {
        JSONArray a = dc.optJSONArray("sunset_" + m); if (a == null || a.isNull(i)) continue;
        if (puesta == null) puesta = a.getString(i);
        int j = busca(hc, a.getString(i).substring(0, 13) + ":00");
        int c = cielo(num(hc, "cloud_cover_low_" + m, j), num(hc, "cloud_cover_mid_" + m, j), num(hc, "cloud_cover_high_" + m, j)); if (c >= 0) v.add(c);
      }
      if (puesta != null && !v.isEmpty()) {
        JSONObject a = new JSONObject(); a.put("hora", puesta.substring(11, 16)); a.put("cielo", centralBajo(v)); a.put("seguridad", seguridad(v, AIRE.length)); dia.put("atardecer", a);
      }
    }
    JSONObject ayer = null;
    for (int i = 0; i < fechas.length(); i++) {
      JSONObject dia = dias.optJSONObject(fechas.getString(i)), n = Noche.armar(fechas.getString(i), hc);
      if (n != null && dia != null) dia.put("noche", n); else if (n != null && i == 0) ayer = n;
    }
    if (dias.length() == 0) throw new JSONException("sin datos");
    JSONObject out = new JSONObject(); out.put("v", V);
    // Marea: nivel del mar hora por hora frente a Hanga Roa; la pantalla busca la alta y la baja.
    JSONObject hm = agua.getJSONObject(2).getJSONObject("hourly"); JSONArray nivel = hm.optJSONArray("sea_level_height_msl");
    if (nivel != null) { JSONObject m = new JSONObject(); m.put("desde", hm.getJSONArray("time").getString(0)); m.put("nivel", nivel); out.put("marea", m); } out.put("generado", ahora); out.put("modelos", hay); out.put("dias", dias); if (ayer != null) out.put("nocheAyer", ayer);
    return out;
  }
}

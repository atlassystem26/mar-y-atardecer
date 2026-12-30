package app.marycielo.rapanui;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Cómo se verán las estrellas la noche que empieza un día: nubes, luna, abrigo y qué buscar. */
final class Noche {
  static final int PASO = 10; // minutos entre cálculos de posición
  interface Cuerpo { double[] ver(long t); }
  /** Lluvias de estrellas que se ven desde el hemisferio sur; noche del máximo según el calendario 2027 de la IMO. */
  private static final String[][] LLUVIAS = {
    {"02-07", "Alfa Centáuridas", "pocas, unas 6 por hora en un cielo perfecto"}, {"05-05", "Eta Acuáridas", "hasta unas 50 por hora en un cielo perfecto; mejor antes de amanecer"},
    {"07-30", "Delta Acuáridas del sur", "hasta unas 25 por hora en un cielo perfecto"}, {"10-21", "Oriónidas", "hasta unas 20 por hora en un cielo perfecto; mejor después de medianoche"},
    {"11-17", "Leónidas", "hasta unas 15 por hora en un cielo perfecto; mejor antes de amanecer"}, {"12-06", "Púpidas-Vélidas", "unas 10 por hora en un cielo perfecto"}, {"12-13", "Gemínidas", "la más intensa del año; mejor después de medianoche"}};
  /** Eclipses calculados para la isla. La fecha es la de la noche en que conviene avisar. */
  private static final String[][] ECLIPSES = {
    {"2027-02-05", "Mañana temprano: eclipse parcial de Sol", "El sábado 6, con el máximo cerca de las 9:00. La Luna tapará casi la mitad del ancho del Sol. Míralo solo con lentes para eclipse."},
    {"2027-08-16", "Eclipse penumbral de Luna", "Máximo cerca de la 1:15 de la madrugada. Es leve: la Luna apenas se oscurece."},
    {"2028-01-11", "Eclipse parcial de Luna muy leve", "Máximo cerca de las 23:15. Solo un borde se oscurece."},
    {"2028-01-25", "Mañana temprano: eclipse parcial de Sol", "Pequeño, con el máximo cerca de las 8:20. Míralo solo con lentes para eclipse."}};
  private static final Object[][] ESTRELLAS = {{"las Pléyades", 56.9, 24.1}, {"Aldebarán", 69.0, 16.5}, {"Régulo", 152.1, 12.0}, {"Espiga", 201.3, -11.2}, {"Antares", 247.4, -26.4}};
  private static final Object[][] PAISAJE = {{"Orión y las Tres Marías", 84.0, -1.2, 25}, {"La Cruz del Sur", 187.5, -60.0, 25}, {"Escorpión", 247.4, -26.4, 25}};

  static String hora(long t) { return Datos.formato("H:mm", t); }
  static String rumbo(double a) { return new String[] {"norte", "noreste", "este", "sureste", "sur", "suroeste", "oeste", "noroeste"}[(int) Math.round(a / 45) % 8]; }
  static String donde(double[] h) { return h[0] > 65 ? "casi sobre tu cabeza" : (h[0] < 25 ? "bajo, " : "") + "hacia el " + rumbo(h[1]); }
  private static long cruce(Cuerpo c, long a, long z, double alto, boolean sube) {
    for (long t = a; t < z; t += PASO * 60000L) {
      double x = c.ver(t)[0] - alto, y = c.ver(t + PASO * 60000L)[0] - alto;
      if (sube ? x < 0 && y >= 0 : x >= 0 && y < 0) return t + (long) (PASO * 60000L * (x / (x - y)));
    }
    return -1;
  }
  static long mediodia(String fecha) {
    Calendar k = Calendar.getInstance(Datos.ISLA); k.clear(); k.set(Integer.parseInt(fecha.substring(0, 4)), Integer.parseInt(fecha.substring(5, 7)) - 1, Integer.parseInt(fecha.substring(8, 10)), 12, 0); return k.getTimeInMillis();
  }

  /** nubes, etc. salen de la respuesta horaria del tiempo (h). Devuelve null si el pronóstico no cubre la noche. */
  static JSONObject armar(String fecha, JSONObject h) throws JSONException {
    long doce = mediodia(fecha), fin = doce + 24 * 3600000L;
    long puesta = cruce(Astro::verSol, doce, fin, -0.83, false), alba = cruce(Astro::verSol, doce, fin, -0.83, true), oscuro = cruce(Astro::verSol, doce, fin, -15, false), claro = cruce(Astro::verSol, doce, fin, -15, true);
    long medio = (oscuro + claro) / 2; double ilum = Astro.iluminada(medio), edad = Astro.edad(medio);

    // Hora por hora, desde que oscurece hasta que aclara.
    JSONArray horas = new JSONArray(); List<double[]> val = new ArrayList<>(); List<Long> ts = new ArrayList<>();
    for (long t = (puesta / 3600000L) * 3600000L; t <= alba + 3599999L; t += 3600000L) {
      int j = Pronostico.busca(h, Datos.formato("yyyy-MM-dd'T'HH:mm", t)); if (j < 0) return null;
      List<Double> nub = new ArrayList<>(), tem = new ArrayList<>(), vie = new ArrayList<>(), llu = new ArrayList<>(); double[] v = new double[Pronostico.AIRE.length];
      boolean conLuna = Astro.verLuna(t)[0] > 0;
      for (int m = 0; m < v.length; m++) {
        String s = "_" + Pronostico.AIRE[m]; double b = Pronostico.num(h, "cloud_cover_low" + s, j), c = Pronostico.num(h, "cloud_cover_mid" + s, j), a = Pronostico.num(h, "cloud_cover_high" + s, j);
        // Las nubes altas son más transparentes: cuentan a medias.
        double n = 100 * (1 - (1 - b / 100) * (1 - c / 100) * (1 - 0.5 * a / 100)); nub.add(n);
        double r = Pronostico.num(h, "precipitation" + s, j); llu.add(r); tem.add(Pronostico.num(h, "temperature_2m" + s, j)); vie.add(Pronostico.num(h, "wind_speed_10m" + s, j));
        v[m] = Double.isNaN(n) ? Double.NaN : r >= 0.2 ? 0 : (1 - n / 100) * (conLuna ? 1 - 0.6 * ilum : 1);
      }
      double n = Pronostico.mediana(nub); if (Double.isNaN(n)) return null;
      JSONObject o = new JSONObject(); o.put("t", t); o.put("h", Integer.parseInt(Datos.formato("H", t))); o.put("nubes", Math.round(n)); o.put("aire", Pronostico.seguro(Pronostico.mediana(tem))); o.put("viento", Pronostico.seguro(Pronostico.mediana(vie))); o.put("lluvia", Pronostico.seguro(Pronostico.mediana(llu)));
      horas.put(o);
      if (t >= oscuro - 600000L && t <= claro) { val.add(v); ts.add(t); }
    }
    if (val.size() < 3) return null;
    // Las mejores dos horas seguidas dentro de las cinco primeras de oscuridad; si más tarde es mucho mejor, se dice aparte.
    int mejor = 0, tarde = 0; double vm = -1, vt = -1;
    for (int i = 0; i + 1 < val.size(); i++) { double x = valor(val, i); if (i <= 4 && x > vm + 0.03) { vm = x; mejor = i; } if (i > 4 && x > vt + 0.03) { vt = x; tarde = i; } }
    List<Integer> notas = new ArrayList<>();
    for (int m = 0; m < Pronostico.AIRE.length; m++) { double x = (val.get(mejor)[m] + val.get(mejor + 1)[m]) / 2; if (!Double.isNaN(x)) notas.add(nota(x)); }
    JSONObject n = new JSONObject(); n.put("puesta", puesta); n.put("alba", alba); n.put("oscuro", oscuro); n.put("claro", claro); n.put("horas", horas);
    n.put("nota", nota(vm)); n.put("seguridad", Pronostico.seguridad(notas, Pronostico.AIRE.length)); n.put("mejor", hora(ts.get(mejor)) + " a " + hora(ts.get(mejor) + 7200000L));
    n.put("despues", nota(vt) > nota(vm) ? hora(ts.get(tarde)) + " a " + hora(ts.get(tarde) + 7200000L) : "");
    long centro = ts.get(mejor) + 3600000L; JSONObject c = horas.getJSONObject((int) ((centro - horas.getJSONObject(0).getLong("t")) / 3600000L));
    n.put("nubes", c.get("nubes")); n.put("aire", c.get("aire")); n.put("viento", c.get("viento"));
    if (!c.isNull("aire")) n.put("abrigo", abrigo(c.getDouble("aire"), c.optDouble("viento", 0)));

    JSONObject l = new JSONObject(); l.put("ilum", Math.round(ilum * 100)); l.put("edad", Math.round(edad)); l.put("fase", Astro.fase(edad));
    // Salida y puesta más cercanas a la noche: entre las 12:00 de hoy y las 12:00 de mañana.
    long sale = cruce(Astro::verLuna, doce, fin, -0.83, true), pone = cruce(Astro::verLuna, doce, fin, -0.83, false);
    l.put("sale", sale < 0 ? "" : hora(sale)); l.put("pone", pone < 0 ? "" : hora(pone)); l.put("saleT", sale); l.put("poneT", pone);
    JSONArray alt = new JSONArray(); for (long t = puesta; t <= alba; t += 1800000L) alt.put(Math.round(Astro.verLuna(t)[0])); l.put("altura", alt); n.put("luna", l);

    n.put("eventos", eventos(fecha, oscuro, claro, ilum, edad)); n.put("mirar", mirar(oscuro, claro, ilum));
    return n;
  }
  /** La noche en curso o la que viene: la primera cuyo amanecer no ha llegado. */
  static JSONObject actual(JSONObject guardado, long ahora) throws JSONException {
    JSONObject d = guardado.getJSONObject("dias"), m = guardado.optJSONObject("nocheAyer"); if (m != null && m.getLong("alba") <= ahora) m = null;
    for (java.util.Iterator<String> i = d.keys(); i.hasNext(); ) { JSONObject n = d.getJSONObject(i.next()).optJSONObject("noche"); if (n != null && n.getLong("alba") > ahora && (m == null || n.getLong("alba") < m.getLong("alba"))) m = n; }
    return m;
  }
  private static double valor(List<double[]> v, int i) { List<Double> x = new ArrayList<>(); for (int m = 0; m < v.get(i).length; m++) x.add((v.get(i)[m] + v.get(i + 1)[m]) / 2); double r = Pronostico.mediana(x); return Double.isNaN(r) ? 0 : r; }
  /** 0 mala, 1 regular, 2 buena, 3 excelente. Cortes sin calibrar. */
  static int nota(double v) { return v >= 0.75 ? 3 : v >= 0.55 ? 2 : v >= 0.3 ? 1 : 0; }
  /** Para alguien friolento, quieto y de noche. Cortes sin calibrar. */
  static String abrigo(double c, double kmh) {
    double s = c - Math.max(0, kmh - 10) * 0.12;
    return s >= 22 ? "Agradable para tirarse a mirar" : s >= 19 ? "Fresco: lleva polerón" : s >= 16 ? "Frío: lleva chaqueta y manta" : "Muy frío: abrígate bien";
  }
  private static JSONObject dato(String t, String d) throws JSONException { JSONObject o = new JSONObject(); o.put("t", t); o.put("d", d); return o; }

  static JSONArray eventos(String fecha, long oscuro, long claro, double ilum, double edad) throws JSONException {
    JSONArray r = new JSONArray();
    for (String[] e : ECLIPSES) if (e[0].equals(fecha)) r.put(dato(e[1], e[2]));
    for (String[] e : LLUVIAS) if (fecha.endsWith(e[0])) r.put(dato("Lluvia de estrellas: " + e[1], "Esta noche es el máximo, " + e[2] + "." + (ilum > 0.6 ? " La Luna brillante tapará varias." : "")));
    if (Astro.fase(edad).equals("Luna llena")) r.put(dato("Luna llena", "Linda para verla salir, pero borra las estrellas débiles."));
    // Encuentros: se busca el momento de la noche en que los dos se ven y están más juntos.
    String[] nom = new String[10]; Cuerpo[] c = new Cuerpo[10];
    for (int i = 0; i < 5; i++) { final int k = i; nom[i] = Astro.PLANETA[i]; c[i] = t -> Astro.verPlaneta(k, t); final double[] ad = {(Double) ESTRELLAS[i][1], (Double) ESTRELLAS[i][2]}; nom[5 + i] = (String) ESTRELLAS[i][0]; c[5 + i] = t -> Astro.horizonte(ad, t); }
    long a = oscuro - 30 * 60000L, z = claro + 30 * 60000L;
    if (ilum > 0.02) for (int i = 0; i < 10; i++) junta(r, "La Luna junto a " + nom[i], Astro::verLuna, c[i], a, z, 5);
    for (int i = 0; i < 5; i++) for (int j = i + 1; j < 10; j++) junta(r, nom[i] + " junto a " + nom[j], c[i], c[j], a, z, 2.5);
    return r;
  }
  private static void junta(JSONArray r, String titulo, Cuerpo a, Cuerpo b, long de, long hasta, double max) throws JSONException {
    double mejor = max; long cuando = 0; double[] v = null;
    for (long t = de; t <= hasta; t += 20 * 60000L) { double[] x = a.ver(t), y = b.ver(t); if (Math.min(x[0], y[0]) < 10) continue; double s = Astro.separacion(x, y); if (s < mejor) { mejor = s; cuando = t; v = x; } }
    if (v != null) r.put(dato(titulo, "Más juntos cerca de las " + hora(cuando) + ", " + donde(v) + "."));
  }
  /** Qué se puede buscar a ojo esa noche, en horas de oscuridad. */
  static JSONArray mirar(long oscuro, long claro, double ilum) throws JSONException {
    JSONArray r = new JSONArray(); double[] via = {266.4, -29.0};
    String v = rato(t -> Astro.horizonte(via, t), oscuro, claro, 20);
    boolean luz = ilum > 0.4; if (v != null) r.put(dato("Centro de la Vía Láctea", v + (luz ? " Se ve mejor cuando la Luna no está." : "")));
    for (int i = 1; i < 5; i++) { final int k = i; String x = rato(t -> Astro.verPlaneta(k, t), oscuro - 40 * 60000L, claro + 40 * 60000L, 10); if (x != null) r.put(dato(Astro.PLANETA[i], x)); }
    for (Object[] p : PAISAJE) { final double[] ad = {(Double) p[1], (Double) p[2]}; String x = rato(t -> Astro.horizonte(ad, t), oscuro, claro, (Integer) p[3]); if (x != null) r.put(dato((String) p[0], x)); }
    return r;
  }
  private static String rato(Cuerpo c, long a, long z, double min) {
    long de = 0, hasta = 0, alto = 0; double m = -90;
    for (long t = a; t <= z; t += PASO * 60000L) { double[] h = c.ver(t); if (h[0] < min) { if (de > 0) break; continue; } if (de == 0) de = t; hasta = t; if (h[0] > m) { m = h[0]; alto = t; } }
    if (de == 0 || hasta - de < 30 * 60000L) return null;
    long r = 600000L, de2 = Math.round(de / (double) r) * r, h2 = Math.round(hasta / (double) r) * r, al2 = Math.round(alto / (double) r) * r;
    boolean todo = de <= a + PASO * 60000L, fin = hasta >= z - PASO * 60000L;
    return (todo && fin ? "Toda la noche" : todo ? "Desde que oscurece hasta las " + hora(h2) : fin ? "Desde las " + hora(de2) + " hasta el amanecer" : "De " + hora(de2) + " a " + hora(h2)) + ". " + "Lo más alto a las " + hora(al2) + ", " + donde(c.ver(alto)) + ".";
  }
}

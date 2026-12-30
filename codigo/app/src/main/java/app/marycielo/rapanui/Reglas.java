package app.marycielo.rapanui;

import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Las mismas reglas de reglas.mjs. Una prueba compara ambas versiones caso por caso. */
final class Reglas {
  static final class Sitio {
    final String id, nombre; final double lat, lon, mira, sombraCentro, sombraAncho, sombraFactor; final boolean afuera;
    Sitio(String id, String nombre, double lat, double lon, double mira, double sc, double sa, double sf, boolean afuera) {
      this.id = id; this.nombre = nombre; this.lat = lat; this.lon = lon; this.mira = mira;
      sombraCentro = sc; sombraAncho = sa; sombraFactor = sf; this.afuera = afuera;
    }
  }
  static final class Tren { final double h, dir, t; Tren(double h, double dir, double t) { this.h = h; this.dir = dir; this.t = t; } }
  static final class Resultado { int nivel; double ola, pct; boolean turbia, aleja; int olas; }

  static volatile Sitio[] SITIOS = deFabrica();
  /** Bajo qué porcentaje del año es piscina y bajo cuál movido, por sitio (mismo orden que SITIOS). La última fila son las olas de Anakena: chicas, buenas, enormes. */
  static volatile double[][] CORTES = cortesDeFabrica();
  static double[][] cortesDeFabrica() { return new double[][] {{25, 65}, {25, 65}, {10, 25}, {25, 65}, {10, 25}, {25, 60, 85}}; }
  static Sitio[] deFabrica() { return new Sitio[] {
    new Sitio("vinapu", "Vinapu", -27.20, -109.40, 165, 238, 50, 0.35, false),
    new Sitio("hangatee", "Hanga Te'e", -27.20, -109.37, 170, 240, 35, 0.5, false),
    new Sitio("hangaroa", "Caleta de Hanga Roa", -27.15, -109.44, 280, 0, 0, 1, true),
    new Sitio("anakena", "Anakena", -27.07, -109.32, 0, 0, 0, 1, false),
    // Frente al último moai al norte de Tahai: los modelos no lo distinguen de la caleta, así que usa el mismo punto de mar. Va al final para no mover a los demás.
    new Sitio("hangakioe", "Hanga Kio'e", -27.15, -109.44, 290, 0, 0, 1, true),
  }; }
  /** Ajustes que llegan con una versión nueva. Con null vuelve a los de fábrica; si algo no calza, no cambia nada. */
  static void aplicar(JSONObject a) throws JSONException {
    Sitio[] s = deFabrica(); double[][] c = cortesDeFabrica();
    if (a != null) {
      JSONObject k = a.optJSONObject("cortes");
      if (k != null) for (int i = 0; i < c.length; i++) {
        JSONArray x = k.optJSONArray(i < s.length ? s[i].id : "olas"); if (x == null) continue;
        double antes = 0; for (int j = 0; j < c[i].length; j++) { c[i][j] = x.getDouble(j); if (!(c[i][j] > antes && c[i][j] < 100)) throw new JSONException("cortes fuera de rango"); antes = c[i][j]; }
      }
      JSONObject o = a.optJSONObject("sitios");
      if (o != null) for (int i = 0; i < s.length; i++) {
        JSONObject x = o.optJSONObject(s[i].id); if (x == null) continue;
        double f = x.optDouble("sombraFactor", s[i].sombraFactor), n = x.optDouble("sombraAncho", s[i].sombraAncho);
        if (!(f >= 0 && f <= 1 && n >= 0 && n <= 90)) throw new JSONException("sombra fuera de rango");
        s[i] = new Sitio(s[i].id, s[i].nombre, s[i].lat, s[i].lon, x.optDouble("mira", s[i].mira), x.optDouble("sombraCentro", s[i].sombraCentro), n, f, s[i].afuera);
      }
    }
    SITIOS = s; CORTES = c;
  }
  static Sitio sitio(String id) { for (Sitio s : SITIOS) if (s.id.equals(id)) return s; throw new IllegalArgumentException(id); }

  static double dif(double a, double b) { return Math.abs(((a - b + 540) % 360) - 180); }

  static double llega(double dir, Sitio s) {
    double d = dif(dir, s.mira);
    double e = d <= 60 ? 1 : d >= 130 ? 0.15 : 0.15 + 0.85 * (0.5 + 0.5 * Math.cos(Math.PI * (d - 60) / 70));
    if (s.sombraAncho > 0) {
      double x = dif(dir, s.sombraCentro);
      if (x < s.sombraAncho) e *= 1 - (1 - s.sombraFactor) * Math.cos(Math.PI / 2 * x / s.sombraAncho);
    }
    return e;
  }
  static double rompiente(double h, double t) { return 0.39 * Math.pow(9.81, 0.2) * Math.pow(t * h * h, 0.4); }

  /** viento en km/h; NaN si no hay dato. nivel: 0 piscina, 1 movido, 2 mejor no ir. */
  static Resultado evaluar(Sitio s, List<Tren> trenes, double kmh, double vdir, String modelo) {
    Resultado r = new Resultado();
    boolean hayViento = !Double.isNaN(kmh);
    double e = 0;
    for (Tren x : trenes) {
      if (!(x.h > 0) || Double.isNaN(x.dir) || !(x.t > 0)) continue;
      double sube = hayViento && kmh >= 15 && dif(x.dir, vdir) >= 120 ? 1.15 : 1;
      e += Math.pow(rompiente(x.h * llega(x.dir, s) * sube, x.t), 2);
      if (x.h >= 0.5 && x.t >= 8 && dif(x.dir, 0) <= 45) r.turbia = true;
    }
    r.ola = Math.sqrt(e);
    double[][] todos = CORTES; double[] k = todos[3], o = todos[todos.length - 1]; Sitio[] ss = SITIOS;
    for (int i = 0; i < ss.length; i++) if (ss[i].id.equals(s.id)) k = todos[i];
    r.pct = Clima.percentil(modelo, s.id, r.ola);
    r.nivel = r.ola < 0.6 || r.pct < k[0] ? 0 : r.pct < k[1] ? 1 : 2;
    r.olas = r.pct < o[0] ? 0 : r.pct < o[1] ? 1 : r.pct < o[2] ? 2 : 3;
    if (r.turbia) r.nivel = s.afuera ? 2 : Math.max(r.nivel, 1);
    if (hayViento) {
      double c = kmh * Math.max(0, Math.cos(Math.toRadians(dif(vdir, s.mira))));
      if (c >= 35 || kmh >= 45) r.nivel = 2;
      else if (c >= 20) r.nivel = Math.max(r.nivel, 1);
      if (s.afuera && kmh * -Math.cos(Math.toRadians(dif(vdir, s.mira))) >= 20) { r.aleja = true; r.nivel = Math.max(r.nivel, 1); }
    }
    return r;
  }
  static String agua(double c) { return Double.isNaN(c) ? "" : c >= 25 ? "Calentita" : c >= 23 ? "Agradable" : c >= 21 ? "Fresca" : "Fría"; }
}

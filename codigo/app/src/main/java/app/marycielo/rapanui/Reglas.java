package app.marycielo.rapanui;

import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Las mismas reglas de reglas.mjs. Una prueba compara ambas versiones caso por caso. */
final class Reglas {
  static final class Sitio {
    final String id, nombre; final double lat, lon, mira, sombraCentro, sombraAncho, sombraFactor; final boolean afuera;
    /** Cuánto se abre la bahía: ángulo con entrada total, ángulo donde casi no entra y lo que queda. Anakena es angosta: el oleaje del este casi no entra (video del 1-ene-2027). */
    final double[] abre;
    Sitio(String id, String nombre, double lat, double lon, double mira, double sc, double sa, double sf, boolean afuera) {
      this.id = id; this.nombre = nombre; this.lat = lat; this.lon = lon; this.mira = mira;
      sombraCentro = sc; sombraAncho = sa; sombraFactor = sf; this.afuera = afuera; abre = id.equals("anakena") ? new double[] {30, 85, 0.1} : new double[] {60, 130, 0.15};
    }
  }
  static final class Tren { final double h, dir, t; Tren(double h, double dir, double t) { this.h = h; this.dir = dir; this.t = t; } }
  static final class Resultado { int nivel; double seg, ola, pct; boolean turbia, aleja; int olas; }

  static volatile Sitio[] SITIOS = deFabrica();
  /** Bajo qué porcentaje del año es piscina, bueno y movido, por sitio (mismo orden que SITIOS). La última fila son las olas de Anakena: chicas, buenas, enormes. */
  static volatile double[][] CORTES = cortesDeFabrica();
  /** Error medido con un año de datos, mismo orden que SITIOS: fijo y parte por desacuerdo entre modelos. Más la parte por días que faltan. */
  static final double[][] ERROR = {{60, 1.04}, {30, 0.95}, {43, 0.7}, {234, 0.65}, {44, 0.77}};
  /** Los modelos de viento se equivocan unos 6 km/h contra lo medido en el aeropuerto (15 días de diciembre de 2026), aunque coincidan entre ellos. */
  static final double[] ERROR_VIENTO = {-6, 0, 6};
  /** El promedio de modelos aplana los días grandes: estirarlo 1,2 veces sube de 45 a 69% los días enormes avisados a 3 días (un año contra ERA5). */
  static final double ESTIRA = 1.2;
  static final double[] POR_DIA = {0, 5, 13, 23, 40, 60, 90}, Z = {-1.5932, -0.9674, -0.5895, -0.2822, 0, 0.2822, 0.5895, 0.9674, 1.5932};
  static double[][] cortesDeFabrica() { return new double[][] {{25, 45, 65}, {25, 45, 65}, {10, 17, 40}, {25, 45, 65}, {10, 17, 40}, {40, 80, 93}}; }
  static Sitio[] deFabrica() { return new Sitio[] {
    new Sitio("vinapu", "Vinapu", -27.20, -109.40, 165, 238, 50, 0.35, false),
    new Sitio("hangatee", "Vaihu", -27.20, -109.37, 170, 240, 35, 0.5, false),
    new Sitio("hangaroa", "Caleta de Hanga Roa", -27.15, -109.44, 280, 0, 0, 1, true),
    new Sitio("anakena", "Anakena", -27.07, -109.32, 335, 0, 0, 1, false),
    // Frente al último moai al norte de Tahai: los modelos no lo distinguen de la caleta, así que usa el mismo punto de mar. Va al final para no mover a los demás.
    new Sitio("hangakioe", "Último moai", -27.15, -109.44, 290, 0, 0, 1, true),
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
    double a = s.abre[0], b = s.abre[1], m = s.abre[2], e = d <= a ? 1 : d >= b ? m : m + (1 - m) * (0.5 + 0.5 * Math.cos(Math.PI * (d - a) / (b - a)));
    if (s.sombraAncho > 0) {
      double x = dif(dir, s.sombraCentro);
      if (x < s.sombraAncho) e *= 1 - (1 - s.sombraFactor) * Math.cos(Math.PI / 2 * x / s.sombraAncho);
    }
    return e;
  }
  static double rompiente(double h, double t) { return 0.39 * Math.pow(9.81, 0.2) * Math.pow(t * h * h, 0.4); }

  /** viento en km/h; NaN si no hay dato. nivel: 0 piscina, 1 bueno, 2 movido, 3 mejor no ir. */
  static Resultado evaluar(Sitio s, List<Tren> trenes, double kmh, double vdir, String modelo) {
    Resultado r = new Resultado();
    boolean hayViento = !Double.isNaN(kmh);
    double e = 0, mayor = 0;
    for (Tren x : trenes) {
      if (!(x.h > 0) || Double.isNaN(x.dir) || !(x.t > 0)) continue;
      double sube = hayViento && kmh >= 15 && dif(x.dir, vdir) >= 120 ? 1.15 : 1;
      double q = Math.pow(rompiente(x.h * llega(x.dir, s) * sube, x.t), 2); e += q;
      if (q > mayor) { mayor = q; r.seg = x.t; }
      if (x.h >= 0.5 && x.t >= 8 && dif(x.dir, 0) <= 45) r.turbia = true;
    }
    r.ola = Math.sqrt(e);
    double[][] todos = CORTES;
    r.pct = Clima.percentil(modelo, s.id, r.ola); r.aleja = hayViento && aleja(s, kmh, vdir);
    r.nivel = Math.max(tramo(r.ola < 0.6 ? 0 : r.pct, todos[indice(s)]), Math.max(piso(s, kmh, vdir), r.turbia ? pisoNorte(s) : 0));
    r.olas = tramo(r.pct, todos[todos.length - 1]);
    return r;
  }
  static int indice(Sitio s) { Sitio[] ss = SITIOS; for (int i = 0; i < ss.length; i++) if (ss[i].id.equals(s.id)) return i; throw new IllegalArgumentException(s.id); }
  private static int tramo(double p, double[] k) { return p < k[0] ? 0 : p < k[1] ? 1 : p < k[2] ? 2 : 3; }
  /** Con oleaje del norte: caleta y su costa siempre malas, Anakena movida, costa sur a lo más "bueno" (queda al otro lado de la isla). */
  private static int pisoNorte(Sitio s) { return !s.afuera && llega(0, s) < 0.5 ? 1 : 2; }
  static boolean aleja(Sitio s, double kmh, double dir) { return s.afuera && -kmh * Math.cos(Math.toRadians(dif(dir, s.mira))) >= 20; }
  /** Lo peor que puede dejar el viento, sin mirar la ola. */
  static int piso(Sitio s, double kmh, double dir) {
    if (Double.isNaN(kmh)) return 0;
    double c = kmh * Math.cos(Math.toRadians(dif(dir, s.mira)));
    return c >= 35 || kmh >= 45 ? 3 : c >= 20 || aleja(s, kmh, dir) ? 2 : c >= 12 ? 1 : 0;
  }
  /** Cara de la ola en Anakena: 0 limpia, 1 algo picada, 2 picada, según el viento que entra desde el mar. Supuesto. */
  static int cara(Sitio s, double kmh, double dir) { double c = kmh * Math.cos(Math.toRadians(dif(dir, s.mira))); return c >= 18 || kmh >= 40 ? 2 : c >= 8 || (kmh >= 20 && c > -10) ? 1 : 0; }
  static final class Junto { int nivel, olas; double piscina, buena, pct, grandes; }
  private static int centro(double[] a) { double t = 0; for (int i = 0; i < 3; i++) { t += a[i]; if (t > 0.5 + 1e-9) return i; } return 3; }
  /** Una ola chica no molesta para snorkel aunque sea grande para ese sitio: bajo 0,5 m no cuenta y desde 0,7 m cuenta entera.
   *  Junta todos los modelos de ola y de viento: recorre cada caso posible y cuenta en cuántos el mar queda en cada nivel. */
  static Junto combinar(Sitio s, List<Resultado> olas, List<double[]> vientos, int dia) {
    int n = olas.size(), i0 = indice(s); double m = 0, mo = 0, v = 0, pn = 0; double[] p = new double[n]; double[][] c = CORTES;
    for (int i = 0; i < n; i++) { Resultado r = olas.get(i); p[i] = r.pct * Math.max(0, Math.min(1, (r.ola - 0.5) / 0.2)); m += p[i] / n; mo += r.pct / n; if (r.turbia) pn += 1.0 / n; }
    for (double x : p) v += (x - m) * (x - m) / n;
    double e = Math.sqrt(ERROR[i0][0] + ERROR[i0][1] * v + POR_DIA[Math.max(0, Math.min(6, dia))]); int nv = Math.max(1, vientos.size() * ERROR_VIENTO.length);
    double[] cu = new double[4], ol = new double[4];
    for (double z : Z) {
      double q = Math.max(0, Math.min(100, m + e * z)), k = 1.0 / (Z.length * nv); int b = tramo(q, c[i0]);
      ol[tramo(50 + ESTIRA * (mo - 50) + e * z, c[c.length - 1])] += 1.0 / Z.length;
      for (int i = 0; i < nv; i++) { int w = Math.max(b, vientos.isEmpty() ? 0 : piso(s, Math.max(0, vientos.get(i / ERROR_VIENTO.length)[0] + ERROR_VIENTO[i % ERROR_VIENTO.length]), vientos.get(i / ERROR_VIENTO.length)[1])); cu[w] += k * (1 - pn); cu[Math.max(w, pisoNorte(s))] += k * pn; }
    }
    Junto r = new Junto(); r.nivel = centro(cu); r.piscina = cu[0]; r.buena = cu[0] + cu[1]; r.pct = mo; r.olas = centro(ol); r.grandes = ol[2] + ol[3]; return r;
  }
  static String agua(double c) { return Double.isNaN(c) ? "" : c >= 25 ? "Calentita" : c >= 23 ? "Agradable" : c >= 21 ? "Fresca" : "Fría"; }
}

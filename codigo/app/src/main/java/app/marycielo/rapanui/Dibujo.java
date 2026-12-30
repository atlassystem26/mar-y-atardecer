package app.marycielo.rapanui;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** El widget: qué dice y cómo se dibuja. No depende de Android, así se puede probar y mirar sin teléfono. */
final class Dibujo {
  static final String[] IDS = {"vinapu", "hangatee", "hangaroa", "hangakioe", "anakena"}, NOMBRE = {"Vinapu", "Hanga Te'e", "Caleta", "Último moai", "Anakena"};
  static final String[] ESTADO = {"Piscina", "Bueno", "Movido", "No ir"}, OLAS = {"Sin olas", "Chicas", "Buenas", "Enormes"}, NOTA = {"Mala", "Regular", "Buena", "Excelente"};
  /** tono: 0 verde, 1 verde claro, 2 ámbar, 3 rojo, 4 olas, 5 dudoso. dibujo: tamaño de la ola del ícono. */
  static final class Sitio { String nombre, estado; int tono, dibujo; }
  static final class Datito { int icono; String valor, nota; }
  String cuando = "", titulo = "Mar y atardecer", datos = "", leido = "";
  final List<Sitio> sitios = new ArrayList<>(); final List<Datito> datitos = new ArrayList<>();
  /** De noche el widget cambia a estrellas: % despejado por hora, y cuáles son las mejores. */
  boolean deNoche, deTarde, cambia; String sigue = "mar";
  /** Atardecer: puntos de 0 a 100, y por día {puntos, lugar en el ranking}. */
  int puntos, nivel; String vale = "", horaSol = "", finSol = ""; final List<int[]> fila = new ArrayList<>(); final List<String> filaDia = new ArrayList<>();
  int[] despejado, horas; boolean[] mejores, pasadas; int[] altura = {}; long desde, puesta; String corto = "", abrigo = "", paso = "", evento = "";
  double[] marea; float mareaHora = -1; int lunaIlum = -1; boolean lunaCrece;

  static Dibujo aviso(String titulo, String detalle) { Dibujo d = new Dibujo(); d.titulo = titulo; d.cuando = detalle; d.leido = titulo + ". " + detalle; return d; }

  /** vista: "mar" o "noche" si la persona lo eligió con el botón; vacío, según la hora. */
  static Dibujo leer(String guardado, String error, boolean cargando, JSONObject aj, String vista, long ahora) throws JSONException {
    if (guardado.isEmpty()) return aviso(cargando ? "Actualizando…" : "Mar y atardecer", error.isEmpty() ? "Toca la flecha para traer el pronóstico" : error + ". Revisa la conexión");
    String[] t = Datos.momento(ahora, aj); JSONObject o = new JSONObject(guardado), dias = o.getJSONObject("dias"), dia = dias.optJSONObject(t[0]), h = dia == null ? null : dia.getJSONObject("horas").optJSONObject(t[1]);
    if (h == null) return aviso("Pronóstico vencido", cargando ? "Actualizando…" : "Toca la flecha para actualizar");
    Dibujo d = new Dibujo(); d.cuando = t[2] + " a las " + t[1] + ":00";
    long gen = o.getLong("generado"); d.datos = cargando ? "actualizando…" : !error.isEmpty() ? "sin conexión" : "datos " + Datos.formato(ahora - gen > 20 * 3600000L ? "HH:mm 'del' d/M" : "HH:mm", gen);
    JSONArray ver = aj.optJSONArray("sitios"); String mejor = null; int mn = 9, mb = -1; double mp = 999; boolean seg = false; JSONObject an = null;
    for (int i = 0; i < IDS.length; i++) {
      JSONObject s = h.optJSONObject(IDS[i]); if (s == null || !elegido(ver, IDS[i])) continue;
      boolean ana = IDS[i].equals("anakena"), olas = ana && s.getInt("olas") >= 1 && !(s.getInt("nivel") <= 1 && s.getInt("olas") < 2); int n = s.getInt(olas ? "olas" : "nivel"); boolean duda = s.getString(olas ? "olasSeguridad" : "seguridad").equals("baja");
      Sitio x = new Sitio(); x.nombre = NOMBRE[i]; x.estado = (olas ? OLAS : ESTADO)[n] + (duda ? "?" : ""); x.tono = duda ? 5 : olas ? 4 : n; x.dibujo = n; d.sitios.add(x);
      if (olas) an = s;
      if (!ana || s.getInt("nivel") <= 1) {
        int nv = s.getInt("nivel"), b = s.optInt("buena", 50); double p = s.optDouble("pct", 50);
        if (b > mb || b == mb && (nv < mn || nv == mn && p < mp)) { mn = nv; mb = b; mp = p; mejor = NOMBRE[i]; seg = !s.getString("seguridad").equals("baja"); }
      }
    }
    boolean grandes = an != null && an.getInt("olas") >= 2 && !an.getString("olasSeguridad").equals("baja");
    d.titulo = mejor != null && mn <= 1 && seg ? (mn == 0 ? "Piscina en " : "Buen snorkel en ") + mejor : grandes ? "Olas " + OLAS[an.getInt("olas")].toLowerCase() + " en Anakena" : mejor != null && mn <= 1 ? mejor + ", con dudas" : mejor != null && mn == 2 ? "Lo más tranquilo: " + mejor : mejor != null ? "No es día de snorkel" : "Anakena: " + (an == null ? "" : OLAS[an.getInt("olas")].toLowerCase());
    d.titulo = d.titulo.replace("en Último", "en el último");

    int prob = d.titulo.startsWith("Olas") || d.titulo.startsWith("Anakena:") ? an == null ? -1 : an.optInt("grandes", -1) : mb;
    if (prob >= 0 && !d.titulo.startsWith("Lo más") && !d.titulo.startsWith("No es") && !d.titulo.startsWith("Anakena:")) d.cuando += ", " + prob + "% probable";
    JSONObject no = Noche.actual(o, ahora), de = dias.optJSONObject(Datos.formato("yyyy-MM-dd", ahora));
    // Aunque el mar ya muestre mañana, el atardecer de hoy sigue ahí hasta que el sol se pone.
    JSONObject a = (no != null && de != null && ahora < no.getLong("puesta") ? de : dia).optJSONObject("atardecer"); if (a != null) d.dato(0, a.getString("hora") + " · " + a.getInt("puntos") + "/100", "Atardecer " + Tarde.NOTA[a.getInt("nivel")].toLowerCase(java.util.Locale.ROOT) + (a.getString("seguridad").equals("baja") ? "?" : ""));
    JSONObject s = h.optJSONObject("hangaroa"); if (s != null && !s.isNull("agua")) d.dato(1, Math.round(s.getDouble("agua")) + "°", "Agua");
    if (s != null && !s.isNull("aire")) d.dato(2, Math.round(s.getDouble("aire")) + "°", "Aire");
    if (no != null) { JSONObject l = no.getJSONObject("luna"); d.lunaIlum = l.getInt("ilum"); d.lunaCrece = l.getInt("edad") < 180; d.dato(3, NOTA[no.getInt("nota")] + (no.getString("seguridad").equals("baja") ? "?" : ""), "Estrellas"); }
    JSONObject m = o.optJSONObject("marea");
    if (m != null) {
      int i0 = (int) Math.round((Noche.mediodia(t[0]) - Noche.mediodia(m.getString("desde").substring(0, 10))) / 3600000.0); JSONArray v = m.getJSONArray("nivel");
      if (i0 >= 0 && i0 + 23 < v.length()) { d.marea = new double[i0 + 24 < v.length() ? 25 : 24]; for (int i = 0; i < d.marea.length; i++) { d.marea[i] = v.optDouble(i0 + i, Double.NaN); if (Double.isNaN(d.marea[i])) { d.marea = null; break; } } d.mareaHora = Integer.parseInt(t[1]); }
    }
    // Sin elegir nada: el mar de día, el atardecer desde una hora y cuarto antes, y las estrellas de noche.
    List<JSONObject> soles = Tarde.vienen(dias, ahora); boolean hayN = no != null && !oculto(aj, "noche"), hayT = !soles.isEmpty() && !oculto(aj, "sol");
    String v0 = !vista.isEmpty() ? vista : hayN && ahora >= no.getLong("puesta") ? "noche" : hayT && soles.get(0).getLong("t") - ahora <= 75 * 60000L ? "tarde" : "mar"; if (v0.equals("noche") && !hayN || v0.equals("tarde") && !hayT) v0 = "mar";
    d.cambia = hayN || hayT; d.sigue = v0.equals("mar") ? hayT ? "tarde" : "noche" : v0.equals("tarde") && hayN ? "noche" : "mar";
    if (v0.equals("tarde")) d.tarde(soles, ahora);
    if (v0.equals("noche")) d.noche(no, ahora, mejor == null ? "" : mn == 3 ? "No ir" : mejor, t[2]);
    StringBuilder b = new StringBuilder(d.cuando + ". " + d.titulo + ". "); for (Sitio x : d.sitios) b.append(x.nombre).append(": ").append(x.estado).append(". ");
    for (Datito x : d.datitos) b.append(x.nota).append(" ").append(x.valor).append(". "); d.leido = b.toString();
    return d;
  }
  private static String las(String h) { return (h.startsWith("1:") ? "la " : "las ") + h; }
  static boolean oculto(JSONObject aj, String que) { JSONArray v = aj.optJSONArray("oculto"); if (v != null) for (int i = 0; i < v.length(); i++) if (que.equals(v.optString(i))) return true; return false; }
  private void tarde(List<JSONObject> l, long ahora) throws JSONException {
    deTarde = true; sitios.clear(); datitos.clear(); marea = null; JSONObject a = l.get(0); puntos = a.getInt("puntos"); nivel = a.getInt("nivel"); horaSol = a.getString("hora"); finSol = a.getString("fin"); vale = Tarde.vale(a);
    boolean hoy = Datos.formato("yyyy-MM-dd", a.getLong("t")).equals(Datos.formato("yyyy-MM-dd", ahora)); evento = hoy ? "Atardecer de hoy" : "Atardecer de mañana"; corto = a.getString("corto"); titulo = Tarde.NOTA[nivel] + (a.getString("seguridad").equals("baja") ? "?" : ""); cuando = evento + " a las " + horaSol + ", " + puntos + " de 100. " + vale;
    for (int i = 0; i < l.size(); i++) { fila.add(new int[] {l.get(i).getInt("puntos"), Tarde.lugar(l, i)}); filaDia.add(i == 0 ? hoy ? "Hoy" : "Mañ." : Datos.formato("EEE", l.get(i).getLong("t")).replace(".", "") + " " + Datos.formato("d", l.get(i).getLong("t"))); }
  }
  private void noche(JSONObject n, long ahora, String sitio, String como) throws JSONException {
    deNoche = true; sitios.clear(); datitos.clear(); marea = null; int nota = n.getInt("nota"); JSONArray ev = n.getJSONArray("eventos"), hs = n.getJSONArray("horas"); JSONObject l = n.getJSONObject("luna");
    titulo = new String[] {"Mala noche para estrellas", "Noche regular para estrellas", "Buena noche para estrellas", "Noche excelente para estrellas"}[nota];
    if (ev.length() > 0) evento = ev.getJSONObject(0).getString("t"); cuando = ev.length() > 0 ? ev.getJSONObject(0).getString("t") : nota == 0 ? "Esta noche" : "Mejor de " + n.getString("mejor") + (n.getString("seguridad").equals("baja") ? ", dudoso" : ""); datos = ""; corto = NOTA[nota] + (n.getString("seguridad").equals("baja") ? "?" : "");
    puesta = n.getLong("puesta"); JSONArray al = l.getJSONArray("altura"); altura = new int[al.length()]; for (int i = 0; i < altura.length; i++) altura[i] = al.getInt(i);
    List<JSONObject> v = new ArrayList<>(); long osc = n.getLong("oscuro") - 1800000L, cla = n.getLong("claro"); for (int i = 0; i < hs.length(); i++) { long x = hs.getJSONObject(i).getLong("t"); if (x >= osc && x <= cla) v.add(hs.getJSONObject(i)); }
    int k = v.size(); if (k > 0) desde = v.get(0).getLong("t"); despejado = new int[k]; horas = new int[k]; mejores = new boolean[k]; pasadas = new boolean[k]; int de = Integer.parseInt(n.getString("mejor").split(":")[0]);
    for (int i = 0; i < k; i++) { despejado[i] = 100 - v.get(i).getInt("nubes"); horas[i] = v.get(i).getInt("h"); mejores[i] = nota > 0 && (horas[i] == de || horas[i] == (de + 1) % 24); pasadas[i] = v.get(i).getLong("t") + 3600000L <= ahora; }
    if (!n.isNull("aire")) abrigo = Math.round(n.getDouble("aire")) + "°, " + (n.getString("abrigo").startsWith("Agradable") ? "agradable" : n.getString("abrigo").startsWith("Fresco") ? "polerón" : "abrígate");
    long alba = n.getLong("alba"), s0 = l.getLong("saleT"), p0 = l.getLong("poneT"); boolean s1 = s0 > puesta && s0 < alba, p1 = p0 > puesta && p0 < alba;
    paso = s1 ? "Luna desde " + las(l.getString("sale")) : p1 ? "Luna hasta " + las(l.getString("pone")) : altura.length > 0 && altura[altura.length / 2] > 0 ? "Luna toda la noche" : "Sin luna";
    long sale = l.getLong("saleT"), pone = l.getLong("poneT"); if (sale > ahora && !(pone > ahora && pone < sale)) dato(3, l.getString("sale"), "Sale la luna"); else if (pone > ahora) dato(3, l.getString("pone"), "Se va la luna"); else dato(3, lunaIlum + "%", "Luna");
    dato(4, n.getInt("nubes") + "%", "Nubes"); if (!n.isNull("aire")) dato(2, Math.round(n.getDouble("aire")) + "°", n.getString("abrigo").startsWith("Agradable") ? "Agradable" : n.getString("abrigo").startsWith("Fresco") ? "Polerón" : "Abrígate");
    if (!sitio.isEmpty()) dato(5, sitio, como);
  }
  static boolean elegido(JSONArray v, String id) { if (v == null || v.length() == 0) return true; for (int i = 0; i < v.length(); i++) if (id.equals(v.optString(i))) return true; return false; }
  private void dato(int icono, String valor, String nota) { Datito x = new Datito(); x.icono = icono; x.valor = valor; x.nota = nota; datitos.add(x); }

  // ---- Dibujo ----
  private static final int[] OSCURO = {0xFF86E5AE, 0xFFD2EA7E, 0xFFFFCB6B, 0xFFFF9C8C, 0xFF85CBFF, 0xFFCBD5DA}, CLARO = {0xFF0E7A42, 0xFF587400, 0xFF9A5B00, 0xFFC0341F, 0xFF0B5FAE, 0xFF5B6B72}, FUERTE = {0xFF00703C, 0xFF9BD04A, 0xFFFFD21F, 0xFFC42D15, 0xFF005BBB, 0xFFD5DBDE};
  /** De noche todos los aspectos se oscurecen, cada uno con su tono. Mismo orden que Aspecto. */
  private static final int[][] NOCHE = {{0xFF251C5C, 0xFF0D0B1F}, {0xFF4A2D5E, 0xFF1D0E26}, {0xFF0B3A5C, 0xFF06182E}, {0xFF1D2B6B, 0xFF0F1740}, {0xFF1D1847, 0xFF0D0B1F}, {0xFF111111, 0xFF111111}};
  private static final int[][] TARDE = {{0xFF3B2A5E, 0xFFB4502F}, {0xFF5A3A6E, 0xFFB04A3A}, {0xFF0B4A6C, 0xFFB5502F}, {0xFF1D2B6B, 0xFF9C4A50}, {0xFF1D1847, 0xFF7A3550}, {0xFF111111, 0xFF111111}};
  /** Color del sol según el nivel: gris, pálido, dorado, encendido. */
  private static final int[] SOL = {0xFFB9B3BD, 0xFFF0D9B5, 0xFFFFC46B, 0xFFFF9F45};
  static float cabe(Lienzo g, String s, float tam, float min, int f, float w) { while (tam > min && g.ancho(s, tam, f) > w) tam -= 0.5f; return tam; }

  void pintar(Lienzo g, float w, float h, Aspecto a) {
    float m = 14, y; boolean chico = w < 270; int boton = a.boton, tinta = a.tinta, suave = a.suave;
    if (deTarde) { int[] c = TARDE[a.ordinal()]; g.fondo(w, h, 22, c[0], c[1]); tinta = 0xFFFFFFFF; suave = 0xFFFFE2CC; if (a == Aspecto.original || a == Aspecto.vistazo) boton = 0xFFFFD9A0; }
    else if (deNoche) { int[] c = NOCHE[a.ordinal()]; g.fondo(w, h, 22, c[0], c[1]); adorno(g, w, h, Aspecto.noche); tinta = 0xFFFFFFFF; suave = 0xFFD3CCF3; if (a == Aspecto.original) boton = 0xFFF7E7A6; }
    else { g.fondo(w, h, 22, a.arriba, a.abajo); adorno(g, w, h, a); }
    // Botón de actualizar: es el sol, la luna o una burbuja, según el aspecto.
    float bx = w - 29, by = 29; g.circulo(bx, by, 17, boton); flecha(g, bx, by, 0xFF16323A);
    // Botón para pasar del mar a las estrellas y al revés: muestra lo que se verá al tocarlo.
    float der = cambia ? 106 : 74; if (cambia) { g.circulo(bx - 40, by, 17, boton); if (sigue.equals("mar")) ola(g, bx - 40, by, 13, 1, 0xFF16323A); else if (sigue.equals("tarde")) ponerse(g, bx - 40, by, 0xFF16323A); else estrella(g, bx - 40, by + 0.5f, 10, 0xFF16323A); }
    if (deNoche || deTarde) {
      String corto = deTarde ? titulo : this.corto;
      // El evento de la noche, si hay, toma el lugar de "Esta noche".
      String e = evento.isEmpty() ? "Esta noche" : evento; float libre = w - der - m + 10, n = a.titulo != null ? 24 : 18;
      if (chico) { g.texto(e, m, 23, cabe(g, e, 12, 8, 0, libre), 0, suave, 0); g.texto(corto, m, 46, cabe(g, corto, n + 2, 12, 2, libre), 2, tinta, 0); }
      else { e += ":"; float tc = g.ancho(corto, n, 2), te = cabe(g, e, 14, 8, 0, libre - tc - 6); g.texto(e, m, 35, te, 0, suave, 0); g.texto(corto, m + g.ancho(e, te, 0) + 6, 35, n, 2, tinta, 0); }
      y = chico ? 56 : 52; if (deTarde) { tarde(g, w, h, m, y, a); return; } boolean mas = h >= 250; cielo(g, m, y, w - 2 * m, h - y - (mas ? 60 : 12)); if (!mas) return;
    } else {
    String c = cuando + (datos.isEmpty() || chico ? "" : " · " + datos);
    g.texto(c, m, 23, cabe(g, c, 12, 8, 0, w - der + 4), 0, suave, 0);
    String titulo = chico ? this.titulo.replace("Lo más tranquilo: ", "Mejor: ") : this.titulo; float base = a.titulo != null ? 30 : 22, tt = cabe(g, titulo, base, a.titulo != null ? 14 : 10, 2, w - der); g.texto(titulo, m, 47, tt, 2, tinta, 0);
    }
    if (sitios.isEmpty() && datitos.isEmpty()) return;
    boolean bajo = chico && h < 215; y = 58; float pie = bajo ? 28 : 44, libre = h - y - pie - 12;
    int col = chico && sitios.size() > 2 ? 2 : Math.max(1, sitios.size()), filas = (sitios.size() + col - 1) / col;
    boolean curva = marea != null && libre - 66 * filas >= 46; float th = Math.min(filas == 1 ? 92 : 60, (libre - (curva ? 46 : 0) - 6 * (filas - 1)) / filas), tw = (w - 2 * m - 6 * (col - 1)) / col;
    if (!deNoche) for (int i = 0; i < sitios.size(); i++) tarjeta(g, m + (i % col) * (tw + 6), y + (i / col) * (th + 6), tw, th, sitios.get(i), a);
    y += filas * (th + 6);
    if (curva) marea(g, m, y + 2, w - 2 * m, h - pie - y - 10, a);
    int nd = deNoche && chico ? Math.min(3, datitos.size()) : datitos.size(); boolean vin = !deNoche && !bajo && nd > 1 && datitos.get(0).icono == 0; float dw = (w - 2 * m) / (vin ? nd + 0.8f : nd), dy = bajo ? h - 40 : h - pie - 4;
    for (int i = 0; i < nd; i++) {
      Datito d = datitos.get(i); float x = m + i * dw + (vin && i > 0 ? 0.8f * dw + 3 : 0), tx = x + 27, dw0 = dw; if (vin && i == 0) { g.caja(m - 4, dy, 1.8f * dw + 1, 40, 12, a.fondoClaro() ? 0x33E8794A : 0x38FFB45E); dw *= 1.8f; } icono(g, d.icono, x + 11, dy + 21, deNoche ? Aspecto.noche : a);
      if (bajo) { if (d.icono == 0) d.valor = d.valor.split(" ")[0]; g.texto(d.valor, tx - 3, dy + 26, cabe(g, d.valor, 13, 8, 1, dw - 26), 1, tinta, 0); continue; }
      g.texto(d.valor, tx, dy + 19, cabe(g, d.valor, 14.5f, 9, 1, dw - 29), 1, tinta, 0); g.texto(d.nota, tx, dy + 32, cabe(g, d.nota, 11, 8, 0, dw - 29), 0, suave, 0); dw = dw0;
    }
  }
  private static void tarjeta(Lienzo g, float x, float y, float w, float h, Sitio s, Aspecto a) {
    boolean lleno = a == Aspecto.vistazo; int color = lleno ? FUERTE[s.tono] : (a.fondoClaro() ? CLARO : OSCURO)[s.tono], sobre = lleno ? (s.tono == 1 || s.tono == 2 || s.tono == 5 ? 0xFF111111 : 0xFFFFFFFF) : a.tinta;
    g.caja(x, y, w, h, lleno ? 4 : 14, lleno ? color : a.tarjeta);
    boolean lado = h < 66; float r = lado ? Math.min(13, h / 2 - 5) : Math.min(16, (h - 40) / 2);
    float cx = lado ? x + 8 + r : x + w / 2, cy = lado ? y + h / 2 : y + 8 + r; int dentro = lleno ? color : a.fondoClaro() ? 0xFFFFFFFF : 0xFF0A2430;
    if (lado && w < 74) { g.texto(s.nombre, x + w / 2, y + h / 2 - 4, cabe(g, s.nombre, 12, 8, 0, w - 8), 0, sobre, 1); g.texto(s.estado, x + w / 2, y + h / 2 + 12, cabe(g, s.estado, 13, 8, 1, w - 8), 1, lleno ? sobre : color, 1); return; }
    g.circulo(cx, cy, r, lleno ? sobre : color); ola(g, cx, cy, r, s.dibujo, dentro);
    if (lado) { float tx = cx + r + 7, tw = x + w - tx - 5; boolean fino = h < 44; if (h < 31) { g.texto(s.nombre, tx, cy - 2, cabe(g, s.nombre, 9, 7, 0, tw), 0, sobre, 0); g.texto(s.estado, tx, cy + 8.5f, cabe(g, s.estado, 10.5f, 7, 1, tw), 1, lleno ? sobre : color, 0); return; } g.texto(s.nombre, tx, cy - (fino ? 3 : 2), cabe(g, s.nombre, fino ? 10.5f : 12, 8, 0, tw), 0, sobre, 0); g.texto(s.estado, tx, cy + (fino ? 10 : 13), cabe(g, s.estado, fino ? 12.5f : 14, 8, 1, tw), 1, lleno ? sobre : color, 0); }
    else { float b = y + h - 8; g.texto(s.estado, x + w / 2, b, cabe(g, s.estado, 13.5f, 8, 1, w - 8), 1, lleno ? sobre : color, 1); g.texto(s.nombre, x + w / 2, b - 15, cabe(g, s.nombre, 11.5f, 8, 0, w - 8), 0, sobre, 1); }
  }
  /** La ola del ícono crece con el nivel: plana, chica, media, enorme. */
  private static void ola(Lienzo g, float cx, float cy, float r, int n, int color) {
    float[] alto = {0.06f, 0.17f, 0.32f, 0.42f}; int lineas = n == 0 ? 2 : n == 3 ? 1 : 2;
    for (int k = 0; k < lineas; k++) { float y0 = cy + (lineas == 1 ? 0 : (k * 2 - 1) * r * 0.27f); float[] p = new float[50]; for (int i = 0; i < 25; i++) { float u = i / 24f; p[2 * i] = cx + (u - 0.5f) * r * 1.3f; p[2 * i + 1] = y0 - (float) Math.sin(u * Math.PI * 3) * r * alto[n] * (lineas == 1 ? 1 : 0.8f); } g.trazo(p, false, Math.max(1.6f, r * 0.15f), color); }
  }
  private static void flecha(Lienzo g, float x, float y, int c) {
    float[] p = new float[42]; for (int i = 0; i < 21; i++) { double t = Math.toRadians(20 + i * 14); p[2 * i] = x + 6.8f * (float) Math.cos(t); p[2 * i + 1] = y + 6.8f * (float) Math.sin(t); }
    g.trazo(p, false, 2.1f, c); float ex = p[40], ey = p[41]; double d = Math.toRadians(300 + 90); // la punta sigue el giro
    float dx = (float) Math.cos(d), dy = (float) Math.sin(d); g.trazo(new float[] {ex + dx * 5, ey + dy * 5, ex + dy * 4.4f, ey - dx * 4.4f, ex - dy * 4.4f, ey + dx * 4.4f}, true, 0, c);
  }
  /** Contorno de la parte iluminada, como se ve desde el sur: al crecer brilla el lado izquierdo. */
  static float[] luna(float x, float y, float r, int ilum, boolean crece) {
    float[] p = new float[100]; float k = 1 - 2 * ilum / 100f, s = crece ? -1 : 1;
    for (int i = 0; i < 25; i++) { double t = -Math.PI / 2 + Math.PI * i / 24; p[2 * i] = x + s * r * (float) Math.cos(t); p[2 * i + 1] = y + r * (float) Math.sin(t); p[2 * (49 - i)] = x + s * k * r * (float) Math.cos(t); p[2 * (49 - i) + 1] = y + r * (float) Math.sin(t); }
    return p;
  }
  private void icono(Lienzo g, int n, float x, float y, Aspecto a) {
    boolean cl = a.fondoClaro(); int sol = cl ? 0xFFD9660A : 0xFFFFB45E, mar = cl ? 0xFF0B6FA8 : 0xFF7FD3F0, rojo = cl ? 0xFFC0341F : 0xFFFF9C8C;
    if (n == 0) { float[] p = new float[42]; for (int i = 0; i < 21; i++) { double t = Math.PI * (1 + i / 20.0); p[2 * i] = x + 7 * (float) Math.cos(t); p[2 * i + 1] = y + 3 + 7 * (float) Math.sin(t); } g.trazo(p, true, 0, sol); g.trazo(new float[] {x - 11, y + 5.5f, x + 11, y + 5.5f}, false, 2, sol); g.trazo(new float[] {x - 6, y + 9.5f, x + 6, y + 9.5f}, false, 2, sol); }
    else if (n == 1) { float[] p = new float[50]; for (int i = 0; i < 25; i++) { double t = 2 * Math.PI * i / 25; float k = (float) Math.pow(Math.sin(t / 2), 1.5); p[2 * i] = x + 7.5f * (float) Math.sin(t) * k; p[2 * i + 1] = y - 9.5f * (float) Math.cos(t); } g.trazo(p, true, 0, mar); }
    else if (n == 2) { g.caja(x - 3, y - 10, 6, 15, 3, rojo); g.circulo(x, y + 6, 5, rojo); g.caja(x - 1, y - 6, 2, 11, 1, cl ? 0xFFFFFFFF : 0xFF3A1010); }
    else if (n == 4) { int nu = cl ? 0xFF6C7F9C : 0xFFC9D3EA; g.circulo(x - 4.5f, y + 1.5f, 4.8f, nu); g.circulo(x + 1.5f, y - 2, 6, nu); g.circulo(x + 6.5f, y + 2, 4.2f, nu); g.caja(x - 7, y, 16, 6.2f, 3, nu); }
    else if (n == 5) { g.circulo(x, y, 10, mar); ola(g, x, y, 10, 1, cl ? 0xFFFFFFFF : 0xFF0A2430); }
    else { g.circulo(x, y, 10, cl ? 0xFF9AA8C4 : 0x40FFFFFF); if (lunaIlum > 1) g.trazo(luna(x, y, 10, lunaIlum, lunaCrece), true, 0, cl ? 0xFFFFE9A8 : 0xFFF7E7A6); }
  }
  /** La noche hora por hora: estrellas o nubes, el paso de la luna y el mejor rato destacado. */
  private void cielo(Lienzo g, float x, float y, float w, float h) {
    int k = horas.length; if (k == 0) return; float p = w / k, base = y + h - 7, ico = Math.min(12, Math.min(p >= 21 ? p * 0.46f : p * 0.8f, (h - 44) / 2)), cy = base - 17 - ico, sube = cy - ico - y - 20;
    int m0 = -1, m1 = -1, paso = p >= 21 ? 1 : 2, letra = p * 2 >= 38 ? 2 : p * 3 >= 38 ? 3 : 4; for (int i = 0; i < k; i++) if (mejores[i]) { if (m0 < 0) m0 = i; m1 = i; }
    float b0 = x + w, b1 = x; int fijo = m0 < 0 ? 0 : m0;
    if (m0 >= 0) { b0 = x + p * m0; b1 = x + p * (m1 + 1); float falta = Math.max(0, 44 - (b1 - b0)) / 2; b0 = Math.max(x, b0 - falta); b1 = Math.min(x + w, b1 + falta); g.caja(b0, y, b1 - b0, h, 12, 0x38F7E7A6); g.texto("Mejor", (b0 + b1) / 2, y + 14, cabe(g, "Mejor", 12, 8, 1, b1 - b0 - 6), 1, 0xFFF7E7A6, 1); }
    rotulos(g, x, x + w, m0 < 0 ? x + w : b0 - 7, m0 < 0 ? x + w : b1 + 7, y + 14);
    // Paso de la luna: puntos cada 10 minutos, y la luna en lo más alto que alcanza.
    float lx = -1, ly = 0; double alta = 0; float r = Math.min(12, sube * 0.3f);
    for (int i = 0; i < 6 * k; i++) {
      double q = (desde + i * 600000L - puesta) / 1800000.0; int j = (int) Math.floor(q); if (j < 0 || j + 1 >= altura.length) continue;
      double v = altura[j] + (altura[j + 1] - altura[j]) * (q - j); float px = x + p * (i / 6f + 0.5f), py = cy - ico * 0.6f - (float) (Math.max(0, v) / 90) * (sube + ico * 0.4f); if (v <= 0 || px > x + w) continue;
      g.circulo(px, py, 0.9f, 0xCCF7E7A6); if (v > alta && px >= x + r && px <= x + w - r) { alta = v; lx = px; ly = py; }
    }
    if (lx >= 0 && r >= 5) { ly = Math.max(y + 20 + r, Math.min(ly, cy - ico - r - 1)); g.circulo(lx, ly, r, 0xFF4A437C); if (lunaIlum > 1) g.trazo(luna(lx, ly, r, lunaIlum, lunaCrece), true, 0, 0xFFF7E7A6); }
    for (int i = 0; i < k; i++) {
      float mx = x + p * (i + 0.5f); if ((i - fijo) % paso == 0) tiempo(g, mx, cy, ico, despejado[i], pasadas[i]);
      if ((i - fijo) % letra == 0) { String s = horas[i] + ":00"; float an = g.ancho(s, 12, 1) / 2; if (mx - an >= x - 4 && mx + an <= x + w + 4) g.texto(s, mx, base, 12, 1, pasadas[i] ? 0x80E4DEFA : 0xFFF1EDFF, 1); }
    }
  }
  /** Temperatura y luna van a los lados del mejor rato; si a un lado no caben, pasan al otro. */
  private void rotulos(Lienzo g, float x0, float x1, float izq, float der, float y) {
    float a = izq - x0, b = x1 - der, t = g.ancho(abrigo, 11, 1), l = g.ancho(paso, 11, 0);
    if (izq >= x1) { a = b = (x1 - x0 - 8) / 2; der = x1 - b; }
    if (t <= a && l <= b) { rotulo(g, abrigo, x0, y, a, 1, 0); rotulo(g, paso, x1, y, b, 0, 2); return; }
    if (t + l + 14 <= b) { rotulo(g, abrigo, der, y, b - l - 14, 1, 0); rotulo(g, paso, x1, y, l, 0, 2); return; }
    if (t + l + 14 <= a) { rotulo(g, abrigo, x0, y, a - l - 14, 1, 0); rotulo(g, paso, izq, y, l, 0, 2); return; }
    if (t <= a) rotulo(g, abrigo, x0, y, a, 1, 0); else if (t <= b) rotulo(g, abrigo, x1, y, b, 1, 2);
  }
  private static void rotulo(Lienzo g, String s, float x, float y, float w, int f, int al) { g.texto(s, x, y, cabe(g, s, 13, 10, f, w), f, f == 1 ? 0xFFFFFFFF : 0xFFD8D0FA, al); }
  /** Atardecer: puntaje, si vale la pena y el ranking de los próximos días. */
  private void tarde(Lienzo g, float w, float h, float m, float y, Aspecto a) {
    boolean chico = w < 270; float pie = Math.max(52, Math.min(66, (h - y) * 0.42f)), alto = h - y - pie - 14, r = Math.min(chico ? 27 : h > 250 ? 54 : 40, alto / 2 - 1), cx = m + r + 2, cy = y + alto / 2, tx = cx + r + 12, tw = w - m - tx;
    g.circulo(cx, cy, r, SOL[nivel]); String p = String.valueOf(puntos); g.texto(p, cx, cy + r * 0.24f, r * 0.95f, 1, 0xFF33170B, 1); g.texto("de 100", cx, cy + r * 0.62f, Math.max(8, r * 0.27f), 0, 0xFF33170B, 1);
    float u = Math.min(20, alto / 3), y0 = cy - u * 1.5f + u * 0.75f; String[] t = {vale, chico ? "A las " + horaSol : "A las " + horaSol + ", con color hasta las " + finSol, corto};
    g.texto(t[0], tx, y0, cabe(g, t[0], chico ? 14 : 18, 9, 1, tw), 1, 0xFFFFFFFF, 0); g.texto(t[1], tx, y0 + u, cabe(g, t[1], 13, 8, 0, tw), 0, 0xFFFFE9D6, 0); g.texto(t[2], tx, y0 + 2 * u, cabe(g, t[2], 13, 8, 0, tw), 0, 0xFFFFE9D6, 0);
    int n = Math.min(chico ? 5 : 6, fila.size()); float p0 = h - pie - 10, an = (w - 2 * m) / Math.max(1, n), rr = Math.min(12.5f, Math.min((pie - 31) / 2, an / 2 - 3));
    for (int i = 0; i < n; i++) {
      int[] f = fila.get(i); float x = m + an * (i + 0.5f); if (f[1] == 1) g.caja(x - an / 2 + 1, p0, an - 2, pie, 11, 0x40FFE2B0);
      g.texto(filaDia.get(i), x, p0 + 12, cabe(g, filaDia.get(i), 11.5f, 8, 0, an - 4), 0, 0xFFFFFFFF, 1); g.circulo(x, p0 + 16 + rr, rr, SOL[Tarde.nivel(f[0])]); g.texto(String.valueOf(f[0]), x, p0 + 16 + rr + 4.2f, cabe(g, "88", 12, 8, 1, 2 * rr - 4), 1, 0xFF33170B, 1);
      g.texto(f[1] + ".º", x, p0 + pie - 3, 11, f[1] == 1 ? 1 : 0, f[1] == 1 ? 0xFFFFE2B0 : 0xFFFFE9D6, 1);
    }
  }
  private static void ponerse(Lienzo g, float x, float y, int c) { float[] p = new float[42]; for (int i = 0; i < 21; i++) { double t = Math.PI * (1 + i / 20.0); p[2 * i] = x + 6 * (float) Math.cos(t); p[2 * i + 1] = y + 2 + 6 * (float) Math.sin(t); } g.trazo(p, true, 0, c); g.trazo(new float[] {x - 9.5f, y + 4.5f, x + 9.5f, y + 4.5f}, false, 2, c); g.trazo(new float[] {x - 5, y + 8.3f, x + 5, y + 8.3f}, false, 2, c); }
  /** Como en las apps del tiempo: estrellas si está despejado, estrella y nube si hay algunas, nube si está tapado. */
  private static void tiempo(Lienzo g, float x, float y, float r, int claro, boolean paso) {
    int al = paso ? 0x66000000 : 0xFF000000, es = al | 0xF7E7A6, nu = al | 0xB9C3DC;
    if (claro >= 70) { estrella(g, x - r * 0.18f, y + r * 0.12f, r * 0.78f, es); estrella(g, x + r * 0.68f, y - r * 0.55f, r * 0.36f, es); estrella(g, x + r * 0.7f, y + r * 0.62f, r * 0.24f, es); }
    else if (claro >= 35) { estrella(g, x + r * 0.3f, y - r * 0.32f, r * 0.68f, es); nube(g, x - r * 0.1f, y + r * 0.34f, r * 0.74f, nu); }
    else nube(g, x, y, r, nu);
  }
  private static void estrella(Lienzo g, float x, float y, float r, int c) {
    float[] p = new float[20]; for (int i = 0; i < 10; i++) { double t = Math.PI * (i / 5.0 - 0.5), q = i % 2 == 0 ? r : r * 0.45; p[2 * i] = x + (float) (q * Math.cos(t)); p[2 * i + 1] = y + (float) (q * Math.sin(t)); } g.trazo(p, true, 0, c);
  }
  /** Una sola silueta, para que no se note el cruce cuando va transparente. */
  private static void nube(Lienzo g, float x, float y, float r, int c) {
    float[] p = new float[66]; for (int i = 0; i < 33; i++) { double t = Math.PI * (1 + i / 32.0), u = Math.cos(t); double a = 0; for (double[] b : new double[][] {{-0.5, 0.42, 0.12}, {0.08, 0.56, 0.3}, {0.62, 0.36, 0.1}}) { double v = u * 0.98 - b[0]; if (Math.abs(v) < b[1]) a = Math.max(a, b[2] + Math.sqrt(b[1] * b[1] - v * v)); } p[2 * i] = x + (float) (u * r); p[2 * i + 1] = y + r * 0.45f - (float) (a * r); }
    p[1] = y + r * 0.3f; p[65] = y + r * 0.3f; float[] q = java.util.Arrays.copyOf(p, 70); q[66] = x + r * 0.85f; q[67] = y + r * 0.5f; q[68] = x - r * 0.85f; q[69] = y + r * 0.5f; g.trazo(q, true, 0, c);
  }
  private void marea(Lienzo g, float x, float y, float w, float h, Aspecto a) {
    double lo = 9, hi = -9; for (double v : marea) { lo = Math.min(lo, v); hi = Math.max(hi, v); }
    float top = y + 15, bajo = y + h; int n = (marea.length - 1) * 4 + 1; float[] l = new float[2 * n], r = new float[2 * n + 4]; int c = a.fondoClaro() ? 0xFF1F86BE : 0xFF6CC6EE;
    for (int i = 0; i < n; i++) { double v = suave(i / 4.0); l[2 * i] = x + w * i / 4f / 24; l[2 * i + 1] = bajo - 4 - (float) ((v - lo) / Math.max(0.2, hi - lo)) * (bajo - 4 - top); }
    System.arraycopy(l, 0, r, 0, 2 * n); r[2 * n] = l[2 * n - 2]; r[2 * n + 1] = bajo; r[2 * n + 2] = x; r[2 * n + 3] = bajo;
    g.trazo(r, true, 0, (c & 0xFFFFFF) | 0x48000000); g.trazo(l, false, 1.8f, c);
    for (int i = 1; i < marea.length - 1; i++) {
      double p = marea[i - 1], q = marea[i], s = marea[i + 1]; boolean alta = q >= p && q > s, baja = q <= p && q < s; if (!alta && !baja) continue;
      double k = p - 2 * q + s, t = i + (p - s) / (2 * k); int min = (int) Math.round(t * 60); String e = min / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", min % 60); float tx = x + w * (float) t / 24, mw = g.ancho(e, 11, 1) / 2 + 5, cx = Math.max(x + mw, Math.min(x + w - mw, tx)), fx = cx - mw + 3, u = alta ? 1 : -1;
      g.trazo(new float[] {fx, y + 5 - 4.5f * u, fx - 3.6f, y + 5 + 2.5f * u, fx + 3.6f, y + 5 + 2.5f * u}, true, 0, a.tinta); g.texto(e, cx + 5, y + 9, 11, 1, a.tinta, 1);
    }
    if (mareaHora >= 0) { int i = Math.min(n - 1, Math.round(mareaHora * 4)); g.circulo(l[2 * i], l[2 * i + 1], 5, a.arriba); g.circulo(l[2 * i], l[2 * i + 1], 3.6f, 0xFFFF7A45); }
  }
  private double suave(double t) { int i = (int) Math.min(marea.length - 2, Math.floor(t)); double u = t - i, a = marea[Math.max(0, i - 1)], b = marea[i], c = marea[i + 1], d = marea[Math.min(marea.length - 1, i + 2)]; return 0.5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u * u * u); }
  private static void adorno(Lienzo g, float w, float h, Aspecto a) {
    if (a == Aspecto.bitacora) { for (float y = 32; y < h - 6; y += 22) g.trazo(new float[] {0, y, w, y}, false, 1, 0xFFDDE3F7); return; }
    if (a == Aspecto.noche) { java.util.Random r = new java.util.Random(7); for (int i = 0; i < 46; i++) g.circulo(r.nextFloat() * w, r.nextFloat() * h, 0.5f + r.nextFloat() * 0.8f, 0x80CFC6FF); return; }
    if (a.adorno == 0) return;
    for (int k = 0; k < 2; k++) { float[] p = new float[2 * 33 + 4]; float y0 = h - (k == 0 ? 62 : 38); for (int i = 0; i < 33; i++) { p[2 * i] = w * i / 32; p[2 * i + 1] = y0 + (float) Math.sin(i / 32.0 * Math.PI * (4 + k) + k) * 7; } p[66] = w; p[67] = h; p[68] = 0; p[69] = h; g.trazo(p, true, 0, a.adorno); }
  }
}

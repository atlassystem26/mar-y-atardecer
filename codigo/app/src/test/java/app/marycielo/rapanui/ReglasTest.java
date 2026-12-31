package app.marycielo.rapanui;
import static org.junit.Assert.*;
import java.io.InputStream; import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*;
import org.json.*; import org.junit.Test;
public class ReglasTest {
  static String lee(String n) throws Exception { try (InputStream i = ReglasTest.class.getResourceAsStream("/" + n)) { return new String(i.readAllBytes(), StandardCharsets.UTF_8); } }
  @Test public void igualQueJavascript() throws Exception {
    JSONArray a = new JSONArray(lee("casos.json")); assertEquals(4000, a.length());
    for (int i = 0; i < a.length(); i++) {
      JSONObject c = a.getJSONObject(i); List<Reglas.Tren> t = new ArrayList<>();
      JSONArray tr = c.getJSONArray("tr"); for (int k = 0; k < tr.length(); k++) { JSONObject x = tr.getJSONObject(k); t.add(new Reglas.Tren(x.getDouble("h"), x.getDouble("dir"), x.getDouble("t"))); }
      JSONObject w = c.optJSONObject("w");
      Reglas.Resultado r = Reglas.evaluar(Reglas.sitio(c.getString("s")), t, w == null ? Double.NaN : w.getDouble("kmh"), w == null ? 0 : w.getDouble("dir"), c.getString("m"));
      assertEquals("caso " + i, c.getInt("n"), r.nivel); assertEquals(c.getDouble("ola"), r.ola, 1e-9); assertEquals(c.getDouble("p"), r.pct, 1e-6);
      assertEquals("turbia " + i, c.getBoolean("tu"), r.turbia); assertEquals("aleja " + i, c.getBoolean("al"), r.aleja);
      List<Reglas.Resultado> os = new ArrayList<>(); List<double[]> vs = new ArrayList<>(); JSONArray q = c.getJSONArray("os"), v = c.getJSONArray("vs"); JSONObject e = c.getJSONObject("c");
      for (int k = 0; k < q.length(); k++) { Reglas.Resultado x = new Reglas.Resultado(); x.ola = q.getJSONObject(k).getDouble("ola"); x.pct = q.getJSONObject(k).getDouble("pct"); x.turbia = q.getJSONObject(k).getBoolean("turbia"); os.add(x); }
      for (int k = 0; k < v.length(); k++) vs.add(new double[] {v.getJSONObject(k).getDouble("kmh"), v.getJSONObject(k).getDouble("dir")});
      Reglas.Junto j = Reglas.combinar(Reglas.sitio(c.getString("s")), os, vs, c.getInt("di"));
      assertEquals("junto " + i, e.getInt("nivel"), j.nivel); assertEquals(e.getDouble("buena"), j.buena, 1e-9); assertEquals(e.getDouble("piscina"), j.piscina, 1e-9); assertEquals(e.getInt("olas"), j.olas); assertEquals(e.getDouble("grandes"), j.grandes, 1e-9);
    }
  }
  @Test public void seguridad() {
    assertEquals("alta", Pronostico.seguridad(List.of(0,0,0,0), 4)); assertEquals("media", Pronostico.seguridad(List.of(0,0,1,0), 4));
    assertEquals("baja", Pronostico.seguridad(List.of(0,0,1,1), 4)); assertEquals("baja", Pronostico.seguridad(List.of(1,0,2,1), 4));
    assertEquals("baja", Pronostico.seguridad(List.of(0,0,0), 4)); // falta un modelo
    assertEquals(1, Pronostico.central(List.of(0,0,1,1))); // empate: el más cauto
  }
  @Test public void puntajeDelAtardecer() {
    double limpio = Tarde.puntos(0, 0, 0, 0, 0), ideal = Tarde.puntos(5, 40, 40, 0.05, 0), techo = Tarde.puntos(5, 80, 100, 0.05, 0), sinFranja = Tarde.puntos(5, 40, 40, 1, 0), bajas = Tarde.puntos(100, 0, 0, 0.9, 0);
    assertEquals(3, Tarde.nivel(ideal)); assertEquals(1, Tarde.nivel(limpio)); assertTrue(techo > limpio && techo < ideal); assertEquals(0, Tarde.nivel(sinFranja)); assertEquals(0, Tarde.nivel(bajas)); assertTrue(Tarde.puntos(5, 40, 40, 0.05, 1) < 50); assertTrue(Double.isNaN(Tarde.puntos(Double.NaN, 0, 0, 0, 0)));
    assertEquals("21:15", Noche.hora(Tarde.puesta("2026-12-30"))); assertTrue(Tarde.url(hora("2026-12-30T10:00")).matches(".*latitude=-27\\.\\d\\d,-27\\.\\d\\d&longitude=-110\\.\\d\\d,-111\\.\\d\\d&.*"));
  }
  @Test public void avisos() throws Exception {
    JSONObject p = armado(false), aj = new JSONObject(), d = p.getJSONObject("dias").getJSONObject("2026-12-31"); long t = hora("2026-12-30T21:00");
    d.getJSONObject("atardecer").put("nivel", 3).put("puntos", 84).put("seguridad", "alta"); List<Aviso.Cosa> l = Aviso.manana(p, aj, t);
    assertEquals("olas", l.get(0).tipo); assertTrue(l.get(0).detalle, l.get(0).detalle.startsWith("de 18:00 a 20:00, 1,5 a 3")); assertTrue(Aviso.texto(l), Aviso.texto(l).contains("\nAtardecer espectacular: a las 21:15, 84 de 100."));
    for (int h = 18; h <= 20; h++) d.getJSONObject("horas").getJSONObject("" + h).getJSONObject("vinapu").put("nivel", 0).put("piscina", 80).put("agua", 24).put("aire", 24).put("nubes", 20).put("lluvia", 0);
    l = Aviso.manana(p, aj, t); assertEquals("Piscina en Vinapu", l.get(1).titulo); assertEquals("de 18:00 a 20:00, agua a 24° y aire a 24°", l.get(1).detalle);
    JSONObject antes = new JSONObject(); assertTrue(Aviso.nuevo(l, antes, aj, t)); long hoy = Noche.mediodia("2026-12-30") / 86400000L; for (Aviso.Cosa c : l) antes.put(c.tipo, hoy - 1);
    assertFalse(Aviso.nuevo(l, antes, aj, t)); assertTrue(Aviso.nuevo(l, antes, aj, hora("2027-01-01T21:00"))); assertFalse(Aviso.nuevo(new ArrayList<>(), antes, aj, t));
    assertTrue(Aviso.manana(p, new JSONObject("{sitios:['hangaroa'],oculto:['sol','noche']}"), t).isEmpty()); assertTrue(Aviso.manana(p, aj, hora("2027-02-01T21:00")).isEmpty());
    assertEquals(hora("2026-12-30T21:00"), Aviso.proxima(hora("2026-12-30T20:59"), 21)); assertEquals(hora("2026-12-31T21:00"), Aviso.proxima(t, 21));
  }
  static JSONObject armado(boolean faltan) throws Exception {
    List<JSONArray> mar = new ArrayList<>(); int i = 0;
    for (String m : Pronostico.MAR) mar.add(faltan && i++ < 2 ? null : new JSONArray(lee("mar_" + m + ".json")));
    return Pronostico.armar(new JSONArray(lee("aire.json")), new JSONArray(lee("viento.json")), new JSONArray(lee("agua.json")), mar, faltan ? null : new JSONArray(lee("lejos.json")), 1798590000000L);
  }
  @Test public void conRespuestasReales() throws Exception {
    JSONObject o = armado(false); assertTrue(o.getJSONObject("dias").length() >= 6);
    JSONObject jue = o.getJSONObject("dias").getJSONObject("2026-12-31"), h = jue.getJSONObject("horas").getJSONObject("18");
    assertTrue(o.has("nocheAyer")); assertFalse(o.getJSONObject("dias").has("2026-12-28"));
    for (Reglas.Sitio s : Reglas.SITIOS) assertTrue(h.has(s.id));
    JSONObject an = h.getJSONObject("anakena"); assertTrue(an.getDouble("desde") <= an.getDouble("hasta") && an.getDouble("seg") > 2 && an.has("cara")); assertEquals(4, h.getJSONObject("anakena").getJSONArray("votos").length()); assertTrue(jue.has("atardecer")); assertTrue(o.getJSONObject("marea").getJSONArray("nivel").length() >= 144);
    Files.write(Paths.get("/tmp/pronostico.json"), o.toString().getBytes(StandardCharsets.UTF_8));
  }
  static long hora(String t) { return java.time.LocalDateTime.parse(t).atZone(java.time.ZoneId.of("Pacific/Easter")).toInstant().toEpochMilli(); }
  static String mom(String t, String aj) throws Exception { return String.join(" ", Datos.momento(hora(t), new JSONObject(aj))); }
  @Test public void notasDeAntes() throws Exception {
    JSONArray a = Datos.migrarNotas(new JSONArray("[{sitio:'vinapu',real:2,dijo:{nivel:1}},{sitio:'anakena',real:3},{sitio:'vinapu',real:1,escala:4}]"));
    assertEquals(3, a.getJSONObject(0).getInt("real")); assertEquals(2, a.getJSONObject(0).getJSONObject("dijo").getInt("nivel")); assertEquals(3, a.getJSONObject(1).getInt("real")); assertEquals(1, a.getJSONObject(2).getInt("real"));
    assertEquals(a.toString(), Datos.migrarNotas(new JSONArray(a.toString())).toString());
  }
  @Test public void notaConHora() throws Exception {
    long t = hora("2026-12-31T18:11"); assertEquals(hora("2026-12-31T14:00"), Datos.cuando(t, 14)); assertEquals(t, Datos.cuando(t, -1)); assertEquals(t, Datos.cuando(t, 20));
  }
  @Test public void botonVuelveSolo() {
    assertEquals("mar", Datos.vigente("mar", 1000 + Datos.RATO, 1000)); assertEquals("", Datos.vigente("mar", 1000 + Datos.RATO, 1001 + Datos.RATO)); assertEquals("", Datos.vigente("mar", 9000 + Datos.RATO, 1000));
  }
  @Test public void sitiosElegidosAntes() throws Exception {
    assertEquals("[\"vinapu\",\"hangatee\",\"hangakioe\"]", Datos.migrar(new JSONObject("{sitios:['vaihu','vinapu']}")).getJSONArray("sitios").toString());
    assertEquals(1, Datos.migrar(new JSONObject("{sitios:['vinapu'],sitios5:true}")).getJSONArray("sitios").length()); assertFalse(Datos.migrar(new JSONObject()).has("sitios"));
  }
  @Test public void horaDelWidget() throws Exception {
    assertEquals("2026-12-31 18 Hoy", mom("2026-12-31T09:00", "{}")); // jueves: a la salida
    assertEquals("2026-12-31 19 Hoy", mom("2026-12-31T18:40", "{}"));
    assertEquals("2027-01-02 09 Hoy", mom("2027-01-02T09:10", "{}")); // sábado: ahora
    assertEquals("2027-01-02 13 Mañana", mom("2027-01-01T21:00", "{}"));
    assertEquals("2027-01-04 16 Mañana", mom("2027-01-03T21:00", "{salida:16}"));
    assertEquals("2026-12-31 09 Hoy", mom("2026-12-31T09:00", "{libres:[4]}"));
  }
  static Reglas.Resultado vin(List<Reglas.Tren> t) { return Reglas.evaluar(Reglas.sitio("vinapu"), t, Double.NaN, 0, "ecmwf_wam"); }
  @Test public void reglasQueLleganConUnaVersion() throws Exception {
    List<Reglas.Tren> t = List.of(new Reglas.Tren(3, 165, 12)); double ola = vin(t).ola; assertEquals(3, vin(t).nivel);
    try {
      Reglas.aplicar(new JSONObject("{cortes:{vinapu:[97,98,99.9]}}")); assertTrue(vin(t).nivel < 3);
      for (String malo : new String[] {"{cortes:{vinapu:[60,20,70]}}", "{cortes:{olas:[10,20,120]}}", "{sitios:{vinapu:{sombraFactor:3}}}"}) try { Reglas.aplicar(new JSONObject(malo)); fail(malo); } catch (JSONException e) { assertEquals(97, Reglas.CORTES[0][0], 0); }
      Reglas.aplicar(new JSONObject("{sitios:{vinapu:{mira:0}}}")); assertTrue(vin(t).ola < ola); assertEquals("hangaroa", Reglas.SITIOS[2].id);
    } finally { Reglas.aplicar(null); }
    assertEquals(ola, vin(t).ola, 0);
  }
  @Test public void versionesFirmadas() throws Exception {
    java.security.KeyPairGenerator g = java.security.KeyPairGenerator.getInstance("RSA"); g.initialize(2048); java.security.KeyPair k = g.generateKeyPair(), otra = g.generateKeyPair();
    String d = "{\"nombre\":\"0.3\",\"contenido\":{\"n\":3,\"min\":2,\"archivo\":\"contenido-3.json\",\"sha256\":\"" + Version.sha("hola".getBytes()) + "\"}}";
    java.security.Signature f = java.security.Signature.getInstance("SHA256withRSA"); f.initSign(k.getPrivate()); f.update(d.getBytes(StandardCharsets.UTF_8));
    JSONObject s = new JSONObject(); s.put("datos", d); s.put("firma", Base64.getEncoder().encodeToString(f.sign()));
    JSONObject a = Version.abrir(s.toString().getBytes(StandardCharsets.UTF_8), k.getPublic()), c = a.getJSONObject("contenido");
    assertEquals("contenido", Version.tipo(a, 2, 2, 0)); assertEquals("", Version.tipo(a, 2, 3, 0)); assertEquals("", Version.tipo(a, 1, 2, 0)); assertEquals("", Version.tipo(a, 2, 2, 3));
    assertEquals("apk", Version.tipo(new JSONObject("{apk:{codigo:3},contenido:{n:9,min:2}}"), 2, 2, 0));
    Version.revisar("hola".getBytes(), c); try { Version.revisar("chao".getBytes(), c); fail(); } catch (java.security.GeneralSecurityException e) { }
    try { Version.abrir(s.toString().getBytes(StandardCharsets.UTF_8), otra.getPublic()); fail(); } catch (java.security.GeneralSecurityException e) { }
    s.put("datos", d.replace("0.3", "9.9")); try { Version.abrir(s.toString().getBytes(StandardCharsets.UTF_8), k.getPublic()); fail(); } catch (java.security.GeneralSecurityException e) { }
    try { Version.ruta(new JSONObject("{archivo:'../otro/x.apk'}")); fail(); } catch (JSONException e) { }
  }
  @Test public void nocheQueToca() throws Exception {
    JSONObject o = armado(false); assertSame(o.getJSONObject("nocheAyer"), Noche.actual(o, hora("2026-12-29T03:00"))); assertSame(o.getJSONObject("dias").getJSONObject("2026-12-29").getJSONObject("noche"), Noche.actual(o, hora("2026-12-29T20:40")));
    assertSame(o.getJSONObject("dias").getJSONObject("2026-12-29").getJSONObject("noche"), Noche.actual(o, hora("2026-12-30T02:00")));
  }
  @Test public void astrosComoEfemerides() throws Exception {
    JSONArray a = new JSONArray(lee("astro.json")); double[] peor = new double[8]; String[] n = {"Mercurio", "Venus", "Marte", "Júpiter", "Saturno", "Luna", "Sol"};
    for (int i = 0; i < a.length(); i++) {
      JSONObject o = a.getJSONObject(i); long t = o.getLong("t");
      for (int k = 0; k < 7; k++) { double[] v = k < 5 ? Astro.verPlaneta(k, t) : k == 5 ? Astro.verLuna(t) : Astro.verSol(t); JSONArray r = o.getJSONArray(n[k]); peor[k] = Math.max(peor[k], Astro.separacion(v, new double[] {r.getDouble(0), r.getDouble(1)})); }
      peor[7] = Math.max(peor[7], Math.abs(Astro.iluminada(t) - o.getDouble("ilum")));
    }
    System.out.println("PEOR " + Arrays.toString(peor)); for (int k = 0; k < 7; k++) assertTrue(n[k] + peor[k], peor[k] < 0.5); assertTrue(peor[7] < 0.02);
  }
  @Test public void nocheReal() throws Exception {
    JSONObject d = armado(false).getJSONObject("dias"), n = d.getJSONObject("2026-12-31").getJSONObject("noche"), l = n.getJSONObject("luna");
    System.out.println("NOCHE " + n);
    assertEquals("2:41", l.getString("sale").replace("2:42", "2:41")); assertTrue(n.getInt("nota") >= 0); assertTrue(n.getJSONArray("horas").length() >= 9);
    long m = Noche.mediodia("2027-02-05"); assertTrue(Noche.eventos("2027-02-05", m + 11 * 3600000L, m + 16 * 3600000L, 0, 0).getJSONObject(0).getString("t").contains("eclipse"));
    assertEquals("Cuarto creciente", Astro.fase(92)); assertEquals("Luna nueva", Astro.fase(355)); assertEquals("Luna gibosa menguante", Astro.fase(220));
  }
  @Test(expected = JSONException.class) public void conPocosModelosNoInventa() throws Exception { armado(true); }
}

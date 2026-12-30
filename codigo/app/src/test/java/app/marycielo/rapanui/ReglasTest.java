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
      Reglas.Resultado r = Reglas.evaluar(Reglas.sitio(c.getString("s")), t, w == null ? Double.NaN : w.getDouble("kmh"), w == null ? 0 : w.getDouble("dir"));
      assertEquals("caso " + i, c.getInt("n"), r.nivel); assertEquals(c.getDouble("ola"), r.ola, 1e-9);
      assertEquals("turbia " + i, c.getBoolean("tu"), r.turbia); assertEquals("aleja " + i, c.getBoolean("al"), r.aleja);
    }
  }
  @Test public void seguridad() {
    assertEquals("alta", Pronostico.seguridad(List.of(0,0,0,0), 4)); assertEquals("media", Pronostico.seguridad(List.of(0,0,1,0), 4));
    assertEquals("baja", Pronostico.seguridad(List.of(0,0,1,1), 4)); assertEquals("baja", Pronostico.seguridad(List.of(1,0,2,1), 4));
    assertEquals("baja", Pronostico.seguridad(List.of(0,0,0), 4)); // falta un modelo
    assertEquals(1, Pronostico.central(List.of(0,0,1,1))); // empate: el más cauto
  }
  @Test public void cielo() {
    assertEquals(3, Pronostico.cielo(10, 17, 68)); assertEquals(0, Pronostico.cielo(80, 0, 0)); assertEquals(2, Pronostico.cielo(1, 0, 0)); assertEquals(-1, Pronostico.cielo(Double.NaN, 0, 0));
  }
  static JSONObject armado(boolean faltan) throws Exception {
    List<JSONArray> mar = new ArrayList<>(); int i = 0;
    for (String m : Pronostico.MAR) mar.add(faltan && i++ < 2 ? null : new JSONArray(lee("mar_" + m + ".json")));
    return Pronostico.armar(new JSONArray(lee("aire.json")), new JSONArray(lee("agua.json")), mar, 1798590000000L);
  }
  @Test public void conRespuestasReales() throws Exception {
    JSONObject o = armado(false); assertTrue(o.getJSONObject("dias").length() >= 6);
    JSONObject jue = o.getJSONObject("dias").getJSONObject("2026-12-31"), h = jue.getJSONObject("horas").getJSONObject("18");
    for (Reglas.Sitio s : Reglas.SITIOS) assertTrue(h.has(s.id));
    assertEquals(4, h.getJSONObject("anakena").getJSONArray("votos").length()); assertTrue(jue.has("atardecer")); assertTrue(o.getJSONObject("marea").getJSONArray("nivel").length() >= 144);
    Files.write(Paths.get("/tmp/pronostico.json"), o.toString().getBytes(StandardCharsets.UTF_8));
  }
  static long hora(String t) { return java.time.LocalDateTime.parse(t).atZone(java.time.ZoneId.of("Pacific/Easter")).toInstant().toEpochMilli(); }
  static String mom(String t, String aj) throws Exception { return String.join(" ", Datos.momento(hora(t), new JSONObject(aj))); }
  @Test public void horaDelWidget() throws Exception {
    assertEquals("2026-12-31 18 Hoy", mom("2026-12-31T09:00", "{}")); // jueves: a la salida
    assertEquals("2026-12-31 19 Hoy", mom("2026-12-31T18:40", "{}"));
    assertEquals("2027-01-02 09 Hoy", mom("2027-01-02T09:10", "{}")); // sábado: ahora
    assertEquals("2027-01-02 13 Mañana", mom("2027-01-01T21:00", "{}"));
    assertEquals("2027-01-04 16 Mañana", mom("2027-01-03T21:00", "{salida:16}"));
    assertEquals("2026-12-31 09 Hoy", mom("2026-12-31T09:00", "{libres:[4]}"));
  }
  @Test public void reglasQueLleganConUnaVersion() throws Exception {
    List<Reglas.Tren> t = List.of(new Reglas.Tren(1, 165, 10)); double ola = Reglas.evaluar(Reglas.sitio("vinapu"), t, Double.NaN, 0).ola;
    try {
      Reglas.aplicar(new JSONObject("{cortes:[2,3,4]}")); assertEquals(0, Reglas.evaluar(Reglas.sitio("vinapu"), t, Double.NaN, 0).nivel);
      for (String malo : new String[] {"{cortes:[2,1,4]}", "{sitios:{vinapu:{sombraFactor:3}}}"}) try { Reglas.aplicar(new JSONObject(malo)); fail(malo); } catch (JSONException e) { assertEquals(2, Reglas.CORTES[0], 0); }
      Reglas.aplicar(new JSONObject("{sitios:{vinapu:{mira:0}}}")); assertTrue(Reglas.evaluar(Reglas.sitio("vinapu"), t, Double.NaN, 0).ola < ola); assertEquals("hangaroa", Reglas.SITIOS[2].id);
    } finally { Reglas.aplicar(null); }
    assertEquals(ola, Reglas.evaluar(Reglas.sitio("vinapu"), t, Double.NaN, 0).ola, 0);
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
  @Test(expected = JSONException.class) public void conPocosModelosNoInventa() throws Exception { armado(true); }
}

package app.marycielo.rapanui;
import static org.junit.Assert.*;
import java.awt.*; import java.awt.geom.*; import java.awt.image.BufferedImage; import java.io.File; import org.json.*; import org.junit.Test;
public class DibujoTest {
  static final class Awt implements Lienzo {
    final Graphics2D g; final BufferedImage im; final Aspecto a; final java.util.List<float[]> textos = new java.util.ArrayList<>();
    Awt(float w, float h, Aspecto a) { this.a = a; im = new BufferedImage((int) (w * 2), (int) (h * 2), BufferedImage.TYPE_INT_ARGB); g = im.createGraphics(); g.scale(2, 2); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON); }
    void c(int c) { g.setColor(new Color(c, true)); }
    public void fondo(float w, float h, float r, int x, int y) { g.setPaint(new GradientPaint(0, 0, new Color(x, true), 0, h, new Color(y, true))); Shape s = new RoundRectangle2D.Float(0, 0, w, h, 2 * r, 2 * r); g.fill(s); g.clip(s); }
    public void caja(float x, float y, float w, float h, float r, int c) { c(c); g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
    public void circulo(float x, float y, float r, int c) { c(c); g.fill(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r)); }
    public void trazo(float[] p, boolean z, float an, int c) { Path2D.Float q = new Path2D.Float(); q.moveTo(p[0], p[1]); for (int i = 2; i < p.length; i += 2) q.lineTo(p[i], p[i + 1]); if (z) q.closePath(); c(c); if (an > 0) { g.setStroke(new BasicStroke(an, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(q); } else g.fill(q); }
    static final java.util.Map<String, Font> FU = new java.util.HashMap<>();
    Font f(float t, int n) { return FU.computeIfAbsent(a + "" + n, k -> carga(n)).deriveFont(t); }
    Font carga(int n) { try { String s = n == 2 && a.titulo != null ? a.titulo : a.fuente; Font f = s == null ? new Font("SansSerif", n > 0 ? Font.BOLD : 0, 1) : Font.createFont(Font.TRUETYPE_FONT, new File("src/main/assets/fuentes/" + s + (n > 0 ? "-b" : "-n") + ".ttf")); return f; } catch (Exception e) { throw new RuntimeException(e); } }
    public float ancho(String s, float t, int n) { return (float) f(t, n).getStringBounds(s, g.getFontRenderContext()).getWidth(); }
    public void texto(String s, float x, float y, float t, int n, int c, int al) { c(c); g.setFont(f(t, n)); float w = ancho(s, t, n), x0 = x - (al == 1 ? w / 2 : al == 2 ? w : 0); textos.add(new float[] {x0, x0 + w, y}); g.drawString(s, x0, y); }
  }
  @Test public void todosLosAspectosYTamanos() throws Exception {
    JSONObject p = ReglasTest.armado(false); float[][] t = {{360, 200}, {360, 290}, {230, 175}, {412, 180}, {300, 170}};
    for (Aspecto a : Aspecto.values()) for (float[] s : t) {
      Dibujo d = Dibujo.leer(p.toString(), "", false, new JSONObject(), "", ReglasTest.hora("2026-12-31T09:00")); assertEquals(5, d.sitios.size()); assertEquals(4, d.datitos.size());
      Awt g = new Awt(s[0], s[1], a); d.pintar(g, s[0], s[1], a); for (float[] x : g.textos) assertTrue(a + " " + s[0] + " se sale", x[0] >= 0 && x[1] <= s[0]);
      javax.imageio.ImageIO.write(g.im, "png", new File("/tmp/wg-" + a + "-" + (int) s[0] + "x" + (int) s[1] + ".png"));
    }
    for (Aspecto a : Aspecto.values()) for (float[] s : t) {
      Dibujo d = Dibujo.leer(p.toString(), "", false, new JSONObject(), "", ReglasTest.hora("2026-12-29T21:50")); assertTrue(d.deNoche); assertEquals(4, d.datitos.size()); Awt g = new Awt(s[0], s[1], a); d.pintar(g, s[0], s[1], a);
      for (float[] x : g.textos) assertTrue(a + " noche " + s[0] + " se sale", x[0] >= 0 && x[1] <= s[0]); javax.imageio.ImageIO.write(g.im, "png", new File("/tmp/wn-" + a + "-" + (int) s[0] + "x" + (int) s[1] + ".png"));
    }
    for (Aspecto a : Aspecto.values()) for (float[] s : t) for (int v = 0; v < 4; v++) {
      JSONObject q = new JSONObject(p.toString()), ds = q.getJSONObject("dias"); int k = 0; for (String f : new String[] {"2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02", "2027-01-03", "2027-01-04"}) { int x = (v * 31 + 100 * ++k * 7 / 9) % 101; if (v > 0) ds.getJSONObject(f).getJSONObject("atardecer").put("puntos", v == 3 ? 100 : x).put("nivel", v == 3 ? 3 : Tarde.nivel(x)); }
      Dibujo d = Dibujo.leer(q.toString(), "", false, new JSONObject(), "", ReglasTest.hora("2026-12-30T20:20")); assertTrue(d.deTarde); assertEquals("noche", d.sigue); Awt g = new Awt(s[0], s[1], a); d.pintar(g, s[0], s[1], a);
      for (int i = 0; i < g.textos.size(); i++) { float[] x = g.textos.get(i); assertTrue(a + " tarde " + s[0] + " se sale", x[0] >= 0 && x[1] <= s[0] && x[2] <= s[1]); for (int j = 0; j < i; j++) { float[] z = g.textos.get(j); assertFalse(a + " tarde " + s[0] + " se pisan", Math.abs(x[2] - z[2]) < 8 && x[0] < z[1] && z[0] < x[1]); } }
      if (v < 2) javax.imageio.ImageIO.write(g.im, "png", new File("/tmp/wt" + v + "-" + a + "-" + (int) s[0] + "x" + (int) s[1] + ".png"));
    }
    // Todas las noches del pronóstico, y un mejor rato en cada hora posible: ningún texto pisa a otro.
    for (int dia = 29; dia <= 31; dia++) for (int v = 0; v < 11; v++) for (Aspecto a : Aspecto.values()) for (float[] s : t) {
      JSONObject q = new JSONObject(p.toString()), n = q.getJSONObject("dias").optJSONObject("2026-12-" + dia); n = n == null ? null : n.optJSONObject("noche"); if (n == null) continue;
      n.put("nota", v % 4); n.put("mejor", (20 + v) % 24 + ":00 a " + (22 + v) % 24 + ":00"); if (v == 5) n.put("eventos", new JSONArray("[{t:'Lluvia de estrellas Cuadrántidas',d:''}]"));
      Dibujo d = Dibujo.leer(q.toString(), "", false, new JSONObject(), "noche", ReglasTest.hora("2026-12-" + dia + "T21:40")); Awt g = new Awt(s[0], s[1], a); d.pintar(g, s[0], s[1], a); String cual = a + " " + s[0] + "x" + s[1] + " día " + dia + " caso " + v;
      for (int i = 0; i < g.textos.size(); i++) { float[] x = g.textos.get(i); assertTrue(cual + " se sale", x[0] >= 0 && x[1] <= s[0]); for (int j = 0; j < i; j++) { float[] z = g.textos.get(j); assertFalse(cual + " se pisan", Math.abs(x[2] - z[2]) < 8 && x[0] < z[1] && z[0] < x[1]); } }
      if (a == Aspecto.original && dia == 30 && (v == 1 || v == 5 || v == 10)) javax.imageio.ImageIO.write(g.im, "png", new File("/tmp/wx-" + v + "-" + (int) s[0] + "x" + (int) s[1] + ".png"));
    }
    assertFalse(Dibujo.leer(p.toString(), "", false, new JSONObject("{oculto:['noche']}"), "", ReglasTest.hora("2026-12-29T21:50")).deNoche);
    long nx = ReglasTest.hora("2026-12-29T21:50"), dx = ReglasTest.hora("2026-12-31T09:00");
    assertFalse(Dibujo.leer(p.toString(), "", false, new JSONObject(), "mar", nx).deNoche); assertTrue(Dibujo.leer(p.toString(), "", false, new JSONObject(), "noche", dx).deNoche); assertTrue(Dibujo.leer(p.toString(), "", false, new JSONObject(), "mar", nx).cuando.startsWith("Mañana"));
    Dibujo v = Dibujo.leer("", "", false, new JSONObject(), "", 0); Awt g = new Awt(360, 200, Aspecto.original); v.pintar(g, 360, 200, Aspecto.original); assertTrue(v.cuando.startsWith("Toca"));
    assertEquals("Pronóstico vencido", Dibujo.leer(p.toString(), "", false, new JSONObject(), "", 1).titulo);
    assertEquals(1, Dibujo.leer(p.toString(), "", false, new JSONObject("{sitios:['hangatee']}"), "", ReglasTest.hora("2026-12-31T09:00")).sitios.size());
  }
}

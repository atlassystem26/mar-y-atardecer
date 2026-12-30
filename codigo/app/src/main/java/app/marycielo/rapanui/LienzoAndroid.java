package app.marycielo.rapanui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

final class LienzoAndroid implements Lienzo {
  final Bitmap foto; private final Canvas k; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Typeface[] f = new Typeface[3];
  LienzoAndroid(Context c, float w, float h, float escala, Aspecto a) {
    foto = Bitmap.createBitmap(Math.max(1, Math.round(w * escala)), Math.max(1, Math.round(h * escala)), Bitmap.Config.ARGB_8888); k = new Canvas(foto); k.scale(escala, escala); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
    f[0] = letra(c, a.fuente, false); f[1] = letra(c, a.fuente, true); f[2] = a.titulo == null ? f[1] : letra(c, a.titulo, true);
  }
  private static Typeface letra(Context c, String n, boolean b) {
    if (n != null) try { return Typeface.createFromAsset(c.getAssets(), "fuentes/" + n + (b ? "-b" : "-n") + ".ttf"); } catch (RuntimeException e) { /* usa la del teléfono */ }
    return b ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
  }
  private Paint tinta(int c) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(c); return p; }
  @Override public void fondo(float w, float h, float r, int a, int b) {
    // Primero el fondo redondeado; lo que sigue se recorta a la misma forma.
    Path s = new Path(); s.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW); tinta(0xFFFFFFFF).setShader(new LinearGradient(0, 0, 0, h, a, b, Shader.TileMode.CLAMP)); k.drawPath(s, p); p.setShader(null); k.clipPath(s);
  }
  @Override public void caja(float x, float y, float w, float h, float r, int c) { k.drawRoundRect(x, y, x + w, y + h, r, r, tinta(c)); }
  @Override public void circulo(float x, float y, float r, int c) { k.drawCircle(x, y, r, tinta(c)); }
  @Override public void trazo(float[] q, boolean z, float an, int c) {
    Path s = new Path(); s.moveTo(q[0], q[1]); for (int i = 2; i < q.length; i += 2) s.lineTo(q[i], q[i + 1]); if (z) s.close();
    tinta(c); if (an > 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(an); } k.drawPath(s, p);
  }
  @Override public float ancho(String s, float t, int n) { p.setTypeface(f[n]); p.setTextSize(t); return p.measureText(s); }
  @Override public void texto(String s, float x, float y, float t, int n, int c, int al) { float w = ancho(s, t, n); k.drawText(s, x - (al == 1 ? w / 2 : al == 2 ? w : 0), y, tinta(c)); }
}

package app.marycielo.rapanui;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import org.json.JSONException;
import org.json.JSONObject;

public class Widget extends AppWidgetProvider {
  static final String REFRESCAR = "app.marycielo.rapanui.REFRESCAR";
  static final String[] ESTADO = {"Piscina", "Movido", "Mejor no ir"}, OLAS = {"Sin olas", "Olas chicas", "Olas buenas", "Olas enormes"}, CIELO = {"Tapado", "Puede ser", "Despejado", "Promete"};
  static final String[] IDS = {"vinapu", "vaihu", "hangaroa", "anakena"};
  static final int[] FILA = {R.id.f0, R.id.f1, R.id.f2, R.id.f3}, CHIP = {R.id.c0, R.id.c1, R.id.c2, R.id.c3}, FONDO = {R.drawable.chip_verde, R.drawable.chip_ambar, R.drawable.chip_rojo}, TINTA = {0xFF0B4A2A, 0xFF6B3D00, 0xFF7D1F12};

  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { pintar(c, false); Refresco.pedir(c); }
  @Override public void onReceive(Context c, Intent i) {
    if (REFRESCAR.equals(i.getAction())) { pintar(c, true); Refresco.pedir(c); } else super.onReceive(c, i);
  }
  static void pintar(Context c, boolean cargando) {
    AppWidgetManager m = AppWidgetManager.getInstance(c); ComponentName yo = new ComponentName(c, Widget.class);
    if (m == null || m.getAppWidgetIds(yo).length == 0) return;
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
    int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    v.setOnClickPendingIntent(R.id.raiz, PendingIntent.getActivity(c, 0, new Intent(c, Principal.class), f));
    v.setOnClickPendingIntent(R.id.refrescar, PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction(REFRESCAR), f));
    vestir(c, v);
    try { llenar(c, v, cargando); } catch (JSONException e) { v.setTextViewText(R.id.pie, "Abre la app para ver el pronóstico"); }
    m.updateAppWidget(yo, v);
  }
  private static void vestir(Context c, RemoteViews v) {
    JSONObject aj = Datos.ajustes(c); Aspecto a = Aspecto.de(aj.optString("aspecto")); org.json.JSONArray ver = aj.optJSONArray("sitios");
    v.setInt(R.id.raiz, "setBackgroundResource", a.fondo); v.setTextColor(R.id.pie, a.suave);
    for (int id : new int[] {R.id.titulo, R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.d0, R.id.d1, R.id.d2}) v.setTextColor(id, a.tinta);
    for (int i = 0; i < IDS.length; i++) {
      boolean si = ver == null || ver.length() == 0; if (ver != null) for (int k = 0; k < ver.length(); k++) si |= IDS[i].equals(ver.optString(k));
      v.setViewVisibility(FILA[i], si ? android.view.View.VISIBLE : android.view.View.GONE);
    }
  }
  private static void llenar(Context c, RemoteViews v, boolean cargando) throws JSONException {
    String p = Datos.pronostico(c), error = Datos.error(c);
    if (p.isEmpty()) { v.setTextViewText(R.id.pie, cargando ? "Actualizando…" : error.isEmpty() ? "Toca el botón para traer el pronóstico" : error + ". Revisa la conexión"); return; }
    long ahora = System.currentTimeMillis(); String[] t = Datos.momento(ahora, Datos.ajustes(c));
    JSONObject o = new JSONObject(p), dia = o.getJSONObject("dias").optJSONObject(t[0]), h = dia == null ? null : dia.getJSONObject("horas").optJSONObject(t[1]);
    long gen = o.getLong("generado");
    if (h == null) { v.setTextViewText(R.id.titulo, "Pronóstico vencido"); v.setTextViewText(R.id.pie, cargando ? "Actualizando…" : "Toca el botón para actualizar"); return; }
    v.setTextViewText(R.id.titulo, t[2] + ", " + t[1] + ":00");
    for (int i = 0; i < IDS.length; i++) {
      JSONObject s = h.optJSONObject(IDS[i]); if (s == null) continue;
      boolean olas = IDS[i].equals("anakena") && !(s.getInt("nivel") == 0 && s.getInt("olas") == 0); String seg = s.getString(olas ? "olasSeguridad" : "seguridad");
      boolean duda = seg.equals("baja"); int n = s.getInt(olas ? "olas" : "nivel");
      String txt = olas ? OLAS[n] : ESTADO[n];
      v.setTextViewText(CHIP[i], duda ? txt + "?" : txt);
      v.setContentDescription(CHIP[i], txt + ", seguridad " + seg);
      v.setInt(CHIP[i], "setBackgroundResource", duda ? R.drawable.chip_gris : olas ? R.drawable.chip_mar : FONDO[n]);
      v.setTextColor(CHIP[i], duda ? 0xFF0B2F3A : olas ? 0xFFFFFFFF : TINTA[n]);
    }
    JSONObject a = dia.optJSONObject("atardecer"), s = h.getJSONObject("hangaroa");
    v.setTextViewText(R.id.d0, a == null ? "" : "Sol " + a.getString("hora") + "\n" + CIELO[a.getInt("cielo")] + (a.getString("seguridad").equals("baja") ? "?" : ""));
    v.setTextViewText(R.id.d1, s.isNull("agua") ? "" : "Agua " + Math.round(s.getDouble("agua")) + " °C\n" + s.getString("aguaTexto"));
    v.setTextViewText(R.id.d2, s.isNull("aire") ? "" : "Aire " + Math.round(s.getDouble("aire")) + " °C" + (s.isNull("viento") ? "" : "\nViento " + Math.round(s.getDouble("viento")) + " km/h"));
    v.setTextViewText(R.id.pie, cargando ? "Actualizando…" : (error.isEmpty() ? "" : error + " · ") + "Datos de las " + Datos.formato(ahora - gen > 20 * 3600000L ? "HH:mm 'del' d/M" : "HH:mm", gen));
  }
}

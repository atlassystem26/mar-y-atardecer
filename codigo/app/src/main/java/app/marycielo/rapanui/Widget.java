package app.marycielo.rapanui;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;
import org.json.JSONException;

public class Widget extends AppWidgetProvider {
  static final String NOCHE = "app.marycielo.rapanui.NOCHE", MAR = "app.marycielo.rapanui.MAR";
  static final String REFRESCAR = "app.marycielo.rapanui.REFRESCAR";

  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { pintar(c, false); Refresco.pedir(c); }
  @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { pintar(c, false); }
  @Override public void onReceive(Context c, Intent i) {
    if (REFRESCAR.equals(i.getAction())) { pintar(c, true); Refresco.pedir(c); } else super.onReceive(c, i);
  }
  static void pintar(Context c, boolean cargando) {
    AppWidgetManager m = AppWidgetManager.getInstance(c); if (m == null) return;
    int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class)); if (ids.length == 0) return;
    Dibujo d; try { d = Dibujo.leer(Datos.pronostico(c), Datos.error(c), cargando, Datos.ajustes(c), System.currentTimeMillis()); } catch (JSONException | RuntimeException e) { d = Dibujo.aviso("Mar y atardecer", "Abre la app para ver el pronóstico"); }
    Aspecto a = Aspecto.de(Datos.ajustes(c).optString("aspecto"));
    for (int id : ids) {
      Bundle o = m.getAppWidgetOptions(id);
      // El teléfono da los límites: parado usa el ancho menor y el alto mayor; acostado, al revés.
      int w1 = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), h1 = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT), w2 = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), h2 = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
      RemoteViews parado = vista(c, d, a, w1, h1);
      m.updateAppWidget(id, w2 > 0 && h2 > 0 && (w2 != w1 || h2 != h1) ? new RemoteViews(vista(c, d, a, w2, h2), parado) : parado);
    }
  }
  private static RemoteViews vista(Context c, Dibujo d, Aspecto a, int w, int h) {
    w = w <= 0 ? 340 : Math.max(200, Math.min(700, w)); h = h <= 0 ? 200 : Math.max(150, Math.min(600, h));
    // Tope de tamaño: las dos versiones juntas deben caber en lo que el teléfono acepta para un widget.
    float e = Math.min(c.getResources().getDisplayMetrics().density, (float) Math.sqrt(900000.0 / (w * h)));
    LienzoAndroid l = new LienzoAndroid(c, w, h, e, a); d.pintar(l, w, h, a);
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget); v.setImageViewBitmap(R.id.dibujo, l.foto); v.setContentDescription(R.id.dibujo, d.leido);
    int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    v.setOnClickPendingIntent(R.id.dibujo, PendingIntent.getActivity(c, 0, new Intent(c, Principal.class).setAction(d.deNoche ? NOCHE : MAR), f));
    v.setOnClickPendingIntent(R.id.refrescar, PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction(REFRESCAR), f));
    return v;
  }
}

package app.marycielo.rapanui;

/** Colores de cada aspecto que se pintan fuera de la pantalla web: barras del sistema y widget. */
enum Aspecto {
  original(0xFF0B4A57, false, R.drawable.fondo_widget, 0xFF0B2F3A, 0xFF4A636B),
  tahai(0xFF5A3A6E, false, R.drawable.fondo_tahai, 0xFFFFE9D2, 0xFFE9C3AB),
  agua(0xFFEAFCFF, true, R.drawable.fondo_agua, 0xFF04303A, 0xFF1F525C),
  bitacora(0xFFFFFFFF, true, R.drawable.fondo_blanco, 0xFF1D2B6B, 0xFF46528C),
  noche(0xFF0D0B1F, false, R.drawable.fondo_noche, 0xFFF1EDFF, 0xFFC5BDEC),
  vistazo(0xFF111111, false, R.drawable.fondo_blanco, 0xFF111111, 0xFF444444);
  final int barra, fondo, tinta, suave; final boolean clara;
  Aspecto(int barra, boolean clara, int fondo, int tinta, int suave) { this.barra = barra; this.clara = clara; this.fondo = fondo; this.tinta = tinta; this.suave = suave; }
  static Aspecto de(String n) { for (Aspecto a : values()) if (a.name().equals(n)) return a; return original; }
}

package app.marycielo.rapanui;

/** Colores de cada aspecto que se pintan fuera de la pantalla web: barras del sistema y widget. */
enum Aspecto {
  //       barra       clara  arriba      abajo       tinta       suave       tarjeta     adorno      boton       letra
  original(0xFF0B4A57, false, 0xFF0F5E6C, 0xFF083944, 0xFFFFFFFF, 0xFFC4E3E3, 0x24FFFFFF, 0x2E5FD0CF, 0xFFD3E9E8, null, null),
  tahai(0xFF5A3A6E, false, 0xFF6A4079, 0xFF2B1430, 0xFFFFFFFF, 0xFFF3CDB4, 0x33FFFFFF, 0x40E8744F, 0xFFFFC27A, "alegreya", null),
  agua(0xFFEAFCFF, true, 0xFFEAFCFF, 0xFFA5E4EA, 0xFF04303A, 0xFF1F525C, 0xB3FFFFFF, 0x6635C3CF, 0xFFFFB224, "nunito", null),
  bitacora(0xFFFFFFFF, true, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF1D2B6B, 0xFF46528C, 0xFFEEF1FC, 0x00000000, 0xFFFFE3A3, "karla", "caveat"),
  noche(0xFF0D0B1F, false, 0xFF1D1847, 0xFF0D0B1F, 0xFFF1EDFF, 0xFFC5BDEC, 0x1FFFFFFF, 0x4D2F2960, 0xFFF7E7A6, "sora", null),
  vistazo(0xFF111111, false, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF111111, 0xFF444444, 0xFFECECEC, 0x00000000, 0xFFECECEC, "archivo", null);
  final int barra, arriba, abajo, tinta, suave, tarjeta, adorno, boton; final boolean clara; final String fuente, titulo;
  Aspecto(int barra, boolean clara, int arriba, int abajo, int tinta, int suave, int tarjeta, int adorno, int boton, String fuente, String titulo) {
    this.barra = barra; this.clara = clara; this.arriba = arriba; this.abajo = abajo; this.tinta = tinta; this.suave = suave; this.tarjeta = tarjeta; this.adorno = adorno; this.boton = boton; this.fuente = fuente; this.titulo = titulo;
  }
  boolean fondoClaro() { return ((arriba >> 8) & 255) > 140; }
  static Aspecto de(String n) { for (Aspecto a : values()) if (a.name().equals(n)) return a; return original; }
}

package deudores;

import java.util.Map;

/** Un campo de un diseño de registro: lo que dice cada renglón de la hoja "diseños" del Excel. */
public record Campo(String nombre, boolean numerico, int largo, Clase clase, Map<String, String> opciones) {

    public enum Clase { CONSTANTE, SIN_USO, CODIGO, IMPORTE, TOTAL, ENTERO, IDENTIFICACION, NOMBRE, FECHA, ACTIVIDAD }

    public boolean esImporte() { return clase == Clase.IMPORTE || clase == Clase.TOTAL; }

    /** Los totales los calcula el programa; lo demás lo carga el usuario. */
    public boolean editable() { return clase != Clase.CONSTANTE && clase != Clase.SIN_USO && clase != Clase.TOTAL; }
}

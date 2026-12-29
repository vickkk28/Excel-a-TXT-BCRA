package deudores;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Arma los TXT: un renglón por fila, terminado en CR LF, en codificación ANSI 1252. */
public final class GeneradorTxt {
    private GeneradorTxt() {}

    private static final Charset ANSI = Charset.forName("windows-1252");
    private static final Map<String, List<String>> ARCHIVOS = new LinkedHashMap<>();
    static {
        ARCHIVOS.put("DATOSENT.TXT", List.of("4301", "4302", "4316"));
        ARCHIVOS.put("DEUDORES.TXT", List.of("4305", "4306", "4307"));
    }

    public static Map<String, String> generar(Libro original, Formato formato) {
        Libro libro = original.copia();
        if (formato == Formato.NORMA_BCRA) for (Diseno d : Diseno.TODOS.values()) for (Fila f : libro.filas(d.codigo()))
            for (int c = 2; c <= d.campos().size(); c++) if (d.campo(c).clase() == Campo.Clase.IMPORTE && !f.get(c).isEmpty()) f.set(c, String.valueOf(enMiles(f.num(c))));
        libro.recalcular(); // los totales siempre son la suma de lo que sale en el archivo
        Map<String, String> salida = new LinkedHashMap<>();
        ARCHIVOS.forEach((nombre, disenos) -> {
            StringBuilder sb = new StringBuilder();
            for (String d : disenos) for (Fila f : libro.filas(d)) sb.append(registro(Diseno.TODOS.get(d), f, formato)).append("\r\n");
            salida.put(nombre, sb.toString());
        });
        return salida;
    }
    /** De centavos a miles de pesos, redondeado. */
    private static long enMiles(long centavos) { return (centavos + 500_00) / 1000_00; }

    static String registro(Diseno d, Fila f, Formato formato) {
        StringJoiner r = new StringJoiner(formato == Formato.NORMA_BCRA ? ";" : "");
        for (int c = 1; c <= d.campos().size(); c++) {
            Campo k = d.campo(c);
            String v = k.clase() == Campo.Clase.NOMBRE ? Textos.denominacion(f.get(c)) : f.get(c);
            if (formato == Formato.ANCHO_FIJO) r.add(completar(k, k.esImporte() ? Textos.conFormato(f.num(c)) : v));
            else if (k.clase() == Campo.Clase.SIN_USO) r.add("");
            else if (!k.opciones().isEmpty() && !v.isEmpty()) r.add(completar(k, v)); // códigos: 1 -> 01
            else r.add(v);
        }
        return r.toString();
    }

    /** Los números se completan con ceros a la izquierda y los textos con espacios a la derecha. */
    static String completar(Campo k, String v) {
        int faltan = k.largo() - v.length();
        if (faltan < 0) throw new IllegalArgumentException(k.nombre() + " supera los " + k.largo() + " caracteres: " + v);
        return k.numerico() ? "0".repeat(faltan) + v : v + " ".repeat(faltan);
    }

    /** Si el importe entra en el largo del campo. Con ancho fijo, los puntos y la coma también ocupan lugar. */
    static boolean entra(Campo k, long centavos, Formato formato) {
        return (formato == Formato.ANCHO_FIJO ? Textos.conFormato(centavos) : String.valueOf(enMiles(centavos))).length() <= k.largo();
    }

    public static void guardar(Path archivo, String texto) throws IOException {
        ByteBuffer b = ANSI.newEncoder().encode(CharBuffer.wrap(texto)); // falla si hay un carácter que no existe en ANSI
        byte[] datos = new byte[b.remaining()];
        b.get(datos);
        Files.write(archivo, datos);
    }
}

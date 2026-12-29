package deudores;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Limpieza de datos, CUIT y textos de ayuda. */
public final class Textos {
    private Textos() {}

    /** Código de actividad (sin ceros a la izquierda) -> descripción. Sale de la hoja "Actividad principal". */
    public static final Map<String, String> ACTIVIDADES = new LinkedHashMap<>();
    private static final Map<String, String> AYUDAS = tabla("ayudas.txt");
    private static final Pattern FECHA = Pattern.compile("(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})");
    static {
        ACTIVIDADES.put("0", "No corresponde");
        ACTIVIDADES.put("999", "Persona humana sin actividad del listado");
        tabla("actividades.txt").forEach((k, v) -> ACTIVIDADES.put(k.replaceFirst("^0+", ""), v));
    }

    public static String ayuda(String diseno, int campo) { return AYUDAS.getOrDefault(diseno + "." + campo, "").replace("\\n", "\n"); }

    static byte[] recurso(String nombre) {
        try (InputStream in = Textos.class.getResourceAsStream("/recursos/" + nombre)) {
            if (in == null) throw new IllegalStateException("Falta el recurso " + nombre);
            return in.readAllBytes();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private static Map<String, String> tabla(String nombre) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String l : new String(recurso(nombre), StandardCharsets.UTF_8).split("\n")) {
            int t = l.indexOf('\t');
            if (t > 0) m.put(l.substring(0, t), l.substring(t + 1).strip());
        }
        return m;
    }

    public static boolean esEntero(String s) { return s.matches("\\d+"); }

    /** Lo que se escribe o se pega: $ 60.000 -> 60000, 60.000,5 -> 60000,50, CUIT sin guiones, 31/12/2026 -> 20261231. */
    public static String limpiar(Campo c, String s) {
        s = s == null ? "" : s.replaceAll("[\\s\\u00a0]+", " ").strip();
        switch (c.clase()) {
            case NOMBRE: return s;
            case IDENTIFICACION: return s.replaceAll("[-. ]", "").toUpperCase(Locale.ROOT);
            case ACTIVIDAD: return s.replace(".", "").replaceFirst("^0+(?=\\d)", "");
            case FECHA:
                Matcher m = FECHA.matcher(s);
                return m.matches() ? m.group(3) + dos(m.group(2)) + dos(m.group(1)) : s;
            default:
                s = s.replaceFirst("^\\$", "").replace(" ", "");
                if (s.matches("\\d{1,3}(\\.\\d{3})+(,\\d+)?")) s = s.replace(".", "");
                else if (s.matches("\\d+\\.\\d{1,2}")) s = s.replace('.', ','); // 60000.50
                s = s.replaceFirst("(\\d),0*$", "$1");
                if (c.esImporte() && s.matches("\\d+,\\d+")) return (s.matches("\\d+,\\d") ? s + "0" : s).replaceFirst("(,\\d\\d)0+$", "$1").replaceFirst("^0+(?=\\d)", "");
                return esEntero(s) ? s.replaceFirst("^0+(?=\\d)", "") : s;
        }
    }
    private static String dos(String s) { return s.length() < 2 ? "0" + s : s; }

    /** Denominación como la pide la norma: mayúsculas, sin tildes, comillas, apóstrofes, punto y coma, + ni $. La Ñ se mantiene. */
    public static String denominacion(String s) {
        s = s.toUpperCase(Locale.ROOT).replace('Ñ', '\u0001');
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('\u0001', 'Ñ');
        return s.replaceAll("[\"'`´’‘“”;+$]", "").replaceAll("\\s+", " ").strip();
    }

    public static boolean cuitValido(String s) {
        if (!s.matches("\\d{11}")) return false;
        int[] pesos = {5, 4, 3, 2, 7, 6, 5, 4, 3, 2};
        int suma = 0;
        for (int i = 0; i < 10; i++) suma += pesos[i] * (s.charAt(i) - '0');
        int r = 11 - suma % 11;
        return (r == 11 ? 0 : r) == s.charAt(10) - '0';
    }

    static boolean esImporte(String s) { return s.matches("\\d{1,15}(,\\d{2})?"); }
    /** "60000,50" -> 6000050 */
    static long aCentavos(String s) {
        if (!esImporte(s)) return 0;
        int coma = s.indexOf(',');
        return coma < 0 ? Long.parseLong(s) * 100 : Long.parseLong(s.substring(0, coma)) * 100 + Long.parseLong(s.substring(coma + 1));
    }
    /** 6000050 -> "60000,50"; 6000000 -> "60000" */
    static String dePesos(long centavos) { return centavos / 100 + (centavos % 100 == 0 ? "" : "," + dos(String.valueOf(centavos % 100))); }
    /** 6000050 -> "60.000,50" */
    static String conFormato(long centavos) { return miles(centavos / 100) + "," + dos(String.valueOf(centavos % 100)); }

    public static String miles(long n) { return String.format(Locale.GERMANY, "%,d", n); } // 60.000
}

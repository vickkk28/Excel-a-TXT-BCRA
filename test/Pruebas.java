package deudores;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Pruebas sin librerías, con datos inventados. Se corren con compilar.bat / compilar.sh. */
public class Pruebas {
    static final Formato FIJO = Formato.ANCHO_FIJO, NORMA = Formato.NORMA_BCRA;
    static int ok;
    static void igual(Object esperado, Object real) { if (!esperado.equals(real)) throw new AssertionError("Esperaba <" + esperado + "> y dio <" + real + ">"); ok++; }
    static Fila deudor(Libro l, String cuit, String nombre, String deuda) {
        Fila d = Libro.nuevaFila("4305"), a = Libro.nuevaFila("4306");
        d.set(3, cuit); d.set(4, nombre); d.set(5, "3");
        a.set(3, cuit); a.set(4, "17"); a.set(12, deuda);
        l.filas("4305").add(d); l.filas("4306").add(a); l.recalcular();
        return d;
    }
    static long errores(Libro l, Formato f) { return Validador.revisar(l, f).stream().filter(Problema::error).count(); }
    static boolean conTotales(Libro l, long centavos) { return l.filas("4301").get(0).num(4) == centavos; }

    public static void main(String[] x) throws Exception {
        Libro l = Libro.vacio();
        Fila d = deudor(l, "20111111112", "Peña Ángel O'Connor; S.A.", "60000,50");
        igual(0L, errores(l, FIJO)); igual(0L, errores(l, NORMA));

        // Ancho fijo: sin ";", importes 00060.000,50, nombres con espacios, Ñ
        var t = GeneradorTxt.generar(l, FIJO);
        String c0 = "000000000,00", t14 = "0000060.000,50", su = "0".repeat(12), nombre = "PEÑA ANGEL OCONNOR S.A." + " ".repeat(55 - 23);
        igual("4305" + "11" + "20111111112" + nombre + "3" + "1" + "0" + "00" + "01" + "0" + c0 + su + c0.repeat(3) + "00000000000,00" + t14 + "000" + "000000" + "0000" + "00" + "00" + "00" + "\r\n"
                + "4306" + "11" + "20111111112" + "17" + c0.repeat(7) + "00060.000,50" + c0.repeat(3) + "00000000" + c0 + "\r\n", t.get("DEUDORES.TXT"));
        igual("4301" + c0 + c0 + t14 + " ".repeat(12) + "\r\n" + "4316" + su + c0.repeat(5) + su + "\r\n", t.get("DATOSENT.TXT"));
        var largos = Map.of("4301", 54, "4302", 74, "4316", 88, "4305", 187, "4306", 171, "4307", 185);
        for (var e : Diseno.TODOS.values()) {
            igual(largos.get(e.codigo()), GeneradorTxt.registro(e, new Fila(e), FIJO).length());
            igual(largos.get(e.codigo()), GeneradorTxt.registro(e, Libro.nuevaFila(e.codigo()), FIJO).length());
            igual(e.campos().size() - 1, (int) GeneradorTxt.registro(e, Libro.nuevaFila(e.codigo()), NORMA).chars().filter(c -> c == ';').count());
        }
        // Norma BCRA: ";" y miles redondeados
        t = GeneradorTxt.generar(l, NORMA);
        igual("4305;11;20111111112;PEÑA ANGEL OCONNOR S.A.;3;1;0;00;01;0;0;;0;0;0;0;60;000;0;0;0;0;0;0;0;00;00;00\r\n4306;11;20111111112;17;0;0;0;0;0;0;0;60;0;0;0;0;0\r\n", t.get("DEUDORES.TXT"));
        igual("4301;0;0;60;\r\n4316;;0;0;0;0;0;\r\n", t.get("DATOSENT.TXT"));

        // Límite: los puntos y la coma ocupan lugar
        for (String[] m : new String[][]{{"9999999,99", "0", "0"}, {"10000000", "1", "0"}}) {
            Libro g = l.copia(); g.filas("4306").get(0).set(12, m[0]); g.recalcular();
            igual(Long.parseLong(m[1]), errores(g, FIJO)); igual(Long.parseLong(m[2]), errores(g, NORMA));
        }
        // Lo que se escribe
        Campo imp = Diseno.TODOS.get("4306").campo(12), fecha = Diseno.TODOS.get("4306").campo(16), id = Diseno.TODOS.get("4305").campo(3);
        String[][] escritos = {{"60000", "60000"}, {"60.000", "60000"}, {"$ 60.000,00", "60000"}, {"60000,5", "60000,50"}, {"60.000,50", "60000,50"}, {"60000.50", "60000,50"},
                {"1.234.567,89", "1234567,89"}, {"0,05", "0,05"}, {"10,00", "10"}, {"100", "100"}, {"60000,500", "60000,50"}, {"60000,555", "60000,555"}, {"00060", "60"}, {"0", "0"}, {"", ""}};
        for (String[] m : escritos) igual(m[1], Textos.limpiar(imp, m[0]));
        igual(5L, Textos.aCentavos("0,05")); igual("0,05", Textos.dePesos(5)); igual("1.234.567,89", Textos.conFormato(123456789));
        igual("20261231", Textos.limpiar(fecha, "31/12/2026")); igual("20111111112", Textos.limpiar(id, "20-11111111-2"));
        // Errores que bloquean
        String[][] malos = {{"3", "20111111113"}, {"3", ""}, {"4", ""}, {"4", "A".repeat(56)}, {"5", ""}, {"5", "7"}, {"16", "18,555"}, {"16", "-5"}, {"16", "abc"}, {"16", "9".repeat(18)}, {"18", "777"}, {"9", ""}, {"25", "3,5"}};
        for (String[] m : malos) { Libro c = l.copia(); c.filas("4305").get(0).set(Integer.parseInt(m[0]), m[1]); for (Formato f : Formato.values()) igual(true, errores(c, f) > 0); }

        // Centavos en los totales: 60.000,50 + 18.000,75
        Fila chico = deudor(l, "20222222223", "Otro", "18000,75");
        chico.set(11, "500,10"); l.recalcular();
        igual(true, conTotales(l, 7800125));
        l.agrupar(d); igual(2, l.filas("4305").size()); // 60.000,50 no se agrupa
        l.agrupar(chico); l.recalcular();
        igual(1, l.filas("4305").size()); igual("18000,75", l.filas("4302").get(0).get(8)); igual("1", l.filas("4302").get(0).get(10));
        igual(true, conTotales(l, 7800125)); igual("500,10", l.filas("4316").get(0).get(7));

        // Excel: guardar y volver a leer da lo mismo; la plantilla viene sin datos
        Path xl = Files.createTempFile("d", ".xlsx"), txt = Files.createTempFile("d", ".txt");
        ArchivoExcel.plantilla().guardar(l, xl);
        for (Formato f : Formato.values()) igual(GeneradorTxt.generar(l, f), GeneradorTxt.generar(ArchivoExcel.abrir(xl).leer(), f));
        for (String h : Diseno.TODOS.keySet()) igual(0, ArchivoExcel.plantilla().leer().filas(h).size());
        GeneradorTxt.guardar(txt, "Ñ\r\n");
        igual(true, Arrays.equals(new byte[]{(byte) 0xD1, 13, 10}, Files.readAllBytes(txt)));
        if (x.length > 0) Files.copy(xl, Path.of(x[0]), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.delete(txt); Files.delete(xl);
        System.out.println("Pruebas OK: " + ok);
    }
}

package deudores;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/** Controla el formato de cada campo (errores) y las reglas cruzadas de la Sección 3 del BCRA (avisos). */
public final class Validador {
    private final Libro libro;
    private final List<Problema> lista = new ArrayList<>();

    private final Formato formato;

    private Validador(Libro l, Formato f) { libro = l; formato = f; }

    public static List<Problema> revisar(Libro l, Formato formato) {
        Validador v = new Validador(l, formato);
        v.formato();
        v.totales();
        v.menores();
        v.deudores();
        v.asistencia();
        for (Fila f : l.filas("4307")) if (f.suma(rango(6, 17)) == 0)
            v.aviso("4307", f, 6, "Fila con todo en cero. Si el deudor no tiene partidas fuera de balance, no va en el 4307.", "Borrar", () -> l.filas("4307").remove(f));
        return v.lista;
    }

    private void error(String d, Fila f, int c, String m) { lista.add(new Problema(true, d, f, c, m, null, null)); }
    private void aviso(String d, Fila f, int c, String m) { lista.add(new Problema(false, d, f, c, m, null, null)); }
    private void aviso(String d, Fila f, int c, String m, String boton, Runnable r) { lista.add(new Problema(false, d, f, c, m, boton, r)); }
    /** Aviso que se corrige poniendo un valor. */
    private void aviso(String d, Fila f, int c, String m, String valor) { aviso(d, f, c, m, "Corregir", () -> f.set(c, valor)); }
    private static int[] rango(int a, int b) { return IntStream.rangeClosed(a, b).toArray(); }

    // ---------- formato ----------
    private void formato() {
        for (Diseno d : Diseno.TODOS.values()) {
            Set<String> claves = new HashSet<>();
            List<Fila> filas = libro.filas(d.codigo());
            for (Fila f : filas) {
                for (int c = 2; c <= d.campos().size(); c++) campo(d, f, c);
                if (d.unaFila()) { if (f != filas.get(0)) error(d.codigo(), f, 2, "Esta hoja lleva una sola fila."); continue; }
                boolean conTipo = d.codigo().equals("4302") || d.codigo().equals("4306");
                if (!f.get(3).isEmpty() && !claves.add(f.deudor() + (conTipo ? "|" + f.get(4) : "")))
                    error(d.codigo(), f, 3, "Fila repetida: ya hay otra igual" + (d.codigo().equals("4306") ? " para ese deudor y tipo de asistencia." : "."));
            }
        }
        if (libro.filas("4305").isEmpty()) error("4305", null, 2, "Tiene que haber al menos un deudor.");
    }

    private void campo(Diseno d, Fila f, int c) {
        Campo k = d.campo(c);
        String s = f.get(c), cod = d.codigo(), n = k.nombre() + ": ";
        switch (k.clase()) {
            case CONSTANTE, SIN_USO -> { return; }
            case NOMBRE -> {
                String t = Textos.denominacion(s);
                if (t.isEmpty()) error(cod, f, c, n + "falta completar.");
                else if (t.length() > k.largo()) error(cod, f, c, n + "supera los " + k.largo() + " caracteres.");
                else if (!t.matches("[\\x20-\\x7eÑ]+")) error(cod, f, c, n + "tiene un carácter no permitido.");
                return;
            }
            case IDENTIFICACION -> {
                if (s.isEmpty()) error(cod, f, c, n + "falta completar.");
                else if (f.get(2).equals("11")) {
                    if (!Textos.cuitValido(s)) error(cod, f, c, "CUIT/CUIL inválido: revisá los 11 números.");
                    else if (!s.matches("(2[034567]|3[034]).*")) aviso(cod, f, c, "El CUIT/CUIL empieza con un prefijo poco habitual.");
                } else if (f.get(2).equals("98") || f.get(2).equals("99")) {
                    if (!s.matches("\\d{5}[A-Z]{2}\\d{4}")) error(cod, f, c, "Para tipo 98 o 99 van 5 números de la entidad, 2 letras del país y 4 números.");
                } else if (!s.matches("[A-Z0-9]{1,11}")) error(cod, f, c, n + "hasta 11 letras o números.");
                return;
            }
            default -> { }
        }
        if (s.isEmpty()) {
            if (k.clase() == Campo.Clase.CODIGO) error(cod, f, c, n + "falta completar.");
            return;
        }
        if (k.esImporte()) {
            if (s.matches("\\d+,\\d{3,}")) error(cod, f, c, n + "tiene más de dos decimales.");
            else if (!Textos.esImporte(s)) error(cod, f, c, n + "no es un importe válido. Va como 60000 o 60000,50.");
            else if (!GeneradorTxt.entra(k, f.num(c), formato)) error(cod, f, c, n + "no entra en los " + k.largo() + " lugares del campo"
                    + (formato == Formato.ANCHO_FIJO ? ", porque los puntos y la coma también ocupan. El máximo es " + (k.largo() == 12 ? "9.999.999,99" : "999.999.999,99") : "") + ".");
            return;
        }
        if (!Textos.esEntero(s)) { error(cod, f, c, n + "tiene que ser un número entero, sin signos ni letras."); return; }
        if (s.length() > k.largo()) { error(cod, f, c, n + "supera los " + k.largo() + " dígitos."); return; }
        if (!k.opciones().isEmpty() && !k.opciones().containsKey(s)) error(cod, f, c, n + "ese código no existe.");
        if (k.clase() == Campo.Clase.FECHA && !s.equals("0")) {
            try {
                if (LocalDate.parse(s, DateTimeFormatter.BASIC_ISO_DATE).isAfter(LocalDate.now())) aviso(cod, f, c, "La fecha de refinanciación es futura.");
            } catch (DateTimeException e) { error(cod, f, c, n + "va como 31/12/2026 o 20261231."); }
        }
    }

    // ---------- reglas del BCRA ----------
    private void totales() {
        if (!libro.filas("4305").isEmpty() && libro.filas("4301").stream().allMatch(f -> f.num(4) == 0))
            aviso("4301", null, 4, "El total de financiaciones no puede ser cero.");
        long prev = 0;
        for (Fila f : libro.filas("4305")) prev += f.suma(11, 13);
        if (libro.filas("4316").isEmpty() && prev > 0) aviso("4316", null, 2, "Hay previsiones cargadas en los deudores y falta la fila de Previsiones.");
        for (Fila f : libro.filas("4316")) if (f.suma(3, 4, 5, 6, 7) == 0 && !libro.filas("4305").isEmpty())
            aviso("4316", f, 3, "No hay ninguna previsión cargada. Si las previsiones contables son realmente cero, consultá si esta fila se presenta igual.");
    }

    private void menores() {
        String d = "4302";
        for (Fila f : libro.filas(d)) {
            String s = f.get(4);
            boolean irrec = f.get(2).equals("4");
            if (s.equals("22") || s.equals("99")) aviso(d, f, 4, "Esa situación no se usa en el 4302.");
            if (irrec && !s.equals("5")) aviso(d, f, 4, "Con concepto 4, la situación tiene que ser 05.", "5");
            if (f.suma(5, 6, 7, 8, 9) == 0) aviso(d, f, 8, "Fila sin ningún importe.", "Borrar", () -> libro.filas(d).remove(f));
            if (Set.of("1", "21", "23").contains(s) && f.suma(7, 9) > 0) aviso(d, f, f.num(7) > 0 ? 7 : 9, "Con situación 01, 21 o 23 no van importes en los campos 7 y 9.");
            if (f.num(10) == 0) aviso(d, f, 10, "Falta la cantidad de deudores.");
            if (s.equals("11") && f.suma(6, 7, 8, 9) > 0) aviso(d, f, 6, "Con situación 11 solo va el campo 5.");
            if (irrec && f.suma(5, 6, 7, 9) > 0) aviso(d, f, 5, "Con concepto 4 el importe va solo en el campo 8.");
        }
    }

    private void deudores() {
        String d = "4305";
        Map<String, Long> totales = libro.totalPorDeudor();
        Set<String> conFecha = new HashSet<>(), sueldos = new HashSet<>(), conDetalle = totales.keySet();
        for (Fila f : libro.filas("4306")) {
            if (f.num(16) > 0) conFecha.add(f.deudor());
            if (f.get(4).equals("33")) sueldos.add(f.deudor());
        }
        Map<String, Integer> gravedad = Map.of("1", 1, "21", 2, "22", 3, "23", 3, "3", 4, "4", 5, "5", 6);
        Map<String, Integer> maxDias = Map.of("21", 90, "23", 90, "3", 180, "4", 365);
        for (Fila f : libro.filas(d)) {
            String cat = f.get(5), sit = f.get(9);
            boolean publico = f.num(6) == 3 || f.num(6) == 4, marcas = f.suma(21, 22, 23, 24) > 0;
            if ((f.get(2).equals("98") || f.get(2).equals("99")) && f.num(6) != 5) aviso(d, f, 6, "Con identificación 98 o 99, el sector es 5 (exterior).", "5");
            if (!publico && f.num(7) > 0) aviso(d, f, 7, "Gobierno solo se completa si el deudor es del sector público.", "0");
            if (!publico && f.num(8) > 0) aviso(d, f, 8, "Provincia solo se completa si el deudor es del sector público; si no, va 00.", "0");
            if (publico && f.num(7) == 0) aviso(d, f, 7, "Deudor del sector público: indicá si es nacional, provincial o municipal.");
            if (publico && f.num(7) == 1 && f.num(8) > 0) aviso(d, f, 8, "Para gobierno nacional, la provincia va en 00.", "0");
            if (publico && f.num(7) > 1 && f.num(8) == 0) aviso(d, f, 8, "Falta la provincia del organismo público.");
            if (f.num(10) == 1 && f.num(16) == 0) aviso(d, f, 16, "Cliente vinculado: falta la máxima asistencia.");
            if (!conDetalle.contains(f.deudor()) && f.num(16) == 0) aviso(d, f, 17, "Falta cargar la deuda de este deudor en Asistencia crediticia (4306).");
            else if (f.num(17) == 0 && f.num(16) == 0) aviso(d, f, 17, "El deudor no tiene ningún importe de deuda.");
            if (f.num(17) > 0 && f.num(17) < Libro.MINIMO) {
                String m = "Debe menos de $25.000: no va uno por uno, sino sumado en el 4302.";
                if (libro.sePuedeAgrupar(f)) aviso(d, f, 17, m, "Pasar al 4302", () -> libro.agrupar(f)); else aviso(d, f, 17, m);
            }
            if ((cat.equals("3") || sit.equals("11")) && f.num(18) > 0) aviso(d, f, 18, "Actividad va en 000 para cartera de consumo o situación 11.", "0");
            if ((cat.equals("1") || cat.equals("2")) && !sit.equals("11") && f.num(18) == 0) aviso(d, f, 18, "Falta la actividad (obligatoria en cartera comercial).");
            if (f.num(18) == 999 && f.get(2).equals("11") && f.get(3).startsWith("3")) aviso(d, f, 18, "La actividad 999 es solo para personas humanas.");
            if (sit.equals("22") && !cat.equals("1")) aviso(d, f, 9, "La situación 22 es solo para cartera comercial.");
            if (sit.equals("99") && f.num(17) > 0) aviso(d, f, 9, "La situación 99 no lleva deuda informada.");
            if (marcas && (cat.equals("1") || Set.of("1", "11", "99").contains(sit)))
                aviso(d, f, 21, "Los campos 21 a 24 van en 0 para cartera comercial o situaciones 01, 11 y 99.", "Corregir", () -> { for (int c = 21; c <= 24; c++) f.set(c, "0"); });
            if (!marcas && f.num(25) > 0) aviso(d, f, 25, "Los días de atraso solo van si alguno de los campos 21 a 24 es Sí.", "0");
            if (marcas && f.num(25) > maxDias.getOrDefault(sit, 9999)) aviso(d, f, 25, "Los días de atraso superan el máximo para la situación informada (" + maxDias.get(sit) + ").");
            if (f.num(24) == 1 && !sit.equals("5")) aviso(d, f, 24, "Irrecuperable por disposición técnica exige situación 05.");
            if (f.num(22) == 0 && f.num(27) > 0) aviso(d, f, 27, "Situación sin reclasificar va en 00 si no hubo recategorización obligatoria.", "0");
            if (f.num(22) == 1 && gravedad.getOrDefault(sit, 0) <= gravedad.getOrDefault(f.get(27), 99))
                aviso(d, f, 27, "Con recategorización, indicá la situación original, que tiene que ser mejor que la actual.");
            if (f.num(21) == 1 && !conFecha.contains(f.deudor())) aviso(d, f, 21, "Refinanciado: falta la fecha de refinanciación en el 4306.");
            boolean paga = sueldos.contains(f.deudor());
            if (!paga && f.num(28) > 0) aviso(d, f, 28, "Va en 00 salvo que tenga asistencia tipo 33 (pago de sueldos).", "0");
            if (paga && (f.num(26) == 0 || f.num(28) == 0)) aviso(d, f, f.num(26) == 0 ? 26 : 28, "Con asistencia tipo 33 hay que completar los campos 26 y 28.");
        }
        Set<String> cargados = new HashSet<>();
        for (Fila f : libro.filas(d)) cargados.add(f.deudor());
        for (String h : List.of("4306", "4307")) for (Fila f : libro.filas(h))
            if (!f.get(3).isEmpty() && !cargados.contains(f.deudor())) error(h, f, 3, "Este deudor no está cargado en la hoja Deudores (4305).");
    }

    private void asistencia() {
        String d = "4306";
        Map<String, String> situaciones = new HashMap<>();
        for (Fila f : libro.filas("4305")) situaciones.put(f.deudor(), f.get(9));
        Map<String, Set<Integer>> permitidos = Map.of("2", Set.of(5, 6), "11", Set.of(12), "31", Set.of(11, 12, 13, 14));
        for (Fila f : libro.filas(d)) {
            String tipo = f.get(4), sit = situaciones.getOrDefault(f.deudor(), "");
            if (f.suma(rango(5, 14)) == 0) aviso(d, f, 12, "Fila sin ningún importe de deuda.");
            for (int c = 5; c <= 13; c += 2) {
                if (f.num(c) > 0 && !Set.of("", "3", "4").contains(sit)) aviso(d, f, c, "La deuda vencida solo se informa si el deudor está en situación 03 o 04.");
                if (f.num(c) > f.num(c + 1)) aviso(d, f, c, "La deuda vencida supera a la deuda total.");
            }
            for (int c : new int[]{9, 10, 13, 14}) if (f.num(c) > 0 && Set.of("1", "21", "22", "23").contains(sit)) {
                aviso(d, f, c, "Con esa situación no van importes en los campos 9, 10, 13 y 14.");
                break;
            }
            if (permitidos.containsKey(tipo)) for (int c = 5; c <= 14; c++) if (f.num(c) > 0 && !permitidos.get(tipo).contains(c)) {
                aviso(d, f, c, "Ese importe no corresponde al tipo de asistencia elegido.");
                break;
            }
            if (f.num(15) > 0 && !tipo.equals("18")) aviso(d, f, 15, "Este campo solo va con asistencia tipo 18.", "0");
            if (f.num(17) > f.suma(Libro.TOTALES_4306)) aviso(d, f, 17, "La financiación MiPyME supera a la deuda total.");
            boolean humana = f.get(2).equals("11") && f.get(3).startsWith("2"), juridica = f.get(2).equals("11") && f.get(3).startsWith("3");
            if (tipo.equals("20") && juridica) aviso(d, f, 4, "La asistencia 20 es solo para personas humanas.");
            if ((tipo.equals("19") || tipo.equals("31")) && humana) aviso(d, f, 4, "Las asistencias 19 y 31 no van con personas humanas.");
        }
    }
}

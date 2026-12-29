package deudores;

import deudores.Campo.Clase;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** Todos los datos cargados, en pesos, y el cálculo de los totales. */
public final class Libro {
    /** Los deudores con menos de este saldo (en centavos: son $ 25.000) no van uno por uno: se agrupan en el 4302. */
    public static final long MINIMO = 25_000_00;
    static final int[] TOTALES_4306 = {6, 8, 10, 12, 14};
    static final int[] TOTALES_4307 = IntStream.rangeClosed(6, 16).toArray();

    private final Map<String, List<Fila>> filas = new LinkedHashMap<>();

    public Libro() { for (String d : Diseno.TODOS.keySet()) filas.put(d, new ArrayList<>()); }

    /** Sin deudores, con la fila única de Previsiones y la de Totales. */
    public static Libro vacio() {
        Libro l = new Libro();
        l.filas("4316").add(nuevaFila("4316"));
        l.recalcular();
        return l;
    }
    public List<Fila> filas(String diseno) { return filas.get(diseno); }
    public Libro copia() {
        Libro l = new Libro();
        filas.forEach((d, fs) -> fs.forEach(f -> l.filas(d).add(f.copia())));
        return l;
    }

    public static Fila nuevaFila(String diseno) {
        Diseno d = Diseno.TODOS.get(diseno);
        Fila f = new Fila(d);
        for (int c = 2; c <= d.campos().size(); c++) {
            Campo k = d.campo(c);
            if (k.esImporte() || k.clase() == Clase.ENTERO || k.clase() == Clase.FECHA || k.clase() == Clase.ACTIVIDAD || k.opciones().containsKey("0")) f.set(c, "0");
        }
        switch (diseno) {
            case "4305" -> { f.set(2, "11"); f.set(6, "1"); f.set(9, "1"); }
            case "4306", "4307" -> f.set(2, "11");
            case "4302" -> f.set(2, "2");
            default -> { }
        }
        return f;
    }

    /** Total por deudor: campos 6, 8, 10, 12 y 14 del 4306 más 6 a 16 del 4307. */
    public Map<String, Long> totalPorDeudor() {
        Map<String, Long> m = new HashMap<>();
        for (Fila f : filas("4306")) m.merge(f.deudor(), f.suma(TOTALES_4306), Long::sum);
        for (Fila f : filas("4307")) m.merge(f.deudor(), f.suma(TOTALES_4307), Long::sum);
        return m;
    }

    /** Completa los totales. Devuelve qué valores distintos había antes (para avisar al abrir un Excel). */
    public List<String> recalcular() {
        List<String> cambios = new ArrayList<>();
        Map<String, Long> totales = totalPorDeudor();
        long financiaciones = 0;
        long previsiones = 0;
        for (Fila f : filas("4305")) {
            long t = totales.getOrDefault(f.deudor(), 0L);
            // Con máxima asistencia informada y saldo cero, el total va vacío
            poner(cambios, "Total de " + f.get(4), f, 17, t == 0 && f.num(16) > 0 ? null : t);
            financiaciones += t;
            previsiones += f.suma(11, 13);
        }
        long menores = 0;
        for (Fila f : filas("4302")) menores += f.suma(5, 6, 7, 8, 9);
        if (filas("4301").isEmpty()) filas("4301").add(nuevaFila("4301"));
        Fila t = filas("4301").get(0);
        poner(cambios, "Total deudores menores a $25 mil", t, 3, menores);
        poner(cambios, "Total de financiaciones", t, 4, menores + financiaciones);
        for (Fila p : filas("4316")) poner(cambios, "Total de previsiones", p, 7, previsiones + p.suma(3, 4));
        return cambios;
    }
    private static void poner(List<String> cambios, String que, Fila f, int campo, Long nuevo) {
        if (f.num(campo) != (nuevo == null ? 0 : nuevo))
            cambios.add(que + ": decía " + Textos.conFormato(f.num(campo)) + ", da " + (nuevo == null ? "vacío" : Textos.conFormato(nuevo)));
        if (nuevo == null) f.set(campo, ""); else f.set(campo, nuevo.longValue());
    }

    public boolean sePuedeAgrupar(Fila deudor) {
        long total = deudor.num(17); // ya lo dejó calculado recalcular()
        return total > 0 && total < MINIMO && deudor.num(16) == 0 && !List.of("22", "99", "").contains(deudor.get(9)) && !deudor.get(5).isEmpty()
                && filas("4307").stream().filter(f -> f.deudor().equals(deudor.deudor())).allMatch(f -> f.suma(15, 16, 17) == 0);
    }

    /** Pasa un deudor menor a $25 mil al 4302 (sumado por categoría y situación) y lo saca de 4305, 4306 y 4307. */
    public void agrupar(Fila d) {
        if (!sePuedeAgrupar(d)) return;
        Fila g = null;
        for (Fila f : filas("4302")) if (f.get(2).equals("2") && f.get(3).equals(d.get(5)) && f.get(4).equals(d.get(9))) g = f;
        if (g == null) {
            g = nuevaFila("4302");
            g.set(3, d.get(5));
            g.set(4, d.get(9));
            filas("4302").add(g);
        }
        // Una fila con cantidad pero sin importes no representa a nadie: se arranca la cuenta de cero
        g.set(10, g.suma(5, 6, 7, 8, 9) == 0 ? 1 : g.num(10) + 1);
        for (Fila f : filas("4306")) if (f.deudor().equals(d.deudor()))
            for (int i = 0; i < 5; i++) g.set(5 + i, g.num(5 + i) + f.num(TOTALES_4306[i]));
        for (Fila f : filas("4307")) if (f.deudor().equals(d.deudor())) {
            g.set(5, g.num(5) + f.suma(6, 9, 12));
            g.set(6, g.num(6) + f.suma(7, 10, 13));
            g.set(8, g.num(8) + f.suma(8, 11, 14));
        }
        if (d.suma(11, 13, 14, 15) > 0) {
            if (filas("4316").isEmpty()) filas("4316").add(nuevaFila("4316"));
            Fila p = filas("4316").get(0);
            p.set(3, p.num(3) + d.suma(11, 13));
            p.set(5, p.num(5) + d.num(14));
            p.set(6, p.num(6) + d.num(15));
        }
        String quien = d.deudor();
        filas("4306").removeIf(f -> f.deudor().equals(quien));
        filas("4307").removeIf(f -> f.deudor().equals(quien));
        filas("4305").remove(d);
    }
}

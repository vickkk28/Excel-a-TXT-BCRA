package deudores;

/**
 * Una fila de una hoja. Los campos se numeran desde 1, igual que en la norma.
 * Los importes se guardan como texto en pesos ("60000" o "60000,50") y se operan en centavos, para no perder precisión.
 */
public final class Fila {
    private final Diseno diseno;
    private final String[] valores;

    public Fila(Diseno d) {
        diseno = d;
        valores = new String[d.campos().size()];
        java.util.Arrays.fill(valores, "");
        valores[0] = d.codigo();
    }
    private Fila(Diseno d, String[] v) { diseno = d; valores = v; }

    public Fila copia() { return new Fila(diseno, valores.clone()); }
    public String get(int campo) { return valores[campo - 1]; }
    public void set(int campo, String v) { valores[campo - 1] = v; }
    /** Para los importes, v va en centavos. */
    public void set(int campo, long v) { set(campo, diseno.campo(campo).esImporte() ? Textos.dePesos(v) : String.valueOf(v)); }

    /** Valor numérico (los importes, en centavos). Vacío o inválido cuenta como 0. */
    public long num(int campo) {
        String s = get(campo);
        if (diseno.campo(campo).esImporte()) return Textos.aCentavos(s);
        return s.length() < 16 && Textos.esEntero(s) ? Long.parseLong(s) : 0;
    }
    public long suma(int... campos) {
        long t = 0;
        for (int c : campos) t += num(c);
        return t;
    }
    /** Identifica al deudor en 4305, 4306 y 4307. */
    public String deudor() { return get(2) + "|" + get(3); }
}

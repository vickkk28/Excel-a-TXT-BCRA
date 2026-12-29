package deudores;

/** Cómo se escriben los TXT. Se elige en la pantalla. */
public enum Formato {
    /**
     * Sin separadores: cada campo ocupa siempre el largo de la hoja "diseños". Importes en pesos con punto y coma,
     * completados con ceros (00060.000,50); textos completados con espacios.
     */
    ANCHO_FIJO("Ancho fijo"),
    /** Sección 3 de "Presentación de informaciones al BCRA": campos separados por ";", sin completar, e importes en miles de pesos. */
    NORMA_BCRA("Norma BCRA");

    private final String texto;
    Formato(String t) { texto = t; }
    @Override public String toString() { return texto; }
}

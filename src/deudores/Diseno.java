package deudores;

import deudores.Campo.Clase;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Los seis diseños de registro (4301, 4302, 4316, 4305, 4306 y 4307). Si el BCRA cambia un campo, se toca acá. */
public record Diseno(String codigo, String titulo, boolean unaFila, List<Campo> campos) {

    private static final Map<String, String> SITUACION = opciones(
            "1", "Normal", "21", "Riesgo bajo / observación", "22", "En negociación (solo comercial)", "23", "Tratamiento especial",
            "3", "Riesgo medio / con problemas", "4", "Riesgo alto", "5", "Irrecuperable", "11", "Cubierto con garantías A", "99", "No clasificado");
    private static final Map<String, String> SITUACION_O_CERO = conCero(SITUACION);
    private static final Map<String, String> NO_SI = opciones("0", "No", "1", "Sí");
    private static final Map<String, String> CATEGORIA = opciones("1", "Comercial", "2", "Comercial asimilable a consumo", "3", "Consumo");
    private static final Map<String, String> TIPO_ID = opciones("11", "CUIT / CUIL / CDI", "98", "Empresa del exterior",
            "99", "Persona del exterior", "77", "Fondo Fid. Desarrollo Provincial");
    private static final Map<String, String> ASISTENCIA = opciones("1", "Adelantos", "2", "Descuento de títulos de crédito",
            "4", "Documentos a sola firma, descontados y comprados", "5", "Hipotecarios sobre la vivienda", "6", "Otras garantías hipotecarias",
            "7", "Prendarios sobre automotores", "8", "Otras garantías prendarias", "9", "Personales", "10", "Tarjetas de crédito",
            "11", "Interfinancieros no previsionables", "12", "A entidades financieras públicas", "13", "Otros préstamos",
            "14", "Otros créditos por intermediación financiera", "15", "Arrendamientos financieros", "16", "Créditos diversos",
            "17", "Préstamos de monto reducido", "18", "Préstamos adicionales", "19", "A instituciones de microcrédito", "20", "A microemprendedores",
            "21", "Prefinanciación y financiación de exportaciones", "22", "Hipotecarios vivienda UVA", "23", "Otras garantías hipotecarias UVA",
            "24", "Prendarios automotores UVA", "25", "Otras garantías prendarias UVA", "26", "Otros préstamos UVA", "27", "Documentos a sola firma UVA",
            "28", "Hipotecarios vivienda UVI", "29", "Personales UVA", "30", "Otras garantías hipotecarias UVI",
            "31", "Obligaciones negociables y títulos de fideicomisos", "32", "Arrendamientos financieros UVA", "33", "MiPyMEs para pago de sueldos");

    public static final Map<String, Diseno> TODOS = new LinkedHashMap<>();
    static {
        // El orden es el de las pestañas de la pantalla
        nuevo("4305", "Deudores", false,
                tipoId(), id(), new Campo("Denominación", false, 55, Clase.NOMBRE, Map.of()), codigo("Categoría", 1, CATEGORIA),
                codigo("Residencia / Sector", 1, opciones("1", "Privado no financiero", "2", "Privado financiero", "3", "Público no financiero",
                        "4", "Público financiero", "5", "Residente en el exterior")),
                codigo("Gobierno", 1, opciones("0", "No aplicable", "1", "Nacional", "2", "Provincial", "3", "Municipal")),
                codigo("Provincia", 2, provincias()), codigo("Situación", 2, SITUACION), codigo("Vinculado a la entidad", 1, NO_SI),
                importe("Previsiones por asistencia crediticia", 12), sinUso(true), importe("Provisiones por resp. eventuales y garantías", 12),
                importe("Incremento cat. 4 ó 5 · criterio general", 12), importe("Incremento cat. 4 ó 5 · opción", 12),
                importe("Máxima asistencia", 14), total("Total de financiaciones del deudor", 14),
                new Campo("Actividad principal", true, 3, Clase.ACTIVIDAD, Textos.ACTIVIDADES),
                codigo("Información transitoria", 1, opciones("0", "No aplicable", "3", "Refinanciada con quita", "4", "Cartera adquirida",
                        "5", "Créditos adicionales", "9", "Zona afectada Bahía Blanca 07/03/25")),
                codigo("Art. 26 inc. 4 Ley 25.326", 1, NO_SI), codigo("Refinanciaciones", 1, NO_SI), codigo("Recategorización obligatoria", 1, NO_SI),
                codigo("Situación jurídica", 1, NO_SI), codigo("Irrecuperable por disp. técnica", 1, NO_SI), entero("Días de atraso", 4),
                codigo("MiPyME", 2, mipymes()), codigo("Situación sin reclasificar", 2, SITUACION_O_CERO),
                codigo("Situación MiPyME (pago de sueldos)", 2, SITUACION_O_CERO));
        nuevo("4306", "Asistencia crediticia", false,
                tipoId(), id(), codigo("Tipo de asistencia", 2, ASISTENCIA),
                importe("Garantías A · Vencida", 12), importe("Garantías A · Total", 12),
                importe("Garantías B, no previsionable 100% · Vencida", 12), importe("Garantías B, no previsionable 100% · Total", 12),
                importe("Garantías B, intereses prev. 100% · Vencida", 12), importe("Garantías B, intereses prev. 100% · Total", 12),
                importe("Sin garantías, no previsionable 100% · Vencida", 12), importe("Sin garantías, no previsionable 100% · Total", 12),
                importe("Sin garantías, intereses prev. 100% · Vencida", 12), importe("Sin garantías, intereses prev. 100% · Total", 12),
                importe("Previsiones créditos adicionales", 12), new Campo("Fecha última refinanciación", true, 8, Clase.FECHA, Map.of()),
                importe("Financiación para MiPyMEs", 12));
        nuevo("4307", "Fuera de balance", false,
                tipoId(), id(), sinUso(true), sinUso(true),
                importe("Adelantos acordados · Contragarantía A", 12), importe("Adelantos acordados · Contragarantía B", 12),
                importe("Adelantos acordados · Sin contragarantía", 12), importe("Resp. eventuales · Contragarantía A", 12),
                importe("Resp. eventuales · Contragarantía B", 12), importe("Resp. eventuales · Sin contragarantía", 12),
                importe("Garantías otorgadas · Contragarantía A", 12), importe("Garantías otorgadas · Contragarantía B", 12),
                importe("Garantías otorgadas · Sin contragarantía", 12), importe("Irrecuperables fuera de balance", 12),
                importe("Otorgadas desde el exterior", 12), importe("Diferencia por adquisición de cartera", 12));
        nuevo("4302", "Menores a $25 mil", false,
                codigo("Concepto", 1, opciones("2", "Saldos menores a $25 mil", "4", "Irrecuperables fuera de balance")),
                codigo("Categoría", 1, CATEGORIA), codigo("Situación", 2, SITUACION),
                importe("Garantías A · Capital e intereses", 12), importe("Garantías B · No previsionable 100%", 12),
                importe("Garantías B · Intereses prev. 100%", 12), importe("Sin garantías · No previsionable 100%", 12),
                importe("Sin garantías · Intereses prev. 100%", 12), entero("Cantidad de deudores", 6));
        nuevo("4316", "Previsiones", true,
                sinUso(true), importe("Previsiones deudores menores a $25 mil", 12), importe("Previsiones no imputadas a ningún deudor", 12),
                importe("Incremento cat. 4 ó 5 · criterio general", 12), importe("Incremento cat. 4 ó 5 · opción", 12),
                total("Total de previsiones constituidas", 12), sinUso(true));
        nuevo("4301", "Totales", true,
                importe("Intereses documentados no devengados", 12), total("Total deudores menores a $25 mil", 12),
                total("Total de financiaciones", 14), sinUso(false));
    }

    public Campo campo(int numero) { return campos.get(numero - 1); }

    private static void nuevo(String codigo, String titulo, boolean unaFila, Campo... resto) {
        List<Campo> campos = new ArrayList<>();
        campos.add(new Campo("Código de diseño", true, 4, Clase.CONSTANTE, Map.of()));
        campos.addAll(List.of(resto));
        TODOS.put(codigo, new Diseno(codigo, titulo, unaFila, List.copyOf(campos)));
    }
    private static Campo tipoId() { return codigo("Tipo de identificación", 2, TIPO_ID); }
    private static Campo id() { return new Campo("Número de identificación", false, 11, Clase.IDENTIFICACION, Map.of()); }
    private static Campo codigo(String n, int largo, Map<String, String> o) { return new Campo(n, true, largo, Clase.CODIGO, o); }
    private static Campo importe(String n, int largo) { return new Campo(n, true, largo, Clase.IMPORTE, Map.of()); }
    private static Campo total(String n, int largo) { return new Campo(n, true, largo, Clase.TOTAL, Map.of()); }
    private static Campo entero(String n, int largo) { return new Campo(n, true, largo, Clase.ENTERO, Map.of()); }
    private static Campo sinUso(boolean numerico) { return new Campo("Sin uso", numerico, 12, Clase.SIN_USO, Map.of()); }

    private static Map<String, String> opciones(String... pares) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) m.put(pares[i], pares[i + 1]);
        return m;
    }
    private static Map<String, String> conCero(Map<String, String> base) {
        Map<String, String> m = opciones("0", "No corresponde");
        m.putAll(base);
        return m;
    }
    private static Map<String, String> provincias() {
        Map<String, String> m = opciones("0", "No corresponde");
        String[] p = {"CABA", "Buenos Aires", "Catamarca", "Córdoba", "Corrientes", "Chaco", "Chubut", "Entre Ríos", "Formosa", "Jujuy", "La Pampa",
                "La Rioja", "Mendoza", "Misiones", "Neuquén", "Río Negro", "Salta", "San Juan", "San Luis", "Santa Cruz", "Santa Fe",
                "Santiago del Estero", "Tierra del Fuego", "Tucumán"};
        for (int i = 0; i < p.length; i++) m.put(String.valueOf(i + 1), p[i]);
        return m;
    }
    private static Map<String, String> mipymes() {
        Map<String, String> m = opciones("0", "No es MiPyME");
        String[] tamanos = {"Micro", "Pequeña", "Mediana T1", "Mediana T2"};
        String[] sectores = {"Agropecuario", "Industria y minería", "Comercio", "Servicios", "Construcción"};
        for (int t = 0; t < 4; t++) for (int s = 0; s < 5; s++) m.put(String.valueOf((t + 4) * 10 + s + 1), tamanos[t] + " · " + sectores[s]);
        return m;
    }
}

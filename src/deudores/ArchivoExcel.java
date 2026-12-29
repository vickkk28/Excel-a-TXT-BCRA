package deudores;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Lee y guarda el Excel sin librerías externas. Un .xlsx es un ZIP con archivos XML: al guardar solo se
 * reemplazan las filas de datos, así quedan intactos los comentarios, las validaciones y la hoja "diseños".
 */
public final class ArchivoExcel {
    private final Map<String, byte[]> partes;
    private final Map<String, String> hojas = new HashMap<>();

    private ArchivoExcel(byte[] xlsx) throws IOException {
        partes = descomprimir(xlsx);
        if (!partes.containsKey("xl/workbook.xml")) throw new IOException("El archivo no es un Excel .xlsx. Si es .xls, abrilo en Excel y guardalo como .xlsx.");
        Map<String, String> rutas = new HashMap<>();
        for (Element r : elementos(xml("xl/_rels/workbook.xml.rels"), "Relationship")) rutas.put(r.getAttribute("Id"), r.getAttribute("Target"));
        for (Element h : elementos(xml("xl/workbook.xml"), "sheet")) {
            String t = rutas.get(h.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id"));
            if (t != null) hojas.put(h.getAttribute("name").strip(), t.startsWith("/") ? t.substring(1) : "xl/" + t);
        }
        List<String> faltan = new ArrayList<>(Diseno.TODOS.keySet());
        faltan.removeAll(hojas.keySet());
        if (!faltan.isEmpty()) throw new IOException("Al Excel le faltan estas hojas: " + String.join(", ", faltan) + ".");
    }
    public static ArchivoExcel abrir(Path p) throws IOException { return new ArchivoExcel(Files.readAllBytes(p)); }
    /** La planilla vacía que viene con el programa. */
    public static ArchivoExcel plantilla() {
        try { return new ArchivoExcel(Textos.recurso("plantilla.xlsx")); } catch (IOException e) { throw new IllegalStateException(e); }
    }

    public Libro leer() throws IOException {
        List<String> textos = new ArrayList<>();
        if (partes.containsKey("xl/sharedStrings.xml")) for (Element si : elementos(xml("xl/sharedStrings.xml"), "si")) textos.add(texto(si));
        Libro libro = new Libro();
        for (Diseno d : Diseno.TODOS.values()) for (Element r : elementos(xml(hojas.get(d.codigo())), "row")) {
            if (r.getAttribute("r").equals("1")) continue; // encabezado
            Fila f = new Fila(d);
            boolean conDatos = false;
            for (Element c : elementos(r, "c")) {
                int campo = columna(c.getAttribute("r"));
                if (campo < 2 || campo > d.campos().size() || d.campo(campo).clase() == Campo.Clase.SIN_USO) continue;
                String v = Textos.limpiar(d.campo(campo), valor(c, textos));
                f.set(campo, v);
                conDatos |= !v.isEmpty();
            }
            if (conDatos) libro.filas(d.codigo()).add(f);
        }
        return libro;
    }
    private static String valor(Element c, List<String> textos) {
        String t = c.getAttribute("t");
        if (t.equals("inlineStr")) return texto(c);
        List<Element> v = elementos(c, "v");
        if (v.isEmpty()) return "";
        String s = v.get(0).getTextContent();
        if (t.equals("s")) return textos.get(Integer.parseInt(s.strip()));
        if (!t.isEmpty() && !t.equals("n")) return s;
        BigDecimal n = new BigDecimal(s.strip()).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros(); // saca el ruido de Excel: 73300.340000000004
        return n.toPlainString().replace('.', ',');
    }

    public void guardar(Libro libro, Path destino) throws IOException {
        Map<String, byte[]> nuevas = new LinkedHashMap<>(partes);
        for (Diseno d : Diseno.TODOS.values()) nuevas.put(hojas.get(d.codigo()), hoja(d, libro).getBytes(StandardCharsets.UTF_8));
        if (nuevas.remove("xl/calcChain.xml") != null) for (String p : List.of("[Content_Types].xml", "xl/_rels/workbook.xml.rels"))
            nuevas.put(p, new String(nuevas.get(p), StandardCharsets.UTF_8).replaceAll("<(Override|Relationship)\\b[^>]*calcChain[^>]*/>", "").getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bytes)) {
            for (var e : nuevas.entrySet()) { z.putNextEntry(new ZipEntry(e.getKey())); z.write(e.getValue()); z.closeEntry(); }
        }
        // Primero a un temporal: si algo falla, el Excel anterior no se rompe
        Path tmp = Files.createTempFile(destino.toAbsolutePath().getParent(), "deudores", ".tmp");
        try {
            Files.write(tmp, bytes.toByteArray());
            Files.move(tmp, destino, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }
    private String hoja(Diseno d, Libro libro) throws IOException {
        String x = new String(partes.get(hojas.get(d.codigo())), StandardCharsets.UTF_8);
        Map<Integer, String> estilos = new HashMap<>();
        Matcher m = Pattern.compile("<c r=\"([A-Z]+)2\"[^>]*?\\bs=\"(\\d+)\"").matcher(x);
        while (m.find()) estilos.put(columna(m.group(1)), m.group(2));
        Matcher e = Pattern.compile("<row [^>]*\\br=\"1\"[^>]*>.*?</row>", Pattern.DOTALL).matcher(x);
        StringBuilder sb = new StringBuilder("<sheetData>").append(e.find() ? e.group() : "");
        int n = 1;
        for (Fila f : libro.filas(d.codigo())) {
            n++;
            sb.append("<row r=\"").append(n).append("\">");
            for (int c = 1; c <= d.campos().size(); c++) {
                String v = f.get(c);
                if (v.isEmpty()) continue;
                sb.append("<c r=\"").append(letra(c)).append(n).append('"');
                if (estilos.containsKey(c)) sb.append(" s=\"").append(estilos.get(c)).append('"');
                if (c > 1 && d.campo(c).clase() != Campo.Clase.NOMBRE && Textos.esEntero(v) && v.length() < 16) sb.append("><v>").append(v).append("</v></c>");
                else if (d.campo(c).esImporte() && Textos.esImporte(v)) sb.append("><v>").append(v.replace(',', '.')).append("</v></c>");
                else sb.append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(escapar(v)).append("</t></is></c>");
            }
            sb.append("</row>");
        }
        sb.append("</sheetData>");
        int a = x.indexOf("<sheetData"), z = x.indexOf("</sheetData>");
        if (a < 0) throw new IOException("La hoja " + d.codigo() + " tiene un formato que no se reconoce.");
        int fin = z < 0 ? x.indexOf('>', a) + 1 : z + "</sheetData>".length();
        return x.substring(0, a).replaceFirst("<dimension ref=\"[^\"]*\"", "<dimension ref=\"A1:" + letra(d.campos().size()) + n + "\"") + sb + conCentavos(d, x.substring(fin));
    }
    /** El Excel original solo deja escribir enteros en los importes: se cambia esa validación para que acepte centavos. */
    private static String conCentavos(Diseno d, String x) {
        return Pattern.compile("<dataValidation [^>]*\\bsqref=\"([A-Z]+)[^>]*>").matcher(x).replaceAll(m -> {
            int c = columna(m.group(1));
            boolean importe = c <= d.campos().size() && d.campo(c).esImporte();
            return Matcher.quoteReplacement(importe ? m.group().replace("type=\"whole\"", "type=\"decimal\"") : m.group());
        });
    }

    // ---------- utilidades ZIP / XML ----------
    private static Map<String, byte[]> descomprimir(byte[] datos) throws IOException {
        Map<String, byte[]> m = new LinkedHashMap<>();
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(datos))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) if (!e.isDirectory()) m.put(e.getName(), z.readAllBytes());
        }
        return m;
    }
    private Document xml(String parte) throws IOException {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); // evita ataques XXE
            return f.newDocumentBuilder().parse(new ByteArrayInputStream(partes.get(parte)));
        } catch (IOException e) { throw e; } catch (Exception e) { throw new IOException("El Excel está dañado (" + parte + ").", e); }
    }
    private static List<Element> elementos(Node n, String nombre) {
        NodeList l = n instanceof Document doc ? doc.getElementsByTagNameNS("*", nombre) : ((Element) n).getElementsByTagNameNS("*", nombre);
        List<Element> r = new ArrayList<>(l.getLength());
        for (int i = 0; i < l.getLength(); i++) r.add((Element) l.item(i));
        return r;
    }
    private static String texto(Element n) {
        StringBuilder sb = new StringBuilder();
        for (Element t : elementos(n, "t")) if (!"rPh".equals(t.getParentNode().getLocalName())) sb.append(t.getTextContent());
        return sb.toString();
    }
    private static int columna(String ref) {
        int n = 0;
        for (char c : ref.toCharArray()) { if (c < 'A' || c > 'Z') break; n = n * 26 + c - 'A' + 1; }
        return n;
    }
    private static String letra(int c) { return (c > 26 ? String.valueOf((char) ('A' + (c - 1) / 26 - 1)) : "") + (char) ('A' + (c - 1) % 26); }
    private static String escapar(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replaceAll("[\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f]", ""); }
}

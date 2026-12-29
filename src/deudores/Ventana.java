package deudores;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Pantalla principal: pestañas con las hojas, revisión de datos y ayuda. */
final class Ventana extends JFrame {
    private static final String TITULO = "Generador TXT · Deudores BCRA";
    private static final int ANCHO_TEXTO = 225;
    private final Preferences prefs = Preferences.userNodeForPackage(Ventana.class);
    private final Map<String, Hoja> hojas = new LinkedHashMap<>();
    private final JTabbedPane pestanas = new JTabbedPane();
    private final JPanel revision = new JPanel();
    private final JTextArea ayuda = new JTextArea();
    private final JLabel ayudaTitulo = new JLabel();
    private final JButton deshacer, agregar;
    private final JComboBox<Formato> formato = new JComboBox<>(Formato.values());
    private final Deque<Libro> historial = new ArrayDeque<>();
    private final Map<Fila, Map<Integer, Boolean>> estados = new HashMap<>();

    private Libro libro;
    private ArchivoExcel excel;
    private Path archivo;
    private boolean sinGuardar;
    private List<Problema> problemas = List.of();

    Ventana() {
        super(TITULO);
        List<java.awt.Image> iconos = new ArrayList<>(); // Windows elige el tamaño según dónde lo muestre
        for (int n : new int[]{16, 32, 64, 256}) iconos.add(new javax.swing.ImageIcon(Textos.recurso("icono-" + n + ".png")).getImage());
        setIconImages(iconos);
        JPanel barra = new JPanel(new BorderLayout());
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 9)), der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 9));
        izq.add(boton("Nuevo", this::nuevo));
        izq.add(boton("Abrir Excel", this::abrir));
        izq.add(boton("Guardar Excel", this::guardar));
        izq.add(Box.createHorizontalStrut(14));
        izq.add(agregar = boton("+ Agregar deudor", this::agregar));
        izq.add(boton("Borrar filas", this::borrar));
        izq.add(deshacer = boton("Deshacer", this::deshacer));
        JButton generar = boton("Generar TXT", this::generar);
        generar.setFont(generar.getFont().deriveFont(Font.BOLD, 16f));
        generar.setBackground(new Color(0x0F5C6E));
        generar.setForeground(Color.WHITE);
        try { formato.setSelectedItem(Formato.valueOf(prefs.get("formato", Formato.ANCHO_FIJO.name()))); } catch (IllegalArgumentException e) { formato.setSelectedItem(Formato.ANCHO_FIJO); }
        formato.addActionListener(e -> { prefs.put("formato", formato().name()); if (terminar()) actualizar(); });
        der.add(new JLabel("Formato:"));
        formato.setToolTipText("<html><b>Ancho fijo:</b> sin separadores, importes como 00060.000,50<br><b>Norma BCRA:</b> separado por ; e importes en miles</html>");
        der.add(formato);
        der.add(generar);
        barra.add(izq, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);

        for (Diseno d : Diseno.TODOS.values()) {
            Hoja h = new Hoja(d, this);
            hojas.put(d.codigo(), h);
            pestanas.addTab(d.titulo(), h.panel);
        }
        pestanas.addChangeListener(e -> { Hoja h = actual(); agregar.setText(h.diseno.codigo().equals("4305") ? "+ Agregar deudor" : "+ Agregar fila"); agregar.setEnabled(!h.diseno.unaFila() || libro == null || libro.filas(h.diseno.codigo()).isEmpty()); mostrarAyuda(h.diseno, 2, null); });

        revision.setLayout(new BoxLayout(revision, BoxLayout.Y_AXIS));
        revision.setBorder(new EmptyBorder(10, 10, 10, 10));
        revision.setBackground(Color.WHITE);
        ayuda.setEditable(false);
        ayuda.setLineWrap(true);
        ayuda.setWrapStyleWord(true);
        ayuda.setBorder(new EmptyBorder(4, 10, 10, 10));
        ayuda.setFont(ayuda.getFont().deriveFont(13f));
        ayudaTitulo.setBorder(new EmptyBorder(8, 10, 4, 10));
        JPanel panelAyuda = new JPanel(new BorderLayout());
        panelAyuda.add(ayudaTitulo, BorderLayout.NORTH);
        panelAyuda.add(new JScrollPane(ayuda));
        JScrollPane sr = new JScrollPane(revision, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sr.getVerticalScrollBar().setUnitIncrement(16);
        JSplitPane lado = new JSplitPane(JSplitPane.VERTICAL_SPLIT, sr, panelAyuda);
        lado.setResizeWeight(0.6);
        lado.setDividerLocation(400);
        lado.setPreferredSize(new Dimension(345, 0));
        add(barra, BorderLayout.NORTH);
        add(pestanas, BorderLayout.CENTER);
        add(lado, BorderLayout.EAST);

        setSize(1360, 800);
        setMinimumSize(new Dimension(1180, 560));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent e) { if (seguirSinGuardar()) { dispose(); System.exit(0); } } });
        cargar(Libro.vacio(), ArchivoExcel.plantilla(), null);
        mostrarAyuda(Diseno.TODOS.get("4305"), 2, null);
    }

    private static JButton boton(String t, Runnable r) { JButton b = new JButton(t); b.addActionListener(e -> r.run()); return b; }
    Libro libro() { return libro; }
    Formato formato() { return (Formato) formato.getSelectedItem(); }
    Hoja hoja(String d) { return hojas.get(d); }
    List<Problema> problemas() { return problemas; }
    private Hoja actual() { return new ArrayList<>(hojas.values()).get(pestanas.getSelectedIndex()); }
    /** true = error, false = aviso, null = nada para marcar. */
    Boolean estado(Fila f, int campo) { Map<Integer, Boolean> m = estados.get(f); return m == null ? null : m.get(campo); }

    // ---------- cambios ----------
    /** Todo cambio pasa por acá: guarda para deshacer, recalcula totales y vuelve a revisar. */
    void cambiar(Runnable cambio) {
        historial.push(libro.copia());
        if (historial.size() > 50) historial.removeLast();
        cambio.run();
        sinGuardar = true;
        actualizar();
    }
    private void deshacer() {
        if (historial.isEmpty()) return;
        actual().tabla.removeEditor();
        libro = historial.pop();
        sinGuardar = true;
        actualizar();
    }
    private void actualizar() {
        libro.recalcular();
        problemas = Validador.revisar(libro, formato());
        estados.clear();
        for (Problema p : problemas) if (p.fila() != null) estados.computeIfAbsent(p.fila(), k -> new HashMap<>()).merge(p.campo(), p.error(), Boolean::logicalOr);
        hojas.values().forEach(Hoja::refrescar);
        int i = 0;
        for (Hoja h : hojas.values()) {
            long n = libro.filas("4305").isEmpty() ? 0 : problemas.stream().filter(p -> p.diseno().equals(h.diseno.codigo())).count();
            pestanas.setTitleAt(i++, h.diseno.titulo() + (n > 0 ? "  (" + n + ")" : ""));
        }
        deshacer.setEnabled(!historial.isEmpty());
        setTitle((archivo == null ? "Planilla nueva" : archivo.getFileName()) + (sinGuardar ? " *" : "") + " - " + TITULO);
        dibujarRevision();
    }
    private void cargar(Libro l, ArchivoExcel e, Path p) {
        libro = l; excel = e; archivo = p; sinGuardar = false;
        historial.clear();
        pestanas.setSelectedIndex(0);
        actualizar();
    }
    private void agregar() {
        if (!terminar()) return;
        Hoja h = actual();
        String d = h.diseno.codigo();
        Fila f = Libro.nuevaFila(d);
        int campo = d.equals("4305") ? 3 : 2;
        if (d.equals("4306") || d.equals("4307")) {
            if (libro.filas("4305").isEmpty()) { mensaje("Primero cargá el deudor en la pestaña Deudores."); return; }
            JComboBox<String> quien = new JComboBox<>();
            libro.filas("4305").forEach(x -> quien.addItem(x.get(4) + "  (" + x.get(3) + ")"));
            int ultimo = 0; // propone el primer deudor que todavía no está en la hoja
            for (int i = libro.filas("4305").size() - 1; i >= 0; i--) { String k = libro.filas("4305").get(i).deudor(); if (libro.filas(d).stream().noneMatch(x -> x.deudor().equals(k))) ultimo = i; }
            quien.setSelectedIndex(ultimo);
            if (JOptionPane.showConfirmDialog(this, new Object[]{"¿De qué deudor es?", quien}, "Agregar fila", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            Fila x = libro.filas("4305").get(quien.getSelectedIndex());
            f.set(2, x.get(2));
            f.set(3, x.get(3));
            campo = d.equals("4306") ? 4 : 6;
        }
        cambiar(() -> libro.filas(d).add(f));
        h.irA(f, campo);
    }
    private void borrar() {
        Hoja h = actual();
        h.tabla.removeEditor();
        int[] sel = h.tabla.getSelectedRows();
        if (sel.length == 0) { mensaje("Seleccioná primero las filas que querés borrar."); return; }
        cambiar(() -> { for (int i = sel.length - 1; i >= 0; i--) libro.filas(h.diseno.codigo()).remove(sel[i]); });
    }
    private boolean terminar() { return actual().terminarEdicion(); }

    // ---------- archivos ----------
    private boolean seguirSinGuardar() {
        terminar();
        if (!sinGuardar) return true;
        int r = JOptionPane.showConfirmDialog(this, "Hay cambios sin guardar en el Excel. ¿Guardarlos?", TITULO, JOptionPane.YES_NO_CANCEL_OPTION);
        if (r == JOptionPane.YES_OPTION) { guardar(); return !sinGuardar; }
        return r == JOptionPane.NO_OPTION;
    }
    private void nuevo() { if (seguirSinGuardar()) cargar(Libro.vacio(), ArchivoExcel.plantilla(), null); }
    private JFileChooser selector() {
        JFileChooser s = new JFileChooser(prefs.get("carpeta", System.getProperty("user.home")));
        s.setFileFilter(new FileNameExtensionFilter("Excel (.xlsx)", "xlsx", "xlsm"));
        return s;
    }
    private void abrir() {
        if (!seguirSinGuardar()) return;
        JFileChooser s = selector();
        if (s.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) abrir(s.getSelectedFile().toPath());
    }
    void abrir(Path p) {
        try {
            ArchivoExcel e = ArchivoExcel.abrir(p);
            Libro l = e.leer();
            List<String> cambios = l.recalcular();
            prefs.put("carpeta", p.toAbsolutePath().getParent().toString());
            cargar(l, e, p);
            if (!cambios.isEmpty()) {
                sinGuardar = true;
                actualizar();
                mensaje("Los totales los calcula el programa. Estos no coincidían con el detalle y se actualizaron:\n\n• "
                        + String.join("\n• ", cambios.subList(0, Math.min(10, cambios.size()))) + (cambios.size() > 10 ? "\n… y " + (cambios.size() - 10) + " más" : ""));
            }
        } catch (IOException | RuntimeException e) { falla("No se pudo abrir el Excel.", e); }
    }
    private void guardar() {
        if (!terminar()) return;
        JFileChooser s = selector();
        s.setSelectedFile(archivo != null ? archivo.toFile() : new File(s.getCurrentDirectory(), "Deudores.xlsx"));
        if (s.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path p = s.getSelectedFile().toPath();
        if (!p.getFileName().toString().toLowerCase().matches(".*\\.xls[xm]")) p = p.resolveSibling(p.getFileName() + ".xlsx");
        if (Files.exists(p) && !pregunta("\"" + p.getFileName() + "\" ya existe. ¿Reemplazarlo?")) return;
        try {
            excel.guardar(libro, p);
            archivo = p;
            sinGuardar = false;
            prefs.put("carpeta", p.toAbsolutePath().getParent().toString());
            actualizar();
        } catch (IOException e) { falla("No se pudo guardar. Si el archivo está abierto en Excel, cerralo y probá de nuevo.", e); }
    }

    private void generar() {
        if (!terminar()) return;
        List<Problema> errores = problemas.stream().filter(Problema::error).toList();
        if (!errores.isEmpty()) {
            mensaje(errores.size() == 1 ? "Hay un error para corregir:\n" + errores.get(0).mensaje() : "Hay " + errores.size() + " errores para corregir. Están en rojo en la planilla.\nEl primero: " + errores.get(0).mensaje());
            irA(errores.get(0));
            return;
        }
        vistaPrevia(GeneradorTxt.generar(libro, formato())).setVisible(true);
    }
    JDialog vistaPrevia(Map<String, String> textos) {
        JDialog d = new JDialog(this, "Generar TXT", true);
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(14, 16, 6, 16));
        JLabel estado = new JLabel(problemas.isEmpty() ? "Sin errores ni avisos." : "El formato está bien, pero " + (problemas.size() == 1 ? "queda " : "quedan ") + problemas.size() + (problemas.size() == 1 ? " aviso" : " avisos") + " sin resolver. Conviene revisar antes de presentar.");
        estado.setForeground(problemas.isEmpty() ? new Color(0x1E6B41) : new Color(0x7D5700));
        estado.setFont(estado.getFont().deriveFont(Font.BOLD));
        p.add(izquierda(estado));
        textos.forEach((n, t) -> {
            p.add(Box.createVerticalStrut(12));
            p.add(izquierda(new JLabel(n + "  ·  " + t.lines().count() + " registros")));
            JTextArea a = new JTextArea(t, 7, 90);
            a.setEditable(false);
            a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            a.setCaretPosition(0);
            p.add(izquierda(new JScrollPane(a)));
        });
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        pie.add(boton("Cancelar", d::dispose));
        pie.add(boton("Guardar todo en un solo TXT", () -> guardarTxt(d, Map.of("COMPLETO.TXT", String.join("", textos.values())))));
        JButton ok = boton("Guardar los TXT", () -> guardarTxt(d, textos));
        ok.setFont(ok.getFont().deriveFont(Font.BOLD));
        pie.add(ok);
        d.getRootPane().setDefaultButton(ok);
        d.add(p);
        d.add(pie, BorderLayout.SOUTH);
        d.pack();
        d.setLocationRelativeTo(this);
        return d;
    }
    private void guardarTxt(JDialog d, Map<String, String> textos) {
        JFileChooser s = new JFileChooser(prefs.get("carpetaTxt", prefs.get("carpeta", System.getProperty("user.home"))));
        s.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        s.setDialogTitle("¿En qué carpeta los guardo?");
        if (s.showDialog(d, "Guardar acá") != JFileChooser.APPROVE_OPTION) return;
        Path carpeta = s.getSelectedFile().toPath();
        List<String> existen = textos.keySet().stream().filter(n -> Files.exists(carpeta.resolve(n))).sorted().toList();
        if (!existen.isEmpty() && !pregunta("En esa carpeta ya hay: " + String.join(", ", existen) + ". ¿Reemplazar?")) return;
        try {
            for (var e : textos.entrySet()) GeneradorTxt.guardar(carpeta.resolve(e.getKey()), e.getValue());
            prefs.put("carpetaTxt", carpeta.toString());
            d.dispose();
            Object[] op = {"Abrir carpeta", "Cerrar"};
            if (JOptionPane.showOptionDialog(this, "Listo. Guardado en:\n" + carpeta, TITULO, JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, op, op[1]) == 0) Desktop.getDesktop().open(carpeta.toFile());
        } catch (IOException | RuntimeException e) { falla("No se pudieron guardar los TXT.", e); }
    }

    // ---------- panel derecho ----------
    private void dibujarRevision() {
        revision.removeAll();
        long errores = problemas.stream().filter(Problema::error).count(), avisos = problemas.size() - errores;
        if (libro.filas("4305").isEmpty() && libro.filas("4306").isEmpty() && libro.filas("4302").isEmpty())
            revision.add(texto("<b>Para empezar</b><br><br>Agregá el primer deudor, o abrí un Excel que ya tengas.<br><br>Los importes se cargan en pesos: 60000 son $ 60.000. Si hay centavos, 60000,50.", null));
        else if (problemas.isEmpty()) revision.add(texto("<b><font color='#1E6B41'>Todo en orden.</font></b><br>Ya podés generar el TXT.", null));
        else {
            revision.add(texto("<b>Revisión</b><br>" + (errores > 0 ? "<font color='#A92B1F'><b>Errores: " + errores + "</b></font>. Hay que corregirlos para generar.<br>" : "")
                    + (avisos > 0 ? "<font color='#7D5700'><b>Avisos: " + avisos + "</b></font>. El BCRA podría rechazarlos." : ""), null));
            Map<String, List<Problema>> grupos = new LinkedHashMap<>();
            for (boolean e : new boolean[]{true, false}) for (Problema p : problemas) if (p.error() == e) grupos.computeIfAbsent(e + p.diseno() + p.mensaje(), k -> new ArrayList<>()).add(p);
            grupos.values().stream().limit(40).forEach(g -> { revision.add(Box.createVerticalStrut(8)); revision.add(tarjeta(g)); });
        }
        revision.add(Box.createVerticalGlue());
        revision.revalidate();
        revision.repaint();
    }
    private JComponent tarjeta(List<Problema> g) {
        Problema p = g.get(0);
        JPanel t = new JPanel(new BorderLayout(0, 5));
        t.setBackground(p.error() ? Hoja.ROJO : Hoja.AMARILLO);
        t.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 4, 0, 0, p.error() ? new Color(0xA92B1F) : new Color(0xD9A419)), new EmptyBorder(7, 9, 7, 7)));
        String filas = String.join(", ", g.stream().filter(x -> x.fila() != null).limit(8).map(x -> String.valueOf(libro.filas(x.diseno()).indexOf(x.fila()) + 1)).toList());
        t.add(texto("<b>" + Diseno.TODOS.get(p.diseno()).titulo() + "</b><br>" + escapar(p.mensaje()) + (filas.isEmpty() ? "" : "<br><font color='#5D6B72'>Fila " + filas + (g.size() > 8 ? "…" : "") + "</font>"), null), BorderLayout.CENTER);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        b.setOpaque(false);
        b.add(boton("Ver", () -> irA(p)));
        List<Problema> con = g.stream().filter(x -> x.arreglo() != null).toList();
        if (!con.isEmpty()) b.add(boton(p.boton() == null ? con.get(0).boton() : p.boton() + (con.size() > 1 ? " (" + con.size() + ")" : ""), () -> { actual().tabla.removeEditor(); cambiar(() -> con.forEach(x -> x.arreglo().run())); }));
        t.add(b, BorderLayout.SOUTH);
        t.setAlignmentX(LEFT_ALIGNMENT);
        t.setMaximumSize(new Dimension(Integer.MAX_VALUE, t.getPreferredSize().height));
        return t;
    }
    private static JLabel texto(String html, Color c) {
        JLabel l = new JLabel("<html><body style='width:" + ANCHO_TEXTO + "px'>" + html + "</body></html>");
        l.setFont(l.getFont().deriveFont(13f));
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }
    private static JComponent izquierda(JComponent c) { c.setAlignmentX(LEFT_ALIGNMENT); return c; }
    private static String escapar(String s) { return s.replace("&", "&amp;").replace("<", "&lt;"); }
    void irA(Problema p) {
        pestanas.setSelectedIndex(new ArrayList<>(hojas.keySet()).indexOf(p.diseno()));
        if (p.fila() != null) hojas.get(p.diseno()).irA(p.fila(), p.campo());
    }
    void mostrarAyuda(Diseno d, int campo, Fila f) {
        Campo k = d.campo(campo);
        ayudaTitulo.setText("<html><b>Campo " + campo + " · " + escapar(k.nombre()) + "</b><br><font color='#5D6B72'>" + (k.numerico() ? "Numérico" : "Texto") + ", hasta " + k.largo() + (k.numerico() ? k.largo() == 1 ? " dígito" : " dígitos" : " caracteres") + "</font></html>");
        StringBuilder sb = new StringBuilder();
        if (k.clase() == Campo.Clase.TOTAL) sb.append("Lo calcula el programa.\n\n");
        else if (k.esImporte()) sb.append("Cargalo en pesos, con o sin centavos: 60000 o 60000,50. El programa le da el formato en el TXT.\n\n");
        if (k.clase() == Campo.Clase.NOMBRE && f != null && !f.get(campo).isEmpty()) sb.append("En el TXT sale: ").append(Textos.denominacion(f.get(campo))).append("\n\n");
        ayuda.setText(sb.append(Textos.ayuda(d.codigo(), campo)).toString());
        ayuda.setCaretPosition(0);
    }

    private void mensaje(String m) { JOptionPane.showMessageDialog(this, m, TITULO, JOptionPane.INFORMATION_MESSAGE); }
    private boolean pregunta(String m) { return JOptionPane.showConfirmDialog(this, m, TITULO, JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION; }
    private void falla(String m, Exception e) { JOptionPane.showMessageDialog(this, m + (e.getMessage() == null ? "" : "\n\n" + e.getMessage()), TITULO, JOptionPane.ERROR_MESSAGE); }
}

package deudores;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.ActionEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.DefaultCellEditor;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;

/** La grilla de una pestaña. A la izquierda queda fija la columna con el número de fila y el nombre del deudor. */
final class Hoja {
    static final Color ROJO = new Color(0xFBDDD8), AMARILLO = new Color(0xFDEFC3), GRIS = new Color(0xF0F3F4), LINEA = new Color(0xD3DADD), SELECCION = new Color(0xCFE6EC), TINTA = new Color(0x1D2A30);

    final Diseno diseno;
    final JTable tabla;
    final JScrollPane panel;
    private final Ventana ventana;
    private final Modelo modelo = new Modelo();
    private final AbstractTableModel modeloFijo;
    private Map<String, String> nombres = Map.of();

    private record Opcion(String codigo, String texto) { @Override public String toString() { return texto; } }

    Hoja(Diseno d, Ventana v) {
        diseno = d;
        ventana = v;
        tabla = new JTable(modelo) {
            @Override public TableCellEditor getCellEditor(int f, int c) { return editor(diseno.campo(c + 2)); }
            @Override public TableCellRenderer getCellRenderer(int f, int c) { return celda; }
        };
        preparar(tabla);
        tabla.setCellSelectionEnabled(true);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tabla.putClientProperty("terminateEditOnFocusLost", true);
        for (int c = 0; c < modelo.getColumnCount(); c++) tabla.getColumnModel().getColumn(c).setPreferredWidth(ancho(diseno.campo(c + 2)));
        TableCellRenderer base = tabla.getTableHeader().getDefaultRenderer();
        tabla.getTableHeader().setDefaultRenderer((t, val, s, f, r, c) -> {
            Component x = base.getTableCellRendererComponent(t, val, s, f, r, c);
            if (x instanceof JLabel l) { l.setVerticalAlignment(SwingConstants.BOTTOM); l.setHorizontalAlignment(SwingConstants.LEFT); }
            return x;
        });
        tabla.getTableHeader().setPreferredSize(new Dimension(0, 96));
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_V, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "pegar");
        tabla.getActionMap().put("pegar", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { pegarPortapapeles(); } });

        boolean conNombre = List.of("4305", "4306", "4307").contains(d.codigo());
        modeloFijo = new AbstractTableModel() {
            @Override public int getRowCount() { return modelo.getRowCount(); }
            @Override public int getColumnCount() { return conNombre ? 2 : 1; }
            @Override public String getColumnName(int c) { return c == 0 ? "Fila" : "Deudor"; }
            @Override public Object getValueAt(int f, int c) { return c == 0 ? String.valueOf(f + 1) : nombres.getOrDefault(filas().get(f).deudor(), ""); }
        };
        JTable fija = new JTable(modeloFijo);
        preparar(fija);
        fija.setSelectionModel(tabla.getSelectionModel());
        fija.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean s, boolean foco, int f, int c) {
                super.getTableCellRendererComponent(t, val, s, false, f, c);
                setBackground(s ? SELECCION : GRIS); setForeground(TINTA); setBorder(new EmptyBorder(0, 7, 0, 5));
                return this;
            }
        });
        fija.getColumnModel().getColumn(0).setPreferredWidth(45);
        if (conNombre) fija.getColumnModel().getColumn(1).setPreferredWidth(190);
        fija.setPreferredScrollableViewportSize(new Dimension(conNombre ? 235 : 45, 0));
        panel = new JScrollPane(tabla);
        panel.setRowHeaderView(fija);
        panel.setCorner(JScrollPane.UPPER_LEFT_CORNER, fija.getTableHeader());
        panel.getViewport().setBackground(Color.WHITE);
        tabla.getSelectionModel().addListSelectionListener(e -> ayuda());
        tabla.getColumnModel().getSelectionModel().addListSelectionListener(e -> ayuda());
    }

    private static void preparar(JTable t) {
        t.setRowHeight(29);
        t.setShowGrid(true);
        t.setGridColor(LINEA);
        t.setIntercellSpacing(new Dimension(1, 1));
        t.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        t.setFillsViewportHeight(true);
        t.setBackground(Color.WHITE);
    }
    private static int ancho(Campo c) {
        return switch (c.clase()) {
            case SIN_USO -> 65; case NOMBRE -> 250; case ACTIVIDAD -> 230; case ENTERO -> 95;
            case CODIGO -> c.opciones().size() < 3 && c.opciones().containsKey("0") ? 120 : 195;
            default -> 160;
        };
    }
    private List<Fila> filas() { return ventana.libro().filas(diseno.codigo()); }

    void refrescar() {
        nombres = new HashMap<>();
        for (Fila f : ventana.libro().filas("4305")) nombres.put(f.deudor(), f.get(4));
        int f = tabla.getSelectedRow(), c = tabla.getSelectedColumn();
        modelo.fireTableDataChanged();
        modeloFijo.fireTableDataChanged();
        if (f >= 0 && f < modelo.getRowCount() && c >= 0) tabla.changeSelection(f, c, false, false);
    }
    void irA(Fila fila, int campo) {
        int f = filas().indexOf(fila);
        if (f < 0) return;
        tabla.changeSelection(f, Math.max(0, campo - 2), false, false);
        tabla.requestFocusInWindow();
    }
    boolean terminarEdicion() { return !tabla.isEditing() || tabla.getCellEditor().stopCellEditing(); }
    private void ayuda() {
        int f = tabla.getSelectionModel().getLeadSelectionIndex(), c = tabla.getColumnModel().getSelectionModel().getLeadSelectionIndex();
        if (c >= 0) ventana.mostrarAyuda(diseno, c + 2, f >= 0 && f < filas().size() ? filas().get(f) : null);
    }

    private void pegarPortapapeles() {
        try {
            String t = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
            if (tabla.getSelectedRow() >= 0 && !t.isEmpty()) pegar(t, tabla.getSelectedRow(), tabla.getSelectedColumn());
        } catch (Exception e) { Toolkit.getDefaultToolkit().beep(); }
    }
    /** Pega un bloque copiado de Excel desde la celda indicada; agrega las filas que falten. */
    void pegar(String texto, int fila0, int col0) {
        ventana.cambiar(() -> {
            String[] lineas = texto.replaceAll("\\r?\\n$", "").split("\\r?\\n", -1);
            for (int i = 0; i < lineas.length; i++) {
                if (fila0 + i >= filas().size()) { if (diseno.unaFila()) break; filas().add(Libro.nuevaFila(diseno.codigo())); }
                String[] celdas = lineas[i].split("\t", -1);
                for (int j = 0; j < celdas.length && col0 + j < modelo.getColumnCount(); j++) {
                    Campo k = diseno.campo(col0 + j + 2);
                    if (k.editable()) filas().get(fila0 + i).set(col0 + j + 2, Textos.limpiar(k, celdas[j]));
                }
            }
        });
    }

    static String mostrar(Campo c, String v) {
        if (c.clase() == Campo.Clase.SIN_USO) return "sin uso";
        if (v.isEmpty()) return "";
        if (!c.opciones().isEmpty()) return "0".repeat(Math.max(0, c.largo() - v.length())) + v + " · " + c.opciones().getOrDefault(v, "código inexistente");
        if (c.clase() == Campo.Clase.FECHA && v.length() == 8 && Textos.esEntero(v)) return v.substring(6) + "/" + v.substring(4, 6) + "/" + v.substring(0, 4);
        return c.esImporte() && Textos.esImporte(v) ? Textos.conFormato(Textos.aCentavos(v)) : v;
    }

    private final DefaultTableCellRenderer celda = new DefaultTableCellRenderer() {
        @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean s, boolean foco, int f, int c) {
            Campo k = diseno.campo(c + 2);
            super.getTableCellRendererComponent(t, mostrar(k, (String) val), s, foco, f, c);
            Boolean p = ventana.estado(filas().get(f), c + 2);
            setBackground(p != null ? p ? ROJO : AMARILLO : s ? SELECCION : k.editable() ? Color.WHITE : GRIS);
            setForeground(k.clase() == Campo.Clase.SIN_USO ? Color.GRAY : TINTA);
            setHorizontalAlignment(k.esImporte() || k.clase() == Campo.Clase.ENTERO ? RIGHT : LEFT);
            setBorder(foco ? javax.swing.BorderFactory.createCompoundBorder(javax.swing.BorderFactory.createLineBorder(new Color(0x0F5C6E), 2), new EmptyBorder(0, 5, 0, 5)) : new EmptyBorder(0, 7, 0, 7));
            return this;
        }
    };

    private static TableCellEditor editor(Campo k) {
        if (k.opciones().isEmpty()) {
            JTextField t = new JTextField();
            if (k.esImporte() || k.clase() == Campo.Clase.ENTERO) t.setHorizontalAlignment(JTextField.RIGHT);
            DefaultCellEditor e = new DefaultCellEditor(t) {
                @Override public Component getTableCellEditorComponent(JTable tb, Object v, boolean s, int f, int c) {
                    Component x = super.getTableCellEditorComponent(tb, v, s, f, c);
                    t.selectAll(); // al escribir se reemplaza lo que había
                    return x;
                }
            };
            e.setClickCountToStart(2);
            return e;
        }
        JComboBox<Opcion> combo = new JComboBox<>();
        k.opciones().keySet().forEach(o -> combo.addItem(new Opcion(o, mostrar(k, o))));
        combo.setMaximumRowCount(14);
        DefaultCellEditor e = new DefaultCellEditor(combo) {
            @Override public Component getTableCellEditorComponent(JTable tb, Object v, boolean s, int f, int c) {
                Component x = super.getTableCellEditorComponent(tb, v, s, f, c);
                combo.setSelectedItem(null);
                for (int i = 0; i < combo.getItemCount(); i++) if (combo.getItemAt(i).codigo().equals(v)) combo.setSelectedIndex(i);
                return x;
            }
            @Override public Object getCellEditorValue() { Object o = super.getCellEditorValue(); return o instanceof Opcion x ? x.codigo() : ""; }
        };
        e.setClickCountToStart(1);
        return e;
    }

    private final class Modelo extends AbstractTableModel {
        @Override public int getRowCount() { return ventana.libro() == null ? 0 : filas().size(); }
        @Override public int getColumnCount() { return diseno.campos().size() - 1; } // el código de diseño es fijo y no se muestra
        @Override public String getColumnName(int c) { return "<html><body style='width:" + (int) ((ancho(diseno.campo(c + 2)) - 14) / 1.3) + "px'><font color='#5D6B72'>Campo " + (c + 2) + "</font><br><b>" + diseno.campo(c + 2).nombre() + "</b></body></html>"; }
        @Override public Object getValueAt(int f, int c) { return filas().get(f).get(c + 2); }
        @Override public boolean isCellEditable(int f, int c) { return diseno.campo(c + 2).editable(); }
        @Override public void setValueAt(Object v, int f, int c) {
            if (f >= filas().size()) return;
            String nuevo = Textos.limpiar(diseno.campo(c + 2), (String) v);
            Fila fila = filas().get(f);
            if (!nuevo.equals(fila.get(c + 2))) ventana.cambiar(() -> fila.set(c + 2, nuevo));
        }
    }
}

package deudores;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

public final class Main {
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> { apariencia(); new Ventana().setVisible(true); }); }

    static void apariencia() {
        UIManager.put("control", new Color(0xEEF1F2));
        UIManager.put("nimbusBase", new Color(0x0F4C5C));
        UIManager.put("nimbusBlueGrey", new Color(0xC3CDD1));
        UIManager.put("nimbusFocus", new Color(0x2F8CA3));
        UIManager.put("nimbusSelectionBackground", new Color(0x0F5C6E));
        boolean segoe = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()).contains("Segoe UI");
        UIManager.put("defaultFont", new FontUIResource(segoe ? "Segoe UI" : Font.SANS_SERIF, Font.PLAIN, 14));
        try { UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel"); } catch (Exception e) { /* queda la apariencia por defecto */ }
        Object[][] es = {{"OptionPane.yesButtonText", "Sí"}, {"OptionPane.noButtonText", "No"}, {"OptionPane.cancelButtonText", "Cancelar"}, {"OptionPane.okButtonText", "Aceptar"},
                {"FileChooser.cancelButtonText", "Cancelar"}, {"FileChooser.lookInLabelText", "Buscar en:"}, {"FileChooser.saveInLabelText", "Guardar en:"},
                {"FileChooser.fileNameLabelText", "Nombre:"}, {"FileChooser.folderNameLabelText", "Carpeta:"}, {"FileChooser.filesOfTypeLabelText", "Tipo:"}, {"FileChooser.acceptAllFileFilterText", "Todos los archivos"}};
        for (Object[] p : es) UIManager.put(p[0], p[1]);
    }
}

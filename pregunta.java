import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * pregunta.java — utilidad de comunicación con el usuario para OpenCode.
 *
 * Uso:
 *     java pregunta.java "mensaje con la pregunta"
 *
 * Qué hace:
 *   1. Muestra el mensaje en un diálogo modal (si hay pantalla); si no, lo imprime en consola.
 *   2. Emite un sonido de alerta (beep) y una notificación de escritorio (notify-send si existe).
 *   3. Registra la pregunta en docs/PREGUNTAS.md con fecha y hora (respuesta pendiente).
 *
 * Nota: la clase no es "public" para poder compilarse con el lanzador de un solo archivo
 * (java pregunta.java), que exige que el nombre del archivo coincida con una clase pública.
 */
class Pregunta {

    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        String mensaje = (args != null && args.length > 0)
                ? String.join(" ", args).trim()
                : "Sin mensaje: ejecuta java pregunta.java \"tu pregunta\"";

        // 1) Registro en el archivo de preguntas (siempre, aunque no haya pantalla).
        String ruta = registrarEnArchivo(mensaje);

        // 2) Aviso al usuario: sonido + notificación de escritorio.
        avisar(mensaje);

        // 3) Diálogo modal (espera a que el usuario lo cierre) o consola si no hay pantalla.
        mostrarDialogo(mensaje);

        // 4) Confirmación en consola para que OpenCode vea el resultado.
        System.out.println("PREGUNTA REGISTRADA EN: " + ruta);
        System.out.println("MENSAJE: " + mensaje);
    }

    /** Añade la pregunta a docs/PREGUNTAS.md creando el archivo si no existe. */
    private static String registrarEnArchivo(String mensaje) {
        Path carpeta = Paths.get("docs");
        Path archivo = carpeta.resolve("PREGUNTAS.md");
        try {
            Files.createDirectories(carpeta);
            if (!Files.exists(archivo)) {
                StringBuilder cabecera = new StringBuilder();
                cabecera.append("# Preguntas al usuario\n\n");
                cabecera.append("Registro de las preguntas hechas a lo largo del desarrollo ");
                cabecera.append("(la respuesta se captura al recibir la respuesta del usuario).\n\n");
                cabecera.append("| # | Fecha y hora | Pregunta | Respuesta |\n");
                cabecera.append("|---|---|---|---|\n");
                Files.writeString(archivo, cabecera.toString(), StandardCharsets.UTF_8);
            }

            int consecutivo = contarFilas(archivo);
            String fila = String.format("| %d | %s | %s | PENDIENTE |%n",
                    consecutivo,
                    LocalDateTime.now().format(FORMATO),
                    escapar(mensaje));
            Files.writeString(archivo, fila, StandardCharsets.UTF_8,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("No se pudo actualizar docs/PREGUNTAS.md: " + e.getMessage());
        }
        return archivo.toAbsolutePath().toString();
    }

    /** Cuenta las filas de datos de la tabla para asignar el siguiente número. */
    private static int contarFilas(Path archivo) throws IOException {
        int filas = 0;
        for (String linea : Files.readAllLines(archivo, StandardCharsets.UTF_8)) {
            String t = linea.trim();
            if (t.startsWith("|") && !t.startsWith("| #") && !t.startsWith("|--")) {
                filas++;
            }
        }
        return filas + 1;
    }

    /** Escapa los caracteres que romperían la tabla Markdown. */
    private static String escapar(String texto) {
        return texto.replace("|", "\\|").replace("\n", " ");
    }

    /** Sonido + notificación de escritorio (best effort: nunca lanza excepción). */
    private static void avisar(String mensaje) {
        try {
            Toolkit.getDefaultToolkit().beep();
        } catch (Throwable ignored) {
            // Sin audio disponible: no es bloqueante.
        }
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "notify-send", "Simulador de Controlador - Pregunta", mensaje);
            pb.redirectErrorStream(true);
            pb.start();
        } catch (Throwable ignored) {
            // Sin notificador de escritorio: no es bloqueante.
        }
    }

    /** Muestra un diálogo modal; si no hay pantalla, imprime en consola. */
    private static void mostrarDialogo(String mensaje) {
        if (!GraphicsEnvironment.isHeadless()) {
            try {
                SwingUtilities.invokeAndWait(() -> JOptionPane.showMessageDialog(
                        null, new PanelPregunta(mensaje),
                        "Pregunta para el equipo", JOptionPane.INFORMATION_MESSAGE));
                return;
            } catch (Throwable e) {
                System.err.println("Sin diálogo gráfico (" + e.getClass().getSimpleName()
                        + "), usando consola.");
            }
        }
        System.out.println();
        System.out.println("========================================");
        System.out.println("PREGUNTA: " + mensaje);
        System.out.println("========================================");
        System.out.flush();
    }

    /** Panel sencillo con el texto de la pregunta (tono oscuro del proyecto). */
    private static final class PanelPregunta extends JPanel {
        PanelPregunta(String mensaje) {
            super(new BorderLayout(0, 12));
            setPreferredSize(new Dimension(540, 150));
            setBackground(new Color(0x1E, 0x1E, 0x1E));
            JLabel etiqueta = new JLabel("<html><div style='width:500px'>"
                    + escapaHtml(mensaje) + "</div></html>", SwingConstants.CENTER);
            etiqueta.setFont(new Font("SansSerif", Font.PLAIN, 16));
            etiqueta.setForeground(Color.WHITE);
            add(etiqueta, BorderLayout.CENTER);
        }
    }

    private static String escapaHtml(String t) {
        return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}

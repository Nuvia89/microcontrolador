package simulador.util;

import simulador.almacenamiento.AlmacenamientoDatos;
import simulador.controlador.Controlador;
import simulador.controlador.PasoEjecucion;
import simulador.cpu.Ensamblador;
import simulador.cpu.ResultadoEnsamblaje;
import simulador.puertos.PuertosEntradaSalida;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Ejecutor en consola (sin JavaFX): ensambla los ejemplos de
 * {@code src/main/resources/ejemplos}, los ejecuta de verdad en el
 * {@link Controlador} y genera dos archivos con la bitácora real del
 * {@link LoggerEjecucion} (ningún dato es manual):
 *
 * <ul>
 *   <li>{@code docs/evidencia_ejecucion.md} — tabla Markdown;</li>
 *   <li>{@code docs/reporte/anexo_evidencia.tex} — el mismo Anexo A en LaTeX
 *       (por eso los dos archivos siempre coinciden).</li>
 * </ul>
 *
 * Uso: {@code mvn -q compile exec:java -Dexec.mainClass=simulador.util.EjecutorConsola}
 * o bien {@code java -cp target/classes simulador.util.EjecutorConsola}.
 */
public final class EjecutorConsola {

    private EjecutorConsola() {
    }

    public static void main(String[] args) throws IOException {
        Path recursos = Paths.get("src/main/resources/ejemplos");
        Path salidaMd = Paths.get("docs/evidencia_ejecucion.md");
        Path salidaTex = Paths.get("docs/reporte/anexo_evidencia.tex");

        StringBuilder md = new StringBuilder();
        md.append("# Evidencia de ejecución\n\n");
        md.append("> Generado por `simulador.util.EjecutorConsola` con la bitácora real\n");
        md.append("> del `LoggerEjecucion` (ningún dato es manual): ensambla → carga →\n");
        md.append("> ejecuta → registra cada instrucción con su PC, palabra y detalle.\n\n");
        md.append("Comando: `mvn -q compile exec:java "
                + "-Dexec.mainClass=simulador.util.EjecutorConsola`\n\n");

        StringBuilder tex = new StringBuilder();
        StringBuilder cuerpoTex = new StringBuilder();

        int escenarios = 0;
        int filasTotales = 0;

        String[] ejemplos = {"parpadeo", "contador", "semaforo", "display",
                "suma", "boton", "potenciometro", "interrupcion"};

        for (String nombre : ejemplos) {
            Path archivo = recursos.resolve(nombre + ".asm");
            if (!Files.exists(archivo)) {
                continue;
            }
            String fuente = Files.readString(archivo, StandardCharsets.UTF_8);
            Escenario e = ejecutar(nombre, fuente);
            escenarios++;
            filasTotales += e.filas;
            md.append(e.texto);
            cuerpoTex.append(e.tex);
        }

        md.append("---\n\n");
        md.append("**Resumen:** ").append(escenarios).append(" escenarios, ")
                .append(filasTotales).append(" filas de bitácora reales.\n");

        // Cabezera del Anexo A (necesita los totales ya calculados)
        tex.append("% Anexo A - Bitacora completa de ejecucion.\n")
           .append("% Generado automaticamente desde docs/evidencia_ejecucion.md\n")
           .append("% (").append(escenarios).append(" escenarios, ")
           .append(filasTotales).append(" filas reales del LoggerEjecucion).\n\n")
           .append("\\begin{longtable}{>{\\centering\\arraybackslash}p{0.05\\textwidth}")
           .append(">{\\raggedright\\arraybackslash}p{0.41\\textwidth}")
           .append(">{\\raggedright\\arraybackslash}p{0.44\\textwidth}}\n")
           .append("\\hline\n")
           .append("\\textbf{\\#} & \\textbf{Instrucci\\'on (PC y palabra)} & ")
           .append("\\textbf{Detalle del execute} \\\\ \\hline\n")
           .append("\\endfirsthead\n")
           .append("\\hline\n")
           .append("\\textbf{\\#} & \\textbf{Instrucci\\'on (PC y palabra)} & ")
           .append("\\textbf{Detalle del execute} \\\\ \\hline\n")
           .append("\\endhead\n")
           .append("\\endfoot\n\n")
           .append(cuerpoTex)
           .append("\\end{longtable}\n");

        Files.createDirectories(salidaMd.getParent());
        Files.writeString(salidaMd, md.toString(), StandardCharsets.UTF_8);
        if (salidaTex.getParent() != null && Files.isDirectory(salidaTex.getParent())) {
            Files.writeString(salidaTex, tex.toString(), StandardCharsets.UTF_8);
        }

        System.out.println("Escritos " + salidaMd + " y " + salidaTex + " ("
                + escenarios + " escenarios, " + filasTotales + " filas).");
    }

    /** Resultado de correr un ejemplo (Markdown + LaTeX). */
    private static final class Escenario {
        final String texto;
        final String tex;
        final int filas;

        Escenario(String texto, String tex, int filas) {
            this.texto = texto;
            this.tex = tex;
            this.filas = filas;
        }
    }

    private static Escenario ejecutar(String nombre, String fuente) {
        Ensamblador ensamblador = new Ensamblador();
        ResultadoEnsamblaje r = ensamblador.ensamblar(fuente);

        StringBuilder md = new StringBuilder();
        md.append("## Escenario: `").append(nombre).append(".asm`\n\n");

        StringBuilder tex = new StringBuilder();
        tex.append("\\multicolumn{3}{l}{\\textbf{Escenario \\texttt{")
            .append(nombre).append(".asm}}} \\\\\n\\hline\n");

        if (!r.esCorrecto()) {
            md.append("**ERROR DE ENSAMBLAJE:**\n\n");
            for (simulador.cpu.ErrorEnsamblaje err : r.errores) {
                md.append("- línea ").append(err.linea).append(": ")
                        .append(err.mensaje).append('\n');
            }
            md.append('\n');
            tex.append("\\multicolumn{3}{p{0.90\\textwidth}}{\\small ERROR DE "
                    + "ENSAMBLAJE, ver el archivo .md} \\\\\n\\hline\n");
            return new Escenario(md.toString(), tex.toString(), 0);
        }

        Controlador c = new Controlador();
        c.cargarPrograma(r.palabras);

        // Entradas del tablero para los escenarios que las necesitan
        PuertosEntradaSalida p = c.getPuertos();
        if (nombre.equals("boton")) {
            p.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                    PuertosEntradaSalida.BAJO);
        }
        if (nombre.equals("potenciometro")) {
            p.escribirSenalAnalogica(2, 777);
        }
        if (nombre.equals("interrupcion")) {
            c.getAlmacenamiento().escribirByte(
                    PuertosEntradaSalida.DIR_EICRA, 0x01);   // flanco de subida
            p.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                    PuertosEntradaSalida.FLUTUANTE);
        }

        // Pasos suficientes para ver el efecto de cada ejemplo
        int pasos = switch (nombre) {
            case "contador" -> 10;
            case "semaforo" -> 10;
            case "display" -> 8;
            case "suma" -> 12;
            case "potenciometro" -> 10;
            case "interrupcion" -> 12;
            default -> 14;
        };
        List<PasoEjecucion> hechos = c.ejecutar(pasos);

        if (nombre.equals("interrupcion")) {
            // Llega el flanco en PD2 y se atiende la interrupción
            p.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                    PuertosEntradaSalida.ALTO);
            hechos = c.ejecutar(pasos);
        }

        String resultado = hechos.size() + " instrucciones/pasos, "
                + c.getLogger().tamano() + " entradas en la bitácora"
                + (c.isDetenido() ? ", CPU DETENIDA: " + c.getError()
                : ", CPU en marcha (PC=" + Hex.a(c.getPc(), 4) + ")") + ".";
        md.append("**Resultado:** ").append(resultado).append("\n\n");

        // Estado final de registros y puertos
        AlmacenamientoDatos m = c.getAlmacenamiento();
        String estado = "r16=0x" + Integer.toHexString(m.leerRegistro(16))
                + ", r17=0x" + Integer.toHexString(m.leerRegistro(17))
                + ", r18=0x" + Integer.toHexString(m.leerRegistro(18))
                + ", r19=0x" + Integer.toHexString(m.leerRegistro(19))
                + ", PORTB=0x" + Integer.toHexString(p.leerLatch(PuertosEntradaSalida.PUERTO_B))
                + ", PORTC=0x" + Integer.toHexString(p.leerLatch(PuertosEntradaSalida.PUERTO_C))
                + ", ciclos=" + c.getCiclos()
                + ", SREG=" + Hex.a(m.leerByte(0x5F), 2);
        md.append("**Estado final:** ").append(estado).append("\n\n");

        tex.append("\\multicolumn{3}{p{0.90\\textwidth}}{\\small Resultado: ")
           .append(texDe(resultado.replaceFirst("\\.$", ""))).append(".\\quad Estado final: ")
           .append(texDe(estado)).append("} \\\\\n\\hline\n");

        // Tabla con la bitácora real
        md.append("| # | Instrucción (PC y palabra) | Detalle del execute |\n");
        md.append("|---|----------------------------|----------------------|\n");
        int n = 0;
        for (LoggerEjecucion.Entrada e : c.getLogger().entradas()) {
            n++;
            String codigo = e.instruccion + "   (PC=" + Hex.a(e.pc, 4)
                    + ", word " + e.palabraHex + ")";
            String detalle = e.detalle;
            md.append("| ").append(n).append(" | ")
              .append(codigo.replace("|", "\\|").replace("\n", " "))
              .append(" | ")
              .append(detalle.replace("|", "\\|").replace("\n", " "))
              .append(" |\n");
            tex.append(n).append(" & ").append(texDe(codigo))
               .append(" & ").append(texDe(detalle))
               .append(" \\\\\n\\hline\n");
        }
        md.append('\n');

        return new Escenario(md.toString(), tex.toString(), n);
    }

    /** Escapa texto para una celda de tabla LaTeX (los flechas van en modo matemático). */
    private static String texDe(String t) {
        String s = t.replace("%", "\\%").replace("&", "\\&")
                .replace("#", "\\#").replace("_", "\\_")
                .replace("{", "\\{").replace("}", "\\}")
                .replace("\n", " ");
        return s.replace("←", "$\\leftarrow$").replace("→", "$\\rightarrow$");
    }
}

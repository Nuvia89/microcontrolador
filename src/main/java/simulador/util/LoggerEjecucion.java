package simulador.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Logger de ejecución: guarda una entrada por cada instrucción ejecutada por el
 * {@link simulador.controlador.Controlador}.
 *
 * Lo usan dos consumidores distintos:
 *  - la consola de la interfaz gráfica (muestra el resultado de cada instrucción), y
 *  - el ejecutor en consola (EjecutorConsola), que genera la tabla de
 *    docs/evidencia_ejecucion.md con datos reales de esta bitácora.
 */
public class LoggerEjecucion {

    /** Una instrucción ejecutada, con su contexto. */
    public static final class Entrada {
        public final long ciclo;
        public final int pc;
        public final String palabraHex;
        public final String instruccion;
        public final String detalle;

        public Entrada(long ciclo, int pc, String palabraHex, String instruccion, String detalle) {
            this.ciclo = ciclo;
            this.pc = pc;
            this.palabraHex = palabraHex;
            this.instruccion = instruccion;
            this.detalle = detalle == null ? "" : detalle;
        }

        /** Formato de una línea de la consola. */
        public String aLinea() {
            return String.format("[%06d] PC=%04X  %-7s %-24s %s",
                    ciclo, pc, palabraHex, instruccion, detalle);
        }

        /** Formato de fila para la tabla Markdown de evidencia. */
        public String aFilaMarkdown() {
            String codigo = instruccion + "   (PC=" + Hex.a(pc, 4) + ", word " + palabraHex + ")";
            return "| " + escapar(codigo) + " | " + escapar(detalle) + " |";
        }

        private static String escapar(String t) {
            return t.replace("|", "\\|").replace("\n", " ");
        }
    }

    private final List<Entrada> entradas = new ArrayList<>();
    private final int limite;

    public LoggerEjecucion() {
        this(5000);
    }

    /** @param limite número máximo de entradas retenidas (se descartan las más viejas). */
    public LoggerEjecucion(int limite) {
        this.limite = Math.max(100, limite);
    }

    public void registrar(Entrada entrada) {
        entradas.add(entrada);
        if (entradas.size() > limite) {
            entradas.remove(0);
        }
    }

    public void limpiar() {
        entradas.clear();
    }

    public List<Entrada> entradas() {
        return Collections.unmodifiableList(entradas);
    }

    public int tamano() {
        return entradas.size();
    }

    public Entrada ultima() {
        return entradas.isEmpty() ? null : entradas.get(entradas.size() - 1);
    }

    /** Devuelve la última entrada que corresponde a la línea de código dada. */
    public List<Entrada> ultimas(int n) {
        int desde = Math.max(0, entradas.size() - n);
        return new ArrayList<>(entradas.subList(desde, entradas.size()));
    }
}

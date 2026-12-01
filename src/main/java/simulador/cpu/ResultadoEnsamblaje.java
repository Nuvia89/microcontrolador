package simulador.cpu;

import simulador.util.Hex;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Resultado de ensamblar un programa: código máquina, símbolos, errores y la
 * correspondencia dirección → línea de fuente (se usa para la consola y para la
 * tabla de evidencia de ejecución).
 */
public final class ResultadoEnsamblaje {

    /** Dirección de palabra donde inicia el programa (según .org, normalmente 0). */
    public final int inicio;
    public final int[] palabras;
    public final Map<String, Integer> simbolos;
    public final List<ErrorEnsamblaje> errores;
    /** Línea de origen que produjo cada dirección de palabra (1 = primera línea). */
    public final Map<Integer, Integer> lineaPorDireccion;
    /** Texto original de cada línea del editor (índice 0 = línea 1). */
    public final String[] lineasFuente;

    public ResultadoEnsamblaje(int inicio, int[] palabras, Map<String, Integer> simbolos,
                               List<ErrorEnsamblaje> errores,
                               Map<Integer, Integer> lineaPorDireccion,
                               String[] lineasFuente) {
        this.inicio = inicio;
        this.palabras = palabras;
        this.simbolos = simbolos;
        this.errores = errores;
        this.lineaPorDireccion = lineaPorDireccion;
        this.lineasFuente = lineasFuente;
    }

    public boolean esCorrecto() {
        return errores.isEmpty();
    }

    /** Texto de la línea de origen que generó la instrucción en esa dirección. */
    public String lineaFuente(int direccion) {
        Integer n = lineaPorDireccion.get(direccion);
        if (n == null || n < 1 || n > lineasFuente.length) {
            return "";
        }
        return lineasFuente[n - 1].trim();
    }

    public int numeroLinea(int direccion) {
        Integer n = lineaPorDireccion.get(direccion);
        return n == null ? 0 : n;
    }

    /** Listado desensamblado: dirección, código hexadecimal e instrucción. */
    public String listado() {
        if (palabras.length == 0) {
            return "(programa vacío)";
        }
        Decodificador dec = new Decodificador();
        StringBuilder sb = new StringBuilder();
        int dir = 0;
        while (dir < palabras.length) {
            int p0 = palabras[dir];
            int p1 = dir + 1 < palabras.length ? palabras[dir + 1] : 0;
            Instruccion ins = dec.decodificar(p0, p1);
            int lineas = ins.palabras();
            sb.append(String.format("%04X: %-10s %-24s", dir,
                    lineas == 2 ? String.format("%04X %04X", p0, p1) : Hex.a(p0, 4),
                    ins.aTexto(dir)));
            String origen = lineaFuente(dir);
            if (!origen.isEmpty()) {
                sb.append(" ; ").append(origen);
            }
            sb.append('\n');
            dir += lineas;
        }
        return sb.toString();
    }

    /** Símbolos en orden alfabético (para el panel de depuración). */
    public String simbolosOrdenados() {
        StringBuilder sb = new StringBuilder();
        simbolos.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> sb.append(String.format("%-16s = %s (0x%04X)%n",
                        e.getKey(), e.getValue(), e.getValue())));
        return sb.toString();
    }

    public Map<String, Integer> getSimbolos() {
        return Collections.unmodifiableMap(simbolos);
    }
}

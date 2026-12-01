package simulador.controlador;

import java.util.Collections;
import java.util.List;

/**
 * Resultado de un paso del ciclo fetch–decode–execute.
 * Lo consume la consola, el panel de depuración y el logger de ejecución.
 */
public final class PasoEjecucion {

    /** Número de ciclo (reloj) en que se ejecutó. */
    public final long ciclo;
    /** Dirección de palabra de la instrucción ejecutada. */
    public final int pc;
    /** Palabra de 16 bits leída de la Flash. */
    public final int palabra;
    /** Texto ensamblador de la instrucción (o descripción del evento). */
    public final String instruccion;
    /** Qué pasó: valores escritos, banderas, saltos tomados, E/S, etc. */
    public final String detalle;
    /** true si el paso atendió una interrupción en vez de una instrucción normal. */
    public final boolean esInterrupcion;
    /** true si el procesador se detuvo (error controlado) en este paso. */
    public final boolean detenido;
    /** Registros R0–R31 modificados en este paso (para resaltarlos en la UI). */
    public final List<Integer> registrosModificados;
    /** Banderas antes y después del paso. */
    public final int sregAntes;
    public final int sregDespues;

    public PasoEjecucion(long ciclo, int pc, int palabra, String instruccion, String detalle,
                         boolean esInterrupcion, boolean detenido,
                         List<Integer> registrosModificados, int sregAntes, int sregDespues) {
        this.ciclo = ciclo;
        this.pc = pc;
        this.palabra = palabra;
        this.instruccion = instruccion;
        this.detalle = detalle;
        this.esInterrupcion = esInterrupcion;
        this.detenido = detenido;
        this.registrosModificados = Collections.unmodifiableList(registrosModificados);
        this.sregAntes = sregAntes;
        this.sregDespues = sregDespues;
    }

    /** Línea de consola / fila de evidencia. */
    public String aTexto() {
        return String.format("[%06d] PC=%04X  %-7s %-22s %s",
                ciclo, pc, String.format("%04X", palabra), instruccion, detalle);
    }
}

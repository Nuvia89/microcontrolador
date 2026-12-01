package simulador.cpu;

/**
 * Error controlado del ensamblador: mensaje más número de línea del fuente.
 * Se muestra tal cual en la consola cuando el ensamblaje no puede completarse.
 */
public final class ErrorEnsamblaje {

    public final int linea;      // número de línea en el editor (1 en adelante)
    public final String mensaje;

    public ErrorEnsamblaje(int linea, String mensaje) {
        this.linea = linea;
        this.mensaje = mensaje;
    }

    @Override
    public String toString() {
        return "Línea " + linea + ": " + mensaje;
    }
}

package simulador.puertos;

/**
 * Observador de cambios en los puertos de E/S. La interfaz gráfica (el tablero con
 * LEDs, botones y cables) se suscribe para repintar los componentes cada vez que la
 * CPU modifica un latch PORT, una dirección DDR o una señal externa.
 */
public interface ObservadorPuertos {
    /** Se invoca cuando cambia algún estado visible de los puertos. */
    void puertosActualizados();
}

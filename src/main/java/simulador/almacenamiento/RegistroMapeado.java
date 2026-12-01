package simulador.almacenamiento;

/**
 * Un registro de periférico mapeado en el espacio de datos (0x20–0xFF).
 *
 * El {@link AlmacenamientoDatos} no "adivina" qué significa escribir en una dirección de
 * periférico: cada periférico (puertos, ADC, Timer0, interrupciones, bandera de estado)
 * registra su propia implementación aquí. Así el bus de datos queda desacoplado de los
 * periféricos (bajo acoplamiento entre módulos).
 */
public interface RegistroMapeado {

    /** @return el valor actual del registro (8 bits, ya enmascarado por el llamador). */
    int leer();

    /** Guarda un valor escrito por la CPU (LDS/STS/IN/OUT/SBI/CBI). */
    void escribir(int valor);
}

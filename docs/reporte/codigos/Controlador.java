package simulador.controlador;

import simulador.almacenamiento.AlmacenamientoDatos;
import simulador.almacenamiento.RegistroMapeado;
import simulador.cpu.Decodificador;
import simulador.cpu.Instruccion;
import simulador.cpu.OpCode;
import simulador.puertos.PuertosEntradaSalida;
import simulador.procesamiento.ProcesamientoSenales;
import simulador.util.Hex;
import simulador.util.LoggerEjecucion;

import java.util.ArrayList;
import java.util.List;

/**
 * Controlador del microcontrolador simulado: orquesta el ciclo
 * <b>fetch → decode → execute</b>, el contador de programa (PC), el puntero de pila,
 * el reloj del sistema y el servicio de interrupciones simples (INT0 y Timer0).
 *
 * Componentes que coordina:
 *  - {@link AlmacenamientoDatos} : registros, SRAM, Flash y EEPROM
 *  - {@link PuertosEntradaSalida}: DDR/PORT/PIN, ADC, Timer0 e interrupciones
 *  - {@link ProcesamientoSenales}: ALU y banderas de SREG
 *  - {@link Decodificador}       : palabra de la Flash → instrucción
 *  - {@link LoggerEjecucion}     : bitácora de cada instrucción ejecutada
 *
 * Un "paso" = una instrucción (o el servicio de una interrupción) y avanza el reloj
 * en un ciclo (simplificación: en el AVR real una instrucción tarda 1–4 ciclos).
 */
public class Controlador {

    private final AlmacenamientoDatos almacenamiento;
    private final PuertosEntradaSalida puertos;
    private final ProcesamientoSenales alu;
    private final Decodificador decodificador;
    private final LoggerEjecucion logger = new LoggerEjecucion();

    private int pc;                 // contador de programa (dirección de palabra)
    private int sp;                 // puntero de pila (dirección de byte)
    private long ciclos;            // reloj del sistema
    private boolean detenido;
    private String error;

    // Estado del paso en curso (para armar PasoEjecucion)
    private final List<Integer> registrosModificados = new ArrayList<>();

    public Controlador() {
        this(new AlmacenamientoDatos());
    }

    public Controlador(AlmacenamientoDatos almacenamiento) {
        this.almacenamiento = almacenamiento;
        this.alu = new ProcesamientoSenales();
        this.puertos = new PuertosEntradaSalida(almacenamiento);
        this.decodificador = new Decodificador();
        registrarPerifericosDeSistema();
        reiniciar();
    }

    /**
     * SREG y SP viven en el espacio de datos pero su valor real está en la ALU y en
     * el Controlador: se registran como periféricos mapeados para que LDS/STS/IN/OUT
     * funcionen sobre ellos.
     */
    private void registrarPerifericosDeSistema() {
        almacenamiento.registrarPeriferico(AlmacenamientoDatos.DIR_SREG, new RegistroMapeado() {
            @Override
            public int leer() {
                return alu.getSreg();
            }

            @Override
            public void escribir(int valor) {
                alu.setSreg(valor);
            }
        });
        almacenamiento.registrarPeriferico(AlmacenamientoDatos.DIR_SPL, new RegistroMapeado() {
            @Override
            public int leer() {
                return sp & 0xFF;
            }

            @Override
            public void escribir(int valor) {
                sp = (sp & 0xFF00) | (valor & 0xFF);
            }
        });
        almacenamiento.registrarPeriferico(AlmacenamientoDatos.DIR_SPH, new RegistroMapeado() {
            @Override
            public int leer() {
                return (sp >> 8) & 0xFF;
            }

            @Override
            public void escribir(int valor) {
                sp = (sp & 0x00FF) | ((valor & 0xFF) << 8);
            }
        });
    }

    // --------------------------------- Reset ---------------------------------
    /** Reinicio del procesador: PC=0, SP=tope de SRAM, banderas en 0, reloj en 0. */
    public void reiniciar() {
        almacenamiento.reiniciar();
        puertos.reiniciar();
        alu.reiniciar();
        pc = 0;
        sp = AlmacenamientoDatos.SP_INICIAL;
        ciclos = 0;
        detenido = false;
        error = null;
        logger.limpiar();
        registrosModificados.clear();
    }

    /** Carga código máquina en la Flash (borra el programa anterior) y reinicia. */
    public void cargarPrograma(int[] palabras) {
        int[] completo = new int[AlmacenamientoDatos.TAM_FLASH];
        int n = Math.min(palabras.length, completo.length);
        System.arraycopy(palabras, 0, completo, 0, n);
        almacenamiento.cargarPrograma(completo, 0);
        reiniciar();
    }

    // ------------------------------- Ejecución -------------------------------
    /**
     * Ejecuta un paso del ciclo fetch–decode–execute (o atiende una interrupción).
     * @return el resultado del paso, o {@code null} si el procesador ya está detenido.
     */
    public PasoEjecucion paso() {
        if (detenido) {
            return null;
        }
        registrosModificados.clear();
        int sregAntes = alu.getSreg();
        long cicloActual = ciclos;
        int direccion = pc;
        int palabra = 0;
        String instruccion = "???";
        String detalle;

        // 1) Interrupciones pendientes (si I está en 1)
        if (alu.isI()) {
            int vector = puertos.interrupcionPendiente();
            if (vector >= 0) {
                return atenderInterrupcion(vector, cicloActual, sregAntes);
            }
        }

        try {
            // 2) FETCH: leer la palabra en el PC
            palabra = almacenamiento.leerPalabra(direccion);
            int palabraSiguiente = (direccion + 1 < AlmacenamientoDatos.TAM_FLASH)
                    ? almacenamiento.leerPalabra(direccion + 1) : 0;

            // 3) DECODE
            Instruccion ins = decodificador.decodificar(palabra, palabraSiguiente);
            instruccion = ins.aTexto(direccion);

            // 4) EXECUTE
            detalle = ejecutar(ins, direccion);
        } catch (RuntimeException ex) {
            detener("Error en " + instruccion + ": " + ex.getMessage());
            return pasoDetenido(cicloActual, sregAntes, direccion, palabra, instruccion);
        }

        // Si el procesador se detuvo dentro de la ejecución (pila, opcode ilegal, …)
        if (detenido) {
            return pasoDetenido(cicloActual, sregAntes, direccion, palabra, instruccion);
        }

        // 5) Reloj: un ciclo por instrucción y avance del Timer0
        ciclos++;
        puertos.tick();

        PasoEjecucion paso = new PasoEjecucion(cicloActual, direccion, palabra,
                instruccion, detalle, false, false,
                new ArrayList<>(registrosModificados), sregAntes, alu.getSreg());
        logger.registrar(new LoggerEjecucion.Entrada(cicloActual, direccion,
                Hex.a(palabra, 4), instruccion, detalle));
        return paso;
    }

    /** Registra y devuelve el paso en el que el procesador se detuvo. */
    private PasoEjecucion pasoDetenido(long cicloActual, int sregAntes, int dir,
                                       int palabra, String instruccion) {
        String detalle = "DETENIDO: " + error;
        logger.registrar(new LoggerEjecucion.Entrada(cicloActual, dir,
                Hex.a(palabra, 4), instruccion, detalle));
        return new PasoEjecucion(cicloActual, dir, palabra, instruccion, detalle,
                false, true, new ArrayList<>(), sregAntes, alu.getSreg());
    }

    /** Ejecuta hasta {@code maxPasos} pasos o hasta que el procesador se detenga. */
    public List<PasoEjecucion> ejecutar(int maxPasos) {
        List<PasoEjecucion> hechos = new ArrayList<>();
        for (int i = 0; i < maxPasos && !detenido; i++) {
            PasoEjecucion p = paso();
            if (p == null) {
                break;
            }
            hechos.add(p);
        }
        return hechos;
    }

    /** Atiende una interrupción: apila el PC, limpia I y salta al vector. */
    private PasoEjecucion atenderInterrupcion(int vector, long cicloActual, int sregAntes) {
        int pcInterrumpido = pc;
        if (!apilarPalabra(pc)) {
            return pasoDetenido(cicloActual, sregAntes, pcInterrumpido, 0,
                    "[INT] " + Hex.a(vector, 4));
        }
        alu.setFlag(ProcesamientoSenales.BIT_I, false);
        puertos.confirmarInterrupcion(vector);
        pc = vector;
        ciclos++;
        puertos.tick();

        String descripcion = "PC guardado=" + Hex.a(pcInterrumpido, 4)
                + ", salta al vector " + Hex.a(vector, 4) + ", I=0";
        logger.registrar(new LoggerEjecucion.Entrada(cicloActual, pcInterrumpido,
                "—", "[INT] " + Hex.a(vector, 4), descripcion));
        return new PasoEjecucion(cicloActual, pcInterrumpido, 0, "[INT] " + Hex.a(vector, 4),
                descripcion, true, false, new ArrayList<>(), sregAntes, alu.getSreg());
    }

    /** Marca el procesador como detenido (error controlado). No escribe en el logger. */
    private void detener(String motivo) {
        detenido = true;
        error = motivo;
    }

    // ============================== EJECUCIÓN =================================
    private String ejecutar(Instruccion ins, int dir) {
        switch (ins.op) {
            case NOP:
                pc += 1;
                return "sin efecto";

            // ------------------------ Transferencias ------------------------
            case LDI:
                escribirRegistro(ins.d, ins.k);
                pc += 1;
                return "r" + ins.d + " ← " + Hex.a(ins.k, 2);

            case MOV:
                escribirRegistro(ins.d, leerRegistro(ins.r));
                pc += 1;
                return "r" + ins.d + " ← r" + ins.r + " = "
                        + Hex.a(leerRegistro(ins.d), 2);

            case LDS: {                              // 2 palabras: opcode + dirección
                int valor = almacenamiento.leerByte(ins.k);
                escribirRegistro(ins.d, valor);
                pc += 2;
                return "r" + ins.d + " ← [" + Hex.a(ins.k, 4) + "] = " + Hex.a(valor, 2);
            }

            case STS: {                              // 2 palabras: dirección + opcode
                int valor = leerRegistro(ins.r);
                almacenamiento.escribirByte(ins.k, valor);
                pc += 2;
                return "[" + Hex.a(ins.k, 4) + "] ← r" + ins.r + " = " + Hex.a(valor, 2);
            }

            case PUSH: {
                int valor = leerRegistro(ins.d);
                if (!apilarByte(valor)) {
                    return detenidoMensaje();
                }
                pc += 1;
                return "pila ← r" + ins.d + " = " + Hex.a(valor, 2);
            }

            case POP: {
                int valor = desapilarByte();
                if (valor < 0) {
                    return detenidoMensaje();
                }
                escribirRegistro(ins.d, valor);
                pc += 1;
                return "r" + ins.d + " ← pila = " + Hex.a(valor, 2);
            }

            case IN: {
                int dirDatos = ins.k + 0x20;
                int valor = almacenamiento.leerByte(dirDatos);
                escribirRegistro(ins.d, valor);
                pc += 1;
                return "r" + ins.d + " ← " + nomIO(dirDatos) + " = " + Hex.a(valor, 2);
            }

            case OUT: {
                int dirDatos = ins.k + 0x20;
                int valor = leerRegistro(ins.r);
                almacenamiento.escribirByte(dirDatos, valor);
                pc += 1;
                return nomIO(dirDatos) + " ← " + Hex.a(valor, 2)
                        + " (" + Hex.binario(valor, 8) + ")";
            }

            // ---------------------- Aritmético-lógicas -----------------------
            case ADD: {
                int res = alu.suma(leerRegistro(ins.d), leerRegistro(ins.r), false);
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case ADC: {
                int res = alu.suma(leerRegistro(ins.d), leerRegistro(ins.r), alu.isC());
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case SUB: {
                int res = alu.resta(leerRegistro(ins.d), leerRegistro(ins.r), false);
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case SBC: {
                int res = alu.resta(leerRegistro(ins.d), leerRegistro(ins.r), alu.isC());
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case AND: {
                int res = alu.y(leerRegistro(ins.d), leerRegistro(ins.r));
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case OR: {
                int res = alu.o(leerRegistro(ins.d), leerRegistro(ins.r));
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case EOR: {
                int res = alu.xor(leerRegistro(ins.d), leerRegistro(ins.r));
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case ANDI: {
                int res = alu.y(leerRegistro(ins.d), ins.k);
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case ORI: {
                int res = alu.o(leerRegistro(ins.d), ins.k);
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case SUBI: {
                int res = alu.resta(leerRegistro(ins.d), ins.k, false);
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case CP: {
                int res = alu.resta(leerRegistro(ins.d), leerRegistro(ins.r), false);
                pc += 1;
                return "compara r" + ins.d + "−r" + ins.r + " → " + resumenAlu(res);
            }
            case CPC: {
                int res = alu.resta(leerRegistro(ins.d), leerRegistro(ins.r), alu.isC());
                pc += 1;
                return "compara r" + ins.d + "−r" + ins.r + " → " + resumenAlu(res);
            }
            case CPI: {
                int res = alu.resta(leerRegistro(ins.d), ins.k, false);
                pc += 1;
                return "compara r" + ins.d + "−" + Hex.a(ins.k, 2) + " → " + resumenAlu(res);
            }

            // ------------------------ Un operando ---------------------------
            case INC: {
                int res = alu.incremento(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case DEC: {
                int res = alu.decremento(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case COM: {
                int res = alu.complemento(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case NEG: {
                int res = alu.negativo(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return resumenAlu(res);
            }
            case SWAP: {
                int res = alu.intercambiarNibbles(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return "r" + ins.d + " ← " + Hex.a(res, 2) + " (nibbles)";
            }
            case LSL: {
                int res = alu.desplazarIzquierda(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return "LSL → " + resumenAlu(res);
            }
            case LSR: {
                int res = alu.desplazarDerecha(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return "LSR → " + resumenAlu(res);
            }
            case ASR: {
                int res = alu.desplazarDerechaAritmetico(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return "ASR → " + resumenAlu(res);
            }
            case ROL: {
                int res = alu.rotarIzquierda(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return "ROL → " + resumenAlu(res);
            }
            case ROR: {
                int res = alu.rotarDerecha(leerRegistro(ins.d));
                escribirRegistro(ins.d, res);
                pc += 1;
                return "ROR → " + resumenAlu(res);
            }

            // --------------------- Bits y E/S de bajo nivel ------------------
            case SBI: {
                int dirDatos = ins.k + 0x20;
                int valor = almacenamiento.leerByte(dirDatos) | (1 << ins.b);
                almacenamiento.escribirByte(dirDatos, valor);
                pc += 1;
                return nomIO(dirDatos) + "[" + ins.b + "] ← 1 (" + Hex.a(valor, 2) + ")";
            }
            case CBI: {
                int dirDatos = ins.k + 0x20;
                int valor = almacenamiento.leerByte(dirDatos) & ~(1 << ins.b);
                almacenamiento.escribirByte(dirDatos, valor);
                pc += 1;
                return nomIO(dirDatos) + "[" + ins.b + "] ← 0 (" + Hex.a(valor, 2) + ")";
            }
            case SBIS: {
                int dirDatos = ins.k + 0x20;
                boolean puesto = ((almacenamiento.leerByte(dirDatos) >> ins.b) & 1) == 1;
                return saltarSi(puesto, dirDatos, ins, dir, "bit " + ins.b);
            }
            case SBIC: {
                int dirDatos = ins.k + 0x20;
                boolean puesto = ((almacenamiento.leerByte(dirDatos) >> ins.b) & 1) == 1;
                return saltarSi(!puesto, dirDatos, ins, dir, "bit " + ins.b);
            }
            case SBRS:
                return saltarSi(((leerRegistro(ins.r) >> ins.b) & 1) == 1,
                        -1, ins, dir, "r" + ins.r + "[" + ins.b + "]");
            case SBRC:
                return saltarSi(((leerRegistro(ins.r) >> ins.b) & 1) == 0,
                        -1, ins, dir, "r" + ins.r + "[" + ins.b + "]");

            // ------------------------------ Pila -----------------------------
            case RET: {
                int destino = desapilarPalabra();
                if (destino < 0) {
                    return detenidoMensaje();
                }
                pc = destino;
                return "retorna a " + Hex.a(destino, 4);
            }
            case RETI: {
                int destino = desapilarPalabra();
                if (destino < 0) {
                    return detenidoMensaje();
                }
                pc = destino;
                alu.setFlag(ProcesamientoSenales.BIT_I, true);
                return "retorna a " + Hex.a(destino, 4) + " y habilita I";
            }

            // --------------------------- Banderas ----------------------------
            case BSET:
                alu.setFlag(ins.d, true);
                pc += 1;
                return Instruccion.aliasBanderas(true, ins.d) + " (SREG=" + Hex.a(alu.getSreg(), 2) + ")";
            case BCLR:
                alu.setFlag(ins.d, false);
                pc += 1;
                return Instruccion.aliasBanderas(false, ins.d) + " (SREG=" + Hex.a(alu.getSreg(), 2) + ")";

            // ------------------------------ Saltos ---------------------------
            case RJMP: {
                int destino = dir + 1 + ins.k;
                pc = destino;
                return "salta a " + Hex.a(destino, 4);
            }
            case RCALL: {
                if (!apilarPalabra(dir + 1)) {
                    return detenidoMensaje();
                }
                int destino = dir + 1 + ins.k;
                pc = destino;
                return "llama a " + Hex.a(destino, 4);
            }
            case JMP:
                pc = ins.k & (AlmacenamientoDatos.TAM_FLASH - 1);
                return "salta a " + Hex.a(pc, 4);
            case CALL: {
                if (!apilarPalabra(dir + 1)) {
                    return detenidoMensaje();
                }
                pc = ins.k & (AlmacenamientoDatos.TAM_FLASH - 4);
                return "llama a " + Hex.a(pc, 4);
            }
            case BRBS: {
                boolean cond = alu.getFlag(ins.d);
                return rama(cond, dir, ins, "bandera " + Instruccion.aliasRama(true, ins.d));
            }
            case BRBC: {
                boolean cond = !alu.getFlag(ins.d);
                return rama(cond, dir, ins, "bandera " + Instruccion.aliasRama(false, ins.d));
            }

            case ILL:
            default:
                detener("Instrucción no soportada en " + Hex.a(dir, 4)
                        + " (código " + Hex.a(almacenamiento.leerPalabra(dir), 4) + ")");
                return detenidoMensaje();
        }
    }

    // ------------------------------- Auxiliares ------------------------------
    /** Salto condicional de SBIS/SBIC/SBRS/SBRC: salta la instrucción siguiente. */
    private String saltarSi(boolean condicion, int dirDatos, Instruccion ins, int dir,
                            String que) {
        if (condicion) {
            int tam = tamanoDe(dir + 1);
            pc = dir + 1 + tam;
            return que + " cumple → salta la siguiente instrucción (" + tam + " palabra(s))";
        }
        pc = dir + 1;
        return que + " no cumple → no salta";
    }

    /** Rama condicional: salta o continúa según la condición evaluada. */
    private String rama(boolean condicion, int dir, Instruccion ins, String que) {
        if (condicion) {
            int destino = dir + 1 + ins.k;
            pc = destino;
            return que + " → salta a " + Hex.a(destino, 4);
        }
        pc = dir + 1;
        return que + " → no salta (sigue en " + Hex.a(pc, 4) + ")";
    }

    /** Tamaño en palabras de la instrucción que está en la dirección dada. */
    private int tamanoDe(int direccion) {
        if (direccion < 0 || direccion >= AlmacenamientoDatos.TAM_FLASH) {
            return 1;
        }
        int p0 = almacenamiento.leerPalabra(direccion);
        int p1 = direccion + 1 < AlmacenamientoDatos.TAM_FLASH
                ? almacenamiento.leerPalabra(direccion + 1) : 0;
        return decodificador.decodificar(p0, p1).palabras();
    }

    private int leerRegistro(int r) {
        return almacenamiento.leerRegistro(r);
    }

    private void escribirRegistro(int r, int valor) {
        int antes = almacenamiento.leerRegistro(r);
        almacenamiento.escribirRegistro(r, valor);
        if (antes != (valor & 0xFF)) {
            registrosModificados.add(r);
        }
    }

    private int leerPalabra(int direccion) {
        if (direccion < 0 || direccion >= AlmacenamientoDatos.TAM_FLASH) {
            detener("PC fuera de la Flash: " + Hex.a(direccion, 4));
            return 0;
        }
        return almacenamiento.leerPalabra(direccion);
    }

    private String resumenAlu(int res) {
        return Hex.a(res, 2) + " (" + Hex.binario(res, 8) + ") " + alu.textoBanderas();
    }

    private String detenidoMensaje() {
        return "DETENIDO: " + (error == null ? "error de pila" : error);
    }

    private String nomIO(int dirDatos) {
        switch (dirDatos) {
            case PuertosEntradaSalida.DIR_PINB: return "PINB";
            case PuertosEntradaSalida.DIR_DDRB: return "DDRB";
            case PuertosEntradaSalida.DIR_PORTB: return "PORTB";
            case PuertosEntradaSalida.DIR_PINC: return "PINC";
            case PuertosEntradaSalida.DIR_DDRC: return "DDRC";
            case PuertosEntradaSalida.DIR_PORTC: return "PORTC";
            case PuertosEntradaSalida.DIR_PIND: return "PIND";
            case PuertosEntradaSalida.DIR_DDRD: return "DDRD";
            case PuertosEntradaSalida.DIR_PORTD: return "PORTD";
            case AlmacenamientoDatos.DIR_SREG: return "SREG";
            default: return Hex.a(dirDatos, 2);
        }
    }

    // --------------------------------- Pila ---------------------------------
    /** Apila un byte (decrementa SP y escribe). */
    private boolean apilarByte(int valor) {
        if (sp <= AlmacenamientoDatos.DIR_INICIO_SRAM) {
            detener("Desbordamiento de pila (stack overflow)");
            return false;
        }
        sp--;
        almacenamiento.escribirByte(sp, valor & 0xFF);
        return true;
    }

    /** Desapila un byte; devuelve −1 si hubo subflujo (y detiene el procesador). */
    private int desapilarByte() {
        if (sp >= AlmacenamientoDatos.SP_INICIAL) {
            detener("Subflujo de pila (stack underflow)");
            return -1;
        }
        int valor = almacenamiento.leerByte(sp);
        sp++;
        return valor;
    }

    /** Apila una dirección de palabra (2 bytes: primero el bajo). */
    private boolean apilarPalabra(int direccion) {
        return apilarByte(direccion & 0xFF) && apilarByte((direccion >> 8) & 0xFF);
    }

    /** Desapila una dirección de palabra; −1 si hubo subflujo. */
    private int desapilarPalabra() {
        int alto = desapilarByte();
        if (alto < 0) {
            return -1;
        }
        int bajo = desapilarByte();
        if (bajo < 0) {
            return -1;
        }
        return ((alto & 0xFF) << 8) | (bajo & 0xFF);
    }

    // -------------------------------- Getters --------------------------------
    public int getPc() {
        return pc;
    }

    public int getSp() {
        return sp;
    }

    public long getCiclos() {
        return ciclos;
    }

    public boolean isDetenido() {
        return detenido;
    }

    public String getError() {
        return error;
    }

    public AlmacenamientoDatos getAlmacenamiento() {
        return almacenamiento;
    }

    public PuertosEntradaSalida getPuertos() {
        return puertos;
    }

    public ProcesamientoSenales getAlu() {
        return alu;
    }

    public LoggerEjecucion getLogger() {
        return logger;
    }

    /** Estado corto para la barra de estado de la interfaz. */
    public String resumen() {
        return String.format("PC=%04X  SP=%04X  ciclos=%d  SREG=%s  %s",
                pc, sp, ciclos, Hex.a(alu.getSreg(), 2),
                detenido ? ("DETENIDO: " + error) : "ejecutando");
    }

    /** Referencia al opcode de una instrucción (para diagnóstico). */
    public static OpCode opcodeDe(Instruccion ins) {
        return ins.op;
    }
}

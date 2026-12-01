# Diseño del software — Simulador de microcontrolador (Práctica 3)

> PASO 2. Definición de arquitectura y PASO 3 (base para la generación de código).

---

## 1. Microcontrolador seleccionado

**Microchip AVR ATmega328P** (el que usa la placa Arduino Uno).

Motivo: es el microcontrolador del curso, su set de instrucciones es reducido y
está bien documentado en el **AVR Instruction Set Manual (DS40002198A)**, que
usamos como fuente de verdad para las codificaciones de 16 bits y para el
comportamiento de las banderas de `SREG`.

### Simplificaciones documentadas

| Aspecto | Real | Simulador |
|---|---|---|
| Ciclos por instrucción | 1 a 4 ciclos según instrucción | **1 ciclo por instrucción** (el contador `ciclos` sirve para medir, no para tiempo real) |
| Reloj | 16 MHz | sin tiempo real; el reloj avanza 1 por paso |
| Periféricos | UART, SPI, TWI, Watchdog | no implementados (sólo lo que necesita la práctica) |
| Flash | 32 KB / 16384 palabras | 16384 palabras de 16 bits (igual) |
| SRAM | 2 KB | 2048 bytes (0x100–0x8FF) + espejo de registros 0x00–0x1F + E/S 0x20–0xFF |
| EEPROM | 1 KB | 1024 bytes |
| Interrupciones | muchas fuentes | RESET (vector 0), INT0 (vector 1), Timer0 OVF (vector 8) |

---

## 2. Arquitectura por capas

```
                    ┌──────────────────────────────────────────┐
                    │              simulador.ui                │
                    │  AplicacionPrincipal · PanelDepuracion   │
                    │  (JavaFX, 1 CSS)                         │
                    │                                          │
                    │  simulador.ui.circuito  ← editor        │
                    │  Circuito · Componente · Cable · Terminal│
                    │  ResolvedorCircuito · CircuitosEjemplo   │
                    │  Lienzo · Paleta · DibujanteCircuito     │
                    └───────────────────┬──────────────────────┘
                                        │ sólo llama a API pública
                    ┌───────────────────▼──────────────────────┐
                    │            simulador.controlador         │
                    │   Controlador  (fetch-decode-execute)    │
                    │   PasoEjecucion (resultado de un paso)   │
                    └──────┬──────────┬──────────┬─────────────┘
                           │          │          │
        ┌──────────────────▼──┐  ┌────▼─────┐  ┌─▼───────────────────┐
        │ simulador.cpu       │  │simulador.│  │simulador.puertos    │
        │ Ensamblador         │  │procesami-│  │PuertosEntradaSalida │
        │ Decodificador       │  │ento      │  │ObservadorPuertos    │
        │ Instruccion/OpCode  │  │Senales   │  └──────────┬──────────┘
        └──────────┬──────────┘  │(ALU+SREG)│             │
                   │             └────┬─────┘             │
                   │                  │                   │
        ┌──────────▼──────────────────▼───────────────────▼──────────┐
        │               simulador.almacenamiento                     │
        │   AlmacenamientoDatos (Flash · registros · E/S · SRAM ·    │
        │                       EEPROM) + RegistroMapeado            │
        └────────────────────────────┬───────────────────────────────┘
                                     │
                        ┌────────────▼────────────┐
                        │   simulador.util        │
                        │ Hex · LoggerEjecucion · │
                        │ EjecutorConsola         │
                        └─────────────────────────┘
```

**Regla de dependencias:** las flechas sólo apuntan hacia abajo. La UI conoce al
`Controlador`; el `Controlador` conoce a `puertos`, `procesamiento`,
`almacenamiento` y `cpu`; `puertos` sólo conoce a `almacenamiento`. **Ninguna
clase del modelo importa JavaFX**, por eso las 156 pruebas corren en modo
*headless*.

### 2.1 Paquete `simulador.ui.circuito` (editor interactivo)

| Clase | Capa | JavaFX | Responsabilidad |
|---|---|---|---|
| `TipoComponente` | modelo | no | Enum con geometría y si aparece en la paleta (MICRO, LED, BOTON, INTERRUPTOR, POTENCIOMETRO, RESISTENCIA, DISPLAY, VCC, GND). |
| `Terminal` | modelo | no | Punto de conexión: posición relativa, pin del micro (puerto/bit), raíl VCC/GND, nivel transitorio. |
| `Componente` | modelo | no | Geometría, selección, estado (encendido, dígito, pulsado, cerrado, valor) y etiquetas. |
| `Cable` | modelo | no | Une dos terminales; `contiene()` para el clic. |
| `Circuito` | modelo | no | Lista de componentes/cables + **union-find de redes** (raíles VCC/GND globales, puentes de botón pulsado, conductancia de resistencias). |
| `ResolvedorCircuito` | modelo | no | Asigna nivel a cada red, empuja señales al micro, calcula estado/etiquetas y genera **advertencias de alimentación**. |
| `CircuitosEjemplo` | modelo | no | Construye el circuito automático de cada ejemplo. |
| `DibujanteCircuito` | vista | sí | Dibuja componentes, cables (coloreados por nivel) y etiquetas. |
| `Lienzo` | vista | sí | Canvas interactivo: colocar, cablear (clic→clic), arrastrar, seleccionar, Supr/clic derecho, zoom, drag & drop. |
| `Paleta` | vista | sí | Panel lateral; clic = modo colocación, arrastrar = drop en el lienzo. |

**Separación de capas:** `Circuito`, `Componente`, `Cable`, `Terminal` y
`ResolvedorCircuito` son **puro Java** (probables con JUnit headless en
`CircuitoTest`); JavaFX se confina en `Lienzo`, `Paleta` y `DibujanteCircuito`.
La lógica de la CPU no se mezcla con la interfaz: el resolvedor sólo usa la API
pública de `PuertosEntradaSalida` (`esSalida`, `leerLatch`,
`escribirSenalExterna`, `escribirSenalAnalogica`).

---

## 3. Paquetes y clases obligatorios

| Requerido por el enunciado | Clase implementada | Rol |
|---|---|---|
| *controlador* | `simulador.controlador.Controlador` | Todas las funciones de un controlador: reset, fetch–decode–execute, interrupciones, pila, reloj, bitácora. |
| *puertos de entrada/salidas* | `simulador.puertos.PuertosEntradaSalida` | PINx/DDRx/PORTx, señales externas, ADC, Timer0, flags de interrupción, avisos a observadores. |
| *procesamiento de señales* | `simulador.procesamiento.ProcesamientoSenales` | ALU (suma/resta lógicas con banderas), operaciones de desplazamiento/rotación, umbrales, filtros. |
| *almacenamiento de datos* | `simulador.almacenamiento.AlmacenamientoDatos` | Flash, registros, E/S mapeada, SRAM, EEPROM, volcado hex. |

### 3.1 `Controlador` (713 líneas)

API pública:

```java
Controlador()                     // crea almacenamiento + puertos + ALU
void  reiniciar()                 // PC=0, SP=0x8FF, banderas=0, ciclos=0
void  cargarPrograma(int[] p)     // Flash ← palabras y reinicia
PasoEjecucion paso()              // un ciclo fetch–decode–execute
List<PasoEjecucion> ejecutar(int) // n pasos o hasta detenerse
int getPc() / getSp() / getCiclos()
boolean isDetenido() / String getError()
AlmacenamientoDatos getAlmacenamiento()
PuertosEntradaSalida getPuertos()
ProcesamientoSenales getAlu()
LoggerEjecucion getLogger()
String resumen()
static OpCode opcodeDe(Instruccion)
```

`paso()` en orden:

1. Si `SREG.I = 1` y hay interrupción pendiente → `atenderInterrupcion()`
   (apila PC con `PUSH`, limpia `I`, salta al vector).
2. **FETCH** `palabra = Flash[PC]`.
3. **DECODE** `Decodificador.decodificar(palabra, palabraSiguiente)`.
4. **EXECUTE** `ejecutar(ins, PC)` → mensaje legible del efecto.
5. `ciclos++`, `puertos.tick()` (Timer0) y `logger.registrar(...)`.

Cualquier fallo (opcode no soportado, pila vacía, PC fuera de Flash) **detiene**
la CPU y deja `error` explicado; el paso se registra igualmente con `DETENIDO:`.

### 3.2 `PuertosEntradaSalida` (439 líneas)

* Registra en `AlmacenamientoDatos` los periféricos `PINx/DDRx/PORTx`
  (0x23–0x2B), `EIFR/EIMSK`, `TCCR0A/B`, `TCNT0`, `OCR0A/B`, `TIFR0`,
  `EICRA`, `TIMSK0`, `ADCL/ADCH/ADCSRA/ADCSRB/ADMUX` mediante
  `RegistroMapeado` (leer/escribir con reacción).
* **Modelo de señales (captura):**
  * `escribirSenalExterna(puerto, bit, nivel)` — empuja lo que el usuario hace
    en el circuito (botón, interruptor). Sólo tiene efecto si el pin es **entrada**
    (`DDR=0`), igual que en el hardware.
  * `escribirSenalAnalogica(canal, 0..1023)` — potenciómetro → registro ADMUX.
* **Modelo de escritura:** el latch `PORTx` escribe el pin físico; si `DDR=1` el
  pin sale al circuito (LED), si es entrada la señal externa manda.
* `tick()` avanza `TCNT0` con el prescaler configurado y desborda al tope,
  poniendo `TOV0`.
* `interrupcionPendiente()` / `confirmarInterrupcion(vector)` gestionan
  INT0 (flanco según `EICRA.ISC01:00`) y Timer0 OVF.
* `agregarObservador(ObservadorPuertos)` → `puertosActualizados()` cada vez que
  cambia algo. **La UI se suscribe y se repinta sin hilos ni timers.**

### 3.3 `ProcesamientoSenales` (333 líneas)

* Banderas `C Z N V H S T I` con constantes `BIT_*` y accesores `isC()…isI()`.
* `suma(a,b,acarreoEntrada)` / `resta(a,b,prestamo)` calculan el resultado **y**
  actualizan banderas según la definición del AVR (`H` = bit 3 con acarreo,
  `V` = overflow con signo, `S = N xor V`).
* `y/o/xor/complemento/incremento/decremento/negativo/intercambiarNibbles`,
  `desplazarIzquierda/Derecha/DerechaAritmetico`, `rotarIzquierda/Derecha`.
* Utilidades de **procesamiento de señales** que da el enunciado:
  `umbral`, `umbralConHistesis`, `promedio`, `desviacionEstandar`,
  y las clases internas `FiltroPromedioMovil` y `FiltroAntirrebote`.

### 3.4 `AlmacenamientoDatos` (241 líneas)

| Región | Direcciones | Detalle |
|---|---|---|
| Espejo de registros | 0x0000–0x001F | escribe/lee R0–R31 |
| E/S dedicada | 0x0020–0x005F | 64 registros, incluye `SREG=0x5F`, `SPL=0x5D`, `SPH=0x5E` |
| E/S extendida | 0x0060–0x00FF | `TIMSK0`, `ADMUX`, `ADCSRA`, `EICRA`, … |
| SRAM | 0x0100–0x08FF | 2048 bytes, `SP_INICIAL=0x08FF` |
| Flash | palabras 0–16383 | 16384 × 16 bits |
| EEPROM | 0–1023 | sobrevive a `reiniciar()`, se borra con `reiniciarTodo()` |

Los periféricos se registran con `registrarPeriferico(dir, RegistroMapeado)`;
una dirección mapeada manda sobre el arreglo plano.

### 3.5 Subsistema `simulador.cpu`

* **`Ensamblador`** (716 líneas): dos pasadas, etiquetas, `.equ`, `.org`,
  comentarios `;`, literales `0x/0b/decimal` con `_` como separador,
  expresiones de dos términos con `+`/`−`, alias (`CLR`, `SER`, `LSL`, `BRNE`…),
  y rangos reales del AVR (`LDI/ANDI/ORI/SUBI/CPI` sólo r16–r31,
  `IN/OUT` sólo A ≤ 0x3F, `SBI/CBI` sólo A ≤ 0x1F). Devuelve
  `ResultadoEnsamblaje` con palabras, listado, símbolos y `errores`
  (`ErrorEnsamblaje` con línea y mensaje).
* **`Decodificador`** (198 líneas): aplica las máscaras oficiales del manual y
  devuelve `Instruccion(OpCode, rd, rr, inmediado, bit)`.
* **`OpCode`**: 47 instrucciones soportadas + `ILL`.
* **`Instruccion`**: traduce a texto ensamblador (`aTexto()`) para la consola.

---

## 4. Flujo de datos de la interfaz

```
   PALETA ──clic/arrastre──▶ Lienzo (modo colocación / drop)
   Clic terminal → clic terminal ──▶ Circuito.conectar() → Cable
   Arrastrar componente ──────────▶ Componente.situar()
        │
        ▼
   Circuito.calcularRedes()  (union-find: cables + raíles VCC/GND
                              + puentes de botón/interruptor/resistencia)
        │
        ▼
   ResolvedorCircuito.resolver()
        ├─▶ PuertosEntradaSalida.escribirSenalExterna / escribirSenalAnalogica
        ├─▶ estado de Componente (encendido, dígito, …) + etiquetas
        └─▶ advertencias de alimentación ──▶ consola

   EDITOR ──Ensamblar──▶ Ensamblador ──▶ ResultadoEnsamblaje
                                        │ correcto → Controlador.cargarPrograma()
                                        │ error    → ListView de errores
   COMBOBOX DE EJEMPLOS ──▶ cargarEjemplo() → editor .asm
                                       └──▶ CircuitosEjemplo.construir()
        (con diálogo de confirmación si el lienzo está modificado)
   BOTÓN "Ejecutar" ──▶ AnimationTimer (10 pasos / cuadro ~16 ms)
   BOTÓN "Paso a paso" ─▶ Controlador.ejecutar(1)
        │
        ▼
   Controlador.paso() ──▶ PasoEjecucion ──▶ consola (texto)
                                        ──▶ LoggerEjecucion (bitácora)
                                        ──▶ PanelDepuracion (registros/banderas/memoria)
                                        ──▶ PuertosEntradaSalida ──▶ Observador
                                              └──▶ resolverCircuito() → Lienzo.pintar()
```

La consola limita su tamaño a 60 000 caracteres (recorta los primeros 20 000)
para que una ejecución larga no consuma memoria. Las advertencias de
alimentación se muestran **una sola vez** cada una (se deduplican con un
`Set<String>`; "Limpiar consola" lo vacía).

---

## 5. Interfaz gráfica (PASO 3)

Un único archivo de estilos: `src/main/resources/tema/estilos.css`
(fondo `#121212`, paneles `#252526`, texto blanco, acentos `#0E639C`/`#FF5252`).

| Zona | Contenido |
|---|---|
| Barra superior | **ComboBox de ejemplos** (carga .asm + circuito) · Ensamblar · Ejecutar · Pausar · Paso a paso · Reiniciar · Limpiar consola + nº de palabras cargadas |
| Columna 1 | **Paleta** de componentes (LED, botón, interruptor, potenciómetro, resistencia, display 7 seg, VCC, GND) |
| Columna 2 | Editor de ensamblador + lista de errores |
| Columna 3 | **Lienzo del circuito interactivo**: barra de zoom (+/−/100 %) *fuera* del `ScrollPane` (evita el desborde) y scroll en ambas direcciones |
| Columna 4 | **Depuración**: r0–r31, banderas SREG, PC/SP/ciclos/SREG, volcado hex de la SRAM, pestaña de símbolos |
| Inferior | Pestañas *Consola de ejecución* y *Listado*, más barra de estado |

### 5.1 Editor de circuito (estilo Wokwi/Tinkercad)

| Acción | Cómo |
|---|---|
| Colocar | clic en la paleta → modo colocación → clic en el lienzo; o **arrastrar** la ficha hasta el lienzo (drag & drop) |
| Cablear | clic en un terminal y clic en otro terminal (pin del micro o de otro componente); el cable en edición se previsualiza en color ámbar |
| Mover | arrastrar el componente |
| Seleccionar | clic sobre el componente o el cable (contorno turquesa) |
| Eliminar | tecla **Supr**, **clic derecho** sobre lo seleccionado o Esc para cancelar |
| Operar | **doble clic** en botón (pulsa), interruptor (abre/cierra) o potenciómetro (sube de 25 %) |
| Zoom | rueda con Ctrl, botones + / − / 100 % |

**Coloreado de cables por nivel lógico:** rojo `#E05B5B` = ALTO, azul `#5B7FE0`
= BAJO, gris `#8A8A8A` = flotante.

**Etiquetas:** cada componente muestra su nombre (`LED 1`, `BOTÓN 2`, `POT 1`…)
y, debajo, el pin al que está conectado (`→ PB0`, `→ GND`, `→ VCC 5V`,
`sin cable`). No existe ninguna etiqueta "entrada" errónea.

### 5.2 Alimentación (decisión del usuario)

* La paleta incluye **VCC (5 V)** y **GND**; todos los terminales VCC forman un
  raíl global y todos los GND otro (como en un simulador real).
* Un LED sólo enciende si su **ánodo llega** (directo o por resistencia) a un
  pin en nivel ALTO **y** su **cátodo a GND**.
* Un botón/interruptor necesita **un lado en GND (o VCC) y el otro en el pin**.
* Si falta la alimentación el componente no funciona y aparece una
  **advertencia en la consola** (p. ej. `ADVERTENCIA: LED 1 no funciona: el
  ÁNODO no tiene fuente…`), deduplicada.

---

## 6. Decisiones de diseño relevantes

1. **El editor no depende de la CPU ni la CPU del editor:** `ResolvedorCircuito`
   recibe `Circuito` y `PuertosEntradaSalida` por constructor y usa sólo su API
   pública (`esSalida`, `leerLatch`, `escribirSenalExterna`,
   `escribirSenalAnalogica`). La UI se suscribe como `ObservadorPuertos` para
   resolver y repintar tras cada cambio. Así el mismo mecanismo alimenta las
   pruebas de sistema y las del circuito (headless).
2. **Bitácora primero:** cada paso deja `LoggerEjecucion.Entrada`
   (ciclo, PC, palabra, instrucción, detalle). De ahí sale
   `docs/evidencia_ejecucion.md` sin escribir nada a mano.
3. **Errores, no excepciones:** la CPU se detiene con un mensaje legible; el
   ensamblaje devuelve una lista de errores con línea, no lanza excepciones.
4. **Cero dependencias del modelo en JavaFX:** permite JUnit headless y una
   futura CLI (`simulador.util.EjecutorConsola` ya la usa). En
   `simulador.ui.circuito` sólo `Lienzo`, `Paleta` y `DibujanteCircuito`
   importan JavaFX.
5. **Ejemplos = código + circuito (decisión del usuario):** el ComboBox de la
   barra superior carga el `.asm` **y** coloca automáticamente el circuito
   correspondiente; si el lienzo tiene cambios pide confirmación antes de
   reemplazarlo y, si se cancela, se conserva el circuito actual.
6. **Alimentación real (decisión del usuario):** la paleta incluye VCC/GND con
   raíles globales; un componente sin alimentación no funciona y genera una
   advertencia en la consola (deduplicada) en lugar de funcionar "gratis".
7. **Display de 7 segmentos como módulo decodificador hex (decisión del
   usuario):** entradas D0..D3 + COM; mostrar los segmentos a..g directamente
   queda como mejora futura.

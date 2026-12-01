# Por qué se seleccionó el ATmega328P sobre las demás opciones (PASO 1)

> Anexo a la Práctica 3: *“Seleccionar un microcontrolador”*.
> El enunciado (`docs/act.md`, PASO 1) ofrece cinco opciones de la lista
> oficial de microcontroladores. Este documento explica la comparación y la
> decisión tomada: **Microchip AVR — ATmega328P** (el chip de la placa Arduino Uno).

---

## 1. Las cinco opciones del enunciado

| Opción del enunciado | Familia representativa | Arquitectura |
|---|---|---|
| Microchip – **PIC** | PIC16F / PIC18F (p. ej. PIC16F887) | 8 bits, RISC, Harvard, instrucciones de 14/16 bits con memoria por bancos |
| Microchip – **AVR** | **ATmega328P** ← elegido | 8 bits, RISC, Harvard, 32 registros, Flash de palabras de 16 bits |
| Microchip – **SAM** | SAMD21 (Arduino Zero / MKR) | 32 bits, ARM Cortex-M0+, Thumb-2 |
| STMicroelectronics – **STM32** | STM32F103 “Blue Pill” | 32 bits, ARM Cortex-M3, Thumb-2 |
| Atmel/Microchip – **8051** | AT89S52 / STC89 | 8 bits, clásico (1980), puertos cuasi-bidireccionales |

---

## 2. Comparativa de los criterios que importan para esta práctica

| Criterio | PIC (16F/18F) | **AVR ATmega328P** | SAM (Cortex-M0+) | STM32 (Cortex-M3) | 8051 |
|---|---|---|---|---|---|
| Ancho de datos | 8 bits | **8 bits** | 32 bits | 32 bits | 8 bits |
| Longitud de instrucción | 14 bits (y 16/20 en PIC18) | **16 bits (fijos; 2 palabras sólo en LDS/STS/JMP/CALL)** | 16/32 bits mixtas (Thumb-2) | 16/32 bits mixtas (Thumb-2) | 8 bits (opcode + operandos) |
| Modelo de E/S | `TRISx`/`PORTx`/`LATx` con bancos | **`DDRx` / `PORTx` / `PINx` por puerto** | `DIR`/`OUT`/`IN` con reloj de periférico | `MODER`/`ODR`/`IDR` + RCC | Puertos cuasi-bidireccionales sin DDR |
| Memoria de registros | 32 bytes en bancos (STATUS.RP0/RP1) | **32 registros GPR, acceso directo a cualquier par** | 16 registros + STACK (ARM) | 16 registros + STACK (ARM) | 4 bancos de 8 bytes vía RSI |
| Periféricos exigidos por la práctica (3 GPIO + ADC + Timer + INT) | Sí (ADC en algunos) | **Sí, todos en el chip y documentados en una sola hoja de datos** | Sí, pero con árbol de relojes (GCLK/PM) | Sí, con RCC/APB/AHB | **No**: el 8051 clásico no trae ADC (requiere conversor externo) |
| Documentación de referencia | Muchas hojas de datos por familia | **Un solo manual libre: AVR Instruction Set Manual DS40002198A** | Hojas de datos de miles de páginas | Referencia de referencia de miles de páginas (RM0008+) | Estándar (no hay un único fabricante) |
| Esfuerzo de simulación completo | Medio-alto (bancos + palabras de 14 bits) | **Bajo-medio: decodificador de 16 bits + 3 registros por puerto** | Alto (NVIC, Thumb-2, buses) | Alto (NVIC, Thumb-2, RCC) | Medio (sin ADC y sin modelo de DDR) |
| Uso en las herramientas del curso y en la industria | Menor en placas didácticas | **Arduino Uno: Tinkercad, Wokwi, laboratorios** | Arduino Zero (menos usado en cursos) | Muy usado en industria, menos en cursos básicos | Histórico / académico |
| Transferencia a lo aprendido | Parcial | **Directa: el mismo chip, mismo set, mismos registros** | Limitada | Limitada | Limitada |

---

## 3. Por qué se eligió el **AVR ATmega328P** (razones de la decisión)

1. **Es el microcontrolador más cercano a las herramientas que ya usamos.**
   Tinkercad, Wokwi y los laboratorios del curso giran alrededor de Arduino Uno,
   cuyo micro es el ATmega328P: lo que se practique aquí se traslada de inmediato
   a una placa real, sin traducciones de arquitectura.

2. **Su conjunto de instrucciones es reducido, regular y está completo en una
   sola referencia oficial.** 32 registros GPR, instrucciones casi todas de
   una sola palabra de 16 bits (dos sólo en `LDS`, `STS`, `JMP`, `CALL`) y el
   manual **DS40002198A** que se usó como fuente de verdad para las
   codificaciones y para las banderas de `SREG`. Convierte el ciclo
   *fetch → decode → execute* en algo directamente visible en pantalla:
   `PC → palabra de 16 bits → instrucción → efecto`.

3. **Tiene exactamente la estructura de E/S que exige la práctica.** Los tres
   puertos **B, C y D** con sus tres registros (`DDRx` dirección, `PORTx`
   escritura, `PINx` lectura) modelan de forma nítida los tres bloques del
   objetivo: **captura** (`PINx`, ADC, INT0), **escritura** (`PORTx` + LEDs,
   display) y **procesamiento de señales** (ALU, filtros, comparaciones). Los
   periféricos necesarios (ADC de 10 bits, Timer0, INT0/INT1) están **en el
   mismo chip**, sin componentes externos.

4. **Es lo bastante simple para simularlo completo y determinista.** No hay
   cachés, pipelines ni bancos de memoria que modelar: un simulador en Java puede
   reproducir exactamente el estado del chip paso a paso, con 8 bits de ancho y
   tiempos en ciclos de instrucción (por eso el semáforo puede usar un retardo
   por bucle y el display un intervalo por dígito).

5. **Documentación y comunidad abundantes.** Hay ejemplos de parpadeo, semáforos,
   contadores binarios y displays de 7 segmentos hechos para este chip, lo que
   permite comparar nuestro simulador con código real y con simuladores
   comerciales del mismo microcontrolador.

6. **Es un chip real de la industria y del curso.** El conocimiento adquirido
   (mapa de memoria Flash/SRAM/EEPROM, espacio de E/S, interrupciones, temporizadores)
   es transferible a cualquier AVR moderno (ATmega48/32U4, ATtiny).

---

## 4. Por qué **no** se eligieron las otras cuatro opciones

* **PIC (PIC16F/PIC18F):** también de 8 bits y muy usado en docencia, pero su
  memoria de E/S y sus registros están **divididos en bancos** (hay que tocar
  `STATUS.RP0/RP1` para llegar a mitad del banco) y las instrucciones miden 14
  bits, lo que complica el decodificador y la visualización de “palabra de
  instrucción” sin aportar nada al objetivo de la práctica. Además, en las
  herramientas citadas por el curso no es el chip de referencia.

* **SAM (ARM Cortex-M0+):** arquitectura de **32 bits** con conjunto Thumb-2
  (instrucciones de 16 y 32 bits mezcladas), NVIC anidada, matriz de buses y árbol
  de relojes (GCLK/PM). Simularlo correctamente exige mucho más trabajo del que
  esta práctica requiere y hace más difícil, no más clara, la enseñanza del ciclo
  básico del procesador.

* **STM32 (Cortex-M3):** mismos inconvenientes que el SAM (32 bits, Thumb-2,
  interrupciones anidadas) más un árbol de periféricos enorme (RCC, AHB/APB con
  preescaladores y habilitaciones de reloj por periférico). Un error mínimo de
  configuración de relojes deja “muerto” un periférico, lo que introduce ruido
  en lugar de claridad para una primera implementación de un simulador.

* **8051:** es el más sencillo en apariencia, pero su modelo de E/S es
  **cuasi-bidireccional** (no existen `DDRx` ni `PORTx` como tal), su memoria se
  accede con bancos vía `RSI`, y la versión clásica **no incluye convertidor
  analógico-digital**, por lo que el ejercicio del potenciómetro necesitaría un
  conversor externo. También está estandarizado sólo a nivel de código, con
  fabricantes y variantes distintos (no hay un único manual de referencia).

---

## 5. Qué implicó la decisión en el software implementado

El microcontrolador elegido definió directamente el diseño (PASO 2 y 3):

| Elemento del ATmega328P | Implementado en |
|---|---|
| Ciclo *fetch → decode → execute*, `PC`, pila | `simulador.controlador.Controlador` |
| `DDRx`/`PORTx`/`PINx` de B, C y D | `simulador.puertos.PuertosEntradaSalida` |
| ALU de 8 bits y banderas `Z C N V H S T I` | `simulador.procesamiento.ProcesamientoSenales` |
| Flash (16384 × 16), SRAM, EEPROM y E/S mapeada | `simulador.almacenamiento.AlmacenamientoDatos` |
| Codificación de 16 bits por instrucción (manual DS40002198A) | `simulador.cpu.Ensamblador` + `Decodificador` |
| ADC de 10 bits, Timer0, INT0 | registros `ADMUX/ADCSRA`, `TCCR0B/TCNT0/TIFR0/TIMSK0`, `EICRA/EIMSK/EIFR` |
| Pines del chip en el lienzo | `simulador.ui.circuito` (`MICRO`, cables, `ResolvedorCircuito`) |

Los 8 programas de ejemplo (`parpadeo`, `boton`, `contador`, `semaforo`,
`display`, `suma`, `potenciometro`, `interrupcion`) usan sólo instrucciones
reales de este AVR y se validan con **156 pruebas** (`mvn -B test`).

---

**Fuentes:** enunciado `docs/act.md` (PASO 1), `README.md` §2, manual
*AVR Instruction Set Manual* (DS40002198A), hoja de datos ATmega328P, y las
herramientas citadas por el curso (Tinkercad, Velxio, Wokwi).

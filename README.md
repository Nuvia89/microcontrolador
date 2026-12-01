# Simulador de un Controlador — Práctica 3

Simulador en **Java + JavaFX** de un microcontrolador, con interfaz de estilo
Tinkercad / Velxio / Wokwi: se colocan componentes (LED, botón, interruptor,
potenciómetro, resistencia, display), se conectan con cables a los pines del chip,
se escribe código en ensamblador y se ejecuta paso a paso viendo registros,
banderas, memoria y puertos en tiempo real.

## 1. Objetivo

Analizar, documentar, probar y reflexionar sobre la implementación de componentes
fundamentales de un controlador (**captura, escritura y procesamiento de señales**)
mediante simulaciones en Java, fortaleciendo la comprensión del funcionamiento
interno de los controladores.

## 2. Microcontrolador seleccionado: Microchip AVR ATmega328P

Se eligió el **ATmega328P** (el microcontrolador de la placa Arduino Uno) por tres
razones:

1. Es el modelo más cercano a los que usan Tinkercad, Velxio y Wokwi, de modo que
   lo que se practique aquí es transferible a esas herramientas.
2. Su arquitectura AVR es de 8 bits, de lectura-escritura, con conjunto de
   instrucciones reducido y bien documentado, ideal para simularlo de forma
   completa y comprensible.
3. Tiene tres puertos de E/S de 8 bits (PORTB, PORTC, PORTD) con registros
   **DDR** (dirección), **PORT** (salida) y **PIN** (entrada), lo que permite
   cubrir exactamente lo que pide la práctica: captura, escritura y procesamiento
   de señales.

La comparación completa frente a las otras cuatro opciones que ofrece el
enunciado (**PIC**, **SAM**, **STM32** y **8051**) está en
[`docs/justificacion_controlador.md`](docs/justificacion_controlador.md).

El simulador implementa un subconjunto representativo del set de instrucciones AVR
(LDI, MOV, ADD, SUB, AND, OR, EOR, INC, DEC, CP, CPI, desplazamientos, saltos
condicionales, IN/OUT, SBI/CBI, LDS/STS, JMP/RJMP/RCALL/RET, SEI/CLI/RETI y NOP),
el ciclo **fetch → decode → execute**, las banderas **Z, C, N, V** (y S, H),
las interrupciones externas (INT0) y de temporizador (Timer0), y el periférico
**ADC** para leer señales analógicas (potenciómetro).

## 3. Requisitos

- JDK 17 o superior (probado con OpenJDK 25).
- Maven 3.9 o superior.
- JavaFX: se descarga automáticamente desde Maven Central (`org.openjfx` 25.0.2);
  no hace falta instalarlo aparte.

En esta máquina Maven está en `~/.local/opt/apache-maven-3.9.16/bin`:

```bash
export PATH="$HOME/.local/opt/apache-maven-3.9.16/bin:$PATH"
```

## 4. Cómo ejecutar

| Acción | Comando |
|---|---|
| Compilar | `mvn compile` |
| Ejecutar las pruebas (unitarias, integración y sistema) | `mvn test` |
| Lanzar la interfaz gráfica | `mvn javafx:run` |
| Verificación rápida sin interfaz | `mvn -q test` |

### Ejemplos incluidos (ComboBox *Ejemplo:*)

| Ejemplo | Qué hace | Dónde se ve |
|---|---|---|
| Parpadeo (LED PB0) | Enciende y apaga un LED en bucle | LED de PB0 parpadeando |
| Botón (PD2 → LED PB1) | El botón controla el LED | Doble clic en el botón → LED de PB1 |
| Contador binario (PB0-PB3) | Cuenta 1 → 15 → 0 en binario | 4 LEDs marcando la cuenta (~0,7 s por valor) |
| **Semáforo (3 LEDs PB0-PB2)** | Fases roja, ámbar y verde con control independiente e intervalo | Un solo LED encendido por fase, ~2 s por fase, corre solo |
| **Contador 1-9 (display 7 seg)** | Cuenta 1, 2, … 9 y vuelve a 1 | Display de 7 segmentos (D0-D3 en PC0-PC3, COM a GND) |
| Suma (sin E/S) | 200 + 100 con acarreo en registros y SRAM | Pestañas DEPURACIÓN y Memoria |
| Potenciómetro (ADC2) | Lee el cursor por el ADC de 10 bits | Doble clic en el POT → `r18`/`r19` |
| Interrupción INT0 | El flanco en PD2 salta al vector y ejecuta el ISR | Consola con el salto y `RETI`; `r17 = 0x77` |

Cada ejemplo carga **su `.asm` y su circuito** al mismo tiempo: se elige en el
ComboBox, se pulsa **Ensamblar** y **Ejecutar**, y todo corre solo. Qué se ve en
consola, en el lienzo y en la depuración está documentado en
[`docs/reporte_salidas.md`](docs/reporte_salidas.md).

Ejecución de la utilidad de preguntas (usada por OpenCode):

```bash
java pregunta.java "mensaje con la pregunta"
```

## 5. Estructura del proyecto

```
microcontrolador/
├── pom.xml                  # Maven: JavaFX + JUnit 5
├── README.md
├── pregunta.java            # Utilidad de preguntas al usuario (PASO 1)
├── docs/                    # Documentación de la práctica (PASO 2, 4 y 5)
│   ├── act.md               # Enunciado de la práctica
│   ├── diseno.md            # Diagrama de clases, mapa de memoria, tabla de instrucciones
│   ├── pruebas.md           # Pruebas técnicas, de integración y de sistema
│   ├── evidencia_ejecucion.md  # Tabla línea de código → resultado (logger real)
│   ├── reporte_salidas.md   # Salidas de cada ejemplo y qué debe visualizarse
│   ├── justificacion_controlador.md  # ATmega328P frente a PIC/SAM/STM32/8051
│   ├── guia_capturas.md     # Escenarios para las capturas de pantalla
│   ├── prompts.md           # Prompts usados con IA
│   ├── PREGUNTAS.md         # Preguntas y respuestas del usuario
│   ├── entendimiento_codigo.md  # Explicación de puertos, almacenamiento y ALU
│   └── notas_para_reporte.md    # Material para el reporte (sin redactarlo)
└── src/
    ├── main/java/simulador/
    │   ├── controlador/     # Controlador: ciclo fetch-decode-execute, PC, reloj, interrupciones
    │   ├── puertos/         # PuertosEntradaSalida: PORT/DDR/PIN, ADC, INT0, Timer0
    │   ├── procesamiento/   # ProcesamientoSenales: ALU, banderas, filtrado de señales
    │   ├── almacenamiento/  # AlmacenamientoDatos: registros, SRAM, Flash, EEPROM
    │   ├── cpu/             # Instrucciones, decodificador y ensamblador
    │   ├── ui/              # Aplicación JavaFX (tema oscuro) y componentes
    │   └── util/            # Logger de ejecución y utilidades
    ├── main/resources/
    │   ├── tema/estilos.css # Única hoja CSS del proyecto
    │   └── ejemplos/        # Programas de ejemplo precargados
    └── test/java/simulador/ # Pruebas JUnit 5
```

## 6. Equipo

| Nombre | Matrícula |
|---|---|
| Yadid Asiel Soto Hernández | zS24006887 |
| Jose de Jesus Berman Islas | zS24006897 |
| Miguel Alejandro Damian Bumas | zS24021396 |

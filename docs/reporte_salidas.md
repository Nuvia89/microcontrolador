# Reporte de salidas y de lo que debe visualizarse — Simulador de microcontrolador (Práctica 3)

> Revisión hecha sobre las **pruebas preconstruidas** (los 8 programas del
> ComboBox y las suites JUnit) antes de la demo con el docente.
> Aquí queda: qué entra, qué sale, **qué debe verse en pantalla** y con qué
> prueba se comprueba cada cosa.

Comandos para la demo:

```bash
export PATH="$HOME/.local/opt/apache-maven-3.9.16/bin:$PATH"
mvn -B test                 # 156 pruebas, todas en verde
mvn -B javafx:run           # ventana del simulador
```

En la ventana: **Ejemplo:** (ComboBox de la barra superior) → elegir el
programa (carga el `.asm` **y** coloca su circuito) → **Ensamblar** →
**Ejecutar**. Los LEDs, el display y los cables del lienzo se actualizan solos
con cada instrucción.

---

## 1. Estado general: qué sí funciona

| # | Ejemplo | Entrada | Salida | Estado | Qué debe verse |
|---|---|---|---|---|---|
| 1 | `parpadeo.asm` | — | LED en **PB0** | **Funciona** | El LED se enciende y apaga en bucle; el cable PB0 alterna rojo (ALTO) / azul (BAJO); la consola crece; `CICLOS` sube. |
| 2 | `boton.asm` | Botón en **PD2** | LED en **PB1** | **Funciona** | Con el botón **suelto**, el LED apagado; al hacer **doble clic** sobre el botón, el LED se enciende. |
| 3 | `contador.asm` | — | **4 LEDs en PB0..PB3** | **Corregido** (antes no servía) | Cuenta binaria visible: los LEDs marcan 1, 2, 3, 4, 5… en binario, cada valor ~0,7 s. Ver §3.2. |
| 4 | `semaforo.asm` | — | **3 LEDs de colores en PB0..PB2** | **Nuevo** | Rojo → ámbar → verde, **un sólo LED encendido por fase**, ~2 s por fase, en bucle solo. Ver §3.3. |
| 5 | `display.asm` | — | **Display de 7 segmentos en PC0..PC3** | **Nuevo** | El display cuenta **1, 2, 3, … 9** y vuelve a 1 (nunca 0 ni letras). Ver §3.4. |
| 6 | `suma.asm` | — | Sin pines: registros y SRAM | **Funciona, sin E/S** | Ver §3.6: se ve en **DEPURACIÓN** (`r16 = 2C`, `r18 = 01`, `C = 1`) y en **Memoria** (`0x0100 = 2C`, `0x0101 = 01`). |
| 7 | `potenciometro.asm` | Potenciómetro en **PC2 (ADC2)** | `r18`/`r19` | **Funciona** | Doble clic en el POT para mover el cursor: el % cambia y los registros se actualizan (`ADCL`/`ADCH`, 0–1023). |
| 8 | `interrupcion.asm` | Botón en **PD2 (INT0)** | `r17 = 0x77` | **Funciona** | Al hacer doble clic aparece en consola el salto al vector `0x0001`, el `RETI`, y en DEPURACIÓN `r17 = 77`. |

### 1.1 Qué se corrigió en esta revisión

| Programa | Qué no servía | Corrección | Prueba que lo garantiza |
|---|---|---|---|
| `contador.asm` | Sólo contaba **en el registro r17** y terminaba en `NOP`: **nunca escribía PORTB**, por lo que los 4 LEDs del circuito quedaban apagados para siempre (el circuito del ejemplo sí los tenía cableados). | Reescrito: configura `DDRB = 0x0F`, escribe la cuenta con `OUT PORTB, r17`, envuelve en 4 bits (`ANDI 0x0F`) y se repite con retardo. | `SistemaTest.contadorBinarioSeEscribeEnPortB`, `CircuitoTest.ejemploContadorEnciendeLosLeds` |
| (no existía) | No había semáforo ni contador visible en display. | Nuevos `semaforo.asm` y `display.asm` con su circuito en el ComboBox. | `SistemaTest.semaforoCambiaDeFaseConIntervalo`, `SistemaTest.displayCuentaDelUnoAlNueve`, `CircuitoTest.ejemploSemaforoEnciendeUnLedPorFase`, `CircuitoTest.ejemploDisplayMuestraElDigito` |
| `EjecutorConsola` | La bitácora de evidencia no incluía los programas nuevos y el Anexo A en LaTeX se generaba a mano. | Ahora genera **los dos archivos** (`docs/evidencia_ejecucion.md` y `docs/reporte/anexo_evidencia.tex`) con 8 escenarios y 102 filas reales. | `java -cp target/classes simulador.util.EjecutorConsola` |

---

## 2. Mapa de salidas y entradas (a qué pin va cada cosa)

| Pin del ATmega328P | Componente del lienzo | Dirección | Programa que lo usa |
|---|---|---|---|
| PB0 | LED rojo / LED simple | Salida | `semaforo` (fase roja), `parpadeo`, `contador` (bit 0) |
| PB1 | LED amarillo / LED simple | Salida | `semaforo` (fase ámbar), `boton`, `contador` (bit 1) |
| PB2 | LED verde / LED simple | Salida | `semaforo` (fase verde), `contador` (bit 2) |
| PB3 | LED simple | Salida | `contador` (bit 3) |
| PC0..PC3 | Display 7 seg · D0..D3 (decodificador hex) | Salida | `display` |
| PC2 | Potenciómetro · cursor (canal **ADC2**) | Entrada analógica | `potenciometro` |
| PD2 | Botón | Entrada digital | `boton`, `interrupcion` |
| PD3 | Interruptor | Entrada digital | ejemplo manual de la guía (escenario 10) |
| COM del display | GND | Alimentación | `display` (si COM no está en GND, la consola avisa y el display queda apagado) |

Registros que se manipulan: **DDRx** (dirección 1=salida), **PORTx** (valor
escrito / pull-up), **PINx** (nivel leído). Eso es exactamente
*captura → escritura → procesamiento de señales* del objetivo de la práctica.

---

## 3. Detalle de cada salida y qué debe visualizarse

### 3.1 Semáforo con control independiente — `semaforo.asm` (nuevo)

* **Pines:** PB0 = LED **rojo**, PB1 = LED **amarillo**, PB2 = LED **verde**
  (cada uno con su propio GND; los tres colores se dibujan en el lienzo).
* **Control independiente:** cada fase se escribe con `LDI` + `OUT PORTB`
  (`0x01`, `0x02`, `0x04`), así que sólo hay **un bit en alto por fase**.
* **Intervalos:** `RCALL retardo` → bucle anidado `LDI/DEC/BRNE` de
  **≈1260 instrucciones por fase** (≈2 s con la ejecución continua de la
  ventana, que corre a 625 instrucciones/s).
* **Qué debe verse:**
  1. Al pulsar **Ejecutar**, se enciende el **LED rojo** (PB0) y se mantiene.
  2. Pasados ~2 s se apaga el rojo y se enciende el **amarillo** (PB1).
  3. Luego el **verde** (PB2) y regresa al rojo: ciclo infinito, solo.
  4. En la consola: `OUT 0x05, r16 → PORTB ← 0x01 / 0x02 / 0x04` cada ~1260 filas.
  5. En DEPURACIÓN: `PORTB` cambia y `CICLOS` no deja de subir; el programa
     **nunca se detiene** (no hay error de CPU).
* **Prueba automática:** `SistemaTest.semaforoCambiaDeFaseConIntervalo`
  verifica la secuencia `0x01 → 0x02 → 0x04 → 0x01…`, que cada fase dure ≥500
  instrucciones y que `bitCount == 1`; `CircuitoTest.ejemploSemaforoEnciendeUnLedPorFase`
  verifica que en el lienzo sólo el LED de la fase activa esté encendido.

### 3.2 Contador binario de E/S — `contador.asm` (corregido)

* **Pines:** PB0..PB3 como salida (`DDRB ← 0x0F`), 4 LEDs en el circuito.
* **Programa:** `INC r17 → ANDI r17,0x0F → OUT PORTB,r17 → RCALL retardo`.
* **Qué debe verse (tabla de la salida):**

| Cuenta (`r17`) | `PORTB` | LED encendidos |
|---|---|---|
| 1 | 0x01 | PB0 |
| 2 | 0x02 | PB1 |
| 3 | 0x03 | PB0, PB1 |
| 5 | 0x05 | PB0, PB2 |
| 15 | 0x0F | los cuatro |
| 0 | 0x00 | ninguno (luego vuelve a 1) |

  Cada valor dura ~0,7 s; los LEDs cambian de a uno, en orden binario.
* **Prueba automática:** `SistemaTest.contadorBinarioSeEscribeEnPortB`
  (DDRB = 0x0F y la secuencia avanza de a uno sin pasar de 0x0F) y
  `CircuitoTest.ejemploContadorEnciendeLosLeds` (con cuenta 5: encendidos
  PB0 y PB2, apagados PB1 y PB3).

### 3.3 Entrada de datos: botón e interruptor

* **Botón (PD2):** con `boton.asm` el LED de PB1 sigue al botón
  (**doble clic** = pulsar/soltar). Prueba: `SistemaTest.botonControlaLed`.
* **Interruptor (PD3):** con el pull-up activo (`PORTD bit 3 = 1`) la red está
  en alto; al cerrarlo va a GND. Prueba: `CircuitoTest.interruptorCerradoUneRedes`.

### 3.4 Contador visible del 1 al 9 en display de 7 segmentos — `display.asm` (nuevo)

* **Pines:** PC0..PC3 como salida → **D0..D3** del módulo decodificador, y
  **COM → GND**.
* **Qué debe verse:**
  1. El display muestra **1** y lo mantiene ~0,7 s.
  2. Sube 2, 3, 4, … hasta **9** y regresa a **1** (no muestra 0 ni A–F,
     porque `CPI r17, 10` reinicia la cuenta).
  3. La etiqueta del componente dice `DISPLAY 1` / `→ PC0`.
  4. Si COM **no** está en GND, la consola avisa
     `ADVERTENCIA: DISPLAY 1 no funciona: el terminal COM no está en GND.`
* **Prueba automática:** `SistemaTest.displayCuentaDelUnoAlNueve` (secuencia
  exacta 1..9 → 1) y `CircuitoTest.ejemploDisplayMuestraElDigito`
  (el dígito dibujado coincide con `PORTC` en 1, 5 y 9).

### 3.5 Entrada analógica — `potenciometro.asm`

* PC2 = canal ADC2, `ADMUX/ADCSRA` con `LDS/STS` (están fuera del rango de
  `IN/OUT`, igual que en el AVR real).
* **Qué debe verse:** doble clic en el POT (0 → 25 → 50 → 75 → 100 %), y en
  DEPURACIÓN `r18` (ADCL) / `r19` (ADCH) cambiando entre 0 y 1023.

### 3.6 Salidas sin componente en el lienzo — `suma.asm`

No hay pines involucrados: el resultado **no** se ve en el circuito. Se ve en:

1. **DEPURACIÓN → REGISTROS:** `r16 = 2C` (200+100 = 300, byte bajo),
   `r18 = 01` (byte alto por el acarreo).
2. **DEPURACIÓN → BANDERAS:** `C = 1`, `H = 1`, `V = 1`, `S = 1`.
3. **DEPURACIÓN → MEMORIA:** en `0x0100 = 2C` y `0x0101 = 01`.
4. **Consola:** `STS 0x0100, r16 → [0x0100] ← 0x2C` y
   `ADD r16, r17 → 0x2C … C=1`.

Si el docente espera “ver algo en el circuito”, hay que decirle que este
ejemplo es de **almacenamiento**, no de E/S: use `Parpadeo`, `Contador`,
`Semáforo` o `Display` para ver salidas físicas.

---

## 4. Qué se ve en cada zona de la pantalla

| Zona de la ventana | Contenido esperado |
|---|---|
| **Paleta (izquierda)** | LED, BOTÓN, INTERRUPTOR, POTENCIÓMETRO, RESISTENCIA, DISPLAY 7 seg, VCC, GND. |
| **Editor** | El `.asm` del ejemplo cargado; la lista **ERRORES** vacía tras «Ensamblar». |
| **Listado (pestaña inferior)** | Direcciones, palabras de 16 bits y símbolos (`ciclo`, `retardo`, `handler`…). |
| **Lienzo (centro)** | El circuito del ejemplo: LEDs encendiéndose/apagándose según el programa, display mostrando el dígito, cables en **rojo** (nivel alto), **azul** (bajo) o **gris** (flotante), etiquetas `→ PIN`. |
| **Consola de ejecución** | Una línea por instrucción: `PC=0x0004  0xB905  OUT 0x05, r16  →  PORTB ← 0x01 (00000001)`; antes, `=== Ensamblaje correcto: N palabras ===`. |
| **DEPURACIÓN (derecha)** | `PC`, `CICLOS`, registros modificados en azul, banderas SREG, memoria y símbolos. |
| **Barra de estado** | `▶ Ejecutando… (10 pasos/cuadro)` al correr, `⏸ Pausado en PC=0xXXXX` en pausa, `■ CPU detenida: …` si hay error (no debe pasar en los 8 ejemplos). |

---

## 5. Correspondencia requisito → pruebas (156 en verde)

| Requisito de la práctica | Dónde se prueba |
|---|---|
| Captura de señales (entrada) | `PuertosEntradaSalidaTest` (26), `SistemaTest.botonControlaLed`, `potenciometroALosRegistros` |
| Escritura de señales (salida) | `PuertosEntradaSalidaTest.pinDeSalida`, `ControladorIntegracionTest.outEscribePuerto`/`cbiSbi` |
| **Semáforo con control independiente e intervalos** | `SistemaTest.semaforoCambiaDeFaseConIntervalo`, `CircuitoTest.ejemploSemaforoCableaTresLedsDeColores`, `CircuitoTest.ejemploSemaforoEnciendeUnLedPorFase` |
| **Entrada/salida: contador binario visible** | `SistemaTest.contadorBinarioSeEscribeEnPortB`, `CircuitoTest.ejemploContadorEnciendeLosLeds` |
| **Contador visible 1..9 en display** | `SistemaTest.displayCuentaDelUnoAlNueve`, `CircuitoTest.ejemploDisplayMuestraElDigito` |
| Procesamiento de señales (ALU y filtros) | `ProcesamientoSenalesTest` (28) |
| Almacenamiento de datos | `AlmacenamientoDatosTest` (17) |
| Clase controlador (ciclo, pila, interrupciones) | `ControladorIntegracionTest` (27) |
| Los 8 programas incluidos ensamblan | `SistemaTest.losProgramasIncluidosSeEnsamblan` |
| Editor de circuito lee conexiones reales | `CircuitoTest` (15) |
| **Total** | **156 pruebas, 0 fallos** (`mvn -B test`) |

---

## 6. Evidencia de ejecución

```bash
mvn -q compile
java -cp target/classes simulador.util.EjecutorConsola
```

Genera con la bitácora **real** del `LoggerEjecucion` (ningún dato manual):

* `docs/evidencia_ejecucion.md` → **8 escenarios, 102 filas**;
* `docs/reporte/anexo_evidencia.tex` → el mismo Anexo A en LaTeX (se genera
  solo, por eso siempre coincide con el `.md`).

Escenarios: `parpadeo`, `contador`, `semaforo`, `display`, `suma`, `boton`,
`potenciometro`, `interrupcion`.

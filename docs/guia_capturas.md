# Guía de capturas de pantalla — Simulador de microcontrolador (Práctica 3)

> **17 capturas** (16 escenarios principales + 1 opcional) con el paso a paso
> exacto. **Las capturas las toma el equipo** (no se generan ni se simulan):
> ejecuta la ventana, sigue los pasos y guarda la imagen en
> `docs/capturas/NN-nombre.png`.
>
> Lanzar la aplicación:
> ```bash
> export PATH="$HOME/.local/opt/apache-maven-3.9.16/bin:$PATH"
> mvn -B javafx:run
> ```
> Los 6 programas de ejemplo están en `src/main/resources/ejemplos/*.asm` y se
> cargan con el **ComboBox «Ejemplo:»** de la barra superior: carga el `.asm`
> en el editor **y** coloca automáticamente su circuito en el lienzo.

| # | Captura | Qué debe verse |
|---|---|---|
| 01 | `ventana-principal` | Ventana completa en tema oscuro, con paleta y circuito |
| 02 | `ensamblar-parpadeo` | Ensamblaje correcto y listado |
| 03 | `error-ensamblaje` | Lista de errores en rojo |
| 04 | `paso-a-paso` | Primer paso y registro resaltado |
| 05 | `ejecucion-continua` | LED parpadeando en el lienzo y consola llenándose |
| 06 | `paleta-colocar` | Modo colocación desde la paleta |
| 07 | `cablear-led-pb0` | Cable trazado de PB0 al ánodo del LED |
| 08 | `advertencia-alimentacion` | LED sin cable: advertencia en la consola |
| 09 | `boton-pd2` | LED de PB1 al pulsar el botón (doble clic) |
| 10 | `interruptor-pd3` | Estado alto/bajo del interruptor |
| 11 | `potenciometro-adc2` | Valor 0–1023 del potenciómetro (doble clic) |
| 12 | `display-7-segmentos` | Dígito hexadecimal en el display |
| 13 | `zoom-lienzo` | Zoom +/− y scroll del lienzo |
| 14 | `cambio-ejemplo-confirmacion` | Diálogo al cambiar de ejemplo con lienzo modificado |
| 15 | `depuracion-registros-banderas` | r0–r31 y banderas SREG |
| 16 | `interrupcion-int0` | ISR en el vector 1 al pulsar el botón |
| 17 | `reinicio-cpu` (opcional) | PC, SP y registros de vuelta al estado inicial |

---

## 01 · Ventana principal (estado inicial)

1. Lanza `mvn -B javafx:run`.
2. Espera a que aparezca la ventana *«Simulador de Microcontrolador ·
   ATmega328P · Práctica 3»*.

**Debe verse:** barra superior con el ComboBox *Ejemplo:* y los botones
*Ensamblar / Ejecutar / Pausar / Paso a paso / Reiniciar / Limpiar consola*;
a la izquierda el panel **Componentes** (paleta) y el editor con `parpadeo.asm`
precargado; al centro el **lienzo del circuito** con el chip ATmega328P, un
LED cableado a PB0 y su GND (ejemplo precargado) más la barra de zoom
(+/−/100 %); a la derecha **DEPURACIÓN**; abajo las pestañas *Consola de
ejecución* / *Listado* y la barra de estado azul.

---

## 02 · Ensamblar `parpadeo.asm`

1. ComboBox *Ejemplo:* → **Parpadeo (LED PB0)** (si preguntado, acepta).
2. Pulsa **Ensamblar**.

**Debe verse:** la lista *ERRORES* vacía, el mensaje *«✓ Programa ensamblado y
cargado…»* en la barra de estado, *«6 palabras · inicio 0x0000»* junto a la
barra, la consola con `=== Ensamblaje correcto: 6 palabras cargadas en la
Flash ===` y el listado, y la pestaña **Símbolos** con `ciclo = 0x0002`.

---

## 03 · Error de ensamblaje

1. En el editor escribe una línea inválida, por ejemplo:
   ```asm
       LDI  r16, 0x01
       MNEMONICO_RARO r16
   ```
2. Pulsa **Ensamblar**.

**Debe verse:** la lista *ERRORES* con una línea en rojo
`Línea 2: …`, barra de estado roja *«✗ Ensamblaje fallido: 1 error(es)…»* y
**no** se carga nada (si luego pulsas Ejecutar, re-ensambla y vuelve al error).

---

## 04 · Paso a paso

1. ComboBox → **Parpadeo (LED PB0)** y pulsa **Ensamblar**.
2. Pulsa **Paso a paso** una sola vez.

**Debe verse:** en *Consola de ejecución* la primera línea
`PC=0x0000  0xE001  LDI r16, 0x01  →  r16 ← 0x01`; en *DEPURACIÓN*
**r16** resaltado en azul (registro modificado), `PC: 0000`, `CICLOS: 0` → 1 y
las banderas en 0.
3. Repite 2–3 veces más y vuelve a capturar: verás avanzar `PC`, `CICLOS` y el
   LED de PB0 encenderse al llegar al `OUT PORTB, r16`.

---

## 05 · Ejecución continua

1. Con `parpadeo.asm` ensamblado, pulsa **Ejecutar**.
2. Deja correr 2–3 segundos.

**Debe verse:** el LED del **lienzo** (cableado a PB0) encendiéndose y
apagándose, su cable cambiando de rojo (ALTO) a azul (BAJO), la consola
llenándose de líneas, `CICLOS` subiendo rápidamente y la barra con
*«▶ Ejecutando… (10 pasos/cuadro)»*.
3. Pulsa **Pausar** y captura de nuevo: la consola deja de crecer y la barra
   muestra *«⏸ Pausado en PC=0x000X»*.

---

## 06 · Colocar un componente desde la paleta

1. En el panel **Componentes** haz **clic** en *● LED*.
2. Mueve el ratón al lienzo (se ve un fantasma ámbar siguiendo al cursor) y
   haz **clic** para colocarlo.

**Debe verse:** el LED nuevo en el lienzo con su etiqueta `LED 2` / `sin cable`
en ámbar, seleccionado con contorno turquesa, y la pista de ayuda
*«Modo colocación: «LED» — haz clic en el lienzo para colocarlo (Esc cancela)»*.
3. Alternativa: **arrastra** la ficha *◉ BOTÓN* desde la paleta hasta el
   lienzo y suéltala (drag & drop). Captura también ese componente colocado.

---

## 07 · Cablear un LED a PB0 a mano

1. ComboBox → **Parpadeo (LED PB0)** para partir del ejemplo, o coloca un LED
   y un GND como en 06.
2. Haz **clic en el terminal del ánodo (A)** del LED (punto pequeño) y luego
   **clic en el pin `PB0`** del chip: se dibuja el cable.
3. Haz **clic en el terminal K** del LED y luego en **GND**.

**Debe verse:** los dos cables dibujados (rojo si la red está en alto, azul si
está en bajo, gris si flota), los terminales pasando de grises a blancos al
cablearse y la etiqueta del LED cambiando a `LED 1` / `→ PB0`. Arrastra un
componente para ver que el cable lo sigue.

---

## 08 · Advertencia de alimentación (LED sin cable)

1. Como en 06, coloca un LED **sin cablear** el ánodo a ningún pin.
2. Pulsa **Ejecutar** (o cualquier paso).

**Debe verse:** en la *Consola de ejecución* un aviso
`ADVERTENCIA: LED 2 no funciona: el ÁNODO no tiene fuente…` (aparece una sola
vez aunque sigas ejecutando), el LED apagado y su etiqueta `sin cable` en
ámbar. Conecta después el ánodo a un pin en salida 1 y el cátodo a GND: el
aviso desaparece (usa **Limpiar consola** para vaciarla) y el LED enciende.

---

## 09 · Botón momentáneo en PD2 controla un LED

1. ComboBox → **Botón (PD2 → LED PB1)** → **Ensamblar** → **Ejecutar**.
2. **Doble clic** sobre el **BOTÓN** del lienzo para pulsarlo.

**Debe verse:** el botón cambia de color al pulsarse, mientras está pulsado el
LED de **PB1** queda encendido y el cable del botón en rojo; al volver a hacer
doble clic (soltar), el LED se apaga. La etiqueta del botón dice `BOTÓN 1` /
`→ PD2`.

---

## 10 · Interruptor en PD3

1. Pega en el editor:
   ```asm
           SBI  DDRB, 2          ; PB2 salida
           CBI  DDRD, 3          ; PD3 entrada
   loop:   IN   r16, PIND
           SBRS r16, 3
           RJMP apagado
           SBI  PORTB, 2
           RJMP loop
   apagado:CBI  PORTB, 2
           RJMP loop
   ```
   (o carga **Interrupción INT0** y usa su botón; aquí se muestra el
   interruptor: colócalo desde la paleta, cablea un lado a GND y el otro a
   **PD3**).
2. **Ensamblar** → **Ejecutar** → **doble clic** en el **INTERRUPTOR**.

**Debe verse:** el interruptor abre/cierra (palanca turquesa al cerrar), el
cable PD3 pasando de rojo (pull-up, alto) a azul (GND, bajo) y el LED PB2
cambiando en consecuencia.

---

## 11 · Potenciómetro en el canal ADC2

1. ComboBox → **Potenciómetro (ADC2)** → **Ensamblar** → **Ejecutar**.
2. **Doble clic** en el **POTENCIÓMETRO** para subir el cursor de 25 % en
   25 % (0 → 25 → … → 100 % → 0).

**Debe verse:** el porcentaje bajo el potenciómetro cambiando, el cursor
turquesa moviéndose; junto a él la etiqueta `POT 1` / `→ PC2`; en *DEPURACIÓN*
los registros `r18` (ADCL) y `r19` (ADCH) cambiando de valor y resaltados en
azul. Captura con un valor intermedio (por ejemplo 75 % ≈ 767/1023).

---

## 12 · Display de 7 segmentos

1. Pega:
   ```asm
           LDI  r16, 0x05
           OUT  DDRC, r16
   loop:   OUT  PORTC, r16
           RJMP loop
   ```
2. Coloca un **DISPLAY** desde la paleta: cablea **COM → GND** y
   **D0..D3 → PC0..PC3**.
3. **Ensamblar** → **Ejecutar**.

**Debe verse:** el display mostrando el dígito **5** en rojo (sobre el fondo
negro de la caja) y la etiqueta `DISPLAY 1` / `→ PC0`. Sin COM en GND aparece
en consola `ADVERTENCIA: DISPLAY 1 no funciona: el terminal COM no está en GND`.
3. Cambia el inmediato a `0x0A`, re-ensambla y captura otra vez: debe mostrar
   la letra **A** hexadecimal.

---

## 13 · Zoom y scroll del lienzo

1. Pulsa el botón **+** de la barra *Circuito:* 2–3 veces (o Ctrl + rueda).
2. Desplaza el lienzo con las barras de scroll / arrastrando con la rueda.

**Debe verse:** el circuito ampliado (hasta 200 %) sin que se corte nada: la
ventana muestra barras de scroll y el texto inferior no desborda; el botón
**100 %** vuelve al tamaño original. Captura también al 50 % (**−**).

---

## 14 · Cambiar de ejemplo con el lienzo modificado

1. Con el circuito de **Parpadeo** cargado, modifica algo (mueve o añade un
   componente, o cablea algo).
2. ComboBox *Ejemplo:* → elige **Contador binario (PB0-PB3)**.

**Debe verse:** el diálogo *«Reemplazar circuito — El lienzo tiene cambios sin
guardar»* con los botones Aceptar/Cancelar. Captura el diálogo; luego pulsa
**Cancelar**: se conserva el circuito y la barra dice *«Carga de ejemplo
cancelada: se conserva tu circuito»*. Repite y pulsa **Aceptar**: el editor
carga `contador.asm` y el lienzo muestra los 4 LEDs en PB0–PB3.

---

## 15 · Depuración: registros y banderas

1. ComboBox → **Suma (sin E/S)** → **Ensamblar** → **Paso a paso** hasta la
   línea `ADD r16, r17` (200 + 100 = 300).

**Debe verse:** en *REGISTROS (r0–r31)* el recuadro **r16** con fondo azul
(clase `modificado`) y el valor `2C`; en *BANDERAS (SREG)* encendidas
**C = 1**, **H = 1**, **V = 1** y **S = 1**, el resto apagadas, y el campo
`SREG: 0x..` de *ESTADO DE LA CPU* coincidiendo.
2. Selecciona la pestaña **Memoria** (volcado hex desde 0x0100 con los bytes
   `2C 01 …`) y luego **Símbolos** (`ciclo = 0x0002`, etiquetas `.equ`).

---

## 16 · Interrupción INT0

1. ComboBox → **Interrupción INT0** → **Ensamblar** → **Ejecutar**.
2. Espera a que el bucle esté en marcha y haz **doble clic** en el **BOTÓN**
   (PD2) para generarlo.

**Debe verse:** en la consola una línea de interrupción (salto al vector
`0x0001`), el `RETI` de vuelta, y en *DEPURACIÓN* el registro **r17 = 77**
que escribió el manejador. La pestaña **Símbolos** muestra
`handler = 0x0001` (vector colocado con `.org 1`).

---

## 17 (opcional) · Reinicio de la CPU

1. Con cualquier programa en marcha, pulsa **Reiniciar**.

**Debe verse:** la consola con `=== Reinicio de la CPU ===`, `PC: 0000`,
`SP: 08FF`, `CICLOS: 0`, todos los registros en `00` y el LED del lienzo
apagado; luego **Limpiar consola** deja la consola vacía.

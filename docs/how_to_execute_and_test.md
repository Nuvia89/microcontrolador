# Cómo ejecutar y probar todo el proyecto — Simulador de microcontrolador (Práctica 3)

> **Objetivo**: compilar, lanzar la interfaz JavaFX, generar la bitácora de ejecución,
> correr todas las pruebas y verificar que la UI funciona con buen contraste.

---

## 0. Preparación del entorno (una sola vez por sesión)

```bash
export PATH="$HOME/.local/opt/apache-maven-3.9.16/bin:$PATH"
export DISPLAY=:0          # ventana gráfica
```

---

## 1. Compilar el proyecto

```bash
cd /home/phanruki/Documents/code/microcontrolador
mvn -B compile
```

*Resultado esperado*: `BUILD SUCCESS` y carpeta `target/classes` con los archivos `.class`.

---

## 2. Lanzar la interfaz JavaFX (UI)

```bash
mvn -B javafx:run
```

Se abre la ventana con título **"Simulador de Microcontrolador · ATmega328P · Práctica 3"**.
Verifica:
- Fondo oscuro `#121212`.
- Paneles `#252526`, texto blanco.
- Paleta de componentes a la izquierda, editor de ensamblador, **lienzo del
  circuito interactivo** (chip ATmega328P + componentes colocados por el
  ejemplo) y panel de depuración.
- Barra superior con el ComboBox de ejemplos y botones Ensamblar, Ejecutar,
  Pausar, Paso a paso, Reiniciar, Limpiar consola.

Si no aparece, revisa que `DISPLAY` esté definido y que el puerto X11 esté disponible.

---

## 3. Generar la evidencia de ejecución (bitácora real)

```bash
mvn -B compile
java -cp target/classes simulador.util.EjecutorConsola
```

El comando crea/actualiza **`docs/evidencia_ejecucion.md`** con **8 escenarios**
(parpadeo, contador, semáforo, display, suma, botón, potenciómetro, interrupción)
y **102 filas** de registro real (PC, palabra, detalle), y también el Anexo A
del reporte **`docs/reporte/anexo_evidencia.tex`** con los mismos datos.

---

## 4. Ejecutar todas las pruebas (unitarias, integración y sistema)

```bash
mvn -B test
```

**Salida esperada**:

```
[INFO] Tests run: 156, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Las 7 suites son:
- `ProcesamientoSenalesTest` – 28
- `AlmacenamientoDatosTest` – 17
- `PuertosEntradaSalidaTest` – 26
- `EnsambladorDecodificadorTest` – 31
- `ControladorIntegracionTest` – 27
- `SistemaTest` – 12
- `CircuitoTest` (editor de circuito) – 15

---

## 5. Verificar la UI (pasos rápidos)

1. **Ensamblar** `parpadeo.asm` → lista de errores vacía, mensaje *«✓ Programa ensamblado...»*.
2. **Paso a paso** → consola muestra primera instrucción, r16 marcado como modificado en el panel de depuración.
3. **Ejecutar** → el LED cableado a PB0 parpadea en el lienzo, consola llena, barra *«▶ Ejecutando… (10 pasos/cuadro)»*.
4. **Pausar** → consola deja de crecer, barra *«⏸ Pausado en PC=…»*.
5. **Reiniciar** → estado vuelve a `PC=0`, `SP=0x8FF`, banderas 0, consola *«=== Reinicio de la CPU ===»*.
6. **Ejemplos de la demo** (ComboBox *Ejemplo:*): *Semáforo (3 LEDs PB0-PB2)*
   → rojo/ámbar/verde alternando solos; *Contador binario (PB0-PB3)* → 4 LEDs
   marcando la cuenta; *Contador 1-9 (display 7 seg)* → el display cuenta 1..9.
   Qué debe verse en cada caso: `docs/reporte_salidas.md`.

---

## 6. Documentación

Todos los pasos y resultados están descritos en los archivos Markdown dentro de `docs/`:
- `how_to_execute_and_test.md` (este documento).
- `diseno.md`, `pruebas.md`, `guia_capturas.md`, `entendimiento_codigo.md`,
  `notas_para_reporte.md`, `PREGUNTAS.md`, `prompts.md`, `evidencia_ejecucion.md`,
  `act.md`, `act.md` (resumen de la práctica).

---

## 7. Contraste de la UI (mejorado)

La paleta sigue siendo oscura (`#121212` fondo, `#252526` paneles),
pero se ajustaron los tamaños de fuente y los colores de texto para que sea más
legible:

| Elemento | Antes | Ahora |
|---|---|---|
| Fuente base | 13 px | **14 px** |
| Título | 15 px | **16 px** |
| Subtítulo | 12 px | **13 px** |
| Texto etiqueta | 11 px | **12 px** |

En `.css` se añadieron reglas de mayor contraste (textos blancos sobre fondos
oscuros, bordes claros en botones, resaltados rojos en error). El tema sigue
solo en `src/main/resources/tema/estilos.css`.

---

## 8. Reproducir sin JavaFX (headless)

```bash
mvn -B compile
java -cp target/classes simulador.util.EjecutorConsola
```

Esto genera la bitácora sin necesidad de una ventana gráfica.

---

¡Listo! Con estos comandos puedes compilar, lanzar la UI, generar la bitácora,
ejecutar las pruebas y verificar el editor de circuito interactivo. Cuando quieras pasar
a la Fase 8 (reporte PDF), responde a la pregunta pendiente en `docs/PREGUNTAS.md`
y confirma que el proyecto está completo.

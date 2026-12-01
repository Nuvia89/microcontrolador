# Notas para el reporte — Simulador de microcontrolador (Práctica 3)

> PASO 5 (reflexión) y base para el reporte Fase 8.

---

## 1. Por qué desarrollé un simulador

1. **Comprender el funcionamiento interno**: al implementar cada instrucción y cada registro, tuve que estudiar el manual del AVR (DS40002198A) y traducirlo a Java, lo que me permitió ver cómo se combinan los bits para formar la palabra de máquina y cómo se actualizan las banderas de SREG.

2. **Aplicar conceptos de bajo nivel**: el simulador obliga a usar conceptos como **fetch‑decode‑execute**, **push/pop de pila**, **interrupciones**, **acceso a memoria** y **acceso a puertos I/O**, que son esenciales para cualquier programador que quiera entender cómo funciona un microcontrolador real.

3. **Desarrollo de herramientas de depuración**: el panel de depuración con registros, banderas, volcado de memoria y símbolos es esencial para depurar en un entorno real; al implementarlo, aprendí a estructurar una vista que muestre el estado sin necesidad de hardware.

4. **Trabajo en equipo**: dividir el proyecto en paquetes (controlador, puertos, procesamiento, almacenamiento) permitió que cada miembro se enfocara en una parte concreta, facilitando la integración y la prueba.

---

## 2. Decisiones de arquitectura y diseño

### 7.1 Paquetes y responsabilidad

| Paquete | Responsabilidad |
|---|---|
| `controlador` | Gestión del ciclo de vida, fetch‑decode‑execute, interrupciones, reloj, bitácora. |
| `puertos` | Modelado de pines, DDR, PORT, ADC, timers, interrupciones, observadores. |
| `almacenamiento` | Flash, registros, E/S mapeada, SRAM, EEPROM. |
| `procesamiento` | ALU (suma/resta lógicas, banderas), operaciones de desplazamiento y rotación. |
| `cpu` | Decodificación, instrucciones, opcodes, ensamblador. |
| `ui` | Interfaz gráfica JavaFX: ventana principal, editor de circuito interactivo (`ui.circuito`), depuración, consola. |
| `util` | Helpers (Hex, Logger, EjecutorConsola). |

### 7.2 Modelo de señales (push)

- El usuario **empuja** una señal externa (botón, interruptor, potenciómetro) mediante `escribirSenalExterna` / `escribirSenalAnalogica`, que es lo que hace `ResolvedorCircuito` al analizar las redes del circuito cableado.
- `PuertosEntradaSalida` **avisa** a los observadores (p.ej. el editor de circuito) cada vez que cambia algo.
- `ResolvedorCircuito` **lee** los puertos, calcula el nivel de cada red y **repinta** el lienzo (`Lienzo.pintar()`). No hay hilos ni timers; la UI se actualiza sólo cuando hay cambios reales.

### 7.3 Bitácora de ejecución

- Cada paso se registra como `LoggerEjecucion.Entrada` (ciclo, PC, palabra, instrucción, detalle).
- `EjecutorConsola` lee la bitácora y genera `docs/evidencia_ejecucion.md` (y el Anexo A del reporte) con **8 escenarios** y **102 filas reales**.
- No se simulan capturas; el usuario debe proporcionar todas las imágenes.

### 7.4 Pruebas

- **Unitarias**: 4 suites (102 pruebas) que cubren cada capa (ALU, almacenamiento, puertos, ensamblador); con integración (27), sistema (12) y circuito (15) suman **156 pruebas**.
- **Integración**: `ControladorIntegracionTest` prueba la interacción completa.
- **Sistema**: `SistemaTest` verifica el comportamiento completo con los **8 programas de ejemplo** (incluidos semáforo y display 1-9).
- **Circuito**: `CircuitoTest` (15 pruebas) verifica el editor: LED que sigue a PORTB, botón leído en PIND, potenciómetro por ADC, advertencias de alimentación y los circuitos de los 8 ejemplos. **Total: 156 pruebas, 0 fallos.**

### 7.5 Correcciones basadas en pruebas

| Nº | Problema | Corrección |
|---|---|---|
| 1 | `registroOrigen` perdía bit 9 → `r16`–`r31` se leían mal | Helper `registroOrigen()` con `(((p >> 9) & 1) << 4) \| (p & 0x0F)` |
| 2 | Máscara `0xFF00` en unoperando → aceptaba registros fuera de rango | Cambiada a `0xFE00` (bit 8 es el MSB de Rd) |
| 4 | `ResultadoEnsamblaje.inicio` siempre 0 | Se guarda la dirección real tras `.org` o cálculo automático |
| 5 | `LDS/STS` avanzaba PC en 1 → error de 2 palabras | `pc += 2` para instrucciones de 2 palabras |
| 6 | Literales sin `_` no se aceptaban | Se eliminan `_` antes de parsear |
| 7 | `SBI/CBI` permitían direcciones fuera de rango | Máscara `0xFF00` limita A a ≤ 0x1F |

---

## 8. Herramientas y flujo de trabajo

1. **Maven 3.9.16** (PATH exportado) → `mvn -B test` → 156 pruebas verdes.
2. **JavaFX 25.0.2** → UI oscura (CSS único) con 17 escenarios de captura.
3. **EjecutorConsola** → genera `docs/evidencia_ejecucion.md` sin intervención manual.
4. **pregunta.java** → permite preguntar al usuario y registrar dudas en `docs/PREGUNTAS.md`.
5. **Documentación**: `act.md`, `prompts.md`, `PREGUNTAS.md`, `evidencia_ejecucion.md`, `diseno.md`, `pruebas.md`, `guia_capturas.md`, `entendimiento_codigo.md`, `notas_para_reporte.md`, `reporte_salidas.md`, `justificacion_controlador.md`.

---

## 9. Estado actual

- **Código**: compilado, todas las pruebas pasan (`mvn -B test` → 0 % de fallos).
- **UI**: se abre con la paleta de componentes, el editor de ensamblador, el **lienzo del circuito interactivo** (colocar, cablear, mover, zoom; ejemplo precargado) y el panel de depuración; el tema oscuro está aplicado a pestañas, consola y memoria.
- **Documentación**: todos los archivos en `docs/` están completos, con los 17 escenarios de captura y la tabla de evidencia de ejecución (102 filas).
- **Próximos pasos**: ejecutar `java pregunta.java "El proyecto está listo para el reporte"` y, tras la confirmación del usuario, generar el reporte Fase 8 (PDF con portada, introducción, evidencia, reflexiones y notas).

---

## 10. Checklist de finalización

- [x] `pom.xml` con JavaFX 25.0.2, JUnit 5.11.4, Maven plugin `javafx:run`.
- [x] `README.md`, `.gitignore`, `pregunta.java`.
- [x] Clases obligatorias (`Controlador`, `PuertosEntradaSalida`, `ProcesamientoSenales`, `AlmacenamientoDatos`).
- [x] 8 programas de ejemplo (`parpadeo`, `boton`, `contador`, `semaforo`, `display`, `suma`, `potenciometro`, `interrupcion`).
- [x] 156 pruebas unitarias/integración/sistema/editor de circuito (todas verdes).
- [x] UI JavaFX con tema oscuro (CSS único) y editor de circuito interactivo (`simulador.ui.circuito`).
- [x] `docs/evidencia_ejecucion.md` (102 filas reales) y `docs/reporte/anexo_evidencia.tex` (mismos datos).
- [x] `docs/reporte_salidas.md` (salidas y qué debe visualizarse por ejemplo) y `docs/justificacion_controlador.md` (ATmega328P frente a PIC/SAM/STM32/8051).
- [x] `docs/prompts.md`, `docs/PREGUNTAS.md` (13 prompts, tabla PENDIENTE vacía).
- [x] `docs/diseno.md`, `docs/pruebas.md`, `docs/guia_capturas.md`, `docs/entendimiento_codigo.md`, `docs/notas_para_reporte.md`.
- [x] **Sin dudas pendientes** en `docs/PREGUNTAS.md`.

---

## 11. Recomendaciones finales

1. **No generar capturas**: el usuario debe tomar todas las imágenes y guardarlas en `docs/capturas/NN-nombre.png`. La guía `guia_capturas.md` describe exactamente qué capturar.
2. **Mantener la documentación actualizada**: cualquier cambio en la arquitectura o en los paquetes debe reflejarse en `diseno.md` y `entendimiento_codigo.md`.
3. **Ejecutar siempre con PATH exportado** (`export PATH="$HOME/.local/opt/apache-maven-3.9.16/bin:$PATH"`) para evitar errores de `mvn` no encontrado.
4. **Revisar PREGUNTAS.md** antes de generar el reporte: si hay filas con estado `PENDIENTE`, el reporte Fase 8 será rechazado.

---

*Este documento está listo para ser entregado una vez el usuario confirme que el proyecto está completo y que no hay dudas pendientes.*
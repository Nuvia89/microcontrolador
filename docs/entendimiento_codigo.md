# Comprensión del código — Simulador de microcontrolador (Práctica 3)

> PASO 5 (reflexión) y base para el reporte Fase 8.

---

## 1. Arquitectura general

El proyecto se divide en siete paquetes dentro de `simulador`:

| Paquete | Claves |
|---|---|
| `controlador` | `Controlador`, `PasoEjecucion` |
| `cpu` | `Ensamblador`, `Decodificador`, `Instruccion`, `OpCode` |
| `puertos` | `PuertosEntradaSalida`, `ObservadorPuertos` |
| `almacenamiento` | `AlmacenamientoDatos`, `RegistroMapeado` |
| `procesamiento` | `ProcesamientoSenales` |
| `util` | `Hex`, `LoggerEjecucion`, `EjecutorConsola` |
| `ui` | `AplicacionPrincipal`, `PanelDepuracion` |
| `ui.circuito` | `Circuito`, `Componente`, `Cable`, `Terminal`, `ResolvedorCircuito`, `CircuitosEjemplo`, `Lienzo`, `Paleta`, `DibujanteCircuito` |

### Principios clave

1. **No dependencias JavaFX en el modelo**: todo lo que es la CPU, la memoria, los puertos, la ALU y el modelo del circuito (`Circuito`, `Componente`, `ResolvedorCircuito`,…) está en código puramente Java sin importar `javafx.*`. Esto permite ejecutar 156 pruebas unitarias/integradas sin ventana gráfica, lo cual es fundamental para CI.

2. **Push model para señales externas**: `ResolvedorCircuito` llama a `puertos.escribirSenalExterna()` / `escribirSenalAnalogica()` según las redes cableadas en el lienzo. `PuertosEntradaSalida` avisa a sus observadores (`ObservadorPuertos.puertosActualizados()`) cada vez que cambia algo, y la UI resuelve y repinta el circuito. Esto evita hilos ni timers en la lógica.

3. **Una sola fuente de verdad**: el archivo `src/main/resources/tema/estilos.css` es el único archivo de estilos. Todo el árbol de nodos usa clases basadas en este CSS.

4. **Registros y memoria son arrays**: para evitar complejidad de objeto, `AlmacenamientoDatos` usa `int[] flash`, `int[] sram`, `int[] eeprom` y `int[] registros`. Los periféricos se registran con `registrarPeriferico(dir, RegistroMapeado)` y reaccionan a leer/escritura.

5. **Una instrucción = un ciclo** (documentado). El contador `ciclos` en `Controlador` se incrementa por cada paso, aunque no representa tiempo real.

---

## 2. Decodificación y encodings críticos

### 2.1 Formato de palabras en Flash

- Flash almacena **palabras de 16 bits**.
- Dirección 0 → primera palabra, dirección 1 → segunda palabra.
- Las instrucciones de 2 palabras (`LDS`, `STS`, `JMP`, `CALL`) toman la segunda palabra
  como argumento y avanzan `PC += 2`; todas las demás avanzan `PC += 1`.
- Las direcciones de Flash válidas son `0 … 16383` (16384 palabras).

### 2.2 Máscaras oficiales (AVR DS40002198A)

| OpCode | Máscara `p & 0x????` | Significado |
|---|---|---|
| `NOP` | `0x0000` | No operation |
| `LDI Rd, K` | `0xF000` | `p & 0xF000 == 0xE000`, Rd ∈ [0,31], K ∈ [0,255] |
| `MOV Rd, Rr` | `0xFC00` | `p & 0xFC00 == 0x2C00`, formato `0000 11rd dddd rrrr` |
| `ADD Rd, Rr` | `0xFC00` | `p & 0xFC00 == 0x0C00`, ADC/ROL si Rd==Rr |
| `SBI A, b` | `0xFF00` | `p & 0xFF00 == 0x9800`, A ≤ 0x1F, b ∈ [0,7] |
| `IN Rd, A` | `0xF800` | `p & 0xF800 == 0xB000`, A ≤ 0x3F, Rd ∈ [0,31] |
| `OUT A, Rr` | `0xF800` | `p & 0xF800 == 0xB800`, A ≤ 0x3F, Rr ∈ [0,31] |
| `RJMP k` | `0xF000` | `p & 0xF000 == 0xC000`, desplazamiento firmado 12 bits |
| `BRBS / BRBC` | `0xF800` | `p & 0xF800 == 0xF000`, bits de condición y salto |

### 2.3 Errores de decodificador que fueron corregidos por las pruebas

| Bug | Causa | Solución |
|---|---|---|
| Bit 9 falta en `registroOrigen` | Máscara `0xFF00` no detectaba r16–r31 | Helper: `(((p >> 9) & 1) << 4) \| (p & 0x0F)` |
| Máscara `0xFF00` en unoperando | Habría aceptado registros > 0x1F | Corregida a `0xFE00` (bit 8 es el MSB de Rd) |
| Restricción falsa MOV sólo r16–r31 | Código rechazaba MOV r0–r15 | Eliminada; MOV a todos los 32 registros |
| `ResultadoEnsamblaje.inicio = 0` | No grababa la primera dirección | Guardado real tras `.org` / cálculo automático |

---

## 3. Banderas (SREG) y sus reglas

| Banderas | Posición | Cuándo se pone a 1 |
|---|---|---|
| **C** (Carry) | BIT_C = 0 | Suma con acarreo (`ADD`, `ADC`, `CP`, `LSL`, `ROL`), resta con préstamo (`SUB`, `SBC`, `CPI`, `LSR`, `ASR`, `ROR`). `INC`/`DEC` **no** modifican C |
| **Z** (Zero) | BIT_Z = 1 | Resultado es 0 |
| **N** (Negativo) | BIT_N = 1 | Bit de signo (bit 7) del resultado es 1 |
| **V** (Overflow) | BIT_V = 1 | Suma/resta con signo que desborde (S = N xor V indica si el resultado es negativo) |
| **H** (Half Carry) | BIT_H = 1 | Suma/resta de 4 bits (acarreo de bit 3 → bit 4) |
| **S** (Signo) | BIT_S = 1 | `S = N xor V` |
| **T** (Bit de transferencia) | BIT_T = 0 | Siempre 0 en el simulador |
| **I** (Interrupción global) | BIT_I = 1 | `SREG.I` habilita/deshabilita todas las interrupciones |

### Reglas de actualización

- `suma(a, b, acarreoEntrada)` → calcula `suma = a + b + acarreoEntrada`, la bandera C es el carry-out (bit 9 de la suma de 9 bits). La bandera V es `1` si hay overflow de signo (`a xor b xor sum` tiene carry-out en bit 8 y bit 7 distinto). H es el carry del nibble bajo (`(a & 0xF) + (b & 0xF) + acarreoEntrada) >> 4`. Z es 1 si resultado == 0. N es el bit 7 del resultado. S = N ^ V.
- `resta(a, b, prestamoEntrada)` → analogía con `suma(a, ~b + 1, prestamoEntrada)`.
- `and/or/xor` con inmediato o registro: **C y H quedan sin tocar** (mantienen su valor anterior). **Z y N se actualizan** con el resultado. V queda 0. S se calcula como N xor V (= N, ya que V=0).
- `complemento(a)` → `~a + 1` (dos complementos), actualiza C, Z, N, V.

---

## 4. Instrucciones clave y sus efectos

| Instrucción | Efecto principal | Banderas |
|---|---|---|
| `LDI Rd, K` | Rd ← K | Ninguna (Z,N pueden quedar dependiendo de implementación; en este simulador se deja Z=0,N=0) |
| `ADD Rd, Rr` | Rd ← Rd + Rr | C, V, H, N, Z, S actualizados |
| `ADC Rd, Rr` | Rd ← Rd + Rr + C | C, V, H, N, Z, S actualizados |
| `SUB Rd, Rr` | Rd ← Rd − Rr | C, V, H, N, Z, S actualizados |
| `SBC Rd, Rr` | Rd ← Rd − Rr − C | C, V, H, N, Z, S actualizados |
| `ANDI Rd, K` | Rd ← Rd & K | Z, N actualizados; C y H sin tocar |
| `CPI Rd, K` | `Rd − K` (solo flags) | C, V, H, N, Z, S actualizados |
| `IN Rd, A` | Rd ← PIN[A] | Ninguna (excepto Z,N si resultado==0) |
| `OUT A, Rr` | PORT[A] ← Rr | Ninguna |
| `SBI A, b` | PORT[A] bit b ← 1 | C, H sin tocar; Z, N dependen del registro objetivo |
| `CBI A, b` | PORT[A] bit b ← 0 | Igual que SBI |
| `RJMP k` | PC ← PC + desplazamiento ±k | PC modificado; flags sin tocar |
| `BRBS / BRBC` | PC ← PC + salto condicional | Flags sin tocar |
| `LDS Rd, k` | Rd ← Memoria_datos[k] | PC += 2 (2 palabras) |
| `STS k, Rr` | Memoria_datos[k] ← Rr | PC += 2 |
| `PUSH Rr` | Pila ← Rr, SP ← SP − 1 | Ninguna |
| `POP Rd` | Rd ← Pila, SP ← SP + 1 | Ninguna |
| `RET` | SP ← SP + 1; PC ← Pila | Ninguna |
| `RETI` | Mismo que RET + SREG.I ← 1 | Habilita interrupciones |

---

## 5. Registro de datos (SRAM / E/S / Flash)

| Región | Dirección inicial | Dirección final | Tamaño | Detalle |
|---|---|---|---|---|
| **Espejo de registros** | 0x0000 | 0x001F | 32 bytes | Write/read en R0–R31. Escritura en cualquier dirección del espejo grava el registro correspondiente. |
| **E/S dedicada** | 0x0020 | 0x005F | 64 bytes | Incluye `SREG=0x5F`, `SPL=0x5D`, `SPH=0x5E`, `TIMSK0=0x6E`, `EICRA=0x69`, `ADMUX=0x7C`, `ADCSRA=0x7A`, `ADCL=0x78`, `ADCH=0x79`. Accesibles con `LDS/STS` o `IN/OUT` (solo A ≤ 0x3F). |
| **E/S extendida** | 0x0060 | 0x00FF | 160 bytes | Periféricos adicionales: `ADCSRB=0x7B`, etc. Accesibles solo con `LDS/STS`. |
| **SRAM** | 0x0100 | 0x08FF | 2048 bytes | `SP_INICIAL = 0x08FF`. La pila crece hacia abajo (SP decrementa). |
| **Flash** | 0x0000 | 0x4000 (palabras 0–16383) | 16384 palabras | Código y datos constantes. Accesible por palabra (16 bits). |
| **EEPROM** | 0x0000 | 0x03FF | 1024 bytes | Sobrevive a `reiniciar()`, se borra con `reiniciarTodo()`. |

---

## 6. Algoritmos auxiliares

### 6.1 `Hex.a(int palabra, int ancho)`

Devuelve una cadena `"0x...."` de `ancho` dígitos hexadecimales, rellenando a la izquierda con ceros si hace falta.

- `Hex.a(0xE001, 4)` → `"0xE001"`
- `Hex.a(0xFF, 4)` → `"0x00FF"`
- Se usa en la bitácora: `Hex.a(palabra, 4)` da `"0xE001"` estilo.

### 6.2 `LoggerEjecucion.Entrada`

```java
public static class Entrada {
    public int ciclo;      // número de ciclo (empieza en 0)
    public int palabra;    // palabra leída de Flash (0x....)
    public String palabraHex; // "0xE001" estilo
    public String instruccion; // texto ensamblado
    public String detalle; // efecto ("r16 ← 0x01", "DETENIDO: …", …)
}
```

Se registra en `Controlador.paso()` al final de cada paso y sale a
`docs/evidencia_ejecucion.md` por `EjecutorConsola`.

### 6.3 `Controlador.paso()` — flujo completo

1. Si `SREG.I == 1` e interrupción pendiente → `atenderInterrupcion()`.
2. FETCH: `palabra = Flash[PC]`, `palabraSiguiente = Flash[PC+1]`.
3. DECODE: `ins = Decodificador.decodificar(palabra, palabraSiguiente)`.
4. EXECUTE: `detalle = ejecutar(ins, PC)` → mensaje legible.
5. `ciclos++`, `puertos.tick()`.
6. Registrar `LoggerEjecucion.Entrada(ciclo, PC, Hex.a(palabra, 4), ins.aTexto(PC), detalle)`.

---

## 7. Dependencias entre clases principales

```
AlmacenamientoDatos
    ↑                       ↑
    |                       |
RegistroMapeado          ProcesamientoSenales
    ↑                       ↑
    |                       |
PuertosEntradaSalida --- Controlador
    ↑                       ↑
    |                       |
ResolvedorCircuito (ui.circuito)
    ↑                       ↑
    |                       |
ObservadorPuertos       Ensamblador → Decodificador
    ↑                       ↑
    |                       |
Lienzo (ui.circuito)   AplicacionPrincipal
```

- `Controlador` usa todo menos JavaFX.
- `PuertosEntradaSalida` usa `AlmacenamientoDatos` y avisa a `ObservadorPuertos`.
- `Ensamblador` usa `Decodificador` y `RegistroMapeado` (para direcciones).
- `PanelDepuracion` lee `Controlador.getAlmacenamiento()`, `Controlador.getAlu()`.
- `ResolvedorCircuito` lee `PuertosEntradaSalida` (sólo API pública) y empuja
  señales; `Lienzo`/`Paleta` son la vista JavaFX del circuito.

---

## 8. Decisiones de diseño tomadas tras corregir pruebas

| # | Decisión | Por qué cambió |
|---|---|---|
| 1 | `registroOrigen` ahora incluye bit 9 (`<<4`) | Sin esto `r16`–`r31` se leían mal en `ADD/MOV/…` |
| 2 | Máscara `0xFF00` → `0xFE00` para unoperando | El bit 8 es el MSB de Rd (`d4`), no el bit 9 |
| 3 | `MOV` ya no está restringido a r16–r31 | El conjunto AVR permite MOV a cualquier registro |
| 4 | `LDS/STS` PC += 2 | Son instrucciones de 2 palabras |
| 5 | Literales con `_` (ej. `0b0000_0100`) | Se eliminan `_` antes de parsear |
| 6 | Expresiones `etiqueta + 1` / `etiqueta − 1` | Soporte de dos términos con `+`/− |
| 7 | `SBI/CBI` solo A ≤ 0x1F | La máscara `0xFF00` limita A a 5 bits |
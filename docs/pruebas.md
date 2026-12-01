# Pruebas de software — Simulador de microcontrolador (Práctica 3)

> PASO 4. Pruebas técnicas (unitarias), de integración y de sistema.

---

## 1. Cómo ejecutarlas

```bash
export PATH="$HOME/.local/opt/apache-maven-3.9.16/bin:$PATH"
mvn -B test
```

**Resultado final: `Tests run: 156, Failures: 0, Errors: 0, Skipped: 0`**

| Suite | Nivel | Pruebas | Archivo |
|---|---|---|---|
| `ProcesamientoSenalesTest` | Técnica / unitaria | 28 | `src/test/java/simulador/procesamiento/ProcesamientoSenalesTest.java` |
| `AlmacenamientoDatosTest` | Técnica / unitaria | 17 | `src/test/java/simulador/almacenamiento/AlmacenamientoDatosTest.java` |
| `PuertosEntradaSalidaTest` | Técnica / unitaria | 26 | `src/test/java/simulador/puertos/PuertosEntradaSalidaTest.java` |
| `EnsambladorDecodificadorTest` | Técnica / unitaria | 31 | `src/test/java/simulador/cpu/EnsambladorDecodificadorTest.java` |
| `ControladorIntegracionTest` | Integración | 27 | `src/test/java/simulador/controlador/ControladorIntegracionTest.java` |
| `SistemaTest` | Sistema (end-to-end) | 12 | `src/test/java/simulador/sistema/SistemaTest.java` |
| `CircuitoTest` | Editor de circuito (modelo puro) | 15 | `src/test/java/simulador/ui/circuito/CircuitoTest.java` |
| **Total** | | **156** | |

Todas corren **sin JavaFX ni display** (el modelo no importa `javafx.*`), por lo
que son reproducibles en cualquier máquina o en CI.

---

## 2. Pruebas técnicas (unitarias)

### 2.1 `ProcesamientoSenalesTest` — 28 pruebas

Verifican la ALU y el bloque de procesamiento de señales por separado.

* Banderas: `banderas`, `reiniciar`.
* Suma/resta: `sumaConAcarreoDeEntrada`, `sumaConSignoDesborda`,
  `sumaDesbordaConAcarreo`, `restaConPrestamo`, `restaConPrestamoDeEntrada`,
  `restaConSignoDesborda`, `restaIgualDaCero`.
* Lógica sin tocar acarreo: `andNoModificaAcarreo`, `orNoModificaAcarreo`,
  `eorPropioDaCero`, `complemento`, `negacion`, `swapNoTocaBanderas`.
* Desplazamientos/rotaciones: `desplazarIzquierda`, `desplazarDerecha`,
  `desplazarDerechaAritmetico`, `rotarIzquierda`, `rotarDerecha`.
* Desbordes de un operando: `incrementoDesborda`, `decrementoDesborda`.
* Señales: `umbral`, `umbralConHistesis`, `promedioYDesviacion`,
  `filtroPromedioMovil`, `ventanaInvalida`, `filtroAntirrebote`.

Casos borde cubiertos: `0x7F + 1` (overflow con signo, `S = N xor V = 0`),
`0x80 − 1`, `0xFF + 1` (acarreo + cero), `0x80 >> 1` con signo.

### 2.2 `AlmacenamientoDatosTest` — 17 pruebas

* Registros: `registrosGenerales`, `espejoDeRegistros`, `sramEnmascara`,
  `registrosFueraDeRango`.
* Regiones: `sram`, `volcadoHex`, `cargarPrograma`, `copiaFlash`,
  `eepromRango`, `eepromSobreviveAlReinicio`, `reiniciarTodoBorraEeprom`.
* Periféricos: `perifericoMapeado`, `perifericoSobreRegistros`.
* Límites y errores: `direccionesFueraDeRango`, `flashFueraDeRango`,
  `programaDemasiadoGrande`, `reiniciarConservaPrograma`.

### 2.3 `PuertosEntradaSalidaTest` — 26 pruebas

* Estado inicial y direcciones: `estadoInicial`, `direcciones`, `resumen`.
* Captura de señales: `pinDeEntradaSinSenal`, `pinDeEntradaConSenalExterna`,
  `senalFlotante`, `senalAnalogicaRango`, `senalExternaIgnoradaEnSalida`,
  `validaciones`.
* Escritura: `pinDeSalida`.
* ADC: `leerAdclDisparaConversion`, `conversionAdc`.
* Timer0: `timer0Detenido`, `timer0Prescalador1`, `timer0Prescalador8`,
  `timer0Desborda`, `limpiaTifr0`, `intPorDesbordamientoTimer0`.
* INT0: `int0Deshabilitada`, `flancoDeSubidaInt0`, `modoNivelNoGeneraFlanco`,
  `modoCualquierCambio`, `confirmaInt0`.
* Observadores: `observadores`, `observadorDuplicado`,
  `reiniciarConservaSenales`.

### 2.4 `EnsambladorDecodificadorTest` — 31 pruebas

Ida y vuelta **texto → palabras → texto**, más comprobación de que las
palabras coinciden con el manual AVR:

* Encodings exactos: `ldi`, `add`, `mov`, `alias`, `sbiCbi`, `inOut`,
  `rjmpRcall`, `pushPop`, `unOperando`, `codigosFijos`, `sbrsSbrc`, `ldsSts`,
  `jmpCall`, `banderas`, `idaYVuelta`.
* Corrección del decodificador: `registroOrigenAlto` (r16–r31 en el registro
  origen), `noConfundeDeUnaPalabra` (las instrucciones de 1 y 2 palabras no se
  confunden).
* Sintaxis: `comentarios`, `directivaEqu`, `directivaOrg`, `simbolosBase`,
  `lineaFuente`, `listado`, `fuenteVacia`.
* Errores: `mnemonicoDesconocido`, `operandosInvalidos`,
  `inmediadoSoloRegistrosAltos`, `etiquetaDuplicada`, `ramaFueraDeRango`,
  `instruccionIlegal`.

---

## 3. Pruebas de integración — `ControladorIntegracionTest` (27)

Unen `Ensamblador → Controlador → puertos → alu → almacenamiento` con programas
ensamblados en el propio test.

* Ciclo de vida: `cargarReinicia`, `reiniciarLimpia`, `pasoAPaso`,
  `ejecutarMaxPasos`, `resumen`, `opcodeDe`.
* Programas: `bucleInfinito`, `contadorConBucle`, `comparaYSalta`,
  `comparaNoSalta`, `sumaConAcarreo`.
* E/S: `outEscribePuerto`, `inLeePin`, `sbisSalta`, `cbiSbi`.
* Pila: `rcallRet`, `pushPop`, `stackUnderflow`, `retSinLlamada`.
* Interrupciones: `interrupcionInt0`, `interrupcionTimer0`,
  `interrupcionDeshabilitada`.
* ADC: `lecturaAdc`.
* Bitácora: `loggerRegistra`, `formatoLinea`.
* Fallos controlados: `instruccionNoSoportada`, `pcFueraDeFlash`.

---

## 4. Pruebas de sistema — `SistemaTest` (12)

Cargan los **mismos archivos** que están en `src/main/resources/ejemplos/`
(releídos del classpath con `recurso(nombre)` y ensamblados con `Ensamblador`),
y verifican el comportamiento visible completo (incluido el circuito mediante
un `ObservadorPuertos` de prueba):

| Prueba | Escenario | Qué comprueba |
|---|---|---|
| `losProgramasIncluidosSeEnsamblan` | los 8 `.asm` de `/ejemplos` | Los programas que ofrece el ComboBox ensamblan sin errores |
| `parpadeoEnciendeLed` | `parpadeo.asm` | PB0 alterna y el LED del circuito se enciende/apaga |
| `botonControlaLed` | `boton.asm` | Al empujar la señal de PD2, el LED de PB1 se enciende |
| `semaforoCambiaDeFaseConIntervalo` | `semaforo.asm` | Secuencia `0x01 → 0x02 → 0x04 → 0x01…`, **un sólo LED por fase** y ≥500 instrucciones de intervalo entre fases |
| `contadorBinarioSeEscribeEnPortB` | `contador.asm` | `DDRB = 0x0F` y la cuenta se escribe en `PORTB` avanzando de a uno sin pasar de 0x0F |
| `displayCuentaDelUnoAlNueve` | `display.asm` | `DDRC = 0x0F` y la secuencia exacta `1,2,…,9,1` (nunca 0 ni A–F) |
| `potenciometroALosRegistros` | `potenciometro.asm` | El valor del potenciómetro llega a ADCL/ADCH por `LDS` |
| `sumaSeGuardaEnSram` | `suma.asm` | 200 + 100 con acarreo queda guardado en 0x0100/0x0101 |
| `contadorUsandoTimer0` | programa con `TCNT0` | El desbordamiento de Timer0 dispara su vector |
| `reinicioDelSistema` | reinicio | PC, SP, banderas, registros y bitácora vuelven al estado inicial |
| `errorDeEnsamblajeNoEjecuta` | fuente inválida | Se reporta el error y **no** se carga nada en la Flash |
| `elLoggerAlimentaLaConsola` | cualquier programa | Cada paso del `LoggerEjecucion` genera una línea de consola |

---

## 4.1 Pruebas del editor de circuito — `CircuitoTest` (15)

Modelo puro (sin JavaFX): verifican que el simulador **lee las conexiones
reales** del lienzo.

| Prueba | Qué comprueba |
|---|---|
| `ledSeEnciendeConPb0AltoYGnd` | PB0 en salida 1 + cátodo a GND → LED encendido, etiqueta `→ PB0` |
| `sinCableNoHayEfecto` | Ánodo sin cable → LED apagado aunque PB0=1 + advertencia en consola |
| `botonEnPd2SeLeeEnPind` | Botón cableado a PD2/VCC: pulsado → `leerPin(2,2)=1`, suelto → red flotante |
| `potenciometroEscribeCanalAdc` | Cursor al 100 % sobre PC2 → señal analógica del canal 2 = 1023 |
| `resistenciaUneRedes` | La resistencia conduce: PB0 → resistencia → LED → GND enciende |
| `eliminarComponenteQuitaSusCables` | Eliminar un componente borra también sus cables |
| `etiquetaMuestraElPinConectado` | La 2.ª línea de la etiqueta es `→ PB1` (nunca «entrada») |
| `advertenciaNoSeRepite` | Las advertencias de alimentación se deduplican |
| `ejemplosConstruyenSuCircuito` | Los 8 ejemplos cablean su circuito y conservan el micro |
| `ejemploParpadeoFunciona` | Ensambla `parpadeo` real → `OUT PORTB` enciende el LED del ejemplo |
| `ejemploSemaforoCableaTresLedsDeColores` | 3 LEDs cableados a PB0/PB1/PB2 con colores rojo/ámbar/verde y sin advertencias de alimentación |
| `ejemploSemaforoEnciendeUnLedPorFase` | Ejecutando `semaforo.asm`, en cada fase sólo el LED de esa fase está encendido |
| `ejemploDisplayMuestraElDigito` | Ejecutando `display.asm`, el display dibuja 1, 5 y 9 con COM en GND y sin advertencias |
| `ejemploContadorEnciendeLosLeds` | Ejecutando `contador.asm` con cuenta 5: encendidos PB0 y PB2, apagados PB1 y PB3 |
| `interruptorCerradoUneRedes` | Cerrado → PD3 a GND; abierto → el pull-up lo mantiene en 1 |

---

## 5. Bugs reales encontrados por las pruebas

Ninguna aserción se relajó para “que pase”; se corrigió el código:

| # | Bug | Prueba que lo detectó | Corrección |
|---|---|---|---|
| 1 | El registro origen de `ADD/SUB/…` perdía el bit 4 (`Rr3..0` sin el MSB), así que `r16`–`r31` se leían mal | `registroOrigenAlto` | Helper `registroOrigen()`: `(((p >> 9) & 1) << 4) \| (p & 0x0F)` |
| 2 | Máscara de instrucciones de un operando `0xFF00` en lugar de `0xFE00` | `unOperando` | `0xFE00` (el bit 8 es `d4`) |
| 3 | Restricción falsa “MOV sólo r16–r31” | `mov` | Eliminada: `MOV` acepta los 32 registros |
| 4 | `ResultadoEnsamblaje.inicio` estaba en 0 siempre | `directivaOrg`, `listado` | Se guarda la dirección real de la primera palabra |
| 5 | `LDS`/`STS` avanzaban el PC en 1 en vez de 2 palabras | `ldsSts` + integración | `pc += 2` (instrucciones de 2 palabras) |
| 6 | No existían expresiones de dos términos (`etiqueta + 1`) | `ramaFueraDeRango` | Analizador de operandos con `+`/`−` |
| 7 | Los literales no admitían `0b0000_0100` | `sbiCbi` | Se eliminan `_` antes de parsear, en hex/bin/dec |
| 8 | `contador.asm` **no escribía `PORTB`**: contaba en `r17` y acababa en `NOP`, así que los 4 LEDs del circuito “Contador binario” nunca se encendían | `contadorBinarioSeEscribeEnPortB`, `ejemploContadorEnciendeLosLeds` | Reescrito: `DDRB=0x0F`, `OUT PORTB,r17`, envolvente de 4 bits y retardo por bucle |
| 9 | No existían semáforo ni contador visible en display (requisitos de la demo) | `semaforoCambiaDeFaseConIntervalo`, `displayCuentaDelUnoAlNueve`, `ejemploSemaforoEnciendeUnLedPorFase`, `ejemploDisplayMuestraElDigito` | Nuevos `semaforo.asm` y `display.asm` + sus circuitos en `CircuitosEjemplo` y en el ComboBox |

---

## 6. Cobertura de los requisitos

| Requisito | Dónde se prueba |
|---|---|
| Captura de señales | `PuertosEntradaSalidaTest` (señales externas/analogicas), `SistemaTest.botonControlaLed`, `potenciometroALosRegistros` |
| Escritura de señales | `PuertosEntradaSalidaTest.pinDeSalida`, `ControladorIntegracionTest.outEscribePuerto`, `cbiSbi` |
| Semáforo con control independiente e intervalos | `SistemaTest.semaforoCambiaDeFaseConIntervalo`, `CircuitoTest.ejemploSemaforoCableaTresLedsDeColores`, `ejemploSemaforoEnciendeUnLedPorFase` |
| Entrada/salida con contador binario visible | `SistemaTest.contadorBinarioSeEscribeEnPortB`, `CircuitoTest.ejemploContadorEnciendeLosLeds` |
| Contador visible 1–9 en display de 7 segmentos | `SistemaTest.displayCuentaDelUnoAlNueve`, `CircuitoTest.ejemploDisplayMuestraElDigito` |
| Procesamiento de señales | `ProcesamientoSenalesTest` (28) |
| Almacenamiento de datos | `AlmacenamientoDatosTest` (17) |
| Clase controlador | `ControladorIntegracionTest` (27) |
| Los 8 programas incluidos ensamblan | `SistemaTest.losProgramasIncluidosSeEnsamblan` |
| Pruebas técnicas | suites 2.1–2.4 (102 pruebas) |
| Pruebas de integración | `ControladorIntegracionTest` (27) |
| Pruebas de sistema | `SistemaTest` (12) |
| Editor de circuito | `CircuitoTest` (15): conexiones reales, alimentación, etiquetas y ejemplos |

---

## 7. Regenerar la evidencia de ejecución

```bash
mvn -q compile
java -cp target/classes simulador.util.EjecutorConsola
```

Reescribe `docs/evidencia_ejecucion.md` con la bitácora real del
`LoggerEjecucion` (**8 escenarios, 102 filas**: `parpadeo`, `contador`,
`semaforo`, `display`, `suma`, `boton`, `potenciometro`, `interrupcion`).
Además escribe el Anexo A del reporte (`docs/reporte/anexo_evidencia.tex`)
desde los mismos datos, así que los dos archivos siempre coinciden.
Ningún dato es manual.

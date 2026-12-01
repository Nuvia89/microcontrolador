# Evidencia de ejecución

> Generado por `simulador.util.EjecutorConsola` con la bitácora real
> del `LoggerEjecucion` (ningún dato es manual): ensambla → carga →
> ejecuta → registra cada instrucción con su PC, palabra y detalle.

Comando: `mvn -q compile exec:java -Dexec.mainClass=simulador.util.EjecutorConsola`

## Escenario: `parpadeo.asm`

**Resultado:** 14 instrucciones/pasos, 14 entradas en la bitácora, CPU en marcha (PC=0x0002).

**Estado final:** r16=0x1, r17=0x0, r18=0x0, r19=0x0, PORTB=0x0, PORTC=0x0, ciclos=14, SREG=0x00

| # | Instrucción (PC y palabra) | Detalle del execute |
|---|----------------------------|----------------------|
| 1 | LDI r16, 0x01   (PC=0x0000, word 0xE001) | r16 ← 0x01 |
| 2 | SBI 0x04, 0   (PC=0x0001, word 0x9A20) | DDRB[0] ← 1 (0x01) |
| 3 | OUT 0x05, r16   (PC=0x0002, word 0xB905) | PORTB ← 0x01 (00000001) |
| 4 | LDI r17, 0x00   (PC=0x0003, word 0xE010) | r17 ← 0x00 |
| 5 | OUT 0x05, r17   (PC=0x0004, word 0xB915) | PORTB ← 0x00 (00000000) |
| 6 | RJMP 0x0002   (PC=0x0005, word 0xCFFC) | salta a 0x0002 |
| 7 | OUT 0x05, r16   (PC=0x0002, word 0xB905) | PORTB ← 0x01 (00000001) |
| 8 | LDI r17, 0x00   (PC=0x0003, word 0xE010) | r17 ← 0x00 |
| 9 | OUT 0x05, r17   (PC=0x0004, word 0xB915) | PORTB ← 0x00 (00000000) |
| 10 | RJMP 0x0002   (PC=0x0005, word 0xCFFC) | salta a 0x0002 |
| 11 | OUT 0x05, r16   (PC=0x0002, word 0xB905) | PORTB ← 0x01 (00000001) |
| 12 | LDI r17, 0x00   (PC=0x0003, word 0xE010) | r17 ← 0x00 |
| 13 | OUT 0x05, r17   (PC=0x0004, word 0xB915) | PORTB ← 0x00 (00000000) |
| 14 | RJMP 0x0002   (PC=0x0005, word 0xCFFC) | salta a 0x0002 |

## Escenario: `contador.asm`

**Resultado:** 10 instrucciones/pasos, 10 entradas en la bitácora, CPU en marcha (PC=0x000B).

**Estado final:** r16=0xf, r17=0x1, r18=0x0, r19=0x0, PORTB=0x1, PORTC=0x0, ciclos=10, SREG=0x00

| # | Instrucción (PC y palabra) | Detalle del execute |
|---|----------------------------|----------------------|
| 1 | LDI r16, 0x0F   (PC=0x0000, word 0xE00F) | r16 ← 0x0F |
| 2 | OUT 0x04, r16   (PC=0x0001, word 0xB904) | DDRB ← 0x0F (00001111) |
| 3 | LDI r17, 0x00   (PC=0x0002, word 0xE010) | r17 ← 0x00 |
| 4 | INC r17   (PC=0x0003, word 0x9513) | 0x01 (00000001) C=0 Z=0 N=0 V=0 H=0 S=0 T=0 I=0 |
| 5 | ANDI r17, 0x0F   (PC=0x0004, word 0x701F) | 0x01 (00000001) C=0 Z=0 N=0 V=0 H=0 S=0 T=0 I=0 |
| 6 | OUT 0x05, r17   (PC=0x0005, word 0xB915) | PORTB ← 0x01 (00000001) |
| 7 | RCALL 0x0008   (PC=0x0006, word 0xD001) | llama a 0x0008 |
| 8 | LDI r20, 0x08   (PC=0x0008, word 0xE048) | r20 ← 0x08 |
| 9 | LDI r21, 0x19   (PC=0x0009, word 0xE159) | r21 ← 0x19 |
| 10 | DEC r21   (PC=0x000A, word 0x955A) | 0x18 (00011000) C=0 Z=0 N=0 V=0 H=0 S=0 T=0 I=0 |

## Escenario: `semaforo.asm`

**Resultado:** 10 instrucciones/pasos, 10 entradas en la bitácora, CPU en marcha (PC=0x000F).

**Estado final:** r16=0x1, r17=0x0, r18=0x0, r19=0x0, PORTB=0x1, PORTC=0x0, ciclos=10, SREG=0x00

| # | Instrucción (PC y palabra) | Detalle del execute |
|---|----------------------------|----------------------|
| 1 | SBI 0x04, 0   (PC=0x0000, word 0x9A20) | DDRB[0] ← 1 (0x01) |
| 2 | SBI 0x04, 1   (PC=0x0001, word 0x9A21) | DDRB[1] ← 1 (0x03) |
| 3 | SBI 0x04, 2   (PC=0x0002, word 0x9A22) | DDRB[2] ← 1 (0x07) |
| 4 | LDI r16, 0x01   (PC=0x0003, word 0xE001) | r16 ← 0x01 |
| 5 | OUT 0x05, r16   (PC=0x0004, word 0xB905) | PORTB ← 0x01 (00000001) |
| 6 | RCALL 0x000D   (PC=0x0005, word 0xD007) | llama a 0x000D |
| 7 | LDI r20, 0x14   (PC=0x000D, word 0xE144) | r20 ← 0x14 |
| 8 | LDI r21, 0x1E   (PC=0x000E, word 0xE15E) | r21 ← 0x1E |
| 9 | DEC r21   (PC=0x000F, word 0x955A) | 0x1D (00011101) C=0 Z=0 N=0 V=0 H=0 S=0 T=0 I=0 |
| 10 | BRNE 0x000F   (PC=0x0010, word 0xF7F1) | bandera BRNE → salta a 0x000F |

## Escenario: `display.asm`

**Resultado:** 8 instrucciones/pasos, 8 entradas en la bitácora, CPU en marcha (PC=0x000D).

**Estado final:** r16=0xf, r17=0x1, r18=0x0, r19=0x0, PORTB=0x0, PORTC=0x1, ciclos=8, SREG=0x00

| # | Instrucción (PC y palabra) | Detalle del execute |
|---|----------------------------|----------------------|
| 1 | LDI r16, 0x0F   (PC=0x0000, word 0xE00F) | r16 ← 0x0F |
| 2 | OUT 0x07, r16   (PC=0x0001, word 0xB907) | DDRC ← 0x0F (00001111) |
| 3 | LDI r17, 0x01   (PC=0x0002, word 0xE011) | r17 ← 0x01 |
| 4 | OUT 0x08, r17   (PC=0x0003, word 0xB918) | PORTC ← 0x01 (00000001) |
| 5 | RCALL 0x000A   (PC=0x0004, word 0xD005) | llama a 0x000A |
| 6 | LDI r20, 0x08   (PC=0x000A, word 0xE048) | r20 ← 0x08 |
| 7 | LDI r21, 0x19   (PC=0x000B, word 0xE159) | r21 ← 0x19 |
| 8 | DEC r21   (PC=0x000C, word 0x955A) | 0x18 (00011000) C=0 Z=0 N=0 V=0 H=0 S=0 T=0 I=0 |

## Escenario: `suma.asm`

**Resultado:** 12 instrucciones/pasos, 12 entradas en la bitácora, CPU en marcha (PC=0x000E).

**Estado final:** r16=0x2c, r17=0x64, r18=0x1, r19=0x0, PORTB=0x0, PORTC=0x0, ciclos=12, SREG=0x00

| # | Instrucción (PC y palabra) | Detalle del execute |
|---|----------------------------|----------------------|
| 1 | LDI r16, 0xC8   (PC=0x0000, word 0xEC08) | r16 ← 0xC8 |
| 2 | LDI r17, 0x64   (PC=0x0001, word 0xE614) | r17 ← 0x64 |
| 3 | ADD r16, r17   (PC=0x0002, word 0x0F01) | 0x2C (00101100) C=1 Z=0 N=0 V=0 H=0 S=0 T=0 I=0 |
| 4 | STS 0x0100, r16   (PC=0x0003, word 0x9300) | [0x0100] ← r16 = 0x2C |
| 5 | LDI r18, 0x00   (PC=0x0005, word 0xE020) | r18 ← 0x00 |
| 6 | ADC r18, r19   (PC=0x0006, word 0x1F23) | 0x01 (00000001) C=0 Z=0 N=0 V=0 H=0 S=0 T=0 I=0 |
| 7 | STS 0x0101, r18   (PC=0x0007, word 0x9320) | [0x0101] ← r18 = 0x01 |
| 8 | NOP   (PC=0x0009, word 0x0000) | sin efecto |
| 9 | NOP   (PC=0x000A, word 0x0000) | sin efecto |
| 10 | NOP   (PC=0x000B, word 0x0000) | sin efecto |
| 11 | NOP   (PC=0x000C, word 0x0000) | sin efecto |
| 12 | NOP   (PC=0x000D, word 0x0000) | sin efecto |

## Escenario: `boton.asm`

**Resultado:** 14 instrucciones/pasos, 14 entradas en la bitácora, CPU en marcha (PC=0x0008).

**Estado final:** r16=0x0, r17=0x0, r18=0x0, r19=0x0, PORTB=0x0, PORTC=0x0, ciclos=14, SREG=0x00

| # | Instrucción (PC y palabra) | Detalle del execute |
|---|----------------------------|----------------------|
| 1 | SBI 0x04, 1   (PC=0x0000, word 0x9A21) | DDRB[1] ← 1 (0x02) |
| 2 | CBI 0x0A, 2   (PC=0x0001, word 0x9852) | DDRD[2] ← 0 (0x00) |
| 3 | IN r16, 0x09   (PC=0x0002, word 0xB109) | r16 ← PIND = 0x00 |
| 4 | SBRS r16, 2   (PC=0x0003, word 0xFF02) | r16[2] no cumple → no salta |
| 5 | LDI r17, 0x00   (PC=0x0004, word 0xE010) | r17 ← 0x00 |
| 6 | SBRS r16, 2   (PC=0x0005, word 0xFF02) | r16[2] no cumple → no salta |
| 7 | RJMP 0x0008   (PC=0x0006, word 0xC001) | salta a 0x0008 |
| 8 | OUT 0x05, r17   (PC=0x0008, word 0xB915) | PORTB ← 0x00 (00000000) |
| 9 | RJMP 0x0002   (PC=0x0009, word 0xCFF8) | salta a 0x0002 |
| 10 | IN r16, 0x09   (PC=0x0002, word 0xB109) | r16 ← PIND = 0x00 |
| 11 | SBRS r16, 2   (PC=0x0003, word 0xFF02) | r16[2] no cumple → no salta |
| 12 | LDI r17, 0x00   (PC=0x0004, word 0xE010) | r17 ← 0x00 |
| 13 | SBRS r16, 2   (PC=0x0005, word 0xFF02) | r16[2] no cumple → no salta |
| 14 | RJMP 0x0008   (PC=0x0006, word 0xC001) | salta a 0x0008 |

## Escenario: `potenciometro.asm`

**Resultado:** 10 instrucciones/pasos, 10 entradas en la bitácora, CPU en marcha (PC=0x000E).

**Estado final:** r16=0x2, r17=0x40, r18=0x9, r19=0x3, PORTB=0x0, PORTC=0x0, ciclos=10, SREG=0x00

| # | Instrucción (PC y palabra) | Detalle del execute |
|---|----------------------------|----------------------|
| 1 | LDI r16, 0x02   (PC=0x0000, word 0xE002) | r16 ← 0x02 |
| 2 | STS 0x007C, r16   (PC=0x0001, word 0x9300) | [0x007C] ← r16 = 0x02 |
| 3 | LDI r17, 0x40   (PC=0x0003, word 0xE410) | r17 ← 0x40 |
| 4 | STS 0x007A, r17   (PC=0x0004, word 0x9310) | [0x007A] ← r17 = 0x40 |
| 5 | LDS r18, 0x0078   (PC=0x0006, word 0x9120) | r18 ← [0x0078] = 0x09 |
| 6 | LDS r19, 0x0079   (PC=0x0008, word 0x9130) | r19 ← [0x0079] = 0x03 |
| 7 | NOP   (PC=0x000A, word 0x0000) | sin efecto |
| 8 | NOP   (PC=0x000B, word 0x0000) | sin efecto |
| 9 | NOP   (PC=0x000C, word 0x0000) | sin efecto |
| 10 | NOP   (PC=0x000D, word 0x0000) | sin efecto |

## Escenario: `interrupcion.asm`

**Resultado:** 12 instrucciones/pasos, 24 entradas en la bitácora, CPU en marcha (PC=0x0006).

**Estado final:** r16=0x1, r17=0x77, r18=0x0, r19=0x0, PORTB=0x0, PORTC=0x0, ciclos=24, SREG=0x80

| # | Instrucción (PC y palabra) | Detalle del execute |
|---|----------------------------|----------------------|
| 1 | RJMP 0x0003   (PC=0x0000, word 0xC002) | salta a 0x0003 |
| 2 | SEI   (PC=0x0003, word 0x9478) | SEI (SREG=0x80) |
| 3 | SBI 0x1D, 0   (PC=0x0004, word 0x9AE8) | 0x3D[0] ← 1 (0x01) |
| 4 | LDI r16, 0x01   (PC=0x0005, word 0xE001) | r16 ← 0x01 |
| 5 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 6 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 7 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 8 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 9 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 10 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 11 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 12 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 13 | [INT] 0x0001   (PC=0x0006, word —) | PC guardado=0x0006, salta al vector 0x0001, I=0 |
| 14 | LDI r17, 0x77   (PC=0x0001, word 0xE717) | r17 ← 0x77 |
| 15 | RETI   (PC=0x0002, word 0x9518) | retorna a 0x0006 y habilita I |
| 16 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 17 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 18 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 19 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 20 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 21 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 22 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 23 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |
| 24 | RJMP 0x0006   (PC=0x0006, word 0xCFFF) | salta a 0x0006 |

---

**Resumen:** 8 escenarios, 102 filas de bitácora reales.

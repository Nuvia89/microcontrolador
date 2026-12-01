; ============================================================
; boton.asm - Si el botón en PD2 está pulsado, enciende PB1
; Práctica 3 - Simulador de microcontrolador (ATmega328P)
; ============================================================
        SBI  DDRB, 1           ; PB1 como salida (LED)
        CBI  DDRD, 2           ; PD2 como entrada (botón)

loop:   IN   r16, PIND         ; lee el pin del botón
        SBRS r16, 2            ; si PD2 = 1 (pulsado), salta el apagado
        LDI  r17, 0x00         ;   → LED apagado
        SBRS r16, 2
        RJMP guardar
        LDI  r17, 0x02         ;   → LED encendido
guardar:
        OUT  PORTB, r17
        RJMP loop

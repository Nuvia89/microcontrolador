; ============================================================
; parpadeo.asm - Enciende y apaga un LED en PB0 cada vuelta
; Práctica 3 - Simulador de microcontrolador (ATmega328P)
; ============================================================
        LDI  r16, 0x01         ; máscara del LED (bit 0)
        SBI  DDRB, 0           ; PB0 como salida

ciclo:  OUT  PORTB, r16        ; LED encendido
        LDI  r17, 0x00
        OUT  PORTB, r17        ; LED apagado
        RJMP ciclo             ; repite para siempre

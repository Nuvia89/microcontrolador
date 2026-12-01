; ============================================================
; interrupcion.asm - ISR en el vector INT0 (palabra 1)
; Práctica 3 - Simulador de microcontrolador (ATmega328P)
; El flanco de subida en PD2 salta al handler que está en la
; palabra 1, igual que en el ATmega328P real.
; ============================================================
        RJMP inicio             ; palabra 0: RESET → salta al programa
        .org 1
handler:
        LDI  r17, 0x77          ; palabra 1: VECTOR INT0
        RETI                    ; palabra 2: vuelve y re-habilita I

inicio: LDI  r18, 0x03          ; ISC01=1, ISC00=1 → flanco de subida
        OUT  EICRA, r18         ; configura INT0 (antes de SEI)
        SBI  EIMSK, 0           ; habilita INT0
        SEI                     ; habilita interrupciones globales
        LDI  r16, 0x01
bucle:  RJMP bucle              ; espera el flanco aquí

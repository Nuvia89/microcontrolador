; ============================================================
; contador.asm - Contador binario 1 → 15 → 0 visible en PB0..PB3
; Práctica 3 - Simulador de microcontrolador (ATmega328P)
;
; La cuenta se hace en el registro r17 (INC + máscara de 4 bits) y se
; ESCRIBE en PORTB, que es lo que enciende los 4 LEDs del circuito:
;   PB0 = bit 0 (1), PB1 = bit 1 (2), PB2 = bit 2 (4), PB3 = bit 3 (8)
; Así 5 se ve como 0101 (encendidos PB0 y PB2) y 15 = 1111 (los cuatro).
;
; El retardo por bucle anidado deja cada valor visible ~0,7 s en la
; ejecución continua de la ventana.
; ============================================================
        LDI  r16, 0x0F          ; PB0..PB3 como salidas
        OUT  DDRB, r16
        LDI  r17, 0x00          ; cuenta = 0

ciclo:  INC  r17                ; cuenta++
        ANDI r17, 0x0F          ; se queda en 4 bits (…, 15, 0, 1, …)
        OUT  PORTB, r17         ; escribe la cuenta en los 4 LEDs
        RCALL retardo           ; intervalo para ver el valor

        RJMP ciclo              ; corre solo para siempre

; ------------------------------------------------------------
; retardo: bucle anidado de ~426 instrucciones (~0,7 s en la UI)
; ------------------------------------------------------------
retardo:
        LDI  r20, 8
ext1:   LDI  r21, 25
ext2:   DEC  r21
        BRNE ext2
        DEC  r20
        BRNE ext1
        RET

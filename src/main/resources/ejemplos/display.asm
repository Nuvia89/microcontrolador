; ============================================================
; display.asm - Contador visible del 1 al 9 en display 7 segmentos
; Práctica 3 - Simulador de microcontrolador (ATmega328P)
;
; El display del editor es un módulo decodificador hexadecimal:
;   D0..D3 = nibble a mostrar (0x0 = 0 … 0xF = F), COM = GND
; Se cablea D0..D3 a PC0..PC3 y COM a GND, por eso el programa
; configura PORTC como salida y escribe ahí la cuenta.
;
; Cuenta 1 → 2 → … → 9, y al pasar del 9 vuelve a empezar en 1
; (nunca muestra 0 ni letras A–F). Cada dígito dura ~426
; instrucciones (~0,7 s en ejecución continua).
; ============================================================
        LDI  r16, 0x0F          ; PC0..PC3 como salidas (D0..D3)
        OUT  DDRC, r16
        LDI  r17, 1             ; cuenta: empieza en 1

ciclo:  OUT  PORTC, r17         ; nibble de la cuenta → display
        RCALL retardo           ; intervalo por dígito

        INC  r17
        CPI  r17, 10            ; ¿llegó a 10?
        BRNE ciclo              ; todavía no: siguiente dígito
        LDI  r17, 1             ; sí: vuelve a empezar en 1
        RJMP ciclo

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

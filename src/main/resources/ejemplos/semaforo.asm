; ============================================================
; semaforo.asm - Semáforo con control independiente de 3 LEDs
; Práctica 3 - Simulador de microcontrolador (ATmega328P)
;
; Cada LED ocupa su propio pin, de modo que se controla de forma
; independiente (SBI/OUT por fase):
;   PB0 = LED ROJO     PB1 = LED AMARILLO     PB2 = LED VERDE
;
; Las tres fases se repiten en bucle con un intervalo (retardo
; por bucle anidado) de ~1260 instrucciones entre cambios, que
; en la ventana son ~2 segundos de ejecución continua.
; ============================================================
        SBI  DDRB, 0            ; PB0 (rojo)     como salida
        SBI  DDRB, 1            ; PB1 (amarillo) como salida
        SBI  DDRB, 2            ; PB2 (verde)    como salida

ciclo:  LDI  r16, 0x01          ; fase 1: sólo ROJO
        OUT  PORTB, r16
        RCALL retardo           ; intervalo de la fase

        LDI  r16, 0x02          ; fase 2: sólo AMARILLO
        OUT  PORTB, r16
        RCALL retardo

        LDI  r16, 0x04          ; fase 3: sólo VERDE
        OUT  PORTB, r16
        RCALL retardo

        RJMP ciclo              ; vuelve a empezar (corre solo)

; ------------------------------------------------------------
; retardo: bucle anidado de ~1260 instrucciones (~2 s en la UI)
; ------------------------------------------------------------
retardo:
        LDI  r20, 20
ext1:   LDI  r21, 30
ext2:   DEC  r21
        BRNE ext2
        DEC  r20
        BRNE ext1
        RET

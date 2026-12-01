; ============================================================
; suma.asm - Suma dos números con acarreo y guarda en SRAM
; Práctica 3 - Simulador de microcontrolador (ATmega328P)
; ============================================================
        LDI  r16, 200          ; operando A
        LDI  r17, 100          ; operando B
        ADD  r16, r17          ; 200 + 100 = 300 (0x12C)
        STS  0x0100, r16       ; guarda byte bajo (0x2C) en SRAM
        LDI  r18, 0x00
        ADC  r18, r19          ; byte alto = acarreo (0x01)
        STS  0x0101, r18       ; guarda byte alto en SRAM
        NOP

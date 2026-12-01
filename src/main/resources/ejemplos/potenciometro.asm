; ============================================================
; potenciometro.asm - Lee el potenciómetro (ADC2) con LDS/STS
; Práctica 3 - Simulador de microcontrolador (ATmega328P)
; ADMUX/ADCSRA/ADCL/ADCH (0x78-0x7C) quedan fuera del rango
; de IN/OUT, por eso se usan LDS/STS (como en el AVR real).
; ============================================================
        LDI  r16, 0x02         ; canal ADC2
        STS  ADMUX, r16
        LDI  r17, 0x40         ; ADSC = 1: inicia la conversión
        STS  ADCSRA, r17
        LDS  r18, ADCL         ; byte bajo del resultado
        LDS  r19, ADCH         ; byte alto del resultado
        NOP

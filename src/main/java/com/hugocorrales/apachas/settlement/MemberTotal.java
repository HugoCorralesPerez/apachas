package com.hugocorrales.apachas.settlement;

/** Suma de céntimos de una persona, tal y como sale de las consultas agregadas. */
public record MemberTotal(Long memberId, long cents) {
}

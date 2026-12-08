package com.dh.demo.entity.enums;

/** Quien provoco un evento de la reserva. SYSTEM = proceso o carga inicial, sin usuario. */
public enum ReservationActorRole {
    GUEST,
    HOST,
    ADMIN,
    SYSTEM
}

package com.dh.demo.event;

import com.dh.demo.dto.BookingEmailDTO;

/**
 * Se publica al crear una reserva. El listener envia el correo solo despues del commit.
 */
public record ReservationCreatedEvent(BookingEmailDTO data) {
}

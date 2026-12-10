package com.dh.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Datos del correo de confirmacion de reserva, ya formateados para mostrar.
 * Se arma dentro de la transaccion (ReservationMapper.toBookingEmail) para no
 * tocar relaciones LAZY desde el hilo @Async del envio.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingEmailDTO {

    private String to;
    private String guestName;

    private Integer reservationId;
    /** CONFIRMED o PENDING. */
    private String status;
    /** Fecha y hora en que se hizo la reserva. */
    private String createdAt;

    private String hotelName;
    private String unitName;
    private String hotelAddress;
    private String cityName;

    private String checkIn;
    private String checkOut;
    private int nights;
    private int guests;
    /** Opcional (null si el huesped no la indico). */
    private String arrivalTime;
    private String totalPrice;

    /** Anfitrion del hotel; null si el hotel no tiene anfitrion asignado. */
    private String providerName;
    private String providerEmail;

    private String reservationUrl;
}

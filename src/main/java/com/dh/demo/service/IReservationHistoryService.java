package com.dh.demo.service;

import com.dh.demo.dto.response.ReservationHistoryResponse;
import com.dh.demo.entity.Reservation;
import com.dh.demo.entity.User;
import com.dh.demo.entity.enums.ReservationEvent;
import java.util.List;

/** Bitacora de eventos de las reservas (tabla reservation_history). */
public interface IReservationHistoryService {

    /**
     * Registra un evento con una copia de los datos actuales de la reserva.
     * actor null = evento del sistema (carga inicial, procesos automaticos).
     * Se llama dentro de la transaccion que cambia la reserva.
     */
    void record(Reservation reservation, ReservationEvent event, User actor);

    /** Linea de tiempo de una reserva, del evento mas viejo al mas nuevo (sin chequear acceso). */
    List<ReservationHistoryResponse> findByReservation(Integer resSec);
}

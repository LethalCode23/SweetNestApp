package com.dh.demo.dto.response;

import com.dh.demo.entity.enums.ReservationActorRole;
import com.dh.demo.entity.enums.ReservationEvent;
import com.dh.demo.entity.enums.ReservationStatus;
import lombok.Builder;
import lombok.Getter;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Un evento de la bitacora de una reserva (GET /api/reservations/{id}/history). */
@Getter
@Builder
public class ReservationHistoryResponse {

    private Integer id;
    private Integer resSec;
    private ReservationEvent event;
    private ReservationStatus status;
    private LocalDateTime at;
    private ReservationActorRole actorRole;
    private Long actorId;
    private String actorName;
    // copia de los datos al momento del evento
    private String hotName;
    private String unitName;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private Integer guests;
    private Integer totalPrice;
}

package com.dh.demo.dto.response;

import com.dh.demo.entity.enums.ReservationStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Getter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
@Builder
public class ReservationResponse {

    private Integer resSec;
    private Integer unitId;
    private String unitName;
    private Integer hotSec;
    private String hotName;
    private Long userId;
    private String userEmail;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private Integer nights;
    private Integer guests;
    private Integer pricePerNight;
    private Integer totalPrice;
    private ReservationStatus status;
    private LocalDateTime createdAt;
    /** Opcionales del formulario de reserva (null si no se enviaron). */
    @JsonFormat(pattern = "HH:mm")
    private LocalTime arrivalTime;
    private String comments;
}

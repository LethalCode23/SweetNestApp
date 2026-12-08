package com.dh.demo.entity;

import com.dh.demo.entity.enums.ReservationActorRole;
import com.dh.demo.entity.enums.ReservationEvent;
import com.dh.demo.entity.enums.ReservationStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Bitacora de eventos de una reserva: una fila por cambio (creada, confirmada, cancelada, finalizada).
 * Guarda una copia de los datos clave al momento del evento, asi el historial se lee aunque
 * despues cambien el hotel o la unidad. Retencion: pendiente de definir (DT-047 del front).
 */
@Entity
@Table(name = "reservation_history", indexes = {
        @Index(name = "idx_rhi_reservation", columnList = "rhiResSec"),
        @Index(name = "idx_rhi_at", columnList = "rhiAt")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReservationHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rhiSec")
    private Integer rhiSec;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "rhiResSec", nullable = false)
    private Reservation reservation;

    @Enumerated(EnumType.STRING)
    @Column(name = "rhiEvent", nullable = false, length = 20)
    private ReservationEvent rhiEvent;

    /** Estado de la reserva despues del evento. */
    @Enumerated(EnumType.STRING)
    @Column(name = "rhiStatus", nullable = false, length = 20)
    private ReservationStatus rhiStatus;

    /** Usuario que provoco el evento (null si fue el sistema). Sin FK: el historial no depende del usuario. */
    @Column(name = "rhiActorSec")
    private Long rhiActorSec;

    @Column(name = "rhiActorName", length = 120)
    private String rhiActorName;

    @Enumerated(EnumType.STRING)
    @Column(name = "rhiActorRole", nullable = false, length = 20)
    private ReservationActorRole rhiActorRole;

    @Column(name = "rhiAt", nullable = false)
    private LocalDateTime rhiAt;

    // ── Copia de los datos clave al momento del evento ──
    @Column(name = "rhiHotName")
    private String rhiHotName;

    @Column(name = "rhiUnitName")
    private String rhiUnitName;

    @Column(name = "rhiCheckIn")
    private LocalDate rhiCheckIn;

    @Column(name = "rhiCheckOut")
    private LocalDate rhiCheckOut;

    @Column(name = "rhiGuests")
    private Integer rhiGuests;

    @Column(name = "rhiTotal")
    private Integer rhiTotal;

    @PrePersist
    void onCreate() {
        if (rhiAt == null) {
            rhiAt = LocalDateTime.now();
        }
    }
}

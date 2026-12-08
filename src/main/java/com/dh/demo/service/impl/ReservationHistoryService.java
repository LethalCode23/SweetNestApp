package com.dh.demo.service.impl;

import com.dh.demo.dto.response.ReservationHistoryResponse;
import com.dh.demo.entity.Reservation;
import com.dh.demo.entity.ReservationHistory;
import com.dh.demo.entity.User;
import com.dh.demo.entity.enums.ReservationActorRole;
import com.dh.demo.entity.enums.ReservationEvent;
import com.dh.demo.repository.ReservationHistoryRepository;
import com.dh.demo.service.IReservationHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReservationHistoryService implements IReservationHistoryService {

    private final ReservationHistoryRepository repository;

    @Override
    @Transactional
    public void record(Reservation reservation, ReservationEvent event, User actor) {

        ReservationHistory entry = new ReservationHistory();
        entry.setReservation(reservation);
        entry.setRhiEvent(event);
        entry.setRhiStatus(reservation.getResStatus());
        entry.setRhiActorRole(roleOf(actor, reservation));
        if (actor != null) {
            entry.setRhiActorSec(actor.getUserSec());
            entry.setRhiActorName(fullName(actor));
        }

        // Copia de los datos clave: el historial se lee igual aunque luego cambien el hotel o la unidad
        entry.setRhiHotName(reservation.getUnit().getHotel().getHotName());
        entry.setRhiUnitName(reservation.getUnit().getUniName());
        entry.setRhiCheckIn(reservation.getResCheckIn());
        entry.setRhiCheckOut(reservation.getResCheckOut());
        entry.setRhiGuests(reservation.getResGuests());
        entry.setRhiTotal(reservation.getResTotal());

        repository.save(entry);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservationHistoryResponse> findByReservation(Integer resSec) {
        return repository.findByReservationResSecOrderByRhiAtAscRhiSecAsc(resSec).stream()
                .map(this::toDto)
                .toList();
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    /** Orden: el dueño de la reserva primero (un admin que reserva para si es GUEST), luego admin, luego anfitrion. */
    private ReservationActorRole roleOf(User actor, Reservation reservation) {
        if (actor == null) {
            return ReservationActorRole.SYSTEM;
        }
        if (reservation.getUser().getUserSec().equals(actor.getUserSec())) {
            return ReservationActorRole.GUEST;
        }
        if (actor.getProfile() != null && Character.valueOf('S').equals(actor.getProfile().getHasControlAccess())) {
            return ReservationActorRole.ADMIN;
        }
        User host = reservation.getUnit().getHotel().getHost();
        if (host != null && host.getUserSec().equals(actor.getUserSec())) {
            return ReservationActorRole.HOST;
        }
        return ReservationActorRole.SYSTEM;
    }

    private String fullName(User user) {
        String first = user.getUserFirstName() == null ? "" : user.getUserFirstName();
        String last = user.getUserLastName() == null ? "" : user.getUserLastName();
        String name = (first + " " + last).trim();
        return name.isEmpty() ? user.getUserEmail() : name;
    }

    private ReservationHistoryResponse toDto(ReservationHistory h) {
        return ReservationHistoryResponse.builder()
                .id(h.getRhiSec())
                .resSec(h.getReservation().getResSec())
                .event(h.getRhiEvent())
                .status(h.getRhiStatus())
                .at(h.getRhiAt())
                .actorRole(h.getRhiActorRole())
                .actorId(h.getRhiActorSec())
                .actorName(h.getRhiActorName())
                .hotName(h.getRhiHotName())
                .unitName(h.getRhiUnitName())
                .checkIn(h.getRhiCheckIn())
                .checkOut(h.getRhiCheckOut())
                .guests(h.getRhiGuests())
                .totalPrice(h.getRhiTotal())
                .build();
    }
}

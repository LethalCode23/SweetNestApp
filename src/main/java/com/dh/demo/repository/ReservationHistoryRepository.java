package com.dh.demo.repository;

import com.dh.demo.entity.ReservationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import java.util.Collection;
import java.util.List;

public interface ReservationHistoryRepository extends JpaRepository<ReservationHistory, Integer> {

    /** Linea de tiempo de una reserva, del evento mas viejo al mas nuevo. */
    List<ReservationHistory> findByReservationResSecOrderByRhiAtAscRhiSecAsc(Integer resSec);

    /**
     * Borra los eventos de esas reservas. La app nunca borra reservas; esto lo usan los tests
     * que limpian a mano (y servira para la purga cuando se defina la retencion, DT-047 del front).
     */
    @Transactional
    void deleteByReservationResSecIn(Collection<Integer> resSecs);
}

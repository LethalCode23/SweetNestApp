package com.dh.demo.service.impl;

import com.dh.demo.event.ReservationCreatedEvent;
import com.dh.demo.service.IEmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envia el correo de confirmacion cuando la reserva ya quedo guardada (AFTER_COMMIT):
 * si la transaccion hace rollback no sale ningun correo. El envio es @Async,
 * asi que la respuesta HTTP no espera al SMTP y un fallo de correo nunca rompe la reserva.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationEmailListener {

    private final IEmailService emailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReservationCreated(ReservationCreatedEvent event) {
        try {
            emailService.sendBookingConfirmation(event.data());
        } catch (Exception ex) {
            log.error("No se pudo encolar el correo de la reserva {}", event.data().getReservationId(), ex);
        }
    }
}

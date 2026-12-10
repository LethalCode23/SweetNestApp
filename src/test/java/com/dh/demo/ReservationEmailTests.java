package com.dh.demo;

import com.dh.demo.dto.BookingEmailDTO;
import com.dh.demo.dto.request.CreateReservationRequest;
import com.dh.demo.dto.request.EmailRequestDTO;
import com.dh.demo.dto.response.ReservationResponse;
import com.dh.demo.entity.Hotel;
import com.dh.demo.entity.HotelUnit;
import com.dh.demo.repository.HotelRepository;
import com.dh.demo.repository.HotelUnitRepository;
import com.dh.demo.repository.ReservationHistoryRepository;
import com.dh.demo.repository.ReservationRepository;
import com.dh.demo.service.IEmailService;
import com.dh.demo.service.IReservationService;
import com.dh.demo.service.impl.EmailService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * HU correo de confirmacion de reserva: al crear una reserva el usuario recibe un
 * correo con el producto, las fechas y el contacto del proveedor.
 */
class ReservationEmailTests {

    // ── Plantilla (unitario, sin Spring) ────────────────────────────────────

    @Nested
    class Template {

        private final JavaMailSender mailSender = mock(JavaMailSender.class);
        private final EmailService emailService = newEmailService();

        private EmailService newEmailService() {
            EmailService service = spy(new EmailService(mailSender));
            ReflectionTestUtils.setField(service, "fromEmail", "no-reply@sweetnest.com");
            ReflectionTestUtils.setField(service, "contactName", "SweetNest");
            ReflectionTestUtils.setField(service, "contactEmail", "info@sweetnest.com");
            ReflectionTestUtils.setField(service, "contactWhatsapp", "573001234567");
            ReflectionTestUtils.setField(service, "contactHours", "Lun a Vie, 8am a 8pm");
            return service;
        }

        private BookingEmailDTO.BookingEmailDTOBuilder base() {
            return BookingEmailDTO.builder()
                    .to("huesped@correo.com")
                    .guestName("Ana Pérez")
                    .reservationId(42)
                    .status("CONFIRMED")
                    .createdAt("9 de diciembre de 2026, 10:15")
                    .hotelName("Hotel Sol")
                    .unitName("Suite 1")
                    .hotelAddress("Calle 1 # 2-3")
                    .cityName("Medellín")
                    .checkIn("lunes 4 de enero de 2027")
                    .checkOut("miércoles 6 de enero de 2027")
                    .nights(2)
                    .guests(2)
                    .arrivalTime("15:30")
                    .totalPrice("$ 400.000")
                    .providerName("Carlos Host")
                    .providerEmail("host@sweetnest.com")
                    .reservationUrl("http://localhost:5173/reservas/42/confirmacion");
        }

        @Test
        void confirmedEmailHasBookingDetailsAndHostContact() {
            BookingEmailDTO data = base().build();

            String html = emailService.buildBookingEmailHtml(data);

            assertEquals("Reserva confirmada #42 - Hotel Sol", emailService.buildBookingSubject(data));
            assertTrue(html.contains("Hotel Sol"));
            assertTrue(html.contains("Suite 1"));
            assertTrue(html.contains("lunes 4 de enero de 2027"));
            assertTrue(html.contains("miércoles 6 de enero de 2027"));
            assertTrue(html.contains("9 de diciembre de 2026, 10:15"));
            assertTrue(html.contains("15:30"));
            assertTrue(html.contains("$ 400.000"));
            assertTrue(html.contains("Carlos Host"));
            assertTrue(html.contains("mailto:host@sweetnest.com"));
            assertTrue(html.contains("https://wa.me/573001234567"));
            assertTrue(html.contains("http://localhost:5173/reservas/42/confirmacion"));
            assertTrue(html.contains("Confirmada"));
            // Responsive: viewport + media query
            assertTrue(html.contains("name=\"viewport\""));
            assertTrue(html.contains("@media only screen and (max-width: 600px)"));
        }

        @Test
        void pendingEmailChangesSubjectAndStatus() {
            BookingEmailDTO data = base().status("PENDING").build();

            assertTrue(emailService.buildBookingSubject(data).startsWith("Reserva recibida (pendiente de confirmación)"));
            assertTrue(emailService.buildBookingEmailHtml(data).contains("Pendiente de confirmación"));
        }

        @Test
        void withoutHostFallsBackToSweetNestContact() {
            BookingEmailDTO data = base().providerName(null).providerEmail(null).build();

            String html = emailService.buildBookingEmailHtml(data);

            assertTrue(html.contains("mailto:info@sweetnest.com"));
            assertFalse(html.contains("Anfitrión"));
        }

        @Test
        void userDataIsHtmlEscaped() {
            BookingEmailDTO data = base().guestName("<script>alert(1)</script>").build();

            String html = emailService.buildBookingEmailHtml(data);

            assertFalse(html.contains("<script>"));
            assertTrue(html.contains("&lt;script&gt;"));
        }

        @Test
        void sendsToTheRegisteredEmail() {
            doNothing().when(emailService).sendHtmlEmail(any());

            emailService.sendBookingConfirmation(base().build());

            ArgumentCaptor<EmailRequestDTO> captor = ArgumentCaptor.forClass(EmailRequestDTO.class);
            verify(emailService).sendHtmlEmail(captor.capture());
            assertEquals("huesped@correo.com", captor.getValue().getTo());
            assertEquals("Reserva confirmada #42 - Hotel Sol", captor.getValue().getSubject());
        }
    }

    // ── Integracion: crear reserva -> se dispara el correo despues del commit ──

    /**
     * Sin @Transactional a proposito: el correo sale en AFTER_COMMIT, y con el
     * rollback del test nunca habria commit. Se limpia a mano en @AfterEach.
     */
    @Nested
    @SpringBootTest
    class AfterCreate {

        private static final String GUEST = "usuario@sweetnest.com";
        private static final LocalDate CHECK_IN = LocalDate.of(2034, 3, 10);

        @MockitoBean private IEmailService emailService;

        @Autowired private IReservationService reservationService;
        @Autowired private HotelRepository hotelRepository;
        @Autowired private HotelUnitRepository hotelUnitRepository;
        @Autowired private ReservationRepository reservationRepository;
        @Autowired private ReservationHistoryRepository reservationHistoryRepository;

        private final List<Integer> created = new ArrayList<>();

        @AfterEach
        void cleanUp() {
            reservationHistoryRepository.deleteByReservationResSecIn(created);
            reservationRepository.deleteAllById(created);
        }

        private Hotel immediateHotel() {
            return hotelRepository.findAll().stream()
                    .filter(h -> h.getHotConfirmReq() != null && h.getHotConfirmReq() == 'N')
                    .findFirst().orElseThrow();
        }

        @Test
        void creatingAReservationSendsTheConfirmationEmail() {
            Hotel hotel = immediateHotel();
            HotelUnit unit = hotelUnitRepository
                    .findByHotelHotSecAndUniStateOrderByUniNameAsc(hotel.getHotSec(), 'A').get(0);

            CreateReservationRequest req = new CreateReservationRequest();
            req.setUnitId(unit.getUniSec());
            req.setCheckIn(CHECK_IN);
            req.setCheckOut(CHECK_IN.plusDays(3));
            req.setGuests(1);

            ReservationResponse res = reservationService.create(req, GUEST);
            created.add(res.getResSec());

            ArgumentCaptor<BookingEmailDTO> captor = ArgumentCaptor.forClass(BookingEmailDTO.class);
            verify(emailService, timeout(2000)).sendBookingConfirmation(captor.capture());

            BookingEmailDTO sent = captor.getValue();
            assertEquals(GUEST, sent.getTo());
            assertEquals(res.getResSec(), sent.getReservationId());
            assertEquals(hotel.getHotName(), sent.getHotelName());
            assertEquals("CONFIRMED", sent.getStatus());
            assertEquals(3, sent.getNights());
            assertNotNull(sent.getCreatedAt());
            assertTrue(sent.getReservationUrl().endsWith("/reservas/" + res.getResSec() + "/confirmacion"));
        }

        @Test
        void failedReservationDoesNotSendEmail() {
            CreateReservationRequest req = new CreateReservationRequest();
            req.setUnitId(-1);
            req.setCheckIn(CHECK_IN);
            req.setCheckOut(CHECK_IN.plusDays(1));
            req.setGuests(1);

            assertThrows(RuntimeException.class, () -> reservationService.create(req, GUEST));
            verify(emailService, after(500).never()).sendBookingConfirmation(any());
        }
    }
}

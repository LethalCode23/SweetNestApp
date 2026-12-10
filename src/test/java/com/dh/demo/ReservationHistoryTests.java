package com.dh.demo;

import com.dh.demo.service.IEmailService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.jayway.jsonpath.JsonPath;
import com.dh.demo.entity.Hotel;
import com.dh.demo.entity.Reservation;
import com.dh.demo.entity.enums.ReservationStatus;
import com.dh.demo.repository.HotelRepository;
import com.dh.demo.repository.IUserRepository;
import com.dh.demo.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HU historial de reservas: bitacora de eventos (tabla reservation_history) y
 * GET /api/reservations/{id}/history.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReservationHistoryTests {

    /** La creacion de reservas dispara el correo de confirmacion: se mockea para no usar SMTP. */
    @MockitoBean private IEmailService emailService;

    @Autowired private MockMvc mockMvc;
    @Autowired private HotelRepository hotelRepository;
    @Autowired private IUserRepository userRepository;
    @Autowired private ReservationRepository reservationRepository;

    private static final String GUEST = "usuario@sweetnest.com";

    // ── helpers ─────────────────────────────────────────────────────────────

    private RequestPostProcessor as(String email, String authority) {
        return SecurityMockMvcRequestPostProcessors.user(email)
                .authorities(new SimpleGrantedAuthority(authority));
    }

    private RequestPostProcessor guest() {
        return as(GUEST, "Usuario");
    }

    /** El admin se busca por perfil (hasControlAccess='S'): el correo del seed puede cambiar. */
    private RequestPostProcessor admin() {
        String email = userRepository.findAll().stream()
                .filter(u -> u.getProfile() != null
                        && Character.valueOf('S').equals(u.getProfile().getHasControlAccess()))
                .findFirst().orElseThrow().getUserEmail();
        return as(email, "Administrador");
    }

    /** Reserva nueva del guest en un hotel con la politica dada ('N' inmediata, 'S' pendiente). */
    private int reserve(char confirmReq, int daysAhead) throws Exception {
        Hotel hotel = hotelRepository.findAll().stream()
                .filter(h -> h.getHotConfirmReq() != null && h.getHotConfirmReq() == confirmReq)
                .findFirst().orElseThrow();
        LocalDate in = LocalDate.now().plusDays(daysAhead);
        String json = "{\"unitId\":%d,\"checkIn\":\"%s\",\"checkOut\":\"%s\",\"guests\":1}"
                .formatted(hotel.getUnits().get(0).getUniSec(), in, in.plusDays(2));

        String body = mockMvc.perform(post("/api/reservations").with(guest())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.resSec");
    }

    // ── Eventos ─────────────────────────────────────────────────────────────

    @Test
    void createdReservationHasOneCreatedEventWithSnapshot() throws Exception {
        int id = reserve('N', 210);

        mockMvc.perform(get("/api/reservations/" + id + "/history").with(guest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].event").value("CREATED"))
                .andExpect(jsonPath("$.data[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data[0].actorRole").value("GUEST"))
                .andExpect(jsonPath("$.data[0].at", notNullValue()))
                .andExpect(jsonPath("$.data[0].hotName", notNullValue()))
                .andExpect(jsonPath("$.data[0].guests").value(1));
    }

    @Test
    void cancellingAddsCancelledEventByGuest() throws Exception {
        int id = reserve('N', 215);

        mockMvc.perform(patch("/api/reservations/" + id + "/cancel").with(guest()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reservations/" + id + "/history").with(guest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].event").value("CREATED"))
                .andExpect(jsonPath("$.data[1].event").value("CANCELLED"))
                .andExpect(jsonPath("$.data[1].status").value("CANCELLED"))
                .andExpect(jsonPath("$.data[1].actorRole").value("GUEST"));
    }

    @Test
    void confirmingByAdminAddsConfirmedEvent() throws Exception {
        int id = reserve('S', 220);

        mockMvc.perform(patch("/api/reservations/" + id + "/confirm").with(admin()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reservations/" + id + "/history").with(guest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data[1].event").value("CONFIRMED"))
                .andExpect(jsonPath("$.data[1].actorRole").value("ADMIN"));
    }

    // ── Acceso ──────────────────────────────────────────────────────────────

    @Test
    void otherUserCannotReadHistory() throws Exception {
        int id = reserve('N', 225);

        mockMvc.perform(get("/api/reservations/" + id + "/history").with(as("viajera@sweetnest.com", "Usuario")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1018));
    }

    @Test
    void historyOfUnknownReservationReturns404() throws Exception {
        mockMvc.perform(get("/api/reservations/999999/history").with(guest()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(1010));
    }

    @Test
    void seededReservationsHaveHistory() throws Exception {
        // Las reservas del seed nacen con su evento CREATED (actor sistema).
        // La CANCELLED del seed (Valle Real) tiene ademas su evento CANCELLED.
        Reservation cancelled = reservationRepository.findAll().stream()
                .filter(r -> r.getResStatus() == ReservationStatus.CANCELLED
                        && GUEST.equals(r.getUser().getUserEmail()))
                .findFirst().orElseThrow();

        mockMvc.perform(get("/api/reservations/" + cancelled.getResSec() + "/history").with(guest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].event").value("CREATED"))
                .andExpect(jsonPath("$.data[0].actorRole").value("SYSTEM"))
                .andExpect(jsonPath("$.data[1].event").value("CANCELLED"));
    }
}

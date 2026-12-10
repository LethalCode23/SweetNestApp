package com.dh.demo;

import com.dh.demo.service.IEmailService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.jayway.jsonpath.JsonPath;
import com.dh.demo.entity.Hotel;
import com.dh.demo.entity.Reservation;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HU Reservas (realizar reserva): datos opcionales del formulario (hora de llegada y
 * comentarios) y GET /api/reservations/{id} para la pagina de confirmacion.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReservasOptionalDataTests {

    /** La creacion de reservas dispara el correo de confirmacion: se mockea para no usar SMTP. */
    @MockitoBean private IEmailService emailService;

    @Autowired private MockMvc mockMvc;
    @Autowired private HotelRepository hotelRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private IUserRepository userRepository;

    private static final String GUEST = "usuario@sweetnest.com";

    // ── helpers ─────────────────────────────────────────────────────────────

    private RequestPostProcessor as(String email, String authority) {
        return SecurityMockMvcRequestPostProcessors.user(email)
                .authorities(new SimpleGrantedAuthority(authority));
    }

    private RequestPostProcessor guest() {
        return as(GUEST, "Usuario");
    }

    /** Unidad de un hotel con reserva inmediata, en fechas lejanas para no cruzarse con el seed. */
    private int freeUnitId() {
        Hotel hotel = hotelRepository.findAll().stream()
                .filter(h -> h.getHotConfirmReq() != null && h.getHotConfirmReq() == 'N')
                .findFirst().orElseThrow();
        return hotel.getUnits().get(0).getUniSec();
    }

    private ResultActions reserve(String extraJson) throws Exception {
        LocalDate in = LocalDate.now().plusDays(200);
        String json = "{\"unitId\":%d,\"checkIn\":\"%s\",\"checkOut\":\"%s\",\"guests\":1%s}"
                .formatted(freeUnitId(), in, in.plusDays(2), extraJson);
        return mockMvc.perform(post("/api/reservations").with(guest())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private int reserveOk(String extraJson) throws Exception {
        String body = reserve(extraJson)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.resSec");
    }

    // ── Datos opcionales ────────────────────────────────────────────────────

    @Test
    void createWithOptionalDataReturnsAndStoresThem() throws Exception {
        int id = reserveOk(",\"arrivalTime\":\"15:30\",\"comments\":\"  Llegamos tarde  \"");

        Reservation saved = reservationRepository.findById(id).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals("Llegamos tarde", saved.getResComments());

        mockMvc.perform(get("/api/reservations/" + id).with(guest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.arrivalTime").value("15:30"))
                .andExpect(jsonPath("$.data.comments").value("Llegamos tarde"));
    }

    @Test
    void createWithoutOptionalDataLeavesThemNull() throws Exception {
        reserve("")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.arrivalTime").doesNotExist())
                .andExpect(jsonPath("$.data.comments").doesNotExist());
    }

    @Test
    void blankCommentsAreStoredAsNull() throws Exception {
        int id = reserveOk(",\"comments\":\"   \"");
        org.junit.jupiter.api.Assertions.assertNull(
                reservationRepository.findById(id).orElseThrow().getResComments());
    }

    @Test
    void commentsLongerThan500AreRejected() throws Exception {
        reserve(",\"comments\":\"" + "a".repeat(501) + "\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001));
    }

    // ── GET /api/reservations/{id} ──────────────────────────────────────────

    @Test
    void ownerAndAdminCanReadReservation() throws Exception {
        int id = reserveOk("");

        mockMvc.perform(get("/api/reservations/" + id).with(guest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.resSec").value(id));

        // El admin se busca por perfil (hasControlAccess='S'), no por correo: el seed puede cambiarlo
        String adminEmail = userRepository.findAll().stream()
                .filter(u -> u.getProfile() != null && 'S' == u.getProfile().getHasControlAccess())
                .findFirst().orElseThrow().getUserEmail();

        mockMvc.perform(get("/api/reservations/" + id).with(as(adminEmail, "Administrador")))
                .andExpect(status().isOk());
    }

    @Test
    void otherUserCannotReadReservation() throws Exception {
        int id = reserveOk("");

        mockMvc.perform(get("/api/reservations/" + id).with(as("viajera@sweetnest.com", "Usuario")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1018));
    }

    @Test
    void unknownReservationReturns404() throws Exception {
        mockMvc.perform(get("/api/reservations/999999").with(guest()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(1010));
    }

    @Test
    void anonymousCannotReadReservation() throws Exception {
        mockMvc.perform(get("/api/reservations/1"))
                .andExpect(status().isUnauthorized());
    }
}

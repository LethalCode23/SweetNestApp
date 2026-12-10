package com.dh.demo;

import com.dh.demo.service.IEmailService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.dh.demo.entity.Hotel;
import com.dh.demo.entity.HotelType;
import com.dh.demo.entity.HotelUnit;
import com.dh.demo.repository.HotelRepository;
import com.dh.demo.repository.HotelTypeRepository;
import com.dh.demo.repository.HotelUnitRepository;
import com.jayway.jsonpath.JsonPath;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Sprint III - Fase 4 (feedback "Gestion de unidades", "Precios" y "Confirmacion de reservas"):
 * un alojamiento creado desde el panel se puede reservar, su precio coincide en todos lados
 * y las reservas pendientes se pueden confirmar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HotelUnitsAndConfirmationTests {

    /** La creacion de reservas dispara el correo de confirmacion: se mockea para no usar SMTP. */
    @MockitoBean private IEmailService emailService;

    @Autowired private MockMvc mockMvc;
    @Autowired private HotelRepository hotelRepository;
    @Autowired private HotelTypeRepository hotelTypeRepository;
    @Autowired private HotelUnitRepository hotelUnitRepository;

    private RequestPostProcessor admin() {
        return SecurityMockMvcRequestPostProcessors.user("admin@sweetnest.com")
                .authorities(new SimpleGrantedAuthority("Administrador"));
    }

    private RequestPostProcessor guest() {
        return SecurityMockMvcRequestPostProcessors.user("usuario@sweetnest.com")
                .authorities(new SimpleGrantedAuthority("Usuario"));
    }

    private HotelType type(String name) {
        return hotelTypeRepository.findAll().stream()
                .filter(t -> t.getTypName().equals(name)).findFirst().orElseThrow();
    }

    private int anyCity() {
        return hotelRepository.findAll().get(0).getCity().getCitSec();
    }

    private String hotelBody(String name, int cost, HotelType type, String extra) {
        return """
                {"hotName":"%s","hotDescription":"Prueba","hotAddress":"Calle 1","hotCost":%d,
                 "hotState":"A","hotCitSec":%d,"typeId":%d%s}
                """.formatted(name, cost, anyCity(), type.getTypSec(), extra);
    }

    private int createHotel(String body) throws Exception {
        String res = mockMvc.perform(post("/api/hotel/save").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(res, "$.hotSec")).intValue();
    }

    private List<HotelUnit> unitsOf(int hotSec) {
        return hotelUnitRepository.findByHotelHotSecAndUniStateOrderByUniNameAsc(hotSec, 'A');
    }

    private ResultActions reserve(int unitId) throws Exception {
        LocalDate in = LocalDate.now().plusDays(40);
        return mockMvc.perform(post("/api/reservations").with(guest())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"unitId\":%d,\"checkIn\":\"%s\",\"checkOut\":\"%s\",\"guests\":2}"
                        .formatted(unitId, in, in.plusDays(2))));
    }

    // ── Unidades ────────────────────────────────────────────────────────────

    @Test
    void apartamentoCreadoDesdeElPanelTieneSuUnidadYSePuedeReservar() throws Exception {
        int hotSec = createHotel(hotelBody("Apto Panel", 180000, type("Apartamento"), ",\"unitCapacity\":3"));

        List<HotelUnit> units = unitsOf(hotSec);
        assertEquals(1, units.size(), "Se crea la unidad automatica");
        HotelUnit unit = units.get(0);
        assertEquals("Apto Panel", unit.getUniName());
        assertEquals(3, unit.getUniCapacity().intValue());
        assertEquals(180000, unit.getUniPrice().intValue(), "El precio de la unidad es el costo por noche");

        reserve(unit.getUniSec())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.pricePerNight").value(180000))
                .andExpect(jsonPath("$.data.totalPrice").value(360000));
    }

    @Test
    void hotelMultiUnidadPermiteAgregarUnidades() throws Exception {
        int hotSec = createHotel(hotelBody("Hotel Panel", 200000, type("Hotel"), ""));

        mockMvc.perform(post("/api/hotel-unit").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hotSec\":%d,\"uniName\":\"Suite 2\",\"uniCapacity\":4,\"uniPrice\":250000,\"uniState\":\"A\"}"
                                .formatted(hotSec)))
                .andExpect(status().isCreated());

        assertEquals(2, unitsOf(hotSec).size());
    }

    @Test
    void noSePuedeBorrarLaUnicaUnidad() throws Exception {
        int hotSec = createHotel(hotelBody("Hotel una unidad", 100000, type("Hotel"), ""));
        int uniSec = unitsOf(hotSec).get(0).getUniSec();

        mockMvc.perform(delete("/api/hotel-unit/" + uniSec).with(admin()))
                .andExpect(status().isConflict());
    }

    @Test
    void editarElCostoDeUnAlojamientoDeUnaUnidadActualizaElPrecioDeLaUnidad() throws Exception {
        HotelType casa = type("Casa");
        int hotSec = createHotel(hotelBody("Casa Panel", 150000, casa, ""));

        mockMvc.perform(put("/api/hotel/update/" + hotSec).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(hotelBody("Casa Panel", 175000, casa, "")))
                .andExpect(status().isOk());

        assertEquals(175000, unitsOf(hotSec).get(0).getUniPrice().intValue());
    }

    @Test
    void losDatosSembradosTienenPreciosReales() {
        for (Hotel h : hotelRepository.findAll()) {
            for (HotelUnit u : h.getUnits()) {
                assertTrue(u.getUniPrice() >= 10000,
                        "Precio irreal en " + u.getUniName() + ": " + u.getUniPrice());
            }
        }
    }

    // ── Confirmacion ────────────────────────────────────────────────────────

    @Test
    void sinIndicarConfirmacionElHotelEsDeReservaInmediata() throws Exception {
        int hotSec = createHotel(hotelBody("Sin flag", 120000, type("Casa"), ""));

        assertEquals('N', hotelRepository.findById(hotSec).orElseThrow().getHotConfirmReq().charValue());
        reserve(unitsOf(hotSec).get(0).getUniSec())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    @Test
    void hotelQueRequiereConfirmacionDejaLaReservaPendienteYElAdminLaConfirma() throws Exception {
        int hotSec = createHotel(hotelBody("Con flag", 120000, type("Casa"), ",\"hotConfirmReq\":\"S\""));

        String res = reserve(unitsOf(hotSec).get(0).getUniSec())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        int resSec = ((Number) JsonPath.read(res, "$.data.resSec")).intValue();

        mockMvc.perform(patch("/api/reservations/" + resSec + "/confirm").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }
}

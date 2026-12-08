package com.dh.demo;

import com.dh.demo.entity.Hotel;
import com.dh.demo.repository.HotelRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sprint III - Fase 5:
 * - DT-036: un token invalido o vencido en Authorization no debe romper los endpoints publicos (200),
 *   mientras que en los protegidos sigue respondiendo 401 (1022).
 * - 5.9: el detalle del alojamiento expone location { address, city, department, country }.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase5PublicAndLocationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private HotelRepository hotelRepository;

    @Test
    void tokenInvalidoNoRompeEndpointsPublicos() throws Exception {
        mockMvc.perform(get("/api/hotel/findByHotel")
                        .header("Authorization", "Bearer token.invalido.vencido"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/hotel/suggestions").param("q", "bo")
                        .header("Authorization", "Bearer token.invalido.vencido"))
                .andExpect(status().isOk());
    }

    @Test
    void tokenInvalidoEnRutaProtegidaDevuelve401() throws Exception {
        mockMvc.perform(get("/api/users/all")
                        .header("Authorization", "Bearer token.invalido.vencido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1022));
    }

    @Test
    void detalleDelHotelExponeUbicacionCompletaConDepartamentoYPais() throws Exception {
        Hotel hotel = hotelRepository.findAll().get(0);
        String expectedCity = hotel.getCity().getCitName();
        String expectedDepartment = hotel.getCity().getDepartment().getDepName();
        String expectedCountry = hotel.getCity().getDepartment().getPais().getPaiName();

        mockMvc.perform(get("/api/hotel/findDetailById/" + hotel.getHotSec()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.location.address").value(hotel.getHotAddress()))
                .andExpect(jsonPath("$.data.location.city").value(expectedCity))
                .andExpect(jsonPath("$.data.location.department").value(expectedDepartment))
                .andExpect(jsonPath("$.data.location.country").value(expectedCountry));
    }
}

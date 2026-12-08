package com.dh.demo;

import com.dh.demo.entity.Category;
import com.dh.demo.entity.Feature;
import com.dh.demo.entity.Hotel;
import com.dh.demo.repository.CategoryRepository;
import com.dh.demo.repository.HotelRepository;
import com.dh.demo.repository.IFeatureRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Sprint III - Fase 6 (feedback "Testing": operaciones de categorias y caracteristicas).
 *
 * Sin @Transactional a proposito: el 409 por "esta en uso" sale de la FK al hacer commit,
 * y dentro de la transaccion de un test ese commit no ocurre. Cada test borra lo que crea.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CategoryFeatureCrudTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private IFeatureRepository featureRepository;
    @Autowired private HotelRepository hotelRepository;
    @Autowired private TransactionTemplate tx;

    private RequestPostProcessor admin() {
        return SecurityMockMvcRequestPostProcessors.user("admin@sweetnest.com")
                .authorities(new SimpleGrantedAuthority("Administrador"));
    }

    /** Una categoria y una caracteristica que algun hotel sembrado usa. */
    private int usedCategoryId() {
        return tx.execute(s -> hotelRepository.findAll().stream()
                .flatMap(h -> h.getCategories().stream())
                .map(Category::getCatSec).findFirst().orElseThrow());
    }

    private int usedFeatureId() {
        return tx.execute(s -> hotelRepository.findAll().stream()
                .map(Hotel::getFeatures).flatMap(java.util.List::stream)
                .map(Feature::getFeaSec).findFirst().orElseThrow());
    }

    // ── Categorias ──────────────────────────────────────────────────────────

    @Test
    void categoriaCrudCompleto() throws Exception {
        String body = mockMvc.perform(post("/api/category/save").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"catName\":\"Montana\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.catEst").value("A"))
                .andReturn().getResponse().getContentAsString();
        int id = ((Number) JsonPath.read(body, "$.catSec")).intValue();

        mockMvc.perform(put("/api/category/update/" + id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"catName\":\"Montaña\",\"catEst\":\"I\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.catName").value("Montaña"))
                .andExpect(jsonPath("$.catEst").value("I"));

        mockMvc.perform(delete("/api/category/delete/" + id).with(admin()))
                .andExpect(status().isNoContent());
        assertFalse(categoryRepository.existsById(id));
    }

    @Test
    void borrarCategoriaEnUsoDevuelve409YNoLaBorra() throws Exception {
        int id = usedCategoryId();

        mockMvc.perform(delete("/api/category/delete/" + id).with(admin()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1017));
        assertTrue(categoryRepository.existsById(id));
    }

    @Test
    void categoriaInexistenteDevuelve404() throws Exception {
        mockMvc.perform(put("/api/category/update/99999").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"catName\":\"X\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/category/delete/99999").with(admin()))
                .andExpect(status().isNotFound());
    }

    // ── Caracteristicas ─────────────────────────────────────────────────────

    @Test
    void caracteristicaCrudCompleto() throws Exception {
        String body = mockMvc.perform(post("/api/feature").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"feaName\":\"Gimnasio\",\"feaEst\":\"A\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int id = ((Number) JsonPath.read(body, "$.data.feaSec")).intValue();

        mockMvc.perform(put("/api/feature/" + id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"feaName\":\"Gym\",\"feaEst\":\"A\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feaName").value("Gym"));

        mockMvc.perform(delete("/api/feature/" + id).with(admin()))
                .andExpect(status().isOk());
        assertFalse(featureRepository.existsById(id));
    }

    @Test
    void borrarCaracteristicaEnUsoDevuelve409YNoLaBorra() throws Exception {
        int id = usedFeatureId();

        mockMvc.perform(delete("/api/feature/" + id).with(admin()))
                .andExpect(status().isConflict());
        assertTrue(featureRepository.existsById(id));
    }

    @Test
    void caracteristicaInexistenteDevuelve404() throws Exception {
        mockMvc.perform(delete("/api/feature/99999").with(admin()))
                .andExpect(status().isNotFound());
    }
}

package com.dh.demo;

import com.dh.demo.entity.Feature;
import com.dh.demo.entity.Hotel;
import com.dh.demo.repository.HotelImagesRepository;
import com.dh.demo.repository.HotelRepository;
import com.dh.demo.repository.IFeatureRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Sprint III - Fase 3 (feedback "Alta de hotel con caracteristicas" y "Eliminacion de imagenes").
 *
 * Sin @Transactional a proposito: el archivo se borra en afterCommit, y con el rollback
 * de un test transaccional ese callback nunca correria. Cada test deja la BD como estaba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "app.upload.dir=target/test-uploads")
class HotelFeaturesAndImagesTests {

    private static final Path UPLOADS = Paths.get("target/test-uploads");

    @Autowired private MockMvc mockMvc;
    @Autowired private HotelRepository hotelRepository;
    @Autowired private IFeatureRepository featureRepository;
    @Autowired private HotelImagesRepository imagesRepository;
    @Autowired private TransactionTemplate tx;

    private RequestPostProcessor admin() {
        return SecurityMockMvcRequestPostProcessors.user("admin@sweetnest.com")
                .authorities(new SimpleGrantedAuthority("Administrador"));
    }

    private record SeedHotel(int citSec, int typSec) { }

    private SeedHotel seedHotel() {
        return tx.execute(s -> {
            Hotel h = hotelRepository.findAll().get(0);
            return new SeedHotel(h.getCity().getCitSec(), h.getType().getTypSec());
        });
    }

    private String hotelBody(String name, List<Integer> featureIds) {
        SeedHotel seed = seedHotel();
        return """
                {"hotName":"%s","hotDescription":"Prueba","hotAddress":"Calle 1",
                 "hotCost":100000,"hotState":"A","hotCitSec":%d,"typeId":%d,"featureIds":%s}
                """.formatted(name, seed.citSec(), seed.typSec(), featureIds);
    }

    private int createHotel(String name, List<Integer> featureIds) throws Exception {
        String body = mockMvc.perform(post("/api/hotel/save").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(hotelBody(name, featureIds)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.hotSec")).intValue();
    }

    private List<Integer> twoFeatureIds() {
        return featureRepository.findAll().stream().limit(2).map(Feature::getFeaSec).toList();
    }

    private int uploadImage(int hotSec) throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "foto.png", "image/png", new byte[]{1, 2, 3, 4});

        String body = mockMvc.perform(multipart("/api/hotel-images/save").file(file)
                        .param("hotSec", String.valueOf(hotSec))
                        .param("hotImgPri", "1")
                        .with(admin()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.hotImgSec")).intValue();
    }

    private Path fileOf(int hotImgSec) {
        String url = imagesRepository.findById(hotImgSec).orElseThrow().getHotImgUrl();
        return UPLOADS.resolve(url.substring(1));
    }

    // ── Alta con caracteristicas ────────────────────────────────────────────

    @Test
    void crearHotelConCaracteristicasEnUnSoloRequest() throws Exception {
        List<Integer> ids = twoFeatureIds();
        assertEquals(2, ids.size(), "El DataInitializer siembra al menos 2 caracteristicas");

        String body = mockMvc.perform(post("/api/hotel/save").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(hotelBody("Con features", ids)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.features.length()").value(2))
                .andReturn().getResponse().getContentAsString();

        int hotSec = ((Number) JsonPath.read(body, "$.hotSec")).intValue();
        int saved = tx.execute(s -> hotelRepository.findById(hotSec).orElseThrow().getFeatures().size());
        assertEquals(2, saved);

        mockMvc.perform(delete("/api/hotel/delete/" + hotSec).with(admin())).andExpect(status().isNoContent());
    }

    @Test
    void crearHotelConCaracteristicaInexistenteDevuelve404() throws Exception {
        mockMvc.perform(post("/api/hotel/save").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(hotelBody("Feature mala", List.of(99999))))
                .andExpect(status().isNotFound());
    }

    @Test
    void editarConListaVaciaQuitaLasCaracteristicas() throws Exception {
        int hotSec = createHotel("Quitar features", twoFeatureIds());

        mockMvc.perform(put("/api/hotel/update/" + hotSec).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(hotelBody("Quitar features", List.of())))
                .andExpect(status().isOk());

        int saved = tx.execute(s -> hotelRepository.findById(hotSec).orElseThrow().getFeatures().size());
        assertEquals(0, saved);

        mockMvc.perform(delete("/api/hotel/delete/" + hotSec).with(admin())).andExpect(status().isNoContent());
    }

    // ── Eliminacion de imagenes ─────────────────────────────────────────────

    @Test
    void borrarImagenBorraTambienElArchivo() throws Exception {
        int hotSec = createHotel("Con imagen", List.of());
        int hotImgSec = uploadImage(hotSec);
        Path file = fileOf(hotImgSec);
        assertTrue(Files.exists(file), "El upload guarda el archivo");

        mockMvc.perform(delete("/api/hotel-images/delete/" + hotImgSec).with(admin()))
                .andExpect(status().isNoContent());

        assertFalse(imagesRepository.existsById(hotImgSec));
        assertFalse(Files.exists(file), "El archivo fisico tambien se borra");

        mockMvc.perform(delete("/api/hotel/delete/" + hotSec).with(admin())).andExpect(status().isNoContent());
    }

    @Test
    void borrarHotelBorraLosArchivosDeSusImagenes() throws Exception {
        int hotSec = createHotel("Hotel a borrar", List.of());
        Path first = fileOf(uploadImage(hotSec));
        Path second = fileOf(uploadImage(hotSec));

        mockMvc.perform(delete("/api/hotel/delete/" + hotSec).with(admin()))
                .andExpect(status().isNoContent());

        assertFalse(hotelRepository.existsById(hotSec));
        assertFalse(Files.exists(first));
        assertFalse(Files.exists(second));
    }

    @Test
    void borrarImagenInexistenteDevuelve404() throws Exception {
        mockMvc.perform(delete("/api/hotel-images/delete/99999").with(admin()))
                .andExpect(status().isNotFound());
    }
}

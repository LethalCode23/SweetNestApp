package com.dh.demo;

import com.dh.demo.repository.IProfileRepository;
import com.dh.demo.service.IEmailService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Sprint III - Fase 6 (feedback "Testing": registro de usuarios y asignacion de roles).
 * A diferencia de SecurityAuthorizationTests, aca no se simula el usuario: se registra,
 * se hace login de verdad y se usa el JWT que devuelve el backend.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthRegisterTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private IProfileRepository profileRepository;

    @MockitoBean private IEmailService emailService;

    private ResultActions register(String email, String password, Long profileId) throws Exception {
        return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Ana","lastName":"Test","email":"%s","password":"%s","profileId":%s}
                """.formatted(email, password, profileId)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    private String tokenOf(String email, String password) throws Exception {
        String body = login(email, password).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.auth.token");
    }

    private Long adminProfileId() {
        return profileRepository.findAll().stream()
                .filter(p -> p.getName().equals("Administrador")).findFirst().orElseThrow().getId();
    }

    @Test
    void registroYLoginDevuelvenElPerfilUsuario() throws Exception {
        register("nueva@test.com", "Secreta123", null)
                .andExpect(status().is2xxSuccessful())
                .andExpect(jsonPath("$.data.user.profile.proName").value("Usuario"));

        login("nueva@test.com", "Secreta123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.profile.proName").value("Usuario"))
                .andExpect(jsonPath("$.data.auth.token").isNotEmpty());
    }

    @Test
    void quienSeRegistraComoAdminRecibeUnTokenSinPermisosDeAdmin() throws Exception {
        register("intruso@test.com", "Secreta123", adminProfileId()).andExpect(status().is2xxSuccessful());
        String token = tokenOf("intruso@test.com", "Secreta123");

        mockMvc.perform(get("/api/users/all").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1018));
        mockMvc.perform(post("/api/category/save").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"catName\":\"Hack\"}"))
                .andExpect(status().isForbidden());

        // Lo que si le corresponde a un usuario comun sigue funcionando con el mismo token
        mockMvc.perform(get("/api/favorites").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void elTokenDelAdminTieneAccesoDeAdmin() throws Exception {
        String token = tokenOf("admin@sweetnest.com", "Admin123");

        mockMvc.perform(get("/api/users/all").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void emailDuplicadoDevuelve409() throws Exception {
        register("usuario@sweetnest.com", "Secreta123", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    void passwordCortaDevuelve400() throws Exception {
        register("corta@test.com", "123", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001));
    }

    @Test
    void loginConPasswordIncorrectaDevuelve401() throws Exception {
        login("usuario@sweetnest.com", "otraClave")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1003));
    }
}

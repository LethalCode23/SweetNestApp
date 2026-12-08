package com.dh.demo;

import com.dh.demo.entity.Profile;
import com.dh.demo.entity.User;
import com.dh.demo.repository.IProfileRepository;
import com.dh.demo.repository.IUserRepository;
import com.dh.demo.service.IEmailService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Sprint III - Fase 1 (feedback "Autorizacion y permisos en el backend"):
 * un usuario comun no puede darse permisos de administrador ni ejecutar
 * operaciones de administracion. Se prueba sobre todo lo que se RECHAZA.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityAuthorizationTests {

    private static final String GUEST = "usuario@sweetnest.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private IProfileRepository profileRepository;
    @Autowired private IUserRepository userRepository;

    /** El registro manda un email (@Async): en los tests no se envia nada. */
    @MockitoBean private IEmailService emailService;

    // ── helpers ─────────────────────────────────────────────────────────────

    private RequestPostProcessor admin() {
        return SecurityMockMvcRequestPostProcessors.user("admin@sweetnest.com")
                .authorities(new SimpleGrantedAuthority("Administrador"));
    }

    private RequestPostProcessor guest() {
        return SecurityMockMvcRequestPostProcessors.user(GUEST)
                .authorities(new SimpleGrantedAuthority("Usuario"));
    }

    private Profile profile(String name) {
        return profileRepository.findAll().stream()
                .filter(p -> p.getName().equals(name)).findFirst().orElseThrow();
    }

    private User user(String email) {
        return userRepository.findByUserEmail(email).orElseThrow();
    }

    private ResultActions json(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String registerBody(String email, Long profileId) {
        return """
                {"firstName":"Ana","lastName":"Test","email":"%s","password":"Secreta123","profileId":%s}
                """.formatted(email, profileId);
    }

    private void expectForbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(1018));
    }

    // ── 1. Registro ─────────────────────────────────────────────────────────

    @Test
    void registroPublicoIgnoraElPerfilAdministrador() throws Exception {
        Long adminProfileId = profile("Administrador").getId();

        json(post("/api/auth/register"), registerBody("hacker@test.com", adminProfileId))
                .andExpect(status().is2xxSuccessful());

        assertEquals("Usuario", user("hacker@test.com").getProfile().getName(),
                "El registro publico siempre usa el perfil por defecto");
    }

    @Test
    void registroHechoPorAdminRespetaElPerfil() throws Exception {
        Long adminProfileId = profile("Administrador").getId();

        json(post("/api/auth/register").with(admin()), registerBody("nuevo.admin@test.com", adminProfileId))
                .andExpect(status().is2xxSuccessful());

        assertEquals("Administrador", user("nuevo.admin@test.com").getProfile().getName());
    }

    @Test
    void registroSinEmailNiPasswordDevuelve400() throws Exception {
        json(post("/api/auth/register"), "{\"firstName\":\"Ana\",\"lastName\":\"Test\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001));
    }

    // ── 2. Usuarios ─────────────────────────────────────────────────────────

    @Test
    void usuarioComunNoPuedeListarUsuarios() throws Exception {
        expectForbidden(mockMvc.perform(get("/api/users/all").with(guest())));
    }

    @Test
    void usuarioComunNoPuedeConvertirseEnAdministrador() throws Exception {
        User me = user(GUEST);
        Long adminProfileId = profile("Administrador").getId();

        expectForbidden(json(put("/api/users/" + me.getUserSec()).with(guest()), """
                {"firstName":"%s","lastName":"%s","email":"%s","profileId":%d}
                """.formatted(me.getUserFirstName(), me.getUserLastName(), me.getUserEmail(), adminProfileId)));

        assertEquals("Usuario", user(GUEST).getProfile().getName());
    }

    @Test
    void usuarioComunNoPuedeBorrarUsuarios() throws Exception {
        User admin = user("admin@sweetnest.com");
        expectForbidden(mockMvc.perform(delete("/api/users/" + admin.getUserSec()).with(guest())));
    }

    @Test
    void adminPuedeListarUsuarios() throws Exception {
        mockMvc.perform(get("/api/users/all").with(admin()))
                .andExpect(status().isOk());
    }

    @Test
    void adminSinProfileIdNoCambiaElPerfil() throws Exception {
        User me = user(GUEST);

        json(put("/api/users/" + me.getUserSec()).with(admin()), """
                {"firstName":"Nombre","lastName":"Nuevo","email":"%s"}
                """.formatted(me.getUserEmail()))
                .andExpect(status().isOk());

        assertEquals("Usuario", user(GUEST).getProfile().getName());
    }

    // ── 3. Perfiles y permisos ──────────────────────────────────────────────

    @Test
    void usuarioComunNoPuedeCrearPerfiles() throws Exception {
        expectForbidden(json(post("/api/profile/save").with(guest()),
                "{\"proName\":\"Hack\",\"proState\":\"A\",\"isDefault\":\"N\",\"hasControlAccess\":\"S\"}"));
    }

    @Test
    void usuarioComunNoPuedeModificarPermisosDelAdministrador() throws Exception {
        Long adminProfileId = profile("Administrador").getId();

        expectForbidden(json(patch("/api/profiles/" + adminProfileId + "/modules/1/entry-allowed").with(guest()),
                "{\"entryAllowed\":false}"));
        expectForbidden(mockMvc.perform(
                post("/api/PermissionProMod/" + adminProfileId + "/modules/1/submodules/1").with(guest())));
        expectForbidden(mockMvc.perform(
                patch("/api/PermissionProModPer/" + adminProfileId + "/modules/1/submodules/1/actions/R").with(guest())));
    }

    @Test
    void usuarioComunSoloVeLosModulosDeSuPerfil() throws Exception {
        mockMvc.perform(get("/api/profiles/" + profile("Usuario").getId() + "/modules").with(guest()))
                .andExpect(status().isOk());

        expectForbidden(mockMvc.perform(
                get("/api/profiles/" + profile("Administrador").getId() + "/modules").with(guest())));
    }

    // ── 4. Categorias y hoteles ─────────────────────────────────────────────

    @Test
    void usuarioComunNoPuedeCrearNiBorrarCategorias() throws Exception {
        expectForbidden(json(post("/api/category/save").with(guest()), "{\"catName\":\"Hack\",\"catEst\":\"A\"}"));
        expectForbidden(mockMvc.perform(delete("/api/category/delete/1").with(guest())));
    }

    @Test
    void usuarioComunNoPuedeBorrarHoteles() throws Exception {
        expectForbidden(mockMvc.perform(delete("/api/hotel/delete/1").with(guest())));
    }

    @Test
    void usuarioComunNoPuedeTocarCatalogos() throws Exception {
        expectForbidden(json(post("/api/feature").with(guest()), "{}"));
        expectForbidden(json(post("/api/city/save").with(guest()), "{}"));
        expectForbidden(mockMvc.perform(delete("/api/hotel-images/delete/1").with(guest())));
    }

    @Test
    void adminPuedeCrearCategorias() throws Exception {
        json(post("/api/category/save").with(admin()), "{\"catName\":\"Montana\",\"catEst\":\"A\"}")
                .andExpect(status().isCreated());
    }

    // ── 5. Sin sesion ───────────────────────────────────────────────────────

    @Test
    void sinTokenDevuelve401ConCuerpo() throws Exception {
        mockMvc.perform(get("/api/users/all"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1022));
    }

    @Test
    void endpointsPublicosSiguenAbiertos() throws Exception {
        mockMvc.perform(get("/api/category/all")).andExpect(status().isOk());
    }
}

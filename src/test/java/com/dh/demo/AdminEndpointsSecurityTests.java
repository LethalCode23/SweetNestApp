package com.dh.demo;

import com.dh.demo.service.IEmailService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Stream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Sprint III - Fase 6: matriz completa de endpoints de administracion.
 * Un usuario comun recibe 403/1018 y alguien sin sesion 401/1022 en TODOS.
 * Si se agrega un endpoint de administracion nuevo, sumarlo a {@link #adminOnly()}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminEndpointsSecurityTests {

    /** La creacion de reservas dispara el correo de confirmacion: se mockea para no usar SMTP. */
    @MockitoBean private IEmailService emailService;

    @Autowired private MockMvc mockMvc;

    static Stream<Arguments> adminOnly() {
        return Stream.of(
                // hoteles e imagenes
                Arguments.of(HttpMethod.POST, "/api/hotel/save"),
                Arguments.of(HttpMethod.PUT, "/api/hotel/update/1"),
                Arguments.of(HttpMethod.DELETE, "/api/hotel/delete/1"),
                Arguments.of(HttpMethod.POST, "/api/hotel-images/save"),
                Arguments.of(HttpMethod.DELETE, "/api/hotel-images/delete/1"),
                // tipos y unidades
                Arguments.of(HttpMethod.POST, "/api/hotel-types"),
                Arguments.of(HttpMethod.PUT, "/api/hotel-types/1"),
                Arguments.of(HttpMethod.DELETE, "/api/hotel-types/1"),
                Arguments.of(HttpMethod.POST, "/api/hotel-unit"),
                Arguments.of(HttpMethod.PUT, "/api/hotel-unit/1"),
                Arguments.of(HttpMethod.DELETE, "/api/hotel-unit/1"),
                // catalogos
                Arguments.of(HttpMethod.POST, "/api/category/save"),
                Arguments.of(HttpMethod.PUT, "/api/category/update/1"),
                Arguments.of(HttpMethod.DELETE, "/api/category/delete/1"),
                Arguments.of(HttpMethod.POST, "/api/feature"),
                Arguments.of(HttpMethod.PUT, "/api/feature/1"),
                Arguments.of(HttpMethod.DELETE, "/api/feature/1"),
                Arguments.of(HttpMethod.POST, "/api/city/save"),
                Arguments.of(HttpMethod.PUT, "/api/city/update/1"),
                Arguments.of(HttpMethod.DELETE, "/api/city/delete/1"),
                Arguments.of(HttpMethod.POST, "/api/country/save"),
                Arguments.of(HttpMethod.PUT, "/api/country/update/1"),
                Arguments.of(HttpMethod.DELETE, "/api/country/delete/1"),
                Arguments.of(HttpMethod.POST, "/api/department/save"),
                Arguments.of(HttpMethod.PUT, "/api/department/update/1"),
                Arguments.of(HttpMethod.DELETE, "/api/department/delete/1"),
                // usuarios
                Arguments.of(HttpMethod.GET, "/api/users/all"),
                Arguments.of(HttpMethod.GET, "/api/users/1"),
                Arguments.of(HttpMethod.GET, "/api/users/findByEmail/admin@sweetnest.com"),
                Arguments.of(HttpMethod.PUT, "/api/users/1"),
                Arguments.of(HttpMethod.DELETE, "/api/users/1"),
                // perfiles, modulos y permisos
                Arguments.of(HttpMethod.GET, "/api/profile/all"),
                Arguments.of(HttpMethod.POST, "/api/profile/save"),
                Arguments.of(HttpMethod.PUT, "/api/profile/1"),
                Arguments.of(HttpMethod.DELETE, "/api/profile/1"),
                Arguments.of(HttpMethod.POST, "/api/module/save"),
                Arguments.of(HttpMethod.POST, "/api/PermissionProMod/1/modules/1/submodules/1"),
                Arguments.of(HttpMethod.DELETE, "/api/PermissionProMod/1/modules/1/submodules/1"),
                Arguments.of(HttpMethod.PATCH, "/api/PermissionProModPer/1/modules/1/submodules/1/actions/R"),
                Arguments.of(HttpMethod.PATCH, "/api/profiles/1/modules/1/entry-allowed"),
                // otros
                Arguments.of(HttpMethod.POST, "/api/emails/send-simple-email"),
                Arguments.of(HttpMethod.GET, "/api/reservations")
        );
    }

    @ParameterizedTest(name = "usuario comun: {0} {1} -> 403")
    @MethodSource("adminOnly")
    void usuarioComunRecibe403(HttpMethod method, String url) throws Exception {
        mockMvc.perform(request(method, url)
                        .with(SecurityMockMvcRequestPostProcessors.user("usuario@sweetnest.com")
                                .authorities(new SimpleGrantedAuthority("Usuario")))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1018));
    }

    @ParameterizedTest(name = "sin sesion: {0} {1} -> 401")
    @MethodSource("adminOnly")
    void sinSesionRecibe401(HttpMethod method, String url) throws Exception {
        mockMvc.perform(request(method, url).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1022));
    }
}

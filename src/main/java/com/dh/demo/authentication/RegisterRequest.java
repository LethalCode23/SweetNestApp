package com.dh.demo.authentication;

import com.dh.demo.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter // Genera los get
@Setter // Genera los set
@ToString // Para que el println se vea bien
@NoArgsConstructor // VITAL para Jackson
@AllArgsConstructor
@Builder
public class RegisterRequest {

    @NotBlank(message = "{validation.required}")
    private String firstName;

    @NotBlank(message = "{validation.required}")
    private String lastName;

    @NotBlank(message = "{validation.required}")
    @Email
    private String email;

    @NotBlank(message = "{validation.required}")
    @Size(min = 6)
    private String password;

    /**
     * Solo se respeta si quien registra ya está logueado como Administrador
     * (alta de usuarios desde el panel). En el registro público se ignora y
     * se asigna el perfil por defecto. Ver UserService.save.
     */
    private Long profileId;
}
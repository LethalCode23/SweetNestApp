package com.dh.demo.controller;

import com.dh.demo.config.i18n.MessageService;
import com.dh.demo.dto.response.ApiResponse;
import com.dh.demo.dto.response.ContactInfoResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Pattern;

/**
 * HU contacto por WhatsApp: el numero de soporte vive en la configuracion (app.contact.*)
 * para poder cambiarlo sin recompilar el front. Endpoint publico (no exige sesion).
 */
@RestController
@RequestMapping("api/contact")
public class ContactController {

    /** E.164 sin "+": codigo de pais + numero, de 8 a 15 digitos. */
    private static final Pattern E164_DIGITS = Pattern.compile("^[1-9]\\d{7,14}$");

    private final MessageService messageService;
    private final ContactInfoResponse contactInfo;

    public ContactController(MessageService messageService,
                             @Value("${app.contact.whatsapp:}") String whatsapp,
                             @Value("${app.contact.name:SweetNest}") String name,
                             @Value("${app.contact.hours:}") String hours,
                             @Value("${app.contact.email:}") String email) {
        this.messageService = messageService;
        // Se aceptan espacios, guiones o "+" en la configuracion; al front viajan solo digitos.
        // Si el numero no es valido viaja null y el front muestra "no disponible".
        String digits = whatsapp.replaceAll("\\D", "");
        this.contactInfo = ContactInfoResponse.builder()
                .whatsappNumber(E164_DIGITS.matcher(digits).matches() ? digits : null)
                .displayName(name)
                .hours(hours.isBlank() ? null : hours)
                .email(email.isBlank() ? null : email)
                .build();
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ContactInfoResponse>> getContact() {
        return ResponseEntity.ok(ApiResponse.success(messageService.getMessage("contact.found"), contactInfo));
    }
}

package com.dh.demo.dto.response;

import lombok.Builder;
import lombok.Value;

/**
 * Datos publicos de contacto de SweetNest (boton de WhatsApp del front).
 * whatsappNumber: solo digitos, formato internacional sin "+" (ej. 573001234567), o null si no hay uno valido.
 */
@Value
@Builder
public class ContactInfoResponse {
    String whatsappNumber;
    String displayName;
    String hours;
    String email;
}

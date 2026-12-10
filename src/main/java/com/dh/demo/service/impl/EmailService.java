package com.dh.demo.service.impl;

import com.dh.demo.dto.BookingEmailDTO;
import com.dh.demo.dto.RegistrationEmailDTO;
import com.dh.demo.dto.request.EmailRequestDTO;
import com.dh.demo.exception.EmailSendingException;
import com.dh.demo.service.IEmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService implements IEmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    // Contacto de respaldo: se usa cuando el hotel no tiene anfitrion asignado
    @Value("${app.contact.name:SweetNest}")
    private String contactName;

    @Value("${app.contact.email:}")
    private String contactEmail;

    @Value("${app.contact.whatsapp:}")
    private String contactWhatsapp;

    @Value("${app.contact.hours:}")
    private String contactHours;

    @Override
    @Async
    public void sendSimpleEmail(EmailRequestDTO emailRequest) {

        try {

            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(emailRequest.getTo());
            message.setSubject(emailRequest.getSubject());
            message.setText(emailRequest.getBody());

            mailSender.send(message);
            log.info("Correo enviado exitosamente a {}", emailRequest.getTo());

        } catch (Exception ex) {
            log.error("Error al enviar correo a {}", emailRequest.getTo(), ex);
            throw new EmailSendingException("No se pudo enviar el correo a " + emailRequest.getTo());
        }
    }

    @Override
    @Async
    public void sendHtmlEmail(EmailRequestDTO emailRequest) {

        try {

            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(emailRequest.getTo());
            helper.setSubject(emailRequest.getSubject());
            helper.setText(emailRequest.getBody(), true); // true = contenido HTML

            mailSender.send(mimeMessage);
            log.info("Correo HTML enviado exitosamente a {}", emailRequest.getTo());

        } catch (MessagingException ex) {
            log.error("Error al enviar correo HTML a {}", emailRequest.getTo(), ex);
            throw new EmailSendingException("No se pudo enviar el correo a " + emailRequest.getTo());
        }
    }

    @Override
    @Async
    public void sendBookingConfirmation(BookingEmailDTO data) {

        EmailRequestDTO emailRequest = EmailRequestDTO.builder()
                .to(data.getTo())
                .subject(buildBookingSubject(data))
                .body(buildBookingEmailHtml(data))
                .build();

        sendHtmlEmail(emailRequest);
    }

    /** Asunto segun el estado de la reserva. Publico para poder testearlo sin enviar. */
    public String buildBookingSubject(BookingEmailDTO data) {
        String prefix = isPending(data)
                ? "Reserva recibida (pendiente de confirmación)"
                : "Reserva confirmada";
        return prefix + " #" + data.getReservationId() + " - " + data.getHotelName();
    }

    /**
     * HTML del correo de reserva. Layout con tablas y CSS inline (compatible con
     * clientes de correo) + media query para apilar en pantallas chicas.
     * Todo dato variable se escapa. Publico para poder testearlo sin enviar.
     */
    public String buildBookingEmailHtml(BookingEmailDTO data) {

        boolean pending = isPending(data);
        boolean hasHost = data.getProviderEmail() != null && !data.getProviderEmail().isBlank();

        String providerName = hasHost ? data.getProviderName() : contactName;
        String providerEmail = hasHost ? data.getProviderEmail() : contactEmail;
        String whatsappDigits = contactWhatsapp == null ? "" : contactWhatsapp.replaceAll("\\D", "");

        String statusLabel = pending ? "Pendiente de confirmación" : "Confirmada";
        String statusColor = pending ? "#B26A00" : "#1E7B34";
        String statusBg = pending ? "#FFF4E0" : "#E6F4EA";
        String intro = pending
                ? "Recibimos tu reserva. El alojamiento debe confirmarla; te avisaremos en cuanto lo haga."
                : "¡Tu reserva está confirmada! Aquí tienes todos los detalles de tu estadía.";

        String location = joinNonBlank(data.getHotelAddress(), data.getCityName());
        String unitLine = data.getUnitName() != null && !data.getUnitName().equals(data.getHotelName())
                ? data.getUnitName() : null;

        StringBuilder rows = new StringBuilder();
        rows.append(row("Alojamiento", data.getHotelName()));
        if (unitLine != null) rows.append(row("Unidad", unitLine));
        if (!location.isEmpty()) rows.append(row("Dirección", location));
        rows.append(row("Check-in", data.getCheckIn()));
        rows.append(row("Check-out", data.getCheckOut()));
        rows.append(row("Noches", String.valueOf(data.getNights())));
        rows.append(row("Huéspedes", String.valueOf(data.getGuests())));
        if (data.getArrivalTime() != null) rows.append(row("Hora estimada de llegada", data.getArrivalTime()));
        rows.append(row("N.º de reserva", "#" + data.getReservationId()));
        if (data.getCreatedAt() != null) rows.append(row("Reservada el", data.getCreatedAt()));

        StringBuilder contact = new StringBuilder();
        contact.append(row(hasHost ? "Anfitrión" : "Contacto", providerName));
        contact.append(rowHtml("Correo", "<a href=\"mailto:" + esc(providerEmail)
                + "\" style=\"color:#115D8C;text-decoration:none;\">" + esc(providerEmail) + "</a>"));
        if (!whatsappDigits.isEmpty()) {
            contact.append(rowHtml(hasHost ? "Soporte SweetNest" : "WhatsApp",
                    "<a href=\"https://wa.me/" + whatsappDigits
                    + "\" style=\"color:#115D8C;text-decoration:none;\">WhatsApp +" + whatsappDigits + "</a>"));
        }
        if (contactHours != null && !contactHours.isBlank()) {
            contact.append(row("Horario de atención", contactHours));
        }

        return BOOKING_TEMPLATE
                .replace("{{preheader}}", esc((pending ? "Reserva recibida" : "Reserva confirmada")
                        + " en " + data.getHotelName() + " · " + data.getCheckIn()))
                .replace("{{guestName}}", esc(data.getGuestName()))
                .replace("{{intro}}", esc(intro))
                .replace("{{statusLabel}}", esc(statusLabel))
                .replace("{{statusColor}}", statusColor)
                .replace("{{statusBg}}", statusBg)
                .replace("{{rows}}", rows.toString())
                .replace("{{total}}", esc(data.getTotalPrice()))
                .replace("{{contactRows}}", contact.toString())
                .replace("{{reservationUrl}}", esc(data.getReservationUrl()))
                .replace("{{brand}}", esc(contactName));
    }

    private static boolean isPending(BookingEmailDTO data) {
        return "PENDING".equalsIgnoreCase(data.getStatus());
    }

    private static String esc(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value, "UTF-8");
    }

    private static String joinNonBlank(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isBlank()) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(p.trim());
        }
        return sb.toString();
    }

    private static String row(String label, String value) {
        return rowHtml(label, esc(value));
    }

    /** Fila etiqueta/valor; en pantallas chicas las dos celdas se apilan (.sn-col). */
    private static String rowHtml(String label, String valueHtml) {
        return "<tr>"
                + "<td class=\"sn-col sn-label\" width=\"40%\" style=\"padding:8px 0;border-bottom:1px solid #EEF1F4;"
                + "color:#5B6770;font-size:14px;vertical-align:top;\">" + esc(label) + "</td>"
                + "<td class=\"sn-col\" style=\"padding:8px 0;border-bottom:1px solid #EEF1F4;color:#1F2933;"
                + "font-size:14px;font-weight:600;vertical-align:top;\">" + valueHtml + "</td>"
                + "</tr>";
    }

    private static final String BOOKING_TEMPLATE = """
            <!DOCTYPE html>
            <html lang="es">
            <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <meta name="x-apple-disable-message-reformatting">
            <title>Tu reserva en SweetNest</title>
            <style>
              @media only screen and (max-width: 600px) {
                .sn-container { width: 100% !important; }
                .sn-pad { padding: 20px !important; }
                .sn-col { display: block !important; width: 100% !important; }
                .sn-label { padding-bottom: 0 !important; border-bottom: 0 !important; }
                .sn-btn { display: block !important; }
              }
            </style>
            </head>
            <body style="margin:0;padding:0;background-color:#F3F5F7;font-family:Arial,Helvetica,sans-serif;">
            <div style="display:none;max-height:0;overflow:hidden;opacity:0;">{{preheader}}</div>
            <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="background-color:#F3F5F7;">
              <tr>
                <td align="center" style="padding:24px 12px;">
                  <table role="presentation" class="sn-container" width="600" cellpadding="0" cellspacing="0" border="0"
                         style="width:600px;max-width:600px;background-color:#FFFFFF;border-radius:12px;overflow:hidden;">
                    <tr>
                      <td style="background-color:#115D8C;padding:24px 32px;color:#FFFFFF;font-size:24px;font-weight:bold;">
                        SweetNest
                      </td>
                    </tr>
                    <tr>
                      <td class="sn-pad" style="padding:32px;">
                        <p style="margin:0 0 8px;font-size:20px;color:#1F2933;font-weight:bold;">¡Hola {{guestName}}!</p>
                        <p style="margin:0 0 16px;font-size:15px;line-height:22px;color:#3E4C59;">{{intro}}</p>
                        <p style="margin:0 0 24px;">
                          <span style="display:inline-block;padding:6px 12px;border-radius:999px;font-size:13px;font-weight:bold;color:{{statusColor}};background-color:{{statusBg}};">{{statusLabel}}</span>
                        </p>

                        <p style="margin:0 0 8px;font-size:16px;font-weight:bold;color:#0B3B59;">Tu reserva</p>
                        <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
                          {{rows}}
                        </table>
                        <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
                               style="margin-top:12px;background-color:#F3F8FB;border-radius:8px;">
                          <tr>
                            <td style="padding:14px 16px;font-size:15px;color:#0B3B59;font-weight:bold;">Total</td>
                            <td align="right" style="padding:14px 16px;font-size:18px;color:#0B3B59;font-weight:bold;">{{total}}</td>
                          </tr>
                        </table>

                        <p style="margin:28px 0 8px;font-size:16px;font-weight:bold;color:#0B3B59;">Contacto del alojamiento</p>
                        <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
                          {{contactRows}}
                        </table>

                        <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin-top:28px;" width="100%">
                          <tr>
                            <td align="center">
                              <a class="sn-btn" href="{{reservationUrl}}"
                                 style="display:inline-block;background-color:#115D8C;color:#FFFFFF;text-decoration:none;font-size:15px;font-weight:bold;padding:14px 28px;border-radius:8px;">
                                Ver mi reserva
                              </a>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:20px 32px;background-color:#F8FAFB;color:#7B8794;font-size:12px;line-height:18px;text-align:center;">
                        Recibiste este correo porque hiciste una reserva con tu cuenta de {{brand}}.<br>
                        Si no reconoces esta reserva, contáctanos respondiendo a este correo.
                      </td>
                    </tr>
                  </table>
                </td>
              </tr>
            </table>
            </body>
            </html>
            """;

    @Override
    @Async
    public void sendRegistrationConfirmation(RegistrationEmailDTO data) {

        String subject = "¡Bienvenido a SweetNest! Confirma tu registro";

        String body = String.format("""
            <h2>¡Hola %s!</h2>
            <p>Tu cuenta ha sido creada exitosamente en SweetNest.</p>
            <p><strong>Usuario:</strong> %s</p>
            <p><strong>Correo registrado:</strong> %s</p>
            <p>Si estos datos son correctos, ya puedes iniciar sesión con tu cuenta:</p>
            <p><a href="%s">Iniciar sesión</a></p>
            <p>Si no reconoces este registro, ignora este correo.</p>
            """, data.getUsername(), data.getUsername(), data.getTo(), data.getLoginUrl());

        EmailRequestDTO emailRequest = EmailRequestDTO.builder()
                .to(data.getTo())
                .subject(subject)
                .body(body)
                .build();

        sendHtmlEmail(emailRequest);
    }
}
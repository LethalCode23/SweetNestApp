# Plan: correo automático de confirmación de reserva

## Estado
- ✅ Fase 1: backend, con el evento enviado después del commit y la plantilla HTML responsive (2026-12-09)
- ✅ Fase 2: aviso en la página de confirmación del frontend (2026-12-09)
- ⏳ Fase 3: prueba manual con SMTP real (Gmail de escritorio y celular) + commit

## Contexto
HU: después de crear una reserva, el usuario registrado recibe un correo automático con:
- el producto reservado
- la fecha y hora de la reserva
- el contacto del proveedor

El correo va al email del registro, sale en un plazo razonable (menos de 24 h) y tiene un diseño claro que se ve bien en
cualquier dispositivo.

## Diseño
- `ReservationService.create` publica `ReservationCreatedEvent(BookingEmailDTO)`. El DTO lo arma
  `ReservationMapper.toBookingEmail` **dentro de la transacción**, porque las relaciones son LAZY.
- `ReservationEmailListener` (`@TransactionalEventListener(AFTER_COMMIT)`) llama a
  `IEmailService.sendBookingConfirmation(BookingEmailDTO)`, que es `@Async`:
  - si hay rollback, no sale ningún correo;
  - el HTTP no espera al SMTP;
  - un fallo de correo no rompe la reserva.
- Proveedor = `Hotel.host` (nombre y correo). Si el hotel no tiene anfitrión, se usa `app.contact.*`. El WhatsApp de
  soporte va siempre.
- Plantilla: `EmailService.buildBookingEmailHtml`.
  - Tablas con CSS inline y una media query de 600px.
  - Todo dato variable pasa por `HtmlUtils.htmlEscape`.
  - Asunto y texto cambian según `CONFIRMED` / `PENDING`.
- Propiedad nueva: `app.frontend.base-url`, que arma el link "Ver mi reserva".

## Tests
- `ReservationEmailTests`:
  - `Template`: plantilla, asunto, fallback de contacto y escape.
  - `AfterCreate`: integración sin `@Transactional`, para que el commit ocurra y salga el correo.
- Las clases de test que crean reservas mockean `IEmailService` con `@MockitoBean`.

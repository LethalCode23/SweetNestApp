package com.dh.demo.mapper;

import com.dh.demo.dto.BookingEmailDTO;
import com.dh.demo.dto.response.ReservationResponse;
import com.dh.demo.entity.Hotel;
import com.dh.demo.entity.Reservation;
import com.dh.demo.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Component
public class ReservationMapper {

    private static final Locale ES_CO = Locale.forLanguageTag("es-CO");
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ES_CO);
    private static final DateTimeFormatter DATE_TIME_FMT =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy, HH:mm", ES_CO);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @Value("${app.frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl;

    public ReservationResponse toDto(Reservation entity) {

        long nights = ChronoUnit.DAYS.between(entity.getResCheckIn(), entity.getResCheckOut());

        return ReservationResponse.builder()
                .resSec(entity.getResSec())
                .unitId(entity.getUnit().getUniSec())
                .unitName(entity.getUnit().getUniName())
                .hotSec(entity.getUnit().getHotel().getHotSec())
                .hotName(entity.getUnit().getHotel().getHotName())
                .userId(entity.getUser().getUserSec())
                .userEmail(entity.getUser().getUserEmail())
                .checkIn(entity.getResCheckIn())
                .checkOut(entity.getResCheckOut())
                .nights((int) nights)
                .guests(entity.getResGuests())
                .pricePerNight(entity.getResPrice())
                .totalPrice(entity.getResTotal())
                .status(entity.getResStatus())
                .createdAt(entity.getResCreatedAt())
                .arrivalTime(entity.getResArrivalTime())
                .comments(entity.getResComments())
                .build();
    }

    /**
     * Datos del correo de confirmacion. Llamar dentro de la transaccion:
     * lee las relaciones LAZY (usuario, unidad, hotel, ciudad, anfitrion).
     */
    public BookingEmailDTO toBookingEmail(Reservation entity) {

        User user = entity.getUser();
        Hotel hotel = entity.getUnit().getHotel();
        User host = hotel.getHost();

        NumberFormat money = NumberFormat.getCurrencyInstance(ES_CO);
        money.setMaximumFractionDigits(0);

        return BookingEmailDTO.builder()
                .to(user.getUserEmail())
                .guestName(fullName(user))
                .reservationId(entity.getResSec())
                .status(entity.getResStatus().name())
                .createdAt(entity.getResCreatedAt() == null ? null : entity.getResCreatedAt().format(DATE_TIME_FMT))
                .hotelName(hotel.getHotName())
                .unitName(entity.getUnit().getUniName())
                .hotelAddress(hotel.getHotAddress())
                .cityName(hotel.getCity() == null ? null : hotel.getCity().getCitName())
                .checkIn(entity.getResCheckIn().format(DATE_FMT))
                .checkOut(entity.getResCheckOut().format(DATE_FMT))
                .nights((int) ChronoUnit.DAYS.between(entity.getResCheckIn(), entity.getResCheckOut()))
                .guests(entity.getResGuests())
                .arrivalTime(entity.getResArrivalTime() == null ? null : entity.getResArrivalTime().format(TIME_FMT))
                .totalPrice(money.format(entity.getResTotal()))
                .providerName(host == null ? null : fullName(host))
                .providerEmail(host == null ? null : host.getUserEmail())
                .reservationUrl(frontendBaseUrl + "/reservas/" + entity.getResSec() + "/confirmacion")
                .build();
    }

    private static String fullName(User user) {
        String first = user.getUserFirstName() == null ? "" : user.getUserFirstName().trim();
        String last = user.getUserLastName() == null ? "" : user.getUserLastName().trim();
        String name = (first + " " + last).trim();
        return name.isEmpty() ? user.getUserEmail() : name;
    }
}

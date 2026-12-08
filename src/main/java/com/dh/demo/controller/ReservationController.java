package com.dh.demo.controller;

import com.dh.demo.config.i18n.MessageService;
import com.dh.demo.dto.request.CreateReservationRequest;
import com.dh.demo.dto.response.ApiResponse;
import com.dh.demo.dto.response.ReservationHistoryResponse;
import com.dh.demo.dto.response.ReservationResponse;
import com.dh.demo.entity.enums.ReservationStatus;
import com.dh.demo.service.IReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** Reservas. Todo exige sesion. Mensajes: claves reservation.* de messages*.properties. */
@RestController
@RequestMapping("api/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final IReservationService service;
    private final MessageService messageService;

    /** El usuario sale del token, nunca del body. */
    @PostMapping
    public ResponseEntity<ApiResponse<ReservationResponse>> create(
            @Valid @RequestBody CreateReservationRequest request,
            @AuthenticationPrincipal UserDetails principal) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(messageService.getMessage("reservation.created"),
                        service.create(request, principal.getUsername())));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<Page<ReservationResponse>>> findMine(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return ResponseEntity.ok(ApiResponse.success(messageService.getMessage("reservation.found.all"),
                service.findMine(principal.getUsername(), status, PageRequest.of(page, size))));
    }

    /** Bandeja del anfitrion: reservas de SUS hoteles (Fase 2). */
    @GetMapping("/incoming")
    public ResponseEntity<ApiResponse<Page<ReservationResponse>>> findIncoming(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return ResponseEntity.ok(ApiResponse.success(messageService.getMessage("reservation.incoming.found"),
                service.findIncoming(principal.getUsername(), status, PageRequest.of(page, size))));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ReservationResponse>>> findAll(
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return ResponseEntity.ok(ApiResponse.success(messageService.getMessage("reservation.found.all"),
                service.findAll(status, PageRequest.of(page, size))));
    }

    /** Una reserva: dueño, anfitrion del hotel o administrador (pagina de confirmacion del front). */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ReservationResponse>> findById(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetails principal) {

        return ResponseEntity.ok(ApiResponse.success(messageService.getMessage("reservation.found"),
                service.findById(id, principal.getUsername())));
    }

    /** Bitacora de eventos de la reserva (mismo acceso que GET /{id}). */
    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<List<ReservationHistoryResponse>>> findHistory(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetails principal) {

        return ResponseEntity.ok(ApiResponse.success(messageService.getMessage("reservation.history.found"),
                service.findHistory(id, principal.getUsername())));
    }

    @PatchMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<ReservationResponse>> confirm(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetails principal) {

        return ResponseEntity.ok(ApiResponse.success(messageService.getMessage("reservation.confirmed"),
                service.confirm(id, principal.getUsername())));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<ReservationResponse>> cancel(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetails principal) {

        return ResponseEntity.ok(ApiResponse.success(messageService.getMessage("reservation.cancelled"),
                service.cancel(id, principal.getUsername())));
    }
}

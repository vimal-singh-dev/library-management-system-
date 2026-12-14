package com.libraryos.reservation.controller;

import com.libraryos.reservation.service.ReservationService;
import com.libraryos.reservation.service.ReservationService.ReservationDto;
import com.libraryos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    public record PlaceReservationRequest(@NotNull UUID titleId, UUID branchId, UUID memberId) {}

    @GetMapping("/me")
    @PreAuthorize("hasAuthority('RESERVATION_READ')")
    public Page<ReservationDto> myReservations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return reservationService.listMyReservations(PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'LIBRARY_ADMIN', 'SUPER_ADMIN')")
    public Page<ReservationDto> allReservations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return reservationService.listAllReservations(PageRequest.of(page, Math.min(size, 100)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('RESERVATION_WRITE')")
    public ReservationDto placeReservation(@Valid @RequestBody PlaceReservationRequest req) {
        return reservationService.placeReservation(req.titleId(), req.branchId(), req.memberId());
    }

    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('RESERVATION_WRITE')")
    public void cancel(@PathVariable UUID id) {
        SecurityUtils.requirePrincipal();
        reservationService.cancelReservation(id);
    }
}

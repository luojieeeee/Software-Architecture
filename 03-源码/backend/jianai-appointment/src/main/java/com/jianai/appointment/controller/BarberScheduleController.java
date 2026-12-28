package com.jianai.appointment.controller;

import com.jianai.appointment.application.BarberScheduleApplicationService;
import com.jianai.appointment.application.BarberScheduleApplicationService.Schedule;
import com.jianai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/barbers/{barberId}/schedules")
@PreAuthorize("hasAuthority('barber:manage')")
@RequiredArgsConstructor
public class BarberScheduleController {
    private final BarberScheduleApplicationService service;

    @GetMapping("/{date}")
    public Result<Schedule> get(@PathVariable Long barberId,
                                @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(service.get(barberId, date));
    }

    @PutMapping("/{date}")
    public Result<Schedule> put(@PathVariable Long barberId,
                                @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                @RequestBody Schedule request) {
        return Result.ok(service.replace(barberId, date, request));
    }
}

package com.jianai.appointment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.time.LocalTime;

public record RescheduleRequest(@NotNull @Positive Long barberId, @NotNull LocalDate date,
                                @NotNull LocalTime start, @NotNull Integer expectedVersion) {}

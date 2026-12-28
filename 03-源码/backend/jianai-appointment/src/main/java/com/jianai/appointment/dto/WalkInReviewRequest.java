package com.jianai.appointment.dto;

import jakarta.validation.constraints.*;
public record WalkInReviewRequest(@NotNull @Min(1) @Max(5) Integer score,
                                  @Size(max=500) String content) { }

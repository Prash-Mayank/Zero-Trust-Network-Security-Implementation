package edu.galgotias.zerotrust.baseline.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRecordRequest(@NotBlank @Size(max = 200) String text) {
}

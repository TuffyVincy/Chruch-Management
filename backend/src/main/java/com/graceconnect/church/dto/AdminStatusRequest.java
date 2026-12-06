package com.graceconnect.church.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdminStatusRequest {

    @NotNull(message = "Active status is required")
    private Boolean active;
}

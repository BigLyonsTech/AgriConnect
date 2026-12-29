package com.agriconnect.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ReportProblemRequest {

    @NotBlank(message = "Describe what is wrong with the order")
    @Size(max = 1000, message = "Description cannot be longer than 1000 characters")
    private String description;

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}

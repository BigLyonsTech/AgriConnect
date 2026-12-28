package com.agriconnect.farm.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class FarmRequest {

    @NotBlank(message = "Farm name is required")
    @Size(max = 255, message = "Farm name can have at most 255 characters")
    private String name;

    @NotBlank(message = "Location is required")
    @Size(max = 255, message = "Location can have at most 255 characters")
    private String location;

    @NotNull(message = "Size in hectares is required")
    @Positive(message = "Size in hectares must be positive")
    @DecimalMax(value = "1000000", message = "Size in hectares cannot exceed 1,000,000")
    private Double sizeHectares;

    public FarmRequest() {}

    public FarmRequest(String name, String location, Double sizeHectares) {
        this.name = name;
        this.location = location;
        this.sizeHectares = sizeHectares;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public Double getSizeHectares() { return sizeHectares; }
    public void setSizeHectares(Double sizeHectares) { this.sizeHectares = sizeHectares; }
}

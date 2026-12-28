package com.agriconnect.marketplace.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public class ListingRequest {
    private Long farmId;

    @NotBlank(message = "Produce name is required")
    @Size(max = 255, message = "Produce name can have at most 255 characters")
    private String produceName;

    @Size(max = 255, message = "Description can have at most 255 characters")
    private String description;

    @NotNull(message = "Price per unit is required")
    @Positive(message = "Price per unit must be positive")
    @Digits(integer = 10, fraction = 2, message = "Price can have at most 10 digits and 2 decimal places")
    private BigDecimal pricePerUnit;

    @NotBlank(message = "Unit is required")
    @Size(max = 255, message = "Unit can have at most 255 characters")
    private String unit;

    @NotNull(message = "Quantity available is required")
    @Positive(message = "Quantity available must be positive")
    @Digits(integer = 10, fraction = 2, message = "Quantity can have at most 10 digits and 2 decimal places")
    private BigDecimal quantityAvailable;

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }
    public String getProduceName() { return produceName; }
    public void setProduceName(String produceName) { this.produceName = produceName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPricePerUnit() { return pricePerUnit; }
    public void setPricePerUnit(BigDecimal pricePerUnit) { this.pricePerUnit = pricePerUnit; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public BigDecimal getQuantityAvailable() { return quantityAvailable; }
    public void setQuantityAvailable(BigDecimal quantityAvailable) { this.quantityAvailable = quantityAvailable; }
}

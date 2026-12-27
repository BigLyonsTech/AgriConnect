package com.agriconnect.inventory.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public class InventoryItemRequest {
    @NotNull(message = "Farm id is required")
    private Long farmId;

    @NotBlank(message = "Item name is required")
    @Size(max = 255, message = "Item name can have at most 255 characters")
    private String itemName;

    @NotBlank(message = "Category is required")
    @Size(max = 255, message = "Category can have at most 255 characters")
    private String category;

    @NotNull(message = "Quantity is required")
    @PositiveOrZero(message = "Quantity cannot be negative")
    @DecimalMax(value = "100000000", message = "Quantity cannot exceed 100,000,000 kg")
    private Double quantityKg;

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Double getQuantityKg() { return quantityKg; }
    public void setQuantityKg(Double quantityKg) { this.quantityKg = quantityKg; }
}

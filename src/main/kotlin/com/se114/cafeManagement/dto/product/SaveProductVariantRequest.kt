package com.se114.cafeManagement.dto.product

import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.math.BigDecimal

data class SaveProductVariantRequest(
    @field:NotBlank @field:Size(max = 255)
    val size: String,
    @field:Positive @field:Digits(integer = 17, fraction = 2)
    val price: BigDecimal,
    val isActive: Boolean = true
)

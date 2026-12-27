package com.se114.cafeManagement.controller

import com.se114.cafeManagement.dto.product.ProductVariantResponse
import com.se114.cafeManagement.dto.product.SaveProductVariantRequest
import com.se114.cafeManagement.service.ProductVariantService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/products/{productId}/variants")
class ProductVariantController(private val variantService: ProductVariantService) {
    @GetMapping
    fun list(@PathVariable productId: Long): List<ProductVariantResponse> = variantService.list(productId)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @RequestAttribute("actorId") adminId: Long,
        @PathVariable productId: Long,
        @Valid @RequestBody request: SaveProductVariantRequest
    ): ProductVariantResponse = variantService.create(adminId, productId, request)

    @PutMapping("/{variantId}")
    fun update(
        @RequestAttribute("actorId") adminId: Long,
        @PathVariable productId: Long,
        @PathVariable variantId: Long,
        @Valid @RequestBody request: SaveProductVariantRequest
    ): ProductVariantResponse = variantService.update(adminId, productId, variantId, request)

    @DeleteMapping("/{variantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deactivate(
        @RequestAttribute("actorId") adminId: Long,
        @PathVariable productId: Long,
        @PathVariable variantId: Long
    ) {
        variantService.deactivate(adminId, productId, variantId)
    }
}

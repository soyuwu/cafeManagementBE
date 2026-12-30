package com.se114.cafeManagement.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration

@ConfigurationProperties(prefix = "cloudinary")
data class CloudinaryProperties(
    val cloudName: String = "",
    val apiKey: String = "",
    val apiSecret: String = "",
    val folder: String = "cafe-management/products"
) {
    fun isConfigured(): Boolean =
        cloudName.isNotBlank() && apiKey.isNotBlank() && apiSecret.isNotBlank()
}

@Configuration
@EnableConfigurationProperties(CloudinaryProperties::class)
class CloudinaryConfig

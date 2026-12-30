package com.se114.cafeManagement.service

import com.se114.cafeManagement.config.CloudinaryProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.json.JsonMapper
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.util.UUID

interface ImageStorageClient {
    fun uploadImage(fileName: String, contentType: String, bytes: ByteArray): String
}

@Component
class CloudinaryImageStorageClient(
    private val properties: CloudinaryProperties,
    private val jsonMapper: JsonMapper
) : ImageStorageClient {
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    override fun uploadImage(fileName: String, contentType: String, bytes: ByteArray): String {
        if (!properties.isConfigured()) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cloudinary is not configured")
        }

        val timestamp = Instant.now().epochSecond.toString()
        val folder = properties.folder.trim().trim('/')
        val paramsToSign = buildList {
            if (folder.isNotEmpty()) add("folder=$folder")
            add("timestamp=$timestamp")
        }.joinToString("&")
        val signature = sha1Hex(paramsToSign + properties.apiSecret.trim())

        val boundary = "----CafeUpload${UUID.randomUUID().toString().replace("-", "")}"
        val body = buildMultipartBody(boundary, fileName, contentType, bytes, timestamp, folder, signature)

        val request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.cloudinary.com/v1_1/${properties.cloudName.trim()}/image/upload"))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "multipart/form-data; boundary=$boundary")
            .POST(HttpRequest.BodyPublishers.ofByteArray(body))
            .build()

        val response = try {
            httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        } catch (_: Exception) {
            throw ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to upload image to Cloudinary")
        }

        if (response.statusCode() !in 200..299) {
            throw ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cloudinary rejected image upload")
        }

        val root = jsonMapper.readTree(response.body())
        val secureUrl = root.get("secure_url")?.asText()
            ?.takeIf { it.isNotBlank() }
            ?: throw ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cloudinary response missing secure_url")

        return secureUrl
    }

    private fun buildMultipartBody(
        boundary: String,
        fileName: String,
        contentType: String,
        bytes: ByteArray,
        timestamp: String,
        folder: String,
        signature: String
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeText(text: String) = out.write(text.toByteArray(StandardCharsets.UTF_8))
        fun addField(name: String, value: String) {
            writeText("--$boundary\r\n")
            writeText("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
            writeText("$value\r\n")
        }

        addField("api_key", properties.apiKey.trim())
        addField("timestamp", timestamp)
        if (folder.isNotEmpty()) addField("folder", folder)
        addField("signature", signature)

        val safeName = fileName.replace("\"", "").ifBlank { "product-image" }
        writeText("--$boundary\r\n")
        writeText("Content-Disposition: form-data; name=\"file\"; filename=\"$safeName\"\r\n")
        writeText("Content-Type: $contentType\r\n\r\n")
        out.write(bytes)
        writeText("\r\n--$boundary--\r\n")
        return out.toByteArray()
    }

    private fun sha1Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

@Service
class ImageUploadService(
    private val imageStorageClient: ImageStorageClient
) {
    companion object {
        const val MAX_IMAGE_BYTES: Long = 5L * 1024 * 1024
        val ALLOWED_CONTENT_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    }

    fun uploadProductImage(file: MultipartFile): String {
        if (file.isEmpty) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file is required")
        }
        if (file.size > MAX_IMAGE_BYTES) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Image must be 5 MB or smaller")
        }
        val contentType = file.contentType?.trim()?.lowercase()
        if (contentType == null || contentType !in ALLOWED_CONTENT_TYPES) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPEG, PNG, and WebP images are allowed")
        }
        val fileName = file.originalFilename?.trim().orEmpty().ifBlank { "product-image" }
        return imageStorageClient.uploadImage(fileName, contentType, file.bytes)
    }
}

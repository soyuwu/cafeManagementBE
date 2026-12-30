package com.se114.cafeManagement.controller

import com.se114.cafeManagement.dto.upload.ImageUploadResponse
import com.se114.cafeManagement.service.ImageUploadService
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/api/uploads")
class UploadController(
    private val imageUploadService: ImageUploadService
) {
    @PostMapping("/image", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun uploadImage(@RequestParam("file") file: MultipartFile): ImageUploadResponse =
        ImageUploadResponse(imageUploadService.uploadProductImage(file))
}

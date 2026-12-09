package com.example.store_app.models.remote

import com.example.store_app.models.Banner
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Format exact du JSON de GET /api/banners. Les champs inconnus (createdAt, __v…) sont ignorés. */
@Serializable
data class BannerDto(
    @SerialName("_id") val id: String,
    val image: String,
)

fun BannerDto.toDomain() = Banner(id = id, imageUrl = resolveMediaUrl(image))

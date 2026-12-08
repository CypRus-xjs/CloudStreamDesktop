package com.lagradost.cloudstream3.plugins

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Desktop copy of the upstream plugin record
 * (`app/src/main/java/com/lagradost/cloudstream3/plugins/PluginManager.kt`).
 *
 * Extensions compiled against the Android app can reference this type in
 * signatures or serialized payloads; without it they die at load time with
 * `NoClassDefFoundError: com/lagradost/cloudstream3/plugins/PluginData`
 * (observed live for StremioX). Keeping the same package, field names and
 * serial names makes the translated plugin resolve it normally.
 */
@Serializable
data class PluginData(
    @SerialName("internalName") val internalName: String,
    @SerialName("url") val url: String?,
    @SerialName("isOnline") val isOnline: Boolean,
    @SerialName("filePath") val filePath: String,
    @SerialName("version") val version: Int
)

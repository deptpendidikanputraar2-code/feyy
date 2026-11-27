package com.example.domain

import org.json.JSONArray
import org.json.JSONObject

object TemplateRenderMode {
    const val KOP_DAN_TTD_PDF = "KOP_DAN_TTD_PDF"
    const val KOP_PDF_SAJA = "KOP_PDF_SAJA"
    const val HALAMAN_PENUH_BERSIH = "HALAMAN_PENUH_BERSIH"
    const val STANDAR_APP = "STANDAR_APP"

    val ALL = listOf(
        KOP_DAN_TTD_PDF to "Kop & TTD Persis PDF",
        KOP_PDF_SAJA to "Kop PDF + TTD Digital APK",
        HALAMAN_PENUH_BERSIH to "Bingkai/Watermark Penuh PDF",
        STANDAR_APP to "Kop Standar Madrasah APK"
    )

    fun labelFor(mode: String): String = ALL.firstOrNull { it.first == mode }?.second ?: "Kop & TTD Persis PDF"
}

data class TemplateLayoutConfig(
    val templateId: String,
    val renderMode: String = TemplateRenderMode.KOP_DAN_TTD_PDF,
    val headerHeightFraction: Float = 0.135f,
    val footerHeightFraction: Float = 0.30f,
    val horizontalMarginPt: Float = 54f,
    val bodyTopPaddingPt: Float = 12f,
    val defaultCity: String = "Gondanglegi",
    val defaultTextAlign: String = "JUSTIFY",
    val defaultFontSizePt: Float = 11f,
    val defaultLineSpacing: Float = 1.25f,
    val useSerifFont: Boolean = true,
    val defaultDatePosition: String = "BOTTOM_RIGHT", // "BOTTOM_RIGHT", "TOP_RIGHT", "NONE"
    val defaultSignatureTitlePosition: String = "BELOW_NAME" // "BELOW_NAME", "ABOVE_SIG"
)

data class LetterFormatConfig(
    val placeText: String = "Gondanglegi",
    val letterDateText: String = "",
    val attachmentText: String = "-",
    val showMetadataBlock: Boolean = true,
    val datePosition: String = "BOTTOM_RIGHT", // "BOTTOM_RIGHT", "TOP_RIGHT", "NONE"
    val textAlign: String = "JUSTIFY", // "LEFT", "JUSTIFY", "CENTER"
    val fontSizePt: Float = 11f,
    val lineSpacingMult: Float = 1.25f,
    val useSerifFont: Boolean = true,
    val renderModeOverride: String? = null,
    val headerHeightFractionOverride: Float? = null,
    val footerHeightFractionOverride: Float? = null,
    val horizontalMarginPtOverride: Float? = null,
    val signatureMode: String = "TEMPLATE_ORIGINAL", // "TEMPLATE_ORIGINAL", "IN_APP_SINGLE", "IN_APP_DOUBLE", "TANPA_TTD"
    val signatureTitlePosition: String = "BELOW_NAME", // "BELOW_NAME", "ABOVE_SIG"
    val signer1Name: String = "",
    val signer1Title: String = "Ketua Dewan Harian",
    val signer1SignaturePath: String = "",
    val signer2Name: String = "",
    val signer2Title: String = "Sekretaris Umum",
    val signer2SignaturePath: String = ""
)

object TemplateConfigCodec {
    fun parseMap(json: String): Map<String, TemplateLayoutConfig> {
        if (json.isBlank() || json == "{}" || json == "[]") return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val result = mutableMapOf<String, TemplateLayoutConfig>()
            obj.keys().forEach { tplId ->
                val item = obj.optJSONObject(tplId) ?: return@forEach
                result[tplId] = TemplateLayoutConfig(
                    templateId = tplId,
                    renderMode = item.optString("renderMode", TemplateRenderMode.KOP_DAN_TTD_PDF),
                    headerHeightFraction = item.optDouble("headerHeightFraction", 0.135).toFloat().coerceIn(0.05f, 0.45f),
                    footerHeightFraction = item.optDouble("footerHeightFraction", 0.30).toFloat().coerceIn(0.06f, 0.45f),
                    horizontalMarginPt = item.optDouble("horizontalMarginPt", 54.0).toFloat().coerceIn(24f, 96f),
                    bodyTopPaddingPt = item.optDouble("bodyTopPaddingPt", 12.0).toFloat().coerceIn(0f, 48f),
                    defaultCity = item.optString("defaultCity", "Gondanglegi"),
                    defaultTextAlign = item.optString("defaultTextAlign", "JUSTIFY"),
                    defaultFontSizePt = item.optDouble("defaultFontSizePt", 11.0).toFloat().coerceIn(8.5f, 15f),
                    defaultLineSpacing = item.optDouble("defaultLineSpacing", 1.25).toFloat().coerceIn(1.0f, 2.0f),
                    useSerifFont = item.optBoolean("useSerifFont", true),
                    defaultDatePosition = item.optString("defaultDatePosition", "BOTTOM_RIGHT"),
                    defaultSignatureTitlePosition = item.optString("defaultSignatureTitlePosition", "BELOW_NAME")
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encodeMap(map: Map<String, TemplateLayoutConfig>): String {
        val root = JSONObject()
        map.forEach { (tplId, cfg) ->
            root.put(
                tplId,
                JSONObject().apply {
                    put("templateId", tplId)
                    put("renderMode", cfg.renderMode)
                    put("headerHeightFraction", cfg.headerHeightFraction.toDouble())
                    put("footerHeightFraction", cfg.footerHeightFraction.toDouble())
                    put("horizontalMarginPt", cfg.horizontalMarginPt.toDouble())
                    put("bodyTopPaddingPt", cfg.bodyTopPaddingPt.toDouble())
                    put("defaultCity", cfg.defaultCity)
                    put("defaultTextAlign", cfg.defaultTextAlign)
                    put("defaultFontSizePt", cfg.defaultFontSizePt.toDouble())
                    put("defaultLineSpacing", cfg.defaultLineSpacing.toDouble())
                    put("useSerifFont", cfg.useSerifFont)
                    put("defaultDatePosition", cfg.defaultDatePosition)
                    put("defaultSignatureTitlePosition", cfg.defaultSignatureTitlePosition)
                }
            )
        }
        return root.toString()
    }
}

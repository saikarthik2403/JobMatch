package com.jobmatch.app.data.remote.gemini

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class GeminiModelsResponse(
    val models: List<GeminiModelInfo> = emptyList(),
    val nextPageToken: String? = null
)

@Serializable
data class GeminiModelInfo(
    val name: String = "",
    val baseModelId: String = "",
    val displayName: String = "",
    val description: String = "",
    val supportedGenerationMethods: List<String> = emptyList()
)

@Serializable
data class GeminiPart(
    val text: String
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>
)

@Serializable
data class GeminiGenerationConfig(
    val temperature: Double = 0.1,
    val responseMimeType: String? = null,
    val responseSchema: JsonObject? = null
)

@Serializable
data class GeminiGenerateRequest(
    val systemInstruction: GeminiContent? = null,
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null
)

@Serializable
data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate> = emptyList()
)

@Serializable
data class GeminiCandidate(
    val content: GeminiCandidateContent? = null,
    val finishReason: String? = null
)

@Serializable
data class GeminiCandidateContent(
    val parts: List<GeminiPart> = emptyList()
)

@Serializable
data class GeminiJobExtractionBatchResponse(
    val jobs: List<GeminiExtractedJobDto> = emptyList()
)

@Serializable
data class GeminiExtractedJobDto(
    @SerialName("job_id") val jobId: String = "",
    @SerialName("required_skills") val requiredSkills: List<String> = emptyList(),
    @SerialName("preferred_skills") val preferredSkills: List<String> = emptyList(),
    @SerialName("normalized_title") val normalizedTitle: String = "",
    @SerialName("location_text") val locationText: String = "",
    @SerialName("work_mode") val workMode: String = "UNSPECIFIED",
    @SerialName("experience_years_required") val experienceYearsRequired: Int? = null,
    val explanation: String = "",
    @SerialName("improvement_tips") val improvementTips: List<String> = emptyList()
)

@Serializable
data class GeminiResumeExtractionDto(
    val skills: List<String> = emptyList(),
    val titles: List<String> = emptyList(),
    @SerialName("years_of_experience") val yearsOfExperience: Int = 0
)

interface GeminiApi {

    @GET("v1beta/models")
    suspend fun listModels(
        @Header("x-goog-api-key") apiKey: String,
        @Query("pageSize") pageSize: Int = 100
    ): Response<GeminiModelsResponse>

    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body body: GeminiGenerateRequest
    ): Response<GeminiGenerateResponse>
}

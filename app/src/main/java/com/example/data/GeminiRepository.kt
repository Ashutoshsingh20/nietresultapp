package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@JsonClass(generateAdapter = true)
data class GeminiPart(val text: String)

@JsonClass(generateAdapter = true)
data class GeminiContent(val parts: List<GeminiPart>)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(val responseMimeType: String)

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(val content: GeminiContent?)

@JsonClass(generateAdapter = true)
data class GeminiResponse(val candidates: List<GeminiCandidate>?)

object GeminiRepository {
    private const val TAG = "GeminiRepository"
    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Maps standard fields of a file type to the headers found in spreadsheet.
     * Uses Gemini 3.5 Flash, falling back to regex mapping if api key is missing or call fails.
     */
    suspend fun mapColumns(headers: List<String>, fileType: String): Map<String, String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val hasApiKey = apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY"

        if (!hasApiKey) {
            Log.i(TAG, "No valid Gemini API key found, using regex matching.")
            return@withContext performRegexMapping(headers, fileType)
        }

        val prompt = buildPrompt(headers, fileType)
        val requestBodyObject = GeminiRequest(
            contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
            generationConfig = GeminiGenerationConfig(responseMimeType = "application/json")
        )

        val requestBodyJson = moshi.adapter(GeminiRequest::class.java).toJson(requestBodyObject)

        val url = "$BASE_URL?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(requestBodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        try {
            val response: Response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                throw IOException("Gemini API call failed with code: ${response.code} - ${response.message}")
            }
            val responseBodyString = response.body?.string() ?: throw IOException("Empty response body")
            val geminiResponse = moshi.adapter(GeminiResponse::class.java).fromJson(responseBodyString)
            val textOutput = geminiResponse?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: throw IOException("No text content returned from Gemini")

            val type = com.squareup.moshi.Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
            val mapAdapter = moshi.adapter<Map<String, String>>(type)
            val mappedResults = mapAdapter.fromJson(textOutput) ?: throw Exception("Failed to parse output JSON as Map")
            
            // Clean matched column spaces
            val finalMap = mappedResults.mapValues { entry -> 
                headers.firstOrNull { it.equals(entry.value, ignoreCase = true) } ?: entry.value 
            }
            return@withContext finalMap
        } catch (e: Exception) {
            Log.e(TAG, "Gemini parsing failed, falling back to regex mapping: ${e.message}", e)
            return@withContext performRegexMapping(headers, fileType)
        }
    }

    private fun buildPrompt(headers: List<String>, fileType: String): String {
        val fieldsDesc = when (fileType.lowercase()) {
            "student" -> """
                - student_id: The unique identifier for a student (Roll No, Univ. Roll No, Admission No)
                - name: The full name of the student (Name, Student Name)
                - branch: The engineering branch/department (Branch, Dept)
                - section: The student class section (Section, Sec)
                - year: Academic year of study (Year, Yr)
                - semester: Academic semester of study (Semester, Sem)
            """.trimIndent()
            "faculty" -> """
                - faculty_id: The unique identifier for a professor/faculty (Faculty ID, Emp ID)
                - name: The name of the teaching faculty (Name, Faculty Name, Instructor)
                - subject: The subject name / syllabus topic being taught (Subject, Course, Subject Name)
                - branch: The department or branch assigned (Branch, Dept)
                - section: The class section assigned to teach (Section, Sec, Class)
            """.trimIndent()
            else -> """
                - student_id: Links results to the Student Master (Roll No, Student ID, Univ Roll No)
                - subject: Subject name/code associated with the results (Subject, Subject Code, Paper)
                - internal_marks: Raw marks obtained in internal assessment / sessional (Internal, Sessional, Int Marks)
                - external_marks: Raw marks obtained in external end-sem examinations (External, End Sem, Ext Marks)
                - max_internal: Maximum marks possible for internal assessment. If not in sheet, map empty or look for sessional max.
                - max_external: Maximum marks possible for external exam. If not in sheet, map empty or look for external max.
            """.trimIndent()
        }

        return """
            You are a spreadsheet analysis engine for Nokia Institute of Engineering and Technology (NIET).
            Your job is mapping columns of an uploaded "$fileType" spreadsheet to standard column names.

            Columns preset in the sheet:
            ${headers.joinToString(", ")}

            Standard schema fields you MUST map to:
            $fieldsDesc

            Instructions:
            - Map each standard field to exactly one column name from the spreadsheet.
            - If a standard field is not present at all, map it to "".
            - Perform case-insensitive, semantic matching. E.g. "Roll No" should map to "student_id".
            - Respond ONLY with valid JSON. Do not include markdown code block syntax.

            Example format:
            {
              "student_id": "Roll No",
              "name": "Student Name"
            }
        """.trimIndent()
    }

    private fun performRegexMapping(headers: List<String>, fileType: String): Map<String, String> {
        val mapping = mutableMapOf<String, String>()
        val lowercaseHeaders = headers.map { it.lowercase().trim() }

        when (fileType.lowercase()) {
            "student" -> {
                mapping["student_id"] = matchHeader(headers, lowercaseHeaders, listOf("roll", "student.*id", "admn", "admission", "univ.*roll", "id"))
                mapping["name"] = matchHeader(headers, lowercaseHeaders, listOf("name", "student.*name", "student"))
                mapping["branch"] = matchHeader(headers, lowercaseHeaders, listOf("branch", "dept", "department", "stream"))
                mapping["section"] = matchHeader(headers, lowercaseHeaders, listOf("section", "sec"))
                mapping["year"] = matchHeader(headers, lowercaseHeaders, listOf("year", "yr", "academic.*year"))
                mapping["semester"] = matchHeader(headers, lowercaseHeaders, listOf("semester", "sem"))
            }
            "faculty" -> {
                mapping["faculty_id"] = matchHeader(headers, lowercaseHeaders, listOf("faculty.*id", "emp.*id", "id", "teacher.*id"))
                mapping["name"] = matchHeader(headers, lowercaseHeaders, listOf("name", "faculty.*name", "teacher", "professor", "instructor"))
                mapping["subject"] = matchHeader(headers, lowercaseHeaders, listOf("subject", "course", "paper", "subject.*name"))
                mapping["branch"] = matchHeader(headers, lowercaseHeaders, listOf("branch", "dept", "department"))
                mapping["section"] = matchHeader(headers, lowercaseHeaders, listOf("section", "sec"))
            }
            "result" -> {
                mapping["student_id"] = matchHeader(headers, lowercaseHeaders, listOf("roll", "student.*id", "univ.*roll", "id"))
                mapping["subject"] = matchHeader(headers, lowercaseHeaders, listOf("subject", "code", "paper", "subject.*code", "subject.*name"))
                mapping["internal_marks"] = matchHeader(headers, lowercaseHeaders, listOf("internal", "sessional", "int.*marks", "internal.*marks", "int", "sess"))
                mapping["external_marks"] = matchHeader(headers, lowercaseHeaders, listOf("external", "end.*sem", "ext.*marks", "external.*marks", "ext", "exam"))
                mapping["max_internal"] = matchHeader(headers, lowercaseHeaders, listOf("max.*internal", "max.*sessional", "max.*int", "int.*max"))
                mapping["max_external"] = matchHeader(headers, lowercaseHeaders, listOf("max.*external", "max.*end", "max.*ext", "ext.*max"))
            }
        }
        return mapping
    }

    private fun matchHeader(headers: List<String>, lowercaseHeaders: List<String>, patterns: List<String>): String {
        for (pattern in patterns) {
            val regex = pattern.toRegex()
            lowercaseHeaders.forEachIndexed { index, head ->
                if (regex.containsMatchIn(head)) {
                    return headers[index]
                }
            }
        }
        return ""
    }
}

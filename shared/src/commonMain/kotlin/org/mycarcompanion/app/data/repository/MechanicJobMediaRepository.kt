package org.mycarcompanion.app.data.repository

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import org.mycarcompanion.app.data.models.MechanicJobMedia
import org.mycarcompanion.app.data.models.MechanicJobMediaInsert
import org.mycarcompanion.app.data.supabase.SupabaseConfig

class MechanicJobMediaRepository(private val client: SupabaseClient) {

    private val table get() = client.postgrest["mechanic_job_media"]
    private val bucket get() = client.storage["mechanic-job-media"]

    @OptIn(ExperimentalEncodingApi::class)
    suspend fun uploadMedia(
        jobId: String,
        fileName: String,
        base64Data: String,
        mimeType: String,
        caption: String?,
        category: String = "general",
    ): Result<MechanicJobMedia> = runCatching {
        val userId = client.auth.currentUserOrNull()?.id ?: error("Not authenticated")
        val bytes = Base64.decode(base64Data)
        val storagePath = "$userId/$jobId/$fileName"
        bucket.upload(storagePath, bytes) { upsert = false }
        val insert = MechanicJobMediaInsert(
            mechanicJobId = jobId,
            mechanicUserId = userId,
            storagePath = storagePath,
            mediaType = when {
                mimeType.startsWith("video") -> "video"
                mimeType == "application/pdf" -> "document"
                else -> "image"
            },
            fileName = fileName,
            caption = caption?.ifBlank { null },
            category = category,
        )
        table.insert(insert) { select() }.decodeSingle<MechanicJobMedia>()
    }

    suspend fun getMediaForJob(jobId: String): Result<List<MechanicJobMedia>> = runCatching {
        table.select {
            filter { eq("mechanic_job_id", jobId) }
            order("created_at", Order.DESCENDING)
        }.decodeList<MechanicJobMedia>()
    }

    suspend fun getMediaForJobs(jobIds: List<String>): Result<List<MechanicJobMedia>> = runCatching {
        if (jobIds.isEmpty()) return@runCatching emptyList()
        table.select {
            filter { isIn("mechanic_job_id", jobIds) }
            order("created_at", Order.DESCENDING)
        }.decodeList<MechanicJobMedia>()
    }

    /** Row first: a photo on the pre-existing damage record is held by a foreign key, so the file is never orphaned. */
    suspend fun deleteMedia(media: MechanicJobMedia): Result<Unit> = runCatching {
        try {
            table.delete { filter { eq("id", media.id) } }
        } catch (e: Exception) {
            if (e.message?.contains("job_damage_marks") == true) {
                error("This photo is on the pre-existing damage record. Remove it from the damage mark instead.")
            }
            throw e
        }
        bucket.delete(media.storagePath)
    }

    fun publicUrl(storagePath: String): String =
        "${SupabaseConfig.url}/storage/v1/object/public/mechanic-job-media/$storagePath"
}

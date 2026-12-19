package org.mycarcompanion.app.data.repository

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.mycarcompanion.app.data.models.DamageCheckin
import org.mycarcompanion.app.data.models.DamageCheckinInsert
import org.mycarcompanion.app.data.models.DamageMark
import org.mycarcompanion.app.data.models.DamageMarkInsert

/** Pre-existing damage marks and the customer's sign-off. RLS locks the marks once signed. */
class DamageRepository(private val client: SupabaseClient) {

    private val marks get() = client.postgrest["job_damage_marks"]
    private val checkins get() = client.postgrest["job_damage_checkins"]

    private fun userId() = client.auth.currentUserOrNull()?.id ?: error("Not authenticated")

    suspend fun getMarks(jobId: String): Result<List<DamageMark>> = runCatching {
        marks.select {
            filter { eq("mechanic_job_id", jobId) }
            order("created_at", Order.ASCENDING)
        }.decodeList<DamageMark>()
    }

    suspend fun getCheckin(jobId: String): Result<DamageCheckin?> = runCatching {
        checkins.select { filter { eq("mechanic_job_id", jobId) } }.decodeList<DamageCheckin>().firstOrNull()
    }

    suspend fun addMark(jobId: String, panel: String, damageType: String, note: String?): Result<Unit> = runCatching {
        marks.insert(DamageMarkInsert(jobId, userId(), panel, damageType, note?.trim()?.ifBlank { null }))
    }

    suspend fun setMarkPhoto(markId: String, mediaId: String?): Result<Unit> = runCatching {
        marks.update({ set("media_id", mediaId) }) { filter { eq("id", markId) } }
    }

    suspend fun removeMark(markId: String): Result<Unit> = runCatching {
        marks.delete { filter { eq("id", markId) } }
    }

    /** The clean-car case: lets the customer confirm there was nothing to mark. */
    suspend fun setNoDamage(jobId: String, noDamage: Boolean, exists: Boolean): Result<Unit> = runCatching {
        if (exists) checkins.update({ set("no_damage", noDamage) }) { filter { eq("mechanic_job_id", jobId) } }
        else checkins.insert(DamageCheckinInsert(jobId, userId(), noDamage))
    }

    /** The server records "in_app" when the owner calls this, whatever [method] says. */
    suspend fun signOff(jobId: String, method: String, signedName: String?): Result<Unit> = runCatching {
        client.postgrest.rpc("sign_off_job_damage", buildJsonObject {
            put("p_job_id", jobId)
            put("p_method", method)
            signedName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("p_signed_name", it) }
        })
    }
}

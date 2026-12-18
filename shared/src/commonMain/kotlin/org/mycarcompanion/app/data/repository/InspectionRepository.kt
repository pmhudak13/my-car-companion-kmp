package org.mycarcompanion.app.data.repository

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.mycarcompanion.app.data.models.InspectionPackage
import org.mycarcompanion.app.data.models.InspectionPackageWrite
import org.mycarcompanion.app.data.models.JobInspection
import org.mycarcompanion.app.data.models.JobInspectionItem
import org.mycarcompanion.app.data.models.JobInspectionItemUpdate

/** Mechanic Pro inspection packages and the inspections run on jobs. RLS enforces Pro on writes. */
class InspectionRepository(private val client: SupabaseClient) {

    private val packages get() = client.postgrest["inspection_packages"]
    private val inspections get() = client.postgrest["job_inspections"]
    private val items get() = client.postgrest["job_inspection_items"]

    suspend fun getPackages(): Result<List<InspectionPackage>> = runCatching {
        packages.select { order("price", Order.ASCENDING) }.decodeList<InspectionPackage>()
    }

    suspend fun savePackage(id: String?, write: InspectionPackageWrite): Result<Unit> = runCatching {
        if (id == null) packages.insert(write) else packages.update(write) { filter { eq("id", id) } }
    }

    suspend fun deletePackage(id: String): Result<Unit> = runCatching {
        packages.delete { filter { eq("id", id) } }
    }

    suspend fun getInspection(jobId: String): Result<JobInspection?> = runCatching {
        inspections.select { filter { eq("mechanic_job_id", jobId) } }.decodeList<JobInspection>().firstOrNull()
    }

    suspend fun getItems(inspectionId: String): Result<List<JobInspectionItem>> = runCatching {
        items.select {
            filter { eq("inspection_id", inspectionId) }
            order("position", Order.ASCENDING)
        }.decodeList<JobInspectionItem>()
    }

    /** Creates the inspection, its checklist and the fee line on the invoice in one go. */
    suspend fun start(jobId: String, packageId: String): Result<Unit> = runCatching {
        client.postgrest.rpc("start_job_inspection", buildJsonObject {
            put("p_job_id", jobId)
            put("p_package_id", packageId)
        })
    }

    suspend fun updateItem(itemId: String, update: JobInspectionItemUpdate): Result<Unit> = runCatching {
        items.update(update) { filter { eq("id", itemId) } }
    }

    suspend fun setCompleted(inspectionId: String, completedAt: String?): Result<Unit> = runCatching {
        inspections.update({ set("completed_at", completedAt) }) { filter { eq("id", inspectionId) } }
    }

    /** The fee line stays on the invoice; the mechanic removes it there if it shouldn't. */
    suspend fun remove(inspectionId: String): Result<Unit> = runCatching {
        inspections.delete { filter { eq("id", inspectionId) } }
    }
}

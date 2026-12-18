package org.mycarcompanion.app.data.repository

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Duration.Companion.hours
import kotlinx.datetime.Clock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.mycarcompanion.app.data.models.AdminUserEntry
import org.mycarcompanion.app.data.models.GiftedSubscription
import org.mycarcompanion.app.data.models.InvoiceSettings
import org.mycarcompanion.app.data.models.MechanicProfile
import org.mycarcompanion.app.data.models.MechanicProfileInsert
import org.mycarcompanion.app.data.models.UserProfile
import org.mycarcompanion.app.data.models.UserRole
import org.mycarcompanion.app.data.models.UserRoleInsert

class ProfileRepository(private val client: SupabaseClient) {

    private val profiles get() = client.postgrest["profiles"]
    private val roles get() = client.postgrest["user_roles"]
    private val gifts get() = client.postgrest["gifted_subscriptions"]

    suspend fun hasRole(role: String): Result<Boolean> = runCatching {
        val userId = client.auth.currentUserOrNull()?.id ?: return Result.success(false)
        val result = roles.select {
            filter {
                eq("user_id", userId)
                eq("role", role)
            }
        }.decodeList<UserRole>()
        result.isNotEmpty()
    }

    suspend fun getMyProfile(): Result<UserProfile?> = runCatching {
        val userId = client.auth.currentUserOrNull()?.id ?: return Result.success(null)
        profiles.select {
            filter { eq("user_id", userId) }
        }.decodeList<UserProfile>().firstOrNull()
    }

    suspend fun getAllUsers(): Result<List<AdminUserEntry>> = runCatching {
        val allProfiles = profiles.select().decodeList<UserProfile>()
        val allRoles = roles.select().decodeList<UserRole>()
        val roleMap = allRoles.groupBy { it.userId }

        allProfiles.map { profile ->
            val userRoles = roleMap[profile.userId] ?: emptyList()
            val topRole = when {
                userRoles.any { it.role == "admin" } -> "admin"
                userRoles.any { it.role == "mechanic" } -> "mechanic"
                else -> "owner"
            }
            AdminUserEntry(
                userId = profile.userId,
                email = profile.email ?: "",
                isPremium = profile.isPremium,
                subscriptionTier = profile.subscriptionTier,
                role = topRole,
            )
        }
    }

    suspend fun giftPremium(userId: String, reason: String?, mechanicPro: Boolean = false): Result<Unit> = runCatching {
        val adminId = client.auth.currentUserOrNull()?.id
            ?: error("Not authenticated")

        // Insert gifted subscription record
        gifts.insert(
            GiftedSubscription(
                userId = userId,
                giftedBy = adminId,
                reason = reason,
            )
        )

        // Update profile to premium
        profiles.update({
            set("is_premium", true)
            set("is_mechanic_pro", mechanicPro)
            set("subscription_tier", if (mechanicPro) "mechanic_pro" else "premium")
        }) {
            filter { eq("user_id", userId) }
        }
    }

    suspend fun revokePremium(userId: String): Result<Unit> = runCatching {
        // Remove gifted subscription records
        gifts.delete {
            filter { eq("user_id", userId) }
        }

        // Update profile back to free
        profiles.update({
            set("is_premium", false)
            set("is_mechanic_pro", false)
            set("subscription_tier", "free")
        }) {
            filter { eq("user_id", userId) }
        }
    }

    suspend fun getMyMechanicProfile(): Result<MechanicProfile?> = runCatching {
        val userId = client.auth.currentUserOrNull()?.id ?: return Result.success(null)
        client.postgrest["mechanic_profiles"].select {
            filter { eq("user_id", userId) }
        }.decodeList<MechanicProfile>().firstOrNull()
    }

    suspend fun getAllMechanicProfiles(): Result<List<MechanicProfile>> = runCatching {
        client.postgrest["mechanic_profiles"].select {
            order("created_at", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
        }.decodeList<MechanicProfile>()
    }

    suspend fun approveMechanic(userId: String): Result<Unit> = runCatching {
        val now = Clock.System.now().toString()
        client.postgrest["mechanic_profiles"].update({
            set("verification_status", "verified")
            set("verified_at", now)
        }) {
            filter { eq("user_id", userId) }
        }
        client.postgrest["user_roles"].insert(UserRoleInsert(userId = userId, role = "mechanic"))
        // Best-effort "you're approved" email; the approval itself already succeeded
        try {
            client.functions.invoke(
                "notify-verification-status",
                body = buildJsonObject { put("mechanicUserId", userId) },
            )
        } catch (_: Exception) {
        }
    }

    suspend fun convertToMechanic(userId: String): Result<Unit> = runCatching {
        val now = Clock.System.now().toString()
        // Existing profile (e.g. a revoked mechanic): just re-approve. RLS blocks an admin insert for
        // another user with a 403, not a duplicate-key error, so the insert below would abort the restore.
        val hasProfile = client.postgrest["mechanic_profiles"].select {
            filter { eq("user_id", userId) }
        }.decodeList<MechanicProfile>().isNotEmpty()
        if (hasProfile) return@runCatching approveMechanic(userId).getOrThrow()
        // Insert a minimal profile if one doesn't exist yet (idempotent — ignore duplicate-key conflicts)
        val insertResult = runCatching {
            client.postgrest["mechanic_profiles"].insert(
                MechanicProfileInsert(
                    userId = userId,
                    shopName = "My Shop",
                    shopType = "general",
                    updatedAt = now,
                )
            )
        }
        insertResult.onFailure { e ->
            val isDuplicate = e.message?.contains("23505") == true
                || e.message?.contains("duplicate") == true
                || e.message?.contains("already exists") == true
            if (!isDuplicate) throw e
        }
        // Mark verified and grant mechanic role
        approveMechanic(userId).getOrThrow()
    }

    suspend fun rejectMechanic(userId: String): Result<Unit> = runCatching {
        client.postgrest["mechanic_profiles"].update({
            set("verification_status", "rejected")
        }) {
            filter { eq("user_id", userId) }
        }
        // Remove mechanic role so they no longer get the mechanic dashboard
        runCatching {
            client.postgrest["user_roles"].delete {
                filter {
                    eq("user_id", userId)
                    eq("role", "mechanic")
                }
            }
        }
        Unit
    }

    suspend fun revokeMechanicRole(userId: String): Result<Unit> = runCatching {
        client.postgrest["user_roles"].delete {
            filter {
                eq("user_id", userId)
                eq("role", "mechanic")
            }
        }
        runCatching {
            client.postgrest["mechanic_profiles"].update({
                set("verification_status", "rejected")
            }) {
                filter { eq("user_id", userId) }
            }
        }
        Unit
    }

    suspend fun getProfilesByIds(userIds: List<String>): Result<List<UserProfile>> = runCatching {
        if (userIds.isEmpty()) return Result.success(emptyList())
        profiles.select {
            filter { isIn("user_id", userIds) }
        }.decodeList<UserProfile>()
    }

    suspend fun updateProfile(firstName: String, lastName: String): Result<Unit> = runCatching {
        val userId = client.auth.currentUserOrNull()?.id
            ?: error("Not authenticated")
        profiles.update({
            set("first_name", firstName)
            set("last_name", lastName)
        }) {
            filter { eq("user_id", userId) }
        }
    }

    suspend fun upsertMechanicProfile(
        shopName: String,
        shopType: String,
        bio: String?,
        city: String?,
        state: String?,
        yearsExperience: Int?,
        hourlyRate: Double?,
    ): Result<Unit> = runCatching {
        val userId = client.auth.currentUserOrNull()?.id
            ?: error("Not authenticated")
        val now = Clock.System.now().toString()
        val existing = getMyMechanicProfile().getOrNull()
        if (existing != null) {
            client.postgrest["mechanic_profiles"].update({
                set("shop_name", shopName)
                set("shop_type", shopType)
                set("bio", bio)
                set("city", city)
                set("state", state)
                set("years_experience", yearsExperience)
                set("hourly_rate", hourlyRate)
                set("updated_at", now)
            }) {
                filter { eq("user_id", userId) }
            }
        } else {
            client.postgrest["mechanic_profiles"].insert(
                MechanicProfileInsert(
                    userId = userId,
                    shopName = shopName,
                    shopType = shopType,
                    bio = bio,
                    city = city,
                    state = state,
                    yearsExperience = yearsExperience,
                    hourlyRate = hourlyRate,
                    updatedAt = now,
                )
            )
        }
    }

    suspend fun updateInvoiceSettings(settings: InvoiceSettings): Result<Unit> = runCatching {
        val userId = client.auth.currentUserOrNull()?.id ?: error("Not authenticated")
        client.postgrest["mechanic_profiles"].update(settings) {
            filter { eq("user_id", userId) }
        }
    }

    /** Replaces the shop logo. One file per shop, so re-uploading overwrites it. */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun uploadShopLogo(base64Data: String, mimeType: String): Result<String> = runCatching {
        val userId = client.auth.currentUserOrNull()?.id ?: error("Not authenticated")
        if (!mimeType.startsWith("image/")) error("Pick an image file for the logo")
        val bytes = Base64.decode(base64Data)
        if (bytes.size > 2_000_000) error("Logo must be under 2 MB")
        val path = "$userId/logo"
        client.storage["shop-logos"].upload(path, bytes) {
            upsert = true
            contentType = ContentType.parse(mimeType)
        }
        client.postgrest["mechanic_profiles"].update({ set("logo_path", path) }) {
            filter { eq("user_id", userId) }
        }
        path
    }

    suspend fun shopLogoUrl(path: String): String? =
        runCatching { client.storage["shop-logos"].createSignedUrl(path, 1.hours) }.getOrNull()
}

package org.mycarcompanion.app.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A spot of pre-existing damage the mechanic marked on the car diagram before the work. */
@Serializable
data class DamageMark(
    val id: String = "",
    @SerialName("mechanic_job_id") val jobId: String = "",
    val panel: String = "other",
    @SerialName("damage_type") val damageType: String = "other",
    val note: String? = null,
    @SerialName("media_id") val mediaId: String? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class DamageMarkInsert(
    @SerialName("mechanic_job_id") val jobId: String,
    @SerialName("mechanic_user_id") val mechanicUserId: String,
    val panel: String,
    @SerialName("damage_type") val damageType: String,
    val note: String?,
)

/** One per job: "no damage found" and the customer's sign-off, after which the marks lock. */
@Serializable
data class DamageCheckin(
    @SerialName("mechanic_job_id") val jobId: String = "",
    @SerialName("no_damage") val noDamage: Boolean = false,
    @SerialName("signed_at") val signedAt: String? = null,
    @SerialName("signed_name") val signedName: String? = null,
    @SerialName("sign_method") val signMethod: String? = null,
    @SerialName("mark_count") val markCount: Int? = null,
)

@Serializable
data class DamageCheckinInsert(
    @SerialName("mechanic_job_id") val jobId: String,
    @SerialName("mechanic_user_id") val mechanicUserId: String,
    @SerialName("no_damage") val noDamage: Boolean,
)

/** Keys mirror the DB check in 20261218000002_pre_existing_damage.sql and the invoice page. Left = driver side (US). */
val carPanelLabels = linkedMapOf(
    "front_bumper" to "Front bumper",
    "hood" to "Hood",
    "windshield" to "Windshield",
    "roof" to "Roof",
    "rear_window" to "Rear window",
    "trunk" to "Trunk / tailgate",
    "rear_bumper" to "Rear bumper",
    "left_front_fender" to "Driver front fender",
    "left_front_door" to "Driver front door",
    "left_rear_door" to "Driver rear door",
    "left_rear_quarter" to "Driver rear quarter",
    "right_front_fender" to "Passenger front fender",
    "right_front_door" to "Passenger front door",
    "right_rear_door" to "Passenger rear door",
    "right_rear_quarter" to "Passenger rear quarter",
    "left_front_wheel" to "Driver front wheel",
    "right_front_wheel" to "Passenger front wheel",
    "left_rear_wheel" to "Driver rear wheel",
    "right_rear_wheel" to "Passenger rear wheel",
    "interior" to "Interior",
    "other" to "Other / underbody",
)

val damageTypeLabels = linkedMapOf(
    "scratch" to "Scratch / scuff",
    "dent" to "Dent",
    "chip" to "Chip",
    "crack" to "Crack",
    "broken" to "Broken",
    "missing" to "Missing",
    "rust" to "Rust",
    "other" to "Other",
)

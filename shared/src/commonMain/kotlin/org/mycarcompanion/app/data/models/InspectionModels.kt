package org.mycarcompanion.app.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChecklistEntry(val section: String = "", val label: String = "")

@Serializable
data class InspectionPackage(
    val id: String = "",
    @SerialName("mechanic_user_id") val mechanicUserId: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val checklist: List<ChecklistEntry> = emptyList(),
)

/** Insert and update body; mechanic_user_id defaults to auth.uid() in the DB. */
@Serializable
data class InspectionPackageWrite(
    val name: String,
    val price: Double,
    val checklist: List<ChecklistEntry>,
)

@Serializable
data class JobInspection(
    val id: String = "",
    @SerialName("mechanic_job_id") val mechanicJobId: String = "",
    @SerialName("package_name") val packageName: String = "",
    val price: Double = 0.0,
    @SerialName("completed_at") val completedAt: String? = null,
)

@Serializable
data class JobInspectionItem(
    val id: String = "",
    @SerialName("inspection_id") val inspectionId: String = "",
    val position: Int = 0,
    val section: String = "",
    val label: String = "",
    val status: String? = null,
    val note: String? = null,
    @SerialName("media_id") val mediaId: String? = null,
)

/** The only columns the mechanic may change on an item; nulls are sent so green clears note/photo. */
@Serializable
data class JobInspectionItemUpdate(
    val status: String?,
    val note: String?,
    @SerialName("media_id") val mediaId: String?,
)

/** Starting checklists, adapted from common multi-point and pre-purchase inspection forms. */
object InspectionTemplates {
    private fun section(name: String, vararg labels: String) = labels.map { ChecklistEntry(name, it) }

    val basic = section("Under the hood", "Engine oil level and condition", "Coolant level", "Brake fluid", "Washer fluid", "Battery and terminals") +
        section("Tires", "Tread depth", "Tire pressure", "Visible damage or uneven wear") +
        section("Walkaround", "Headlights and taillights", "Brake lights and turn signals", "Wiper blades", "Visible leaks under the car")

    val multiPoint = basic +
        section("Under the hood", "Transmission fluid", "Power steering fluid", "Drive belts", "Hoses", "Air filter", "Cabin air filter") +
        section("Brakes", "Front pads", "Rear pads or shoes", "Rotors / drums", "Brake lines and hoses") +
        section("Steering and suspension", "Shocks / struts", "Ball joints", "Tie rod ends", "CV boots", "Wheel bearings") +
        section("Underbody", "Exhaust system", "Engine and transmission mounts", "Oil and fluid leaks") +
        section("Interior", "Horn", "Dashboard warning lights", "A/C and heat", "Seat belts")

    val prePurchase = multiPoint +
        section("Diagnostics", "Scan for trouble codes", "Readiness monitors", "Odometer matches records") +
        section("Body and frame", "Frame damage or rust", "Panel gaps and paint mismatch (prior repairs)", "Glass and mirrors", "Doors, hood and trunk operation", "Signs of flood damage") +
        section("Road test", "Cold start", "Engine performance", "Transmission shifting", "Braking", "Steering and alignment", "Noises and vibrations") +
        section("Interior", "Power windows and locks", "Infotainment and gauges", "Upholstery and headliner")

    val all = listOf(
        Triple("Basic check", 80.0, basic),
        Triple("Multi-point inspection", 120.0, multiPoint),
        Triple("Pre-purchase (bumper to bumper)", 180.0, prePurchase),
    )
}

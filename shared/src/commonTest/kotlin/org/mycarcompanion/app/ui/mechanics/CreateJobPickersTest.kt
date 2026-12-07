package org.mycarcompanion.app.ui.mechanics

import kotlin.test.Test
import kotlin.test.assertEquals
import org.mycarcompanion.app.data.models.MechanicJob
import org.mycarcompanion.app.ui.formatDate
import org.mycarcompanion.app.ui.formatOdometer

class CreateJobPickersTest {
    private fun job(name: String, email: String?, make: String, vin: String?, miles: Int?, created: String) = MechanicJob(
        id = created, mechanicUserId = "m", clientName = name, clientEmail = email,
        vehicleMake = make, vehicleModel = "X", vehicleYear = 2017, vehicleVin = vin,
        mileageIn = miles, createdAt = created,
    )

    private val jobs = listOf(
        job("Jordan Lee", "JL@x.com", "Toyota", "VIN1", 86000, "2026-11-14"),
        job("Jordan Lee", "jl@x.com", "Toyota", "VIN1", 84000, "2026-06-01"),
        job("Jordan Lee", "jl@x.com", "Honda", null, 30000, "2026-05-01"),
        job("Maria Gomez", null, "Honda", null, null, "2026-10-30"),
    )

    @Test fun customersAreUniqueAndNewestFirst() {
        val c = recentCustomers(jobs, "")
        assertEquals(listOf("Jordan Lee", "Maria Gomez"), c.map { it.name })
        assertEquals("2026-11-14", c.first().lastDate)
        assertEquals(listOf("Maria Gomez"), recentCustomers(jobs, "gomez").map { it.name })
    }

    @Test fun carsGroupByVinWithHighestMileage() {
        val cars = carsForCustomer(jobs, "Jordan Lee", "jl@x.com")
        assertEquals(2, cars.size)
        assertEquals(86000, cars.first { it.make == "Toyota" }.lastMileage)
    }

    @Test fun formatters() {
        assertEquals("Dec 4, 2026", formatDate("2026-12-04T10:00:00Z"))
        assertEquals("oops", formatDate("oops"))
        assertEquals("48,210 mi", formatOdometer(48210))
        assertEquals("999 mi", formatOdometer(999))
    }

    @Test fun dashboardStage() {
        val open = job("A", null, "Toyota", null, null, "2026-12-01")
        assertEquals("Estimate", jobStage(open).first)
        assertEquals("Waiting on approval", jobStage(open.copy(totalCost = 100.0)).first)
        assertEquals("Approved · in progress", jobStage(open.copy(totalCost = 100.0, estimateApprovedAt = "2026-12-02")).first)
        assertEquals("Done · payment due", jobStage(open.copy(status = "completed")).first)
        assertEquals("Paid", jobStage(open.copy(status = "completed", paymentReceived = true)).first)
    }
}

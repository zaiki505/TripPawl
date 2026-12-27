package com.zaiki.trippawl.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class VehicleProfilesTest {
    private fun car(id: String, name: String, price: Double = 2.0) =
        VehicleProfile(id = id, name = name, fuelPricePerLiter = price)

    @Test
    fun `cars that only this phone has are kept`() {
        val cars = listOf(car("a", "Myvi")).plusMissing(listOf(car("b", "Saga"))) { "new" }

        assertEquals(listOf("a" to "Myvi", "b" to "Saga"), cars.map { it.id to it.name })
    }

    @Test
    fun `a car with the same name is not added twice`() {
        val cars = listOf(car("a", "Myvi", price = 3.0))
            .plusMissing(listOf(car("b", " myvi ", price = 2.0))) { "new" }

        assertEquals(listOf(car("a", "Myvi", price = 3.0)), cars)
    }

    @Test
    fun `a different car with the same id gets a new id`() {
        val cars = listOf(car("car_default", "Myvi"))
            .plusMissing(listOf(car("car_default", "Saga"))) { "new" }

        assertEquals(listOf("car_default" to "Myvi", "new" to "Saga"), cars.map { it.id to it.name })
    }
}

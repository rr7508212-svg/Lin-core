package com.example

import com.example.core.power.EffectivePowerState
import com.example.core.power.PowerGovernorEngine
import com.example.core.power.PowerProfileMode
import com.example.core.power.ThermalLevel
import com.example.core.power.WorkloadSignals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerGovernorEngineTest {

    @Test
    fun adaptiveModeDropsToEcoWhenIdleAndCool() {
        val (state, guard) = PowerGovernorEngine.decideEffectiveState(
            mode = PowerProfileMode.ADAPTIVE,
            workload = WorkloadSignals(),
            thermalStatusRaw = 0,
            thermalHeadroom = 0.25f,
            batteryTempC = 31.0f,
            maxZoneTempC = 45.0f,
        )
        assertEquals(EffectivePowerState.ECO, state)
        assertFalse(guard)
    }

    @Test
    fun adaptiveModeScalesToBurstOnHeavyWorkloadWhenCool() {
        val (state, guard) = PowerGovernorEngine.decideEffectiveState(
            mode = PowerProfileMode.ADAPTIVE,
            workload = WorkloadSignals(activeShellRunning = true),
            thermalStatusRaw = 0,
            thermalHeadroom = 0.40f,
            batteryTempC = 34.0f,
            maxZoneTempC = 55.0f,
        )
        assertEquals(EffectivePowerState.BURST, state)
        assertFalse(guard)
    }

    @Test
    fun thermalGuardOverridesPerformanceModeWhenBatteryHot() {
        val (state, guard) = PowerGovernorEngine.decideEffectiveState(
            mode = PowerProfileMode.PERFORMANCE,
            workload = WorkloadSignals(isLocalDisplayRunning = true),
            thermalStatusRaw = 0,
            thermalHeadroom = 0.50f,
            batteryTempC = 42.5f,
            maxZoneTempC = 65.0f,
        )
        assertEquals(EffectivePowerState.THERMAL_GUARD, state)
        assertTrue(guard)
    }

    @Test
    fun thermalGuardOverridesAllModesOnCriticalOsHeat() {
        val (state, guard) = PowerGovernorEngine.decideEffectiveState(
            mode = PowerProfileMode.ECO,
            workload = WorkloadSignals(),
            thermalStatusRaw = 3, // SEVERE
            thermalHeadroom = null,
            batteryTempC = 36.0f,
            maxZoneTempC = null,
        )
        assertEquals(EffectivePowerState.THERMAL_GUARD, state)
        assertTrue(guard)
    }

    @Test
    fun pollIntervalAdaptsToState() {
        assertTrue(
            PowerGovernorEngine.pollIntervalFor(EffectivePowerState.ECO) >
                PowerGovernorEngine.pollIntervalFor(EffectivePowerState.BURST),
        )
        assertEquals(ThermalLevel.CRITICAL, PowerGovernorEngine.mapThermalLevel(4, 30f))
        assertEquals(ThermalLevel.COOL, PowerGovernorEngine.mapThermalLevel(0, 32f))
    }
}

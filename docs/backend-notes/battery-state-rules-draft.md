# Battery State Rules - Draft

## 1. Purpose

This document defines the rules and conditions
for transitioning between different battery states.

The battery has four states:

-IDLE

-CHARGING

-DISCHARGING

-FAULT

## 2. State Transition Table

| From | Condition / event | Guard | To |
|------|-------------------|-------|----|
|IDLE  |Surplus Power become available|SOC <= 85%, surplusPct >= 10% , fresh telemetry, no fault|CHARGING|
|IDLE  |Grid Load becomes very high|SOC >= 25%, gridLoadPct >= 80% , fresh telemetry, no fault|DISCHARGING|
|CHARGING|Available Surplus become insufficient|surplusPct <= 5%, minimum residence time of 5 seconds|IDLE|
|CHARGING|Battery reaches upper SOC limit|SOC >= 90% (overrides 5-second residence time)|IDLE|
|CHARGING|Fault is reported|fault=true (immediately override)|FAULT|
|CHARGING|SOC reaches 100% while charging|Flag INCONSISTENT_TELEMETRY and request zero charging power|FAULT|
|DISCHARGING|Grid Load becomes low|gridLoadPct <= 70%,minimum residence time of 5 seconds|IDLE|
|DISCHARGING|Battery reaches lower SOC limit|SOC<=20% (overrides 5-second residence time)|IDLE|
| DISCHARGING | Fault is reported | fault = true (immediate override) | FAULT |
|IDLE|Fault is reported|fault=true(immediate override)| FAULT | 
| FAULT | Fault recovery and explicit reset | Fresh telemetry; consistent telemetry; fault = false; currentFaultCause = null; explicit RESET event | IDLE |

## 3. Additional Rules

1. FAULT overrides all normal battery states.
2. Normal state transitions are subject to a proposed minimum residence time of 5 seconds (pending implementation and confirmation).
3. Fault and SOC protection override the 5-second rule.
4. Charging is allowed only from available surplus power.
5. Maximum charging power per battery is initially 5 kW.
6. Maximum discharging power per battery is initially 5 kW.
7. Actual power limits can be overridden by device configuration.
8. batteryPowerKw represents measured power, not requested power.
9. Keep batteryPowerKw separate from requestedBatteryPowerKw.
10. SOC at 100% while charging causes INCONSISTENT_TELEMETRY.
11. When inconsistent telemetry is detected, request zero
    charging power and enter FAULT.
12. Clearing the fault flag alone must not automatically
    resume the previous command.
13. Regional power allocation must respect battery SOC,
    energy capacity, power ratings and available power budgets.
14. A battery can transition from FAULT to IDLE only after an explicit RESET event and successful validation of all four safety checks:
    - telemetryFresh = true
    - telemetryConsistent = true
    - fault = false
    - currentFaultCause = null
15. If any RESET safety check fails, the battery remains in FAULT with a rejection reason.
16. On successful RESET, requestedBatteryPowerKw is set to 0.0 kW.
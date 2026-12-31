# Day 15 – Battery Transition Audit Log

## 1. What did we work on today?

Today, we implemented an **Audit Log** for battery state transitions in GridWeaver.

The purpose of an audit log is to maintain a history of battery state changes.

For example:

- IDLE → CHARGING
- CHARGING → DISCHARGING
- FAULT → IDLE

Whenever a battery changes its state, we create a record containing information about that change.

If the battery state does not change, we do not create a new record.

---

## 2. TransitionRecord

We created a Java record named `TransitionRecord`.

Its purpose is to store information about one battery state transition.

It contains the following fields:

| Field | Meaning |
|---|---|
| transitionId | Unique ID for the transition |
| eventId | ID of the telemetry event |
| deviceId | Device that changed its state |
| regionId | Region where the device belongs |
| previousState | Battery's old state |
| newState | Battery's new state |
| reason | Reason for the transition |
| processedAt | Date and time when it was processed |

### Important concepts

**UUID:** Used to generate a unique identifier for every transition.

**Instant:** Represents a point in time.

**Java Record:** A simple way to create a class mainly used for storing data.

---

## 3. TransitionLog

We created a class named `TransitionLog`.

Its responsibility is to store battery transition records.

### Why did we use ArrayDeque?

`ArrayDeque` is a data structure that allows us to add and remove elements from both ends.

We use:

- `addLast()` – adds a new record at the end.
- `removeFirst()` – removes the oldest record.

### Why do we need capacity?

We don't want the audit log to grow without limits.

We configured a default capacity of 1000 records.

When the capacity is exceeded, the oldest record is removed.

For example:

If the capacity is 3 and we add 4 records:

- Record 1
- Record 2
- Record 3
- Record 4

Record 1 will be removed.

The log will contain records 2, 3 and 4.

### Why did we use synchronized?

We used `synchronized` on the log operations.

This helps prevent multiple threads from modifying or reading the collection at the same time in an unsafe way.

We used it in:

- `add()`
- `size()`
- `getAll()`

### Important methods

**add(TransitionRecord record)**

Adds a new transition record and removes the oldest record if capacity is exceeded.

**size()**

Returns the number of records currently stored.

**getAll()**

Returns an immutable copy of all stored records using `List.copyOf()`.

**Constructor**

Checks whether capacity is positive. If capacity is zero or negative, it throws an `IllegalArgumentException`.

It also rejects null records.

---

## 4. Integrating TransitionLog into DeviceStateStore

We integrated `TransitionLog` into `DeviceStateStore`.

We added a constructor dependency:

`private final TransitionLog transitionLog;`

We also created a method:

`applyBatteryTransition()`

This method performs the following operations:

1. Finds the existing device.
2. Checks whether the device exists.
3. Reads its previous battery state.
4. Compares the previous state with the new state.
5. If the states are different, creates an updated DeviceState.
6. Creates a TransitionRecord.
7. Adds the record to TransitionLog.
8. Returns the updated device state.

### Important condition

`if (previousState != newState)`

This condition is very important.

It ensures that we create an audit record only when an actual state change happens.

If the previous state and new state are the same, we return the existing device state without creating another audit record.

This prevents duplicate transition records for unchanged states.

---

## 5. Integration with LineProcessor

We updated `LineProcessor` to use:

`store.applyBatteryTransition()`

Previously, it used:

`store.updateBatteryState()`

Now, when telemetry is processed and the battery state changes, the audit log is updated.

We also pass the transition reason from the transition result.

This connects battery state processing with audit logging.

---

## 6. Integration with BatteryController

We also integrated audit logging with the battery reset API.

Endpoint:

`POST /api/batteries/{deviceId}/reset`

When a battery is in FAULT state, a reset request can attempt to move it back to IDLE.

### Successful reset

If the reset is accepted:

- Previous state = FAULT
- New state = IDLE
- An audit record is created.

### Rejected reset

If the reset is rejected:

- The battery remains in FAULT.
- No audit record is created because no state transition happened.

This ensures that only successful state changes are recorded.

---

## 7. Testing

We created and updated unit tests for the audit log implementation.

### TransitionRecord tests

Tested that all record fields are stored correctly.

### TransitionLog tests

Tested:

1. Storing a transition record.
2. Removing the oldest record when capacity is exceeded.
3. Ensuring the log never exceeds its capacity.
4. Maintaining insertion order.
5. Rejecting invalid capacity.
6. Rejecting null records.

### DeviceStateStore tests

Tested:

1. Creating an audit record when the battery state changes.
2. Not creating an audit record when the battery state remains unchanged.

### BatteryController tests

Tested:

1. Rejected reset does not create an audit record.
2. Successful reset creates an audit record.
3. Previous state and new state are recorded correctly.

### Final test result

**Maven Build: SUCCESS**

- Tests run: 98
- Failures: 0
- Errors: 0
- Skipped: 0

---

## 8. Practical Verification

We also attempted to verify the application using the telemetry simulator.

Simulator result:

- Events sent: 45
- Failed events: 0
- Peak connections: 3
- Status: COMPLETED

However, we have not yet confirmed that the Eclipse debugger reached the audit-log insertion line during this run.

Runtime verification is still pending.

---

## 9. Important Java Concepts Learned

| Concept | What it means |
|---|---|
| Java Record | Used to store data |
| UUID | Generates unique identifiers |
| Instant | Represents date and time |
| ArrayDeque | Stores records in a deque |
| synchronized | Helps make shared operations thread-safe |
| List.copyOf() | Creates an immutable copy of a list |
| Constructor Injection | Supplies dependencies through a constructor |
| Atomic device update | Uses compute() to update a device entry |
| Capacity | Maximum number of records to retain |

---



## 10.  Summary

Today, we implemented a bounded, thread-safe battery transition audit log.

We created `TransitionRecord` and `TransitionLog`, integrated them with `DeviceStateStore`, `LineProcessor` and `BatteryController`, and tested the implementation.

All 98 Maven tests passed successfully.

**Main learning:** We now understand how to maintain a history of important state changes in a Java Spring Boot backend application.


# Day 16 – API Development (Transitions & Regional Metrics)

## 1. Today's Work

Today, I worked on implementing two backend APIs in the GridWeaver project:

- GET `/api/transitions`
- GET `/api/metrics`

## 2. Transitions API

Implemented the GET `/api/transitions` endpoint to retrieve battery state transition records.

**Features added:**
- Retrieve transition history.
- Filter records using `deviceId` and `regionId`.
- Retrieve records after a particular sequence number using `after`.
- Added pagination using `limit` and `nextCursor`.
- Set the maximum limit to 200 records.
- Added validation for invalid limits.

**Testing:**
- Tested the API using Postman.
- Verified HTTP 200 for valid requests.
- Verified HTTP 400 when the limit is 0.
- Verified that actual transition records are returned with sequence numbers and device information.

## 3. Regional Metrics API

Implemented the GET `/api/metrics` endpoint to retrieve regional energy metrics.

**Features added:**
- Calculate total generation and demand for each region.
- Calculate net demand before battery power.
- Calculate net import after considering battery power.
- Calculate grid load percentage.
- Calculate surplus percentage.
- Added metric status to identify whether regional capacity is available.

**Configuration:**

Added independently configurable rated import capacity for each region in `application.properties`.

- Zone A: 100 kW
- Zone B: 100 kW

**Testing:**

Tested the API using Postman and the telemetry replay script.

For Zone A, verified the following values:

| Metric | Result |
|---|---:|
| Generation | 0.5 kW |
| Demand | 3.0 kW |
| Net demand before battery | 2.5 kW |
| Net import | 0.5 kW |
| Grid load | 2.5% |
| Surplus | 0% |
| Metric status | OK |

Also tested the zero-capacity condition. When the rated import capacity was set to 0:

- Grid load percentage returned `null`.
- Surplus percentage returned `null`.
- Metric status returned `NO_CAPACITY`.

After testing, restored both regional capacities to 100 kW.

## 4. Testing and Verification

- Tested both APIs using Postman.
- Executed the telemetry replay script.
- Verified actual transition records.
- Tested regional metric calculations.
- Tested the `NO_CAPACITY` condition.
- Ran `mvn clean test` successfully.

Initially, the application context test failed because port 9000 was already in use by the running backend. After stopping the existing backend, the Maven build completed successfully.

## 5. Git Commits

Created two separate commits:

1. `36fd7af` – feat: add GET /api/transitions with paging and filters
2. `166383b` – feat: add GET /api/metrics

Both commits were created successfully, and the Git working tree is clean.

## 6. Today's Learning

- Learned how to implement REST APIs using Spring Boot.
- Understood pagination and filtering in API requests.
- Learned how to calculate regional energy metrics.
- Understood how battery discharge affects net import.
- Learned how to handle missing or zero regional capacity.
- Practiced API testing using Postman.
- Learned how to organize related changes into separate Git commits.

## 7. Conclusion

Today, I successfully implemented and tested the Transitions API and Regional Metrics API for GridWeaver. Both features were committed separately, and all Maven tests passed.
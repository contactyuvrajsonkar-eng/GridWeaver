## What is Telemetry?

Telemetry is a bridge between solar devices and backend automatically collecting and sending data.

We can understand with an example imagine a city with three kind of devices like solar,consumer(factories,home) and battery(storing) and its regions are divided into zones ,so consider if zone a has spare power and zone b has shortage in power so they can send the required power from Zone A-> so in this scenario ,consider a simulator as thousands of devices telemetry is present between the devices so devices in every regions try to send small message like "i am solar__01 in zone 1 PRODUCING 4.5KW right now" to each other and that mesage is telemetry

## What is Contract?
Its a mutual agreement of the exact format of the data,so both program can understand each other without any surprises

## The mistakes that i get to know when i did in JSON

Mistake i did while creating timestamp

{

Timestamp: "2026-13-16T09:30:00Z"

}

Correct way to write timestamp

{

Timestamp: "2026-12-16T09:30:00Z"

}

I entered timestamps wrong as i was typing 13 over here it will be accepted but i got to know that after 2026 the next input is month so we have 12 month then i got to know i need to focus on understanding timestamp format.
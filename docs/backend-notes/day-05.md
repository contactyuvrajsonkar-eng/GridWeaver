## What is the difference between an event and a guard?
An event is what happens to trigger a state transition, while a guard is the condition  that must be true for that transition to actually happen

## Why is "fault overrides everything" safer in a state machine than in scattered if statements?
A state machine handles faults in one place, so normal operations cannot accidentally ignore or override them.

## What did the dependency lookup tell you (version, where you found it)?
From that dependency lookup i get to know how state machine dependency is there in pom.xml and the version i found from this website https://mvnrepository.com/
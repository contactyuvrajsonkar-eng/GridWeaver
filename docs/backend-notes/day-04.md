## 1. Why Double and not double?

We use Double because it can store null when a measurement is missing. Primitive double cannot store null and gets a default value of 0.0.

## 2.What did Jackson do with the unknown color field?

jackson ignored the unknown color field and successfully parse the JSON without throwing an exception.

## 3. What happens when a required field is missing?

Jackson can assign a null value only if its data type is wrapper type like Boolean,Double so we get to know that if we didnt assign this then jackson will set the default primitive properties to 0.0

## 4. What did Jackson do with the broken line?
 
 For handling this issue we have an exception called as jacksonexception so first the brokenLine will get executed as its written in try block but the exception will be handled by catch block it will decide what to print so in this case we will print an error message instead of long stack trace 
package com.preperation.java.java17;

/*
===========================================================================================
Sealed Classes and Interfaces (JEP 409 — Final)
===========================================================================================
Sealed types let you strictly control which classes or interfaces can extend or implement a superclass.
Every permitted subtype must explicitly declare itself as final, sealed, or non-sealed.4

Microservices Use Case: Modeling closed domain states (such as payment outcomes or Kafka event hierarchies) so the compiler knows every possible subtype.
*/
public sealed interface SealedPaymentResult permits PaymentSuccess, PaymentFailed, PaymentPending {
}

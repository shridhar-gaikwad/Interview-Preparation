package com.preperation.java.java17;

/*
=======================================================================================================
                                    Records (JEP 395 — Final)
=======================================================================================================
Records are transparent, shallowly immutable data carriers introduced to eliminate boilerplate code in data-transfer classes.
java.lang.Record and cannot extend any other class or be extended. They can implement interfaces.
At compile time, the JVM automatically generates:
    - A constructor matching all record components
    - Accessor methods named after the fields (id(), email() — without the get prefix)
    - equals(), hashCode(), and toString() based on all components

Java automatically generates:
    Private final fields
    Constructor
    Getter-like methods (id(), name())
    equals()
    hashCode()
    toString()

IMPORTANT : Never Use Records as JPA @Entity Classes: Hibernate/JPA requires a non-final class, a no-arg constructor, and mutable fields
for proxies and dirty checking. Use Records strictly for REST DTOs, Spring Data JPA interface/class projections, and Kafka event payloads.

 */
public record EmployeeRecord(int id, String name, String role, double salary) {

//    Compact Constructor (Can add validation logic)
    public EmployeeRecord {
        if(id < 0 || role == null || name == null || salary < 0){
            throw new IllegalArgumentException("Invalid Input.");
        }
    }

    public String displayIDName(){
        return id + " " + name;
    }
}

/*
Features of Records
1. Immutable by Default
2. Automatic Methods (equals(), hashCode(), toString())
3. Compact Constructor
4. Additional Methods Allowed
*/

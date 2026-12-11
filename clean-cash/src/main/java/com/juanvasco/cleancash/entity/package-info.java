/**
 * JPA entities mapped to the Flyway schema, one subpackage per domain (user, transaction, goal, report, common).
 * <p>
 * Each domain keeps together its entities, its enums (exchanged and stored as numeric codes) and the JPA
 * converters of those enums. Entities keep their own rules (verification attempts, goal progress,
 * which movements can be updated or finished).
 */
package com.juanvasco.cleancash.entity;

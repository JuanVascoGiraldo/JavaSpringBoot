/**
 * HTTP layer, one subpackage per domain (user, attendance, health).
 * <p>
 * In each subpackage, the {@code *Controller} has the routes and the calls to the service, and the
 * {@code *Api} interface it implements has the OpenAPI documentation. Controllers validate the DTOs,
 * resolve the TIMESTAMP header and contain no business rules.
 */
package com.juanvasco.workattendance.controller;

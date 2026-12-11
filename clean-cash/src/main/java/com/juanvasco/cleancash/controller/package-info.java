/**
 * HTTP layer, one subpackage per domain (user, transaction, goal, report, health).
 * <p>
 * In each subpackage, the {@code *Controller} has the routes and the calls to the service, and the
 * {@code *Api} interface it implements has the OpenAPI documentation. Controllers validate the DTOs,
 * take the authenticated user with {@code @CurrentUser} and contain no business rules.
 */
package com.juanvasco.cleancash.controller;

/**
 * <h1>Core Domain Exceptions – Business vs. Technical Failures</h1>
 *
 * <p>This package contains all domain‑specific exceptions thrown by the core
 * (entities, use cases, command objects). They represent <b>business rule violations</b>
 * or <b>recoverable errors</b> that can be understood and, in some cases, fixed by a
 * business user or operator.</p>
 *
 * <h2>Design Philosophy – Explicit Error Ownership</h2>
 * <p>As stated in the Manifesto (§8) and ADR‑0011, the system distinguishes between
 * <b>domain (business) exceptions</b> and <b>technical (infrastructure) exceptions</b>.
 * This separation ensures that the global exception handler maps:</p>
 * <ul>
 *   <li>Domain exceptions → predictable 4xx HTTP status codes (e.g., 404, 409, 400).</li>
 *   <li>Technical exceptions → 500 Internal Server Error (unexpected system failure).</li>
 * </ul>
 *
 * <h2>Classification – Business vs. Technical</h2>
 * <p>All exceptions in this package are <b>domain‑specific</b> and are thrown from the
 * core layer. They are further classified by <b>who can resolve the issue</b>:</p>
 *
 * <h3>✅ Business Exceptions (client can understand and often fix)</h3>
 * <ul>
 *   <li><b>{@link com.festival.tap.core.exception.TapNotFoundException}</b> – The requested tap ID does not exist.
 *       The client (or user) may have used a wrong identifier. → HTTP 404.</li>
 *   <li><b>{@link com.festival.tap.core.exception.TapAlreadyOpenException}</b> – Attempt to open a tap that is already open.
 *       The client should not retry the same command. → HTTP 409.</li>
 *   <li><b>{@link com.festival.tap.core.exception.TapAlreadyClosedException}</b> – Attempt to close a tap that is already closed.
 *       Same handling as above. → HTTP 409.</li>
 *   <li><b>{@link com.festival.tap.core.exception.InvalidTapCommandException}</b> – A command object failed structural or
 *       semantic validation (e.g., negative flow volume, blank tapId, invalid status string).
 *       The client must correct the request. → HTTP 400.</li>
 * </ul>
 *
 * <h3>⚠️ System‑Level Exceptions (unexpected, require operator/developer investigation)</h3>
 * <ul>
 *   <li><b>{@link com.festival.tap.core.exception.SequenceConflictException}</b> – Optimistic concurrency conflict in the event store.
 *       Indicates concurrent modification; the client may retry. Still mapped to 409, but the
 *       root cause is a technical race condition, not a user error.</li>
 *   <li><b>{@link com.festival.tap.core.exception.CorruptedEventStreamException}</b> – The event stream for a tap is malformed
 *       (duplicate OPEN, orphan CLOSE). This indicates data corruption that must be investigated
 *       by an operator. → HTTP 500, but with a specific error code for monitoring.</li>
 * </ul>
 *
 * <h2>Generic Exceptions (IllegalArgumentException / IllegalStateException) – Use Cases & Limits</h2>
 * <p>We do not use {@code IllegalArgumentException} or {@code IllegalStateException} for
 * business‑rule violations because they do not carry domain semantics and make it impossible
 * for the global exception handler to return the correct HTTP status or error code.</p>
 * <p>These generic exceptions are <b>only allowed</b> in the following cases:</p>
 * <ul>
 *   <li>Strict guard clauses at the <b>very boundary of the core</b> (e.g., command constructors)
 *       when the input is structurally malformed (null, blank, etc.). Even there, they are
 *       replaced by {@link com.festival.tap.core.exception.InvalidTapCommandException} for clarity.</li>
 *   <li>In technical helpers that are never exposed to the business layer.</li>
 * </ul>
 * <p>For all domain logic (opening/closing, flow validation, state transitions),
 * <b>use the domain‑specific exceptions defined in this package</b>.</p>
 *
 * <h2>List of Business Exceptions (Client‑Actionable)</h2>
 * <ol>
 *   <li>{@link com.festival.tap.core.exception.TapNotFoundException}</li>
 *   <li>{@link com.festival.tap.core.exception.TapAlreadyOpenException}</li>
 *   <li>{@link com.festival.tap.core.exception.TapAlreadyClosedException}</li>
 *   <li>{@link com.festival.tap.core.exception.InvalidTapCommandException}</li>
 * </ol>
 *
 * <h2>List of System‑Level Exceptions (Operator Action Required)</h2>
 * <ol>
 *   <li>{@link com.festival.tap.core.exception.SequenceConflictException}</li>
 *   <li>{@link com.festival.tap.core.exception.CorruptedEventStreamException}</li>
 * </ol>
 *
 * <h2>HTTP Mapping Overview</h2>
 * <ul>
 *   <li>400 Bad Request → {@link com.festival.tap.core.exception.InvalidTapCommandException}</li>
 *   <li>404 Not Found → {@link com.festival.tap.core.exception.TapNotFoundException}</li>
 *   <li>409 Conflict → {@link com.festival.tap.core.exception.TapAlreadyOpenException}, {@link com.festival.tap.core.exception.TapAlreadyClosedException}, {@link com.festival.tap.core.exception.SequenceConflictException}</li>
 *   <li>500 Internal Server Error → {@link com.festival.tap.core.exception.CorruptedEventStreamException}</li>
 * </ul>
 *
 * @see com.festival.common.exception.GlobalExceptionHandler
 * @see com.festival.common.exception.ApiError
 */
package com.festival.tap.core.exception;
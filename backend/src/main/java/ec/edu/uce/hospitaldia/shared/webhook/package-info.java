/**
 * Inbound webhook foundation shared by every provider (DP-287): signature verification,
 * idempotent event registration and the mapping of receipt results to HTTP responses.
 *
 * <p>It lives in {@code shared} because Stripe (payment) and n8n (notifications) callbacks belong
 * to different bounded contexts that must not depend on each other. It holds no business logic.
 */
package ec.edu.uce.hospitaldia.shared.webhook;

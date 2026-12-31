package ec.edu.uce.hospitaldia.backend.config;

import io.sentry.Hint;
import io.sentry.SentryEvent;
import io.sentry.SentryOptions;
import io.sentry.protocol.Message;
import io.sentry.protocol.Request;
import org.springframework.stereotype.Component;

/**
 * Removes the data that could identify a patient from every event before it goes to Sentry (DP-259).
 *
 * <p>An event keeps the exception types, their stack traces, and the method and path of the request.
 * The exception messages are removed because some include stored values (PostgreSQL adds the
 * duplicated key, for example); the full message stays in the server log.
 */
@Component
class SentryEventScrubber implements SentryOptions.BeforeSendCallback {

    @Override
    public SentryEvent execute(SentryEvent event, Hint hint) {
        event.setUser(null);
        event.setBreadcrumbs(null);
        event.setExtras(null);
        event.setRequest(methodAndPath(event.getRequest()));
        boolean hasException = event.getExceptions() != null && !event.getExceptions().isEmpty();
        if (hasException) {
            event.getExceptions().forEach(exception -> exception.setValue(null));
        }
        event.setMessage(hasException ? null : template(event.getMessage()));
        return event;
    }

    /** Drops the headers, cookies, query string and body. */
    private static Request methodAndPath(Request request) {
        if (request == null) {
            return null;
        }
        Request safe = new Request();
        safe.setMethod(request.getMethod());
        safe.setUrl(request.getUrl());
        return safe;
    }

    /** Keeps the text of the log statement without the values of its parameters. */
    private static Message template(Message message) {
        if (message == null) {
            return null;
        }
        Message safe = new Message();
        safe.setMessage(message.getMessage());
        return safe;
    }
}

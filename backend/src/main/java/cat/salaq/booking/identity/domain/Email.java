package cat.salaq.booking.identity.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** A normalized (trimmed, lower-case) e-mail address. */
public record Email(String value) {

    private static final int MAX_LENGTH = 254;
    private static final Pattern SHAPE = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public Email {
        Objects.requireNonNull(value, "value");
        value = value.strip().toLowerCase(Locale.ROOT);
        if (value.length() > MAX_LENGTH || !SHAPE.matcher(value).matches()) {
            throw new RuleViolationException("The e-mail address is not valid");
        }
    }
}

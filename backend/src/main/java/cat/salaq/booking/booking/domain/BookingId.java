package cat.salaq.booking.booking.domain;

import java.util.UUID;

public record BookingId(UUID value) {

    public static BookingId newId() {
        return new BookingId(UUID.randomUUID());
    }
}

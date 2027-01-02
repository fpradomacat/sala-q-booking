package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.Paged;
import java.util.List;

/** One page of a list, as the API shows it. */
record PageResponse<T>(List<T> items, int page, int size, long total, int pages) {

    static <T> PageResponse<T> of(Paged<T> paged) {
        int pages = (int) Math.ceil(paged.total() / (double) paged.size());
        return new PageResponse<>(paged.items(), paged.page(), paged.size(), paged.total(), pages);
    }
}

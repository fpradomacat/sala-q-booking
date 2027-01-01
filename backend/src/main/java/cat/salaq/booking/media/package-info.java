/**
 * Shared handling of uploaded pictures: validation and normalisation, and a limit on how often one
 * person may upload. Depends on nothing else, so any module may use it.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Media")
package cat.salaq.booking.media;

package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.User;

/** Port: creates the access token returned after a successful login. */
public interface AccessTokenIssuer {

    AccessToken issue(User user);
}

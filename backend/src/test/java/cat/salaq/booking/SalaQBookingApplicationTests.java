package cat.salaq.booking;

import cat.salaq.booking.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@IntegrationTest
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SalaQBookingApplicationTests {

	@Test
	void contextLoads() {
	}

}

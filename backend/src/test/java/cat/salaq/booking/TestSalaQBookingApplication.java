package cat.salaq.booking;

import org.springframework.boot.SpringApplication;

public class TestSalaQBookingApplication {

	public static void main(String[] args) {
		SpringApplication.from(SalaQBookingApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}

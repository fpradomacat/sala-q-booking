package cat.salaq.booking;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Enforces the module boundaries decided in ADR-0001 and ADR-0002.
 * Needs neither Spring context nor database.
 */
class ModularityTests {

    private final ApplicationModules modules = ApplicationModules.of(SalaQBookingApplication.class);

    @Test
    void moduleBoundariesAreRespected() {
        modules.verify();
    }

    @Test
    void expectedModulesExist() {
        var names = modules.stream().map(module -> module.getIdentifier().toString()).toList();

        org.assertj.core.api.Assertions.assertThat(names)
                .containsExactlyInAnyOrder("identity", "scheduling", "booking", "notifications", "media");
    }

    @Test
    void writeModuleDocumentation() {
        new Documenter(modules).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}

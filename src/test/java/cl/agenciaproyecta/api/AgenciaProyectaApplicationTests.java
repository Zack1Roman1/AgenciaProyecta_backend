package cl.agenciaproyecta.api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Aporta las variables que ConfiguracionValidator exige al arrancar.
// La base de datos es H2 en memoria (src/test/resources/application.yaml).
@SpringBootTest(properties = {
		"JWT_SECRET=clave-solo-para-tests-de-al-menos-32-caracteres",
		"DB_PASSWORD=clave-solo-para-tests"
})
class AgenciaProyectaApplicationTests {

	@Test
	void contextLoads() {
	}

}

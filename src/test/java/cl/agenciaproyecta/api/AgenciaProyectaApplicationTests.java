package cl.agenciaproyecta.api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Aporta las variables que ConfiguracionValidator exige al arrancar.
// Las propiedades inline tienen prioridad sobre las variables de entorno del
// desarrollador (SPRING_PROFILES_ACTIVE, DB_URL, ADMIN_*, ...), de modo que el
// test siempre corre contra H2 en memoria y sin crear el administrador inicial.
@SpringBootTest(properties = {
		"JWT_SECRET=clave-solo-para-tests-de-al-menos-32-caracteres",
		"DB_PASSWORD=clave-solo-para-tests",
		"spring.datasource.url=jdbc:h2:mem:agenciaproyecta;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.flyway.enabled=false",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"ADMIN_EMAIL=",
		"ADMIN_PASSWORD="
})
class AgenciaProyectaApplicationTests {

	@Test
	void contextLoads() {
	}

}

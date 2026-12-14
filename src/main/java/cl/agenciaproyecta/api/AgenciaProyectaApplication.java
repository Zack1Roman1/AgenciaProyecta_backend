package cl.agenciaproyecta.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class AgenciaProyectaApplication {

	public static void main(String[] args) {
		SpringApplication.run(AgenciaProyectaApplication.class, args);
	}

}

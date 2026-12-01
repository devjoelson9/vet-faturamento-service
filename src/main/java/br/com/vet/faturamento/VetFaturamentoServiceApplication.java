package br.com.vet.faturamento;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class VetFaturamentoServiceApplication {

	public static void main(String[] args) {
		// Carrega o .env local (quando existir) e expõe as chaves como system properties.
		// Em containers as variáveis já vêm do docker-compose.
		Dotenv.configure()
				.ignoreIfMissing()
				.systemProperties()
				.load();

		SpringApplication.run(VetFaturamentoServiceApplication.class, args);
	}

}

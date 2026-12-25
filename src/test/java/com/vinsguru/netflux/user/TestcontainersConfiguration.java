package com.vinsguru.netflux.user;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.nio.file.Path;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

	// Runs before any singleton is created, so the key file exists when the application loads it
	@Bean
	static BeanFactoryPostProcessor testRsaKeyWriter() {
		return beanFactory -> TestRsaKey.writePrivateKey(Path.of("target/test-private-key.pem"));
	}

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse("postgres:latest"));
	}

}

package com.betpulse;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
		"betpulse.opendota.scheduler-enabled=false",
		"betpulse.opendota.result-scheduler-enabled=false",
		"betpulse.markets.resolution-scheduler-enabled=false",
		"betpulse.markets.close-grace=0s",
		"betpulse.settlement.scheduler-enabled=false",
		"betpulse.rate-limit.enabled=false",
		"betpulse.espn.scheduler-enabled=false",
		"betpulse.football.scheduler-enabled=false",
		"betpulse.basketball.scheduler-enabled=false",
        "betpulse.dota-series.scheduler-enabled=false"
})
public abstract class IntegrationTestBase {

	private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

	static {
		POSTGRES.start();
	}

	@DynamicPropertySource
	static void datasourceProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		registry.add("spring.datasource.username", POSTGRES::getUsername);
		registry.add("spring.datasource.password", POSTGRES::getPassword);
	}

}

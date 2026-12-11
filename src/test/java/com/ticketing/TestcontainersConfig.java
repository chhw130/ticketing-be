package com.ticketing;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.mysql.MySQLContainer;

/**
 * 테스트 전용 MySQL과 Redis. 테스트를 시작할 때 빈 컨테이너를 띄우고, 끝나면 버린다.
 * 그래서 테스트가 개발용 MySQL·Redis의 데이터를 건드리지 않는다.
 *
 * 테스트 클래스에 @Import(TestcontainersConfig.class)를 붙여 쓴다. 빠뜨리면 개발 DB에 연결되니 주의한다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

	// @ServiceConnection: 컨테이너의 주소·포트·계정을 datasource 설정에 자동으로 넣어 준다 (application.yml 값보다 우선)
	@Bean
	@ServiceConnection
	MySQLContainer mysql() {
		// 락 동작까지 같도록 docker-compose.yml과 같은 버전을 쓴다
		return new MySQLContainer("mysql:8.4")
				.withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci")
				.withUrlParam("rewriteBatchedStatements", "true");
	}

	@Bean
	@ServiceConnection(name = "redis")
	GenericContainer<?> redis() {
		return new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);
	}
}

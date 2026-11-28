package io.github.fernando_mariani.TechFixOrg;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TechFixOrgApplication {

	public static void main(String[] args) {
		SpringApplication.run(TechFixOrgApplication.class, args);
	}

}
